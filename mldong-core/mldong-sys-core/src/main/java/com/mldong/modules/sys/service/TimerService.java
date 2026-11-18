package com.mldong.modules.sys.service;

import cn.hutool.core.lang.Dict;
import com.mldong.base.CommonPage;
import com.mldong.timer.TimerModel;

import java.util.List;

/**
 * 定时任务服务（基础调度契约 2026-11-19 换代）。
 *
 * <p>对外只有一套任务标识：{@code page/detail} 吐出的 id 可以直接喂给
 * update/start/stop/executeImmediate/reset/detail，不需要换成类简单名。
 * 未知任务、非法表达式一律明确失败并带可定位原因，不再静默返回成功。</p>
 */
public interface TimerService {
    /**
     * 停止：阻止新的周期执行，不强杀已进入 action 的执行。
     */
    Dict stop(String name);

    /**
     * 启动：按当前生效表达式装配真实处理器后开始调度。
     */
    Dict start(String name);

    /**
     * 分页查询
     */
    CommonPage<TimerModel> page(Dict param);

    /**
     * 重置：默认/当前 cron 均恢复代码声明值、备注恢复默认名称，保持启停状态，不清历史。
     * <p>需要显式 {@code ids}；空清单明确失败，不暗中扩大为全量。</p>
     *
     * @return 逐项结果 {@code {total, successCount, failCount, items:[{id,success,msg}]}}
     */
    Dict reset(List<String> names);

    /**
     * 修改：运行态也保存并按新表达式重排后续触发；仅改备注不重排。
     */
    Dict update(String id, String remark, String redisCron);

    /**
     * 详情
     */
    TimerModel getById(String id);

    /**
     * 立即执行（同步）：停止状态也可显式跑一次，不改周期状态。
     *
     * @return {@code {executed, reason, costMs}}；处理器抛错时整体按业务异常返回，不返回成功
     */
    Dict executeImmediate(String id);
}
