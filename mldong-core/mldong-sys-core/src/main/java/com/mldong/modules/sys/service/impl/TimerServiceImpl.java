package com.mldong.modules.sys.service.impl;

import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.lang.Dict;
import cn.hutool.core.util.ObjectUtil;
import cn.hutool.core.util.PageUtil;
import cn.hutool.core.util.StrUtil;
import org.dromara.hutool.cron.pattern.CronPattern;
import com.mldong.base.CommonPage;
import com.mldong.exception.ServiceException;
import com.mldong.modules.sys.service.TimerService;
import com.mldong.timer.TimerCache;
import com.mldong.timer.TimerConfigGuard;
import com.mldong.timer.TimerExecutionGateway;
import com.mldong.timer.TimerModel;
import com.mldong.timer.TimerScheduler;
import com.mldong.timer.TimerStateEnum;
import com.mldong.timer.TimerTaskRunner;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.aop.support.AopUtils;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/**
 * 定时任务服务实现（基础调度契约 2026-11-19 换代，方案 §3.2/§3.3/§4.1/§4.2）。
 *
 * <p>四条硬线：</p>
 * <ol>
 *   <li>周期条目与立即执行共用 {@link TimerExecutionGateway}，任务体永远绑真实 runner.action()，
 *       重建时不会退化成空函数或只写时间戳的占位回调。</li>
 *   <li>先准备后切换：解析任务、校验表达式、确认处理器都在写入之前完成；准备失败旧配置旧调度原样保留。</li>
 *   <li>同任务管理操作串行（Redis 持有者锁），避免旧快照把已停止任务拉起或丢已提交修改。</li>
 *   <li>未知任务明确失败，缓存缺项按注册信息核定恢复并留痕，不无声成功。</li>
 * </ol>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class TimerServiceImpl implements TimerService {

    private final Map<String, TimerTaskRunner> timerTaskRunnerMap;
    private final TimerCache timerCache;
    private final TimerScheduler timerScheduler;
    private final TimerExecutionGateway timerExecutionGateway;

    /** 已注册处理器的解析结果：对外 id、缓存/调度标识、真实处理器。 */
    private static class Handle {
        final String publicId;
        final String cacheKey;
        final TimerTaskRunner runner;

        Handle(String publicId, String cacheKey, TimerTaskRunner runner) {
            this.publicId = publicId;
            this.cacheKey = cacheKey;
            this.runner = runner;
        }
    }

    // ==================== 标识统一解析 ====================

    private Handle resolve(String publicId) {
        if (StrUtil.isEmpty(publicId)) {
            ServiceException.throwBiz(99999999, "任务标识是必填项");
        }
        TimerTaskRunner runner = timerTaskRunnerMap.get(publicId);
        String beanName = publicId;
        if (runner == null) {
            // 兼容按类简单名提交（历史读数与部分前端入口用形状不一的标识）
            for (Map.Entry<String, TimerTaskRunner> entry : timerTaskRunnerMap.entrySet()) {
                if (StrUtil.equalsIgnoreCase(AopUtils.getTargetClass(entry.getValue()).getSimpleName(), publicId)) {
                    runner = entry.getValue();
                    beanName = entry.getKey();
                    break;
                }
            }
        }
        if (runner == null) {
            for (Map.Entry<String, TimerTaskRunner> entry : timerTaskRunnerMap.entrySet()) {
                if (StrUtil.equalsIgnoreCase(entry.getKey(), publicId)) {
                    runner = entry.getValue();
                    beanName = entry.getKey();
                    break;
                }
            }
        }
        if (runner == null) {
            ServiceException.throwBiz(99999999, "任务不存在：" + publicId);
        }
        if (runner.isXxlJob()) {
            ServiceException.throwBiz(99999999,
                    "任务 " + beanName + " 走外部调度平台（isXxlJob=true），不由本地管理入口操作");
        }
        if (StrUtil.isEmpty(runner.getCron())) {
            ServiceException.throwBiz(99999999, "任务 " + beanName + " 未声明默认表达式，无法装配周期调度");
        }
        return new Handle(beanName, AopUtils.getTargetClass(runner).getSimpleName(), runner);
    }

    /** 缓存缺项按注册信息与代码默认值核定恢复（无声成功是禁项）。 */
    private TimerModel loadOrRebuild(Handle handle) {
        TimerModel model = timerCache.get(handle.cacheKey);
        if (model == null) {
            log.warn("任务 {} 管理缓存缺项，按注册信息与代码默认值核定恢复", handle.cacheKey);
            model = new TimerModel().build(handle.runner);
            timerCache.put(handle.cacheKey, model);
        }
        model.setTimerName(handle.cacheKey);
        return model;
    }

    /** 同任务管理操作串行（配置版本冲突明确反馈，不靠等待长时间 action 结束）。 */
    private final TimerConfigGuard timerConfigGuard;

    private <T> T underManagementLock(String cacheKey, Supplier<T> operation) {
        return timerConfigGuard.underLock(cacheKey, operation);
    }

    private void validateCron(String cron) {
        if (StrUtil.isEmpty(cron)) {
            ServiceException.throwBiz(99999999, "redisCron是必填项");
        }
        try {
            new CronPattern(cron);
        } catch (Exception e) {
            ServiceException.throwBiz(99999999, "cron表达式不合法：" + cron);
        }
    }

    /** 按当前状态装配或撤下周期条目；停止态只存配置不注册周期执行。 */
    private void applySchedule(Handle handle, TimerModel model) {
        if (TimerStateEnum.RUNNING.getCode().equals(model.getState())) {
            timerScheduler.schedule(handle.cacheKey, model.getRedisCron(), handle.runner);
        } else {
            timerScheduler.remove(handle.cacheKey);
        }
    }

    /** 仅在本进程仍持有本次配置版本时补偿，不覆盖之后的管理修改。 */
    private boolean restoreIfCurrent(String cacheKey, String expectedCron, TimerModel model, String oldCron) {
        TimerModel current = timerCache.get(cacheKey);
        if (current == null || !StrUtil.equals(current.getRedisCron(), expectedCron)) {
            log.warn("任务 {} 配置已被后续管理修改（现值={}），本次不回滚", cacheKey,
                    current == null ? "缺项" : current.getRedisCron());
            return false;
        }
        model.setRedisCron(oldCron);
        timerCache.put(cacheKey, model);
        return true;
    }

    // ==================== 管理入口 ====================

    @Override
    public Dict start(String name) {
        Handle handle = resolve(name);
        return underManagementLock(handle.cacheKey, () -> {
            TimerModel model = loadOrRebuild(handle);
            boolean alreadyRunning = TimerStateEnum.RUNNING.getCode().equals(model.getState());
            if (alreadyRunning && timerScheduler.isScheduled(handle.cacheKey)) {
                return Dict.create().set("id", handle.publicId).set("changed", false)
                        .set("msg", "任务已在运行，未重建调度、未改变下一次触发");
            }
            model.setState(TimerStateEnum.RUNNING.getCode());
            timerCache.put(handle.cacheKey, model);
            try {
                timerScheduler.schedule(handle.cacheKey, model.getRedisCron(), handle.runner);
            } catch (Exception e) {
                if (alreadyRunning) {
                    restoreIfCurrent(handle.cacheKey, model.getRedisCron(), model, model.getRedisCron());
                }
                model.setState(TimerStateEnum.STOP.getCode());
                timerCache.put(handle.cacheKey, model);
                log.error("任务 {} 启动装配失败", handle.cacheKey, e);
                ServiceException.throwBiz(99999999, "启动失败：" + e.getMessage());
            }
            return Dict.create().set("id", handle.publicId).set("changed", true)
                    .set("state", model.getState()).set("redisCron", model.getRedisCron());
        });
    }

    @Override
    public Dict stop(String name) {
        Handle handle = resolve(name);
        return underManagementLock(handle.cacheKey, () -> {
            TimerModel model = loadOrRebuild(handle);
            timerScheduler.remove(handle.cacheKey);
            if (!TimerStateEnum.STOP.getCode().equals(model.getState())) {
                model.setState(TimerStateEnum.STOP.getCode());
                timerCache.put(handle.cacheKey, model);
            }
            return Dict.create().set("id", handle.publicId).set("state", TimerStateEnum.STOP.getCode())
                    .set("msg", "已停止周期准入；已进入 action 的执行自然结束");
        });
    }

    @Override
    public Dict update(String id, String remark, String redisCron) {
        validateCron(redisCron);                     // 准备阶段：先验后写
        Handle handle = resolve(id);
        return underManagementLock(handle.cacheKey, () -> {
            TimerModel model = loadOrRebuild(handle);
            String oldCron = model.getRedisCron();
            Integer state = model.getState();
            boolean planChanged = !StrUtil.equals(oldCron, redisCron);
            boolean remarkChanged = !StrUtil.equals(StrUtil.nullToEmpty(model.getRemark()),
                    StrUtil.nullToEmpty(remark));
            if (!planChanged && !remarkChanged) {
                return Dict.create().set("id", handle.publicId).set("rescheduled", false)
                        .set("msg", "配置无变化，未重建调度、未改变下一次触发");
            }
            if (remark != null) {
                model.setRemark(remark);
            }
            if (planChanged) {
                model.setRedisCron(redisCron);
            }
            timerCache.put(handle.cacheKey, model);
            if (!planChanged) {
                return Dict.create().set("id", handle.publicId).set("rescheduled", false)
                        .set("msg", "仅改备注：计划版本与下一次触发不变");
            }
            try {
                applySchedule(handle, model);
            } catch (Exception e) {
                boolean compensated = restoreIfCurrent(handle.cacheKey, redisCron, model, oldCron);
                if (compensated) {
                    try {
                        applySchedule(handle, model);
                    } catch (Exception inner) {
                        log.error("任务 {} 回滚后重新装配仍失败", handle.cacheKey, inner);
                        ServiceException.throwBiz(99999999, "调度切换失败且回滚装配失败，任务已暂停新准入，需人工 reset 或 start 重建："
                                + inner.getMessage());
                    }
                    ServiceException.throwBiz(99999999, "调度切换失败，已恢复旧配置与旧调度：" + e.getMessage());
                }
                ServiceException.throwBiz(99999999, "调度切换失败且配置已被后续修改，未回滚；请按权威状态重新加载后处理："
                        + e.getMessage());
            }
            return Dict.create().set("id", handle.publicId).set("rescheduled", true)
                    .set("state", state).set("redisCron", redisCron);
        });
    }

    @Override
    public Dict reset(List<String> names) {
        if (CollectionUtil.isEmpty(names)) {
            ServiceException.throwBiz(99999999,
                    "ids 是必填项：空清单不会扩大为全量重置，需要全量时请显式提交任务清单");
        }
        List<String> targets = new ArrayList<>(new LinkedHashSet<>(names));
        // 预检：任一标识未知即整单不写入（"预检失败不写入"）
        List<Handle> handles = targets.stream().map(this::resolve).collect(Collectors.toList());
        List<Dict> items = new ArrayList<>();
        int success = 0;
        for (Handle handle : handles) {
            Dict item = Dict.create().set("id", handle.publicId);
            try {
                underManagementLock(handle.cacheKey, () -> {
                    TimerModel model = loadOrRebuild(handle);
                    String defaultCron = handle.runner.getCron();
                    String defaultRemark = handle.runner.getName();
                    boolean planChanged = !StrUtil.equals(model.getRedisCron(), defaultCron)
                            || !StrUtil.equals(model.getCron(), defaultCron);
                    model.setCron(defaultCron);
                    model.setRedisCron(defaultCron);
                    model.setRemark(defaultRemark);
                    timerCache.put(handle.cacheKey, model);
                    if (planChanged) {
                        applySchedule(handle, model);
                    }
                    return item.set("success", true)
                            .set("rescheduled", planChanged)
                            .set("state", model.getState())
                            .set("redisCron", defaultCron);
                });
                success++;
            } catch (Exception e) {
                log.error("任务 {} 重置失败", handle.cacheKey, e);
                item.set("success", false).set("msg", e.getMessage());
            }
            items.add(item);
        }
        return Dict.create().set("total", items.size()).set("successCount", success)
                .set("failCount", items.size() - success).set("items", items);
    }

    @Override
    public Dict executeImmediate(String id) {
        Handle handle = resolve(id);
        TimerExecutionGateway.Result result =
                timerExecutionGateway.executeNow(handle.cacheKey, handle.runner);
        if (result.isFailure()) {
            ServiceException.throwBiz(99999999, "任务执行失败：" + result.error.getMessage());
        }
        return Dict.create().set("id", handle.publicId).set("executed", result.executed)
                .set("reason", result.reason).set("costMs", result.costMs);
    }

    @Override
    public TimerModel getById(String id) {
        Handle handle = resolve(id);
        TimerModel model = timerCache.get(handle.cacheKey);
        if (model == null) {
            model = loadOrRebuild(handle);
        }
        model.setId(handle.publicId);
        model.setTimerName(handle.publicId);
        return model;
    }

    @Override
    public CommonPage<TimerModel> page(Dict param) {
        List<TimerModel> timerModelList = new ArrayList<>();
        List<TimerModel> finalTimerModelList = timerModelList;
        timerTaskRunnerMap.keySet().forEach(key -> {
            TimerTaskRunner timerTaskRunner = timerTaskRunnerMap.get(key);
            String cacheKey = AopUtils.getTargetClass(timerTaskRunner).getSimpleName();
            TimerModel timerModel = timerCache.get(cacheKey);
            if (timerModel != null && !timerTaskRunner.isXxlJob()) {
                // 对外 id 用 Bean 名；缓存/调度标识仍是类简单名，由 resolve 统一映射
                timerModel.setId(key);
                timerModel.setTimerName(key);
                timerModel.setActionClass(AopUtils.getTargetClass(timerTaskRunner).getName());
                finalTimerModelList.add(timerModel);
            }
        });
        if (StrUtil.isNotEmpty(param.getStr("keywords"))) {
            timerModelList = timerModelList.stream().filter(timerModel ->
                    StrUtil.containsAnyIgnoreCase(timerModel.getTimerName(), param.getStr("keywords"))
                            || StrUtil.containsAnyIgnoreCase(timerModel.getRemark(), param.getStr("keywords"))
            ).collect(Collectors.toList());
        }
        if (param.getInt("m_EQ_state") != null) {
            timerModelList = timerModelList.stream().filter(timerModel ->
                    param.getInt("m_EQ_state").equals(timerModel.getState())
            ).collect(Collectors.toList());
        }

        int pageNum = param.get("pageNum", 1);
        int pageSize = param.get("pageSize", 10);
        int start = PageUtil.getStart(pageNum - 1, pageSize);
        int end = Math.min(start + pageSize, timerModelList.size());
        if (start > end) {
            start = end;
        }
        List<TimerModel> pageRows = timerModelList.subList(start, end);

        CommonPage<TimerModel> page = new CommonPage<>();
        page.setPageNum(pageNum);
        page.setPageSize(pageSize);
        page.setRecordCount(timerModelList.size());
        page.setRows(pageRows);
        page.setTotalPage(PageUtil.totalPage(timerModelList.size(), pageSize));
        return page;
    }
}
