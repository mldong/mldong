package com.mldong.modules.wf.event;

import cn.hutool.core.convert.Convert;
import cn.hutool.core.util.StrUtil;
import com.mldong.jeeflow.core.JeeflowEngine;
import com.mldong.jeeflow.core.ServiceContext;
import com.mldong.jeeflow.domain.ProcessInstance;
import com.mldong.jeeflow.domain.ProcessTask;
import com.mldong.jeeflow.enums.ProcessEventTypeEnum;
import com.mldong.jeeflow.event.ProcessEvent;
import com.mldong.jeeflow.event.ProcessEventListener;
import com.mldong.jeeflow.spi.IProcessRepository;
import com.mldong.modules.sys.api.MessageApi;
import com.mldong.modules.sys.api.UserApi;
import com.mldong.modules.sys.enums.MessageTypeEnum;
import com.mldong.web.LoginUserHolder;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import jakarta.annotation.PostConstruct;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;

/**
 * wf 流程事件 → sys 站内信 消息监听器（issues/13 根因闭环）。
 *
 * <p>分工（与统一 spec 一致）：<b>引擎只 fire 事件</b>（任务落库后 fire PROCESS_TASK_START、
 * 实例办结/拒绝 fire PROCESS_INSTANCE_END，对齐内置版 CreateTaskHandler / EndProcessHandler
 * 时机），<b>不保证消息落库</b>；"事件 → 消息全量字段" 的组装 + 消息持久化是<b>集成层职责</b>。
 * 本监听器就是 Java 集成层的这个"事件→消息"装配。</p>
 *
 * <p>语义对齐内置版 WfMessageProcessEventListener + WfMessageUtil + WfMessageHandlerImpl 的
 * <b>可观测行为</b>（内置版 wf 模块在本集成仓已删除，此处按 jeeflow 引擎事件重写等价装配）：
 * <ul>
 *   <li>PROCESS_TASK_START    → TODO(10)   接收人 = 任务处理人（actorIds，纯数字/去重/去空）</li>
 *   <li>PROCESS_INSTANCE_END  → NOTICE(20) 接收人 = 发起人（createUser）
 *       —— 引擎在 finish/reject 两条路径都 fire，故办结与拒绝都通知发起人</li>
 *   <li>CC_CREATE             → NOTICE(20) 接收人 = 事件直传的抄送人（ccActorId，issues/102 六语言统一）
 *       —— 引擎在 createCcInstance 逐行落库后逐抄送人 fire（ccActorId 直传事件体，免反查 cc 表），
 *       标题「你被抄送：{流程名}」/ 正文「{发起人}发起的【{流程名}】已抄送给你，请知悉。」
 *       / url「/wf/process-instance/index?id={instId}」，与 PHP 参考实现 v1.3.8 逐项一致</li>
 *   <li>PROCESS_INSTANCE_START → 不产生消息（instance-start 接收人为空被过滤）</li>
 * </ul>
 *
 * <p>三条铁律（与内置版一致）：
 * <ol>
 *   <li>开关 {@code g.wf-message-enabled}（默认 true）关闭 → 直接跳过（性能 0 损耗）</li>
 *   <li>全局 try/catch：消息任何异常只打日志，绝不打断审批主流程</li>
 *   <li>接收人过滤：去空、仅纯数字 ID、去重；过滤后为空则不发</li>
 * </ol>
 *
 * <p>装配方式：jeeflow 引擎的 {@link ServiceContext} 是 {@code SimpleContext}（纯 Map），
 * {@code ProcessPublisher.notify} 经 {@code findList(ProcessEventListener.class)} 查找监听器，
 * <b>不自动发现 Spring bean</b>。故本类在 {@code @PostConstruct} 把自身 {@code put} 进
 * ServiceContext（注入 {@link JeeflowEngine} 仅为保证引擎上下文已初始化，与
 * WfHandlerRegistryConfig 同款顺序约束）。</p>
 *
 * @author mldong
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class WfMessageProcessEventListener implements ProcessEventListener {

    /** 工作流业务子分类 code（内置版 WfMessageHandlerImpl.BIZ_TYPE_WORKFLOW 的子分类部分） */
    private static final String BIZ_TYPE_WORKFLOW_SUB = "WORKFLOW";

    /**
     * 当前端（appCode）的工作流 bizType = {@code {appCode}_WORKFLOW}。
     *
     * <p>Java 消息中心是多端隔离的：{@code MessageServiceImpl.page/getUnreadCount/setRead}
     * 都按 {@code biz_type LIKE '<appCode>_%'} 过滤（{@code MenuAppCodeEnum}/{@code BizTypeCodes}
     * 契约）。故监听器落库必须带上<b>发起端</b>的 appCode 前缀，与读端 {@code LoginUserHolder}
     * 同源取 appCode，保证「谁发起、落在谁的端、读端按同 appCode 过滤可见」。写裸 {@code WORKFLOW}
     * 会被读端 {@code LIKE '<appCode>_%'} 全部滤掉（BS/WEB 端 appCode=PLATFORM → 恒 0，
     * 即 issues/#13「messagePage 恒空」的第二个根因）。goframe/salvo 读端无前缀过滤、salvo 无
     * biz_type 列，故裸 {@code WORKFLOW} 在它们那侧仍成立——前缀是 Java 基座多端隔离的专属要求。</p>
     */
    private String workflowBizType() {
        String appCode = LoginUserHolder.getAppCode();
        return StrUtil.isEmpty(appCode) ? BIZ_TYPE_WORKFLOW_SUB : appCode + "_" + BIZ_TYPE_WORKFLOW_SUB;
    }

    /** 依赖 JeeflowEngine 保证引擎上下文（ServiceContext）已初始化，可安全 put */
    private final JeeflowEngine jeeflowEngine;
    /** jeeflow 引擎仓储（任务/实例/定义反查，SPI bean：jeeflowProcessRepository） */
    private final IProcessRepository repository;
    /** sys 站内信发送（SPI bean：MessageProvider） */
    private final MessageApi messageApi;
    /** sys 用户查询（realName，SPI bean） */
    private final UserApi userApi;
    /** 工作流消息开关（application.yml 配置，默认 true） */
    @Value("${g.wf-message-enabled:true}")
    private boolean wfMessageEnabled;

    // ─── L2-30 门禁 · 事件流水 sink（spec 11-events §11.3/§11.8，13 栈共用协议）──────────
    // 硬要求：JEEFLOW_GATE_EVENT_SINK 未设 / 非 "1" ⇒ 整个 sink 一行逻辑都不执行（产品默认行为零影响）。
    // static final 只在类加载时求值一次，关闭态运行期余下的是一次布尔短路——不读 env、不取 bean、不碰 redis。
    private static final boolean GATE_EVENT_SINK_ENABLED =
            "1".equals(System.getenv("JEEFLOW_GATE_EVENT_SINK"));
    /** 事件流水 key 前缀（逐字协议：jeeflow:gate:events:&lt;instanceId&gt;） */
    private static final String GATE_EVENT_KEY_PREFIX = "jeeflow:gate:events:";
    /** 事件流水 TTL：每次 push 后 EXPIRE 1800s */
    private static final Duration GATE_EVENT_TTL = Duration.ofSeconds(1800);

    /**
     * sink 用的 redis 客户端：<b>复用框架既有</b> {@code StringRedisTemplate}
     * （与 {@code com.mldong.auth.RefreshTokenManager} 同款用法，同一 spring.redis.* 连接工厂，
     * 故 {@code REDIS_DB} 库号/密码/哨兵等配置一并继承）。零新建连接池、零新配置项、零新依赖
     * （spring-data-redis 经 mldong-wf-api → mldong-base → spring-boot-starter-data-redis 传递可得）。
     * <p>{@code required = false}：sink 关闭时即使该 bean 不存在也不会让本监听器创建失败，启动行为不变。</p>
     */
    @Autowired(required = false)
    private StringRedisTemplate gateRedisTemplate;

    @PostConstruct
    public void register() {
        // 显式注册进引擎上下文（SimpleContext 不自动发现 Spring bean）
        ServiceContext.put("wfMessageListener", this);
    }

    @Override
    public void onEvent(ProcessEvent event) {
        // L2-30 门禁：先把事件流水落进 redis（RPUSH 保序；按引擎 fire 的原始次序立即写，
        // 不进下面的 afterCommit 队列），再走原有「事件→站内信」装配。env 未开 ⇒ 整段不执行。
        if (GATE_EVENT_SINK_ENABLED) {
            writeGateEventSink(event);
        }
        // 铁律 1：开关关闭 → 直接跳过（性能 0 损耗）
        if (!wfMessageEnabled) {
            return;
        }
        ProcessEventTypeEnum type = event.getEventType();
        Long sourceId = event.getSourceId();
        if (type == null || sourceId == null) {
            return;
        }
        // 铁律 2：全局异常捕获 → 绝不影响流程引擎
        try {
            Runnable action;
            switch (type) {
                case PROCESS_TASK_START:
                    // 任务开始（新待办 / 分支节点 / 退回重办 都会触发）→ 给处理人发 TODO 待办
                    action = () -> handleTaskStart(sourceId);
                    break;
                case PROCESS_INSTANCE_END:
                    // 实例办结（finish 或 reject 都 fire）→ 给发起人发 NOTICE
                    action = () -> handleInstanceEnd(sourceId);
                    break;
                case CC_CREATE:
                    // 抄送知会（issues/102）：接收人 = 事件直传 ccActorId（免反查 cc 表）→ 给抄送人发 NOTICE
                    action = () -> handleCcCreate(sourceId, event.getCcActorId());
                    break;
                default:
                    // PROCESS_INSTANCE_START（接收人为空被过滤）：不产生消息
                    return;
            }
            // 引擎在事务内同步 fire 事件（CreateTaskHandler 于 runInTx 内调 notify）。
            // 监听器反查任务/处理人走独立自动提交连接（JdbcProcessRepository.findTaskById →
            // dataSource.getConnection），READ COMMITTED 下事务未提交前读不到刚落库的 task/actor，
            // 当场处理会漏发 TODO（NOTICE 因实例已在上一事务提交而侥幸正常）。
            // 故延迟到引擎事务 afterCommit：此时 task/instance 已落库可见，且回滚场景不会误发消息。
            afterCommitIfActive(action);
        } catch (Throwable e) {
            // 非常关键：引擎不会因为消息而中断
            log.error("[工作流消息] 监听器异常（已忽略，不影响流程）", e);
        }
    }

    /**
     * 当前线程有活跃事务 → 注册 {@code afterCommit} 延后执行（事件在引擎事务内 fire，须等提交后
     * 反查/落消息）；无事务（如不经事务模板的路径）→ 立即执行。落消息异常只打日志（铁律 2 兜底）。
     */
    private void afterCommitIfActive(Runnable action) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    try {
                        action.run();
                    } catch (Throwable e) {
                        log.error("[工作流消息] afterCommit 落消息异常（已忽略，不影响流程）", e);
                    }
                }
            });
        } else {
            action.run();
        }
    }

    /**
     * L2-30 门禁事件流水：key {@code jeeflow:gate:events:<instanceId>}，<b>RPUSH</b> 保序，
     * value 逐字 {@code <code>|<规范名>|<sourceId>}（sourceId 取不到写 {@code -}），
     * 每次 push 后 EXPIRE 1800s。
     *
     * <p>规范名与码值一律取自引擎 {@link ProcessEventTypeEnum}（{@code name()} / {@code getCode()}），
     * 本类<b>不持有任何数字表</b>——引擎按 spec §11.3 补齐 1..9 后集成层无需改动，新事件自动进流水；
     * 也符合 §11.2 原则 3「集成层跨语言判据一律用规范名」。</p>
     *
     * <p>instanceId 取法：优先取事件载荷 {@code data.instanceId}（任务类事件 code 3/5/6/7 的
     * sourceId 是 {@code taskId}，只有载荷里的 instanceId 才能把整条流归到同一个 key），
     * 取不到才退回 sourceId（实例起止/抄送类事件 sourceId 本身即 instanceId）。</p>
     *
     * <p>异常隔离：sink 任何异常只打日志（spec §11.5），既不打断审批主流程，也不影响后续消息装配。</p>
     */
    private void writeGateEventSink(ProcessEvent event) {
        try {
            ProcessEventTypeEnum type = event.getEventType();
            Long sourceId = event.getSourceId();
            if (type == null) {
                return;
            }
            Long instanceId = event.getData() == null ? null : event.getData().getLong("instanceId");
            if (instanceId == null) {
                instanceId = sourceId;
            }
            if (instanceId == null || gateRedisTemplate == null) {
                return;
            }
            String key = GATE_EVENT_KEY_PREFIX + instanceId;
            String line = type.getCode() + "|" + type.name() + "|" + (sourceId == null ? "-" : sourceId);
            gateRedisTemplate.opsForList().rightPush(key, line);
            gateRedisTemplate.expire(key, GATE_EVENT_TTL);
        } catch (Throwable e) {
            log.error("[工作流门禁] 事件流水 sink 异常（已忽略，不影响流程）", e);
        }
    }

    /** 任务开始（新待办）：接收人 = 当前任务处理人，TODO */
    private void handleTaskStart(Long taskId) {
        ProcessTask task = repository.findTaskById(taskId);
        if (task == null) {
            return;
        }
        ProcessInstance instance = repository.findInstanceById(task.getProcessInstanceId());
        if (instance == null) {
            return;
        }
        List<Long> receivers = toReceivers(task.getActorIds());
        if (receivers.isEmpty()) {
            return;
        }
        String processName = processName(instance);
        String nodeName = task.getDisplayName();
        String startUserName = userName(instance.getOperator());
        String title = StrUtil.format("待审批：{}（{}）", processName, nodeName);
        String content = StrUtil.format("{}发起的流程已到达【{}】节点，请及时处理。", startUserName, nodeName);
        String url = StrUtil.format("/wf/process-task/todo?id={}&processInstanceId={}",
                task.getTaskId(), task.getProcessInstanceId());
        sendBatch(receivers, title, content, MessageTypeEnum.TODO, instance.getInstanceId(), url,
                senderId(instance), startUserName);
    }

    /** 实例办结（finish/reject）：接收人 = 发起人，NOTICE */
    private void handleInstanceEnd(Long instanceId) {
        ProcessInstance instance = repository.findInstanceById(instanceId);
        if (instance == null) {
            return;
        }
        List<Long> receivers = toReceivers(one(instance.getCreateUser()));
        if (receivers.isEmpty()) {
            return;
        }
        String processName = processName(instance);
        String title = StrUtil.format("流程已办结：{}", processName);
        String content = "你发起的流程已全部审批完成，正式归档。";
        String url = StrUtil.format("/wf/process-instance/index?id={}", instanceId);
        sendBatch(receivers, title, content, MessageTypeEnum.NOTICE, instanceId, url,
                senderId(instance), userName(instance.getOperator()));
    }

    /**
     * 抄送知会（CC_CREATE / issues/102 六语言统一）：接收人 = 事件直传的 {@code ccActorId}
     * （免反查 cc 表），NOTICE(20)。标题/正文/url 与 PHP 参考实现（jeeflow-php v1.3.8 /
     * mldong-laravel-jeeflow {@code onCcCreate}）逐项一致；接收人过滤复用 {@link #toReceivers}
     * （trim / 非空 / 仅纯数字 / 去重 / 空则不发，铁律 3）。
     */
    private void handleCcCreate(Long instanceId, String ccActorId) {
        List<Long> receivers = toReceivers(one(ccActorId));
        if (receivers.isEmpty()) {
            return;
        }
        ProcessInstance instance = repository.findInstanceById(instanceId);
        if (instance == null) {
            return;
        }
        String processName = processName(instance);
        String startUserName = userName(instance.getOperator());
        String title = StrUtil.format("你被抄送：{}", processName);
        String content = StrUtil.format("{}发起的【{}】已抄送给你，请知悉。", startUserName, processName);
        String url = StrUtil.format("/wf/process-instance/index?id={}", instanceId);
        sendBatch(receivers, title, content, MessageTypeEnum.NOTICE, instanceId, url,
                senderId(instance), startUserName);
    }

    // ─── helpers ────────────────────────────────────────────────────────────────

    private void sendBatch(List<Long> receivers, String title, String content, MessageTypeEnum type,
                           Long bizId, String url, Long senderId, String senderName) {
        messageApi.batchSendMessage(receivers, title, content, type.getCode(), workflowBizType(), bizId, url,
                senderId, senderName, cn.hutool.core.lang.Dict.create());
    }

    private static Long senderId(ProcessInstance instance) {
        Long id = parseLong(instance.getOperator());
        return id != null ? id : 0L;
    }

    /** 流程名：定义 displayName（对齐 facade.instanceDetail / issues/15），回落 autoGenTitle / businessNo */
    private String processName(ProcessInstance instance) {
        if (instance.getDefineId() != null) {
            ProcessInstance.ProcessDefine define = repository.findDefineById(instance.getDefineId());
            if (define != null && StrUtil.isNotBlank(define.getDisplayName())) {
                return define.getDisplayName();
            }
        }
        String title = instance.getVariables() == null ? null : instance.getVariables().getStr("autoGenTitle");
        if (StrUtil.isNotBlank(title)) {
            return title;
        }
        return StrUtil.blankToDefault(instance.getBusinessNo(), "流程");
    }

    /** 发起人 realName（best-effort，查不到返回空串） */
    private String userName(String userId) {
        Long id = parseLong(userId);
        if (id == null) {
            return "";
        }
        try {
            cn.hutool.core.lang.Dict user = userApi.findById(id);
            return user == null ? "" : StrUtil.nullToEmpty(user.getStr("realName"));
        } catch (Exception e) {
            return "";
        }
    }

    /** 接收人过滤（对齐内置 WfMessageUtil）：去空、仅纯数字 ID、去重、保序 */
    private static List<Long> toReceivers(List<String> ids) {
        LinkedHashSet<Long> set = new LinkedHashSet<>();
        if (ids != null) {
            for (String id : ids) {
                Long v = parseLong(id);
                if (v != null) {
                    set.add(v);
                }
            }
        }
        return new ArrayList<>(set);
    }

    private static List<String> one(String v) {
        List<String> l = new ArrayList<>(1);
        l.add(v);
        return l;
    }

    /** 纯数字 ID（对齐 hutool StrUtil.isNumeric：全 0-9）→ Long；否则 null */
    private static Long parseLong(String s) {
        if (s == null) {
            return null;
        }
        String t = s.trim();
        if (t.isEmpty()) {
            return null;
        }
        for (int i = 0; i < t.length(); i++) {
            char c = t.charAt(i);
            if (c < '0' || c > '9') {
                return null;
            }
        }
        return Convert.toLong(t);
    }
}
