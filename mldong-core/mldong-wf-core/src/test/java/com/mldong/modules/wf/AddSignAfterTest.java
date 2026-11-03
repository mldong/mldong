package com.mldong.modules.wf;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.lang.Dict;
import cn.hutool.core.util.ReflectUtil;
import org.dromara.hutool.json.JSONUtil;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.config.GlobalConfig;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.core.toolkit.GlobalConfigUtils;
import com.mldong.exception.ServiceException;
import com.mldong.modules.sys.api.UserApi;
import com.mldong.modules.wf.api.WfUserApi;
import com.mldong.modules.wf.engine.cfg.Configuration;
import com.mldong.modules.wf.engine.core.AddSignSupport;
import com.mldong.modules.wf.engine.core.FlowEngineImpl;
import com.mldong.modules.wf.engine.core.ServiceContext;
import com.mldong.modules.wf.engine.model.ProcessModel;
import com.mldong.modules.wf.engine.parser.ModelParser;
import com.mldong.modules.wf.entity.ProcessDefine;
import com.mldong.modules.wf.entity.ProcessInstance;
import com.mldong.modules.wf.entity.ProcessTask;
import com.mldong.modules.wf.entity.ProcessTaskActor;
import com.mldong.modules.wf.enums.FlowConst;
import com.mldong.modules.wf.enums.ProcessInstanceStateEnum;
import com.mldong.modules.wf.enums.ProcessSubmitTypeEnum;
import com.mldong.modules.wf.enums.ProcessTaskStateEnum;
import com.mldong.modules.wf.mapper.ProcessInstanceMapper;
import com.mldong.modules.wf.mapper.ProcessTaskActorMapper;
import com.mldong.modules.wf.mapper.ProcessTaskMapper;
import com.mldong.modules.wf.service.ProcessDefineService;
import com.mldong.modules.wf.service.ProcessInstanceService;
import com.mldong.modules.wf.service.impl.ProcessTaskServiceImpl;
import com.mldong.modules.wf.engine.util.FlowUtil;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

/**
 * 「后加签（可重复）」内置引擎线验收——语义照 jeeflow 参考实现
 * {@code com.mldong.jeeflow.test.AddSignAfterTest} 十六格移植，外加一格
 * 「控制键跨请求复活」根因守卫（第十七格）。
 *
 * <p>boot3 移植注：本仓 JSON 腿走 hutool6（{@code org.dromara.hutool.json}），任务/实例变量
 * 读回后标量是 {@code JSONPrimitive} 包装（{@code toString()} 带 JSON 引号），
 * 故轮次读取一律走 {@link AddSignSupport#roundOf}、裸值比较先过
 * {@link AddSignSupport#plainValue} 拆包装——断言语义与 boot2 那份逐字一致。</p>
 *
 * <p>夹具走内联 JSON，<b>不碰共享 flows 目录</b>（内置线没有那份跨语言副本）。</p>
 *
 * <p>仓储替身：{@link MemoryTaskService} 沿用生产 {@code ProcessTaskServiceImpl} 的
 * 建单/办结/废弃/血缘/分支归属逻辑，只把 Mapper 换成内存实现；
 * {@code getDoingTaskList} / {@code getDoneTaskList} / {@code getTaskActors} 三个纯查询腿
 * 直接读内存（生产里它们把条件拼进 SQL，内存替身不解释 Wrapper）。
 * 读写都走拷贝，所以"报错时任务行不得被办结"这类断言打的是仓储读回值，不是引擎手里那个对象。</p>
 *
 * @author mldong
 */
public class AddSignAfterTest {

    private FlowEngineImpl engine;
    private Memory memory;
    private static int seq;

    private static final int AGREE = ProcessSubmitTypeEnum.AGREE.getCode();
    private static final int REJECT = ProcessSubmitTypeEnum.REJECT.getCode();
    private static final int APPLY = ProcessSubmitTypeEnum.APPLY.getCode();
    private static final int ROLLBACK = ProcessSubmitTypeEnum.ROLLBACK.getCode();
    private static final int RETURN = ProcessSubmitTypeEnum.ROLLBACK_TO_OPERATOR.getCode();

    private static final String ADD_SIGN_ON = "\"allowAddSign\":true";
    private static final String APPLY_HANDLER =
            "\"assignmentHandler\":\"com.mldong.modules.wf.flow.handlers.OperatorAssignmentHandler\"";

    /**
     * MyBatis-Plus 的 LambdaQuery/LambdaUpdate 取列名要查实体列缓存，那份缓存平时由 SqlSession
     * 装配时写入；本测试不起 SqlSession，先按 MP 官方测试的做法手动播一次种，
     * 否则生产 {@code finishProcessTask} 里那枚原子认领构造 wrapper 时就炸。
     */
    @BeforeClass
    public static void seedMybatisPlusColumnCache() {
        MybatisConfiguration configuration = new MybatisConfiguration();
        GlobalConfig globalConfig = new GlobalConfig();
        globalConfig.setDbConfig(new GlobalConfig.DbConfig());
        GlobalConfigUtils.setGlobalConfig(configuration, globalConfig);
        org.apache.ibatis.builder.MapperBuilderAssistant assistant =
                new org.apache.ibatis.builder.MapperBuilderAssistant(configuration, "");
        assistant.setCurrentNamespace("com.mldong.modules.wf.mapper");
        TableInfoHelper.initTableInfo(assistant, ProcessTask.class);
        TableInfoHelper.initTableInfo(assistant, ProcessTaskActor.class);
    }

    @Before
    public void setUp() {
        memory = new Memory();
        // Configuration 会新建 SimpleContext 并注册各节点解析器，必须先跑它再往里放服务
        Configuration config = new Configuration();
        ServiceContext.put("processDefineService", proxy(ProcessDefineService.class, memory::define));
        ServiceContext.put("processInstanceService", proxy(ProcessInstanceService.class, memory::instance));
        ServiceContext.put("processTaskService", memory.taskService());
        ServiceContext.put("wfUserApi", proxy(WfUserApi.class, memory::userApi));
        engine = new FlowEngineImpl();
        engine.configure(config);
    }

    // ═══ 夹具 ═══

    private static String node(String id, String type, String props, String text) {
        return "{\"id\":\"" + id + "\",\"type\":\"" + type + "\",\"x\":0,\"y\":0,"
                + "\"properties\":{" + props + "},\"text\":{\"value\":\"" + text + "\"}}";
    }

    private static String edge(String id, String from, String to) {
        return "{\"id\":\"" + id + "\",\"type\":\"snaker:transition\",\"sourceNodeId\":\"" + from
                + "\",\"targetNodeId\":\"" + to + "\",\"properties\":{}}";
    }

    /** start → apply → review → final → end；两参数分别控制申请节点与审批节点的 properties。 */
    private String chain(String applyProps, String reviewProps) {
        String a = applyProps.isEmpty() ? APPLY_HANDLER : applyProps;
        String r = reviewProps.isEmpty() ? "" : "," + reviewProps;
        return "{\"name\":\"addsign-" + (++seq) + "\",\"displayName\":\"后加签夹具\",\"type\":\"approval\","
                + "\"nodes\":["
                + node("start", "snaker:start", "", "开始") + ","
                + node("apply", "snaker:task", "\"form\":\"apply-form\",\"taskType\":0,\"performType\":0," + a, "发起申请") + ","
                + node("review", "snaker:task", "\"form\":\"form-r\",\"assignee\":\"userA\",\"taskType\":0,\"performType\":0" + r, "审批") + ","
                + node("final", "snaker:task", "\"form\":\"form-f\",\"assignee\":\"userF\",\"taskType\":0,\"performType\":0", "终审") + ","
                + node("end", "snaker:end", "", "结束")
                + "],\"edges\":["
                + edge("e1", "start", "apply") + ","
                + edge("e2", "apply", "review") + ","
                + edge("e3", "review", "final") + ","
                + edge("e4", "final", "end")
                + "]}";
    }

    private ProcessDefine registerFlowJson(String jsonStr) {
        ProcessDefine define = new ProcessDefine();
        define.setId(memory.nextDefineId());
        define.setName("addsign-" + seq);
        define.setDisplayName("后加签夹具");
        define.setType("approval");
        define.setState(1);
        define.setVersion(1);
        define.setContent(jsonStr.getBytes(StandardCharsets.UTF_8));
        memory.defines.put(define.getId(), define);
        return define;
    }

    /** 发起并办结申请节点，返回停在 review 的实例；参数是审批节点的 properties 片段。 */
    private ProcessInstance startToReview(String reviewProps) {
        ProcessDefine def = registerFlowJson(chain(APPLY_HANDLER, reviewProps));
        ProcessInstance inst = engine.startProcessInstanceById(def.getId(), "applicant", Dict.create());
        for (ProcessTask t : doing(inst.getId(), "apply")) {
            engine.executeProcessTask(t.getId(), "applicant", plain(APPLY));
        }
        return memory.instances.get(inst.getId());
    }

    private List<ProcessTask> doing(Long instanceId, String name) {
        return memory.tasks.values().stream()
                .filter(t -> instanceId.equals(t.getProcessInstanceId()))
                .filter(t -> ProcessTaskStateEnum.DOING.getCode().equals(t.getTaskState()))
                .filter(t -> name.equals(t.getTaskName()))
                .map(Memory::copy)
                .collect(Collectors.toList());
    }

    private int doingCount(Long instanceId, String name) {
        return doing(instanceId, name).size();
    }

    private int rows(Long instanceId, String name) {
        return (int) memory.tasks.values().stream()
                .filter(t -> instanceId.equals(t.getProcessInstanceId()))
                .filter(t -> name.equals(t.getTaskName())).count();
    }

    /** 进行中任务的 {@code operator} 列恒空是家族不变量（办结才写），测试取办理人要用参与者表。 */
    private String firstActor(ProcessTask t) {
        List<String> ids = memory.actorIdsOf(t.getId());
        return ids.isEmpty() ? null : ids.get(0);
    }

    private ProcessTask row(Long taskId) {
        return memory.tasks.get(taskId);
    }

    private Dict varsOf(Long taskId) {
        ProcessTask t = row(taskId);
        return t == null ? Dict.create() : FlowUtil.variableToDict(t.getVariable());
    }

    private Dict instanceVars(Long instanceId) {
        return FlowUtil.variableToDict(memory.instances.get(instanceId).getVariable());
    }

    private Dict agree(String operators) {
        return plain(AGREE).set(FlowConst.ADD_SIGN_OPERATORS, operators);
    }

    private Dict plain(int submitType) {
        return Dict.create().set(FlowConst.SUBMIT_TYPE, submitType);
    }

    private void assertServiceThrows(String expectedFragment, Runnable body) {
        try {
            body.run();
            fail("应报错：" + expectedFragment);
        } catch (ServiceException e) {
            assertTrue("实际报错文案：" + e.getMessage(),
                    e.getMessage() != null && e.getMessage().contains(expectedFragment));
        }
    }

    // ═══ 正向 ═══

    /** 链式续办：A→B→C→不点人即流出；血缘串成链、轮次递增、账本落在已完成行。 */
    @Test
    public void test01_chainThenStop() {
        ProcessInstance inst = startToReview(ADD_SIGN_ON);
        Long iid = inst.getId();
        ProcessTask a = doing(iid, "review").get(0);

        engine.executeProcessTask(a.getId(), "userA", agree("userB"));
        List<ProcessTask> bList = doing(iid, "review");
        assertEquals("被加签人应在同一节点收到新待办", 1, bList.size());
        ProcessTask b = bList.get(0);
        assertEquals("血缘 parent＝刚办结那条", a.getId(), b.getTaskParentId());
        assertEquals("轮次 1", 1, AddSignSupport.roundOf(row(b.getId()), "review"));
        assertEquals("令牌不得流出本节点", 0, doingCount(iid, "final"));
        assertEquals("本节点只应有 1 条待办", 1, doingCount(iid, "review"));
        assertEquals("加签任务是普通任务，不是会签", Integer.valueOf(0), b.getPerformType());
        assertEquals("参与者＝被加签人", "userB", firstActor(b));

        List<Map<String, Object>> histA = AddSignSupport.historyOf(row(a.getId()));
        assertEquals(1, histA.size());
        Map<String, Object> e0 = histA.get(0);
        assertEquals("userA", e0.get("fromActor"));
        assertEquals(Arrays.asList("userB"), e0.get("toActors"));
        assertEquals(1, ((Number) e0.get("round")).intValue());
        assertEquals("userA", e0.get("operator"));
        assertTrue("时间须是全生态格式串", String.valueOf(e0.get("time"))
                .matches("\\d{4}-\\d{2}-\\d{2} \\d{2}:\\d{2}:\\d{2}"));

        engine.executeProcessTask(b.getId(), "userB", agree("userC"));
        ProcessTask c = doing(iid, "review").get(0);
        assertEquals("轮次递增", 2, AddSignSupport.roundOf(row(c.getId()), "review"));
        assertEquals(b.getId(), c.getTaskParentId());

        // C 不再点人 → 停止条件成立，流出本节点
        engine.executeProcessTask(c.getId(), "userC", plain(AGREE));
        assertEquals("不点人后不得再有本节点待办", 0, doingCount(iid, "review"));
        List<ProcessTask> fin = doing(iid, "final");
        assertEquals("应流转到下一审批节点", 1, fin.size());
        assertEquals("review 共三行", 3, rows(iid, "review"));

        engine.executeProcessTask(fin.get(0).getId(), "userF", plain(AGREE));
        assertEquals("实例办结", ProcessInstanceStateEnum.FINISHED.getCode(),
                memory.instances.get(iid).getState());
    }

    /** 数组两形同判据（规范 06 §2.11）：一次点两人 ⇒ 同圈建两行，最后一位办结且没点人才放行。 */
    @Test
    public void test02_multiSelectWaitsSiblings() {
        ProcessInstance inst = startToReview(ADD_SIGN_ON);
        Long iid = inst.getId();
        ProcessTask a = doing(iid, "review").get(0);

        engine.executeProcessTask(a.getId(), "userA",
                plain(AGREE).set(FlowConst.ADD_SIGN_OPERATORS, Arrays.asList("userB", "userC")));
        assertEquals("同圈应建两行待办", 2, doingCount(iid, "review"));
        assertEquals("不得放行", 0, doingCount(iid, "final"));
        assertEquals("同圈两行的血缘父都是刚办结那条", 2,
                doing(iid, "review").stream().filter(t -> a.getId().equals(t.getTaskParentId())).count());
        assertEquals("同圈两行轮次相同", 2, (int) doing(iid, "review").stream()
                .map(t -> AddSignSupport.roundOf(row(t.getId()), "review"))
                .distinct().count() == 1 ? 2 : 0);

        ProcessTask b = doing(iid, "review").get(0);
        engine.executeProcessTask(b.getId(), firstActor(b), plain(AGREE));
        assertEquals("兄弟待办未完成时不得放行", 0, doingCount(iid, "final"));
        assertEquals(1, doingCount(iid, "review"));

        ProcessTask c = doing(iid, "review").get(0);
        engine.executeProcessTask(c.getId(), firstActor(c), plain(AGREE));
        assertEquals("最后一位办结且没点人才放行", 1, doingCount(iid, "final"));
        assertEquals("放行只能发生一次", 1, rows(iid, "final"));
    }

    /** 加给已办过的人合法（A→B→A 乒乓），轮次继续计数。 */
    @Test
    public void test03_reAddPreviouslyHandledIsLegal() {
        ProcessInstance inst = startToReview(ADD_SIGN_ON);
        Long iid = inst.getId();
        ProcessTask a = doing(iid, "review").get(0);
        engine.executeProcessTask(a.getId(), "userA", agree("userB"));
        ProcessTask b = doing(iid, "review").get(0);
        engine.executeProcessTask(b.getId(), "userB", agree("userA"));
        ProcessTask back = doing(iid, "review").get(0);
        assertTrue("加给已办过的人应合法", memory.actorIdsOf(back.getId()).contains("userA"));
        assertEquals(2, AddSignSupport.roundOf(row(back.getId()), "review"));
    }

    // ═══ 负向：写入口报错且零写入 ═══

    /** 与 tf_nextNodeOperator 同传 ⇒ 报错，且任务行/实例零改动。 */
    @Test
    public void test04_mutexWithNextNodeOperatorRejected() {
        ProcessInstance inst = startToReview(ADD_SIGN_ON);
        Long iid = inst.getId();
        ProcessTask a = doing(iid, "review").get(0);
        int before = rows(iid, "review");
        assertServiceThrows(AddSignSupport.MSG_MUTEX, () -> engine.executeProcessTask(a.getId(), "userA",
                agree("userB").set(FlowConst.NEXT_NODE_OPERATOR, "userF")));
        assertEquals("报错时任务行不得被办结", ProcessTaskStateEnum.DOING.getCode(),
                row(a.getId()).getTaskState());
        assertEquals("不得新增行", before, rows(iid, "review"));
        assertEquals(ProcessInstanceStateEnum.DOING.getCode(), memory.instances.get(iid).getState());
    }

    /** 节点未开开关却传键 ⇒ 报错（不得静默忽略），零写入。 */
    @Test
    public void test05_switchOffRejected() {
        ProcessInstance inst = startToReview("");   // review 不开 allowAddSign
        Long iid = inst.getId();
        ProcessTask a = doing(iid, "review").get(0);
        assertServiceThrows("未开启 allowAddSign", () -> engine.executeProcessTask(a.getId(), "userA", agree("userB")));
        assertEquals(ProcessTaskStateEnum.DOING.getCode(), row(a.getId()).getTaskState());
        assertEquals("不得放行", 0, doingCount(iid, "final"));
        assertEquals("不得建单", 1, rows(iid, "review"));
    }

    /** 加给自己 ⇒ 报错（死循环入口），零写入。 */
    @Test
    public void test06_selfRejected() {
        ProcessInstance inst = startToReview(ADD_SIGN_ON);
        Long iid = inst.getId();
        ProcessTask a = doing(iid, "review").get(0);
        assertServiceThrows(AddSignSupport.MSG_SELF, () -> engine.executeProcessTask(a.getId(), "userA", agree("userA")));
        assertEquals(ProcessTaskStateEnum.DOING.getCode(), row(a.getId()).getTaskState());
        assertEquals("仍只有我自己那一条待办", 1, doingCount(iid, "review"));
    }

    /** 超上限 ⇒ 报错不强制放行（放行＝伪造"审批完成"），零写入。 */
    @Test
    public void test07_maxRoundsRejected() {
        ProcessInstance inst = startToReview(ADD_SIGN_ON + ",\"addSignMaxRounds\":1");
        Long iid = inst.getId();
        ProcessTask a = doing(iid, "review").get(0);
        engine.executeProcessTask(a.getId(), "userA", agree("userB"));   // 第 1 轮，合法
        ProcessTask b = doing(iid, "review").get(0);
        assertServiceThrows("已达上限 1", () -> engine.executeProcessTask(b.getId(), "userB", agree("userC")));
        assertEquals("越界那次不得办结任务行", ProcessTaskStateEnum.DOING.getCode(), row(b.getId()).getTaskState());
        assertEquals("越界那次不得放行", 0, doingCount(iid, "final"));
        // 但第 1 轮那位不点人可以正常流出
        engine.executeProcessTask(b.getId(), "userB", plain(AGREE));
        assertEquals(1, doingCount(iid, "final"));
    }

    // ═══ 解析期硬校验 ═══

    @Test
    public void test08_countersignNodeRejectedAtParse() {
        assertParseFails(chain(APPLY_HANDLER,
                ADD_SIGN_ON + ",\"performType\":1,\"countersignType\":\"PARALLEL\""), "会签节点");
    }

    @Test
    public void test09_firstTaskNodeRejectedAtParse() {
        assertParseFails(chain(APPLY_HANDLER + "," + ADD_SIGN_ON, ADD_SIGN_ON), "首任务节点");
    }

    @Test
    public void test10_invalidConfigValuesRejectedAtParse() {
        assertParseFails(chain(APPLY_HANDLER, "\"allowAddSign\":\"yes\""), "allowAddSign 配置非法");
        assertParseFails(chain(APPLY_HANDLER, ADD_SIGN_ON + ",\"addSignMaxRounds\":-1"), "不得为负");
        assertParseFails(chain(APPLY_HANDLER, ADD_SIGN_ON + ",\"addSignMaxRounds\":\"1.5\""), "必须是整数");
    }

    private void assertParseFails(String flowJson, String expectedFragment) {
        try {
            ModelParser.parse(flowJson.getBytes(StandardCharsets.UTF_8));
            fail("应报解析期配置错误：" + expectedFragment);
        } catch (ServiceException e) {
            assertTrue(e.getMessage(), e.getMessage() != null && e.getMessage().contains(expectedFragment));
        }
    }

    // ═══ 废弃未完成加签任务 ═══

    /** 不同意(2)：实例结束，本节点未完成的兄弟加签任务全部废弃，不留孤儿待办。 */
    @Test
    public void test11_rejectAbandonsSiblings() {
        ProcessInstance inst = startToReview(ADD_SIGN_ON);
        Long iid = inst.getId();
        ProcessTask a = doing(iid, "review").get(0);
        engine.executeProcessTask(a.getId(), "userA",
                plain(AGREE).set(FlowConst.ADD_SIGN_OPERATORS, Arrays.asList("userB", "userC")));
        assertEquals(2, doingCount(iid, "review"));

        ProcessTask b = doing(iid, "review").get(0);
        engine.executeAndJumpToEnd(b.getId(), firstActor(b), plain(REJECT));

        assertEquals("实例应已结束（拒绝档 45）", ProcessInstanceStateEnum.REJECT.getCode(),
                memory.instances.get(iid).getState());
        assertEquals("未完成的加签兄弟不得留待办", 0, doingCount(iid, "review"));
        long abandoned = memory.tasks.values().stream()
                .filter(t -> iid.equals(t.getProcessInstanceId()))
                .filter(t -> "review".equals(t.getTaskName()))
                .filter(t -> ProcessTaskStateEnum.ABANDON.getCode().equals(t.getTaskState()))
                .count();
        assertEquals("被废弃的那条应留废弃态", 1, abandoned);
    }

    /** 退回发起人(6)：申请待办生成，本节点未完成加签任务废弃。 */
    @Test
    public void test12_returnToApplicantAbandonsSiblings() {
        ProcessInstance inst = startToReview(ADD_SIGN_ON);
        Long iid = inst.getId();
        ProcessTask a = doing(iid, "review").get(0);
        engine.executeProcessTask(a.getId(), "userA",
                plain(AGREE).set(FlowConst.ADD_SIGN_OPERATORS, Arrays.asList("userB", "userC")));
        ProcessTask b = doing(iid, "review").get(0);
        engine.executeAndJumpToFirstTaskNode(b.getId(), firstActor(b), plain(RETURN));

        assertEquals("应生成申请待办", 1, doingCount(iid, "apply"));
        assertEquals("本节点未完成加签任务应被废弃", 0, doingCount(iid, "review"));
        assertEquals("不得放行到终审", 0, doingCount(iid, "final"));
    }

    // ═══ 回归、并发与链路边界 ═══

    /** 不开开关的节点行为逐字不变：同意即流出，且不因新判据受影响。 */
    @Test
    public void test13_plainNodeUnchanged() {
        ProcessInstance inst = startToReview("");
        Long iid = inst.getId();
        ProcessTask a = doing(iid, "review").get(0);
        engine.executeProcessTask(a.getId(), "userA", plain(AGREE));
        assertEquals(1, doingCount(iid, "final"));
        assertEquals(1, rows(iid, "review"));
        assertTrue(AddSignSupport.historyOf(row(a.getId())).isEmpty());
    }

    /** 两个同圈加签任务并发办结：只放行一次（后续节点恰好一条待办，不重复创建）。 */
    @Test
    public void test14_concurrentFinishReleasesOnce() throws Exception {
        ProcessInstance inst = startToReview(ADD_SIGN_ON);
        Long iid = inst.getId();
        ProcessTask a = doing(iid, "review").get(0);
        engine.executeProcessTask(a.getId(), "userA",
                plain(AGREE).set(FlowConst.ADD_SIGN_OPERATORS, Arrays.asList("userB", "userC")));
        final List<Long> ids = new ArrayList<>();
        final List<String> actors = new ArrayList<>();
        for (ProcessTask t : doing(iid, "review")) {
            ids.add(t.getId());
            actors.add(firstActor(t));
        }
        assertEquals(2, ids.size());

        final CountDownLatch start = new CountDownLatch(1);
        final CountDownLatch done = new CountDownLatch(2);
        final AtomicInteger errors = new AtomicInteger();
        for (int i = 0; i < ids.size(); i++) {
            final Long taskId = ids.get(i);
            final String actor = actors.get(i);
            Thread th = new Thread(() -> {
                try {
                    start.await();
                    engine.executeProcessTask(taskId, actor, plain(AGREE));
                } catch (Exception e) {
                    errors.incrementAndGet();
                } finally {
                    done.countDown();
                }
            });
            th.start();
        }
        start.countDown();
        done.await();

        assertEquals("并发办结不应报错", 0, errors.get());
        assertEquals("后续节点只应有一条待办", 1, doingCount(iid, "final"));
        assertEquals(0, doingCount(iid, "review"));
    }

    /**
     * 加签链上「退回上一步」(submitType=3) 必须禁：新行与血缘 parent 同节点，
     * 内置引擎既有 {@code canRejected} 守卫不过 ⇒ 走内置等价错误出口
     * （文案＝"无法驳回至上一步处理…会签任务"，与 jeeflow 的 20010008 档同义）。
     *
     * <p><b>并钉"报错零写入"</b>（issues/243 甲案，11-03）：守卫由引擎排在
     * {@code execute()} 内的 {@code finishProcessTask} <b>之前</b>（本类夹具用的是内存
     * {@code Memory} 仓储且没装 txTemplate ⇒ 无回滚，正是能照出这一档的地方）。
     * 修前的形状＝"点了退回、报错了、待办也没了"：b 被静默办结、又没有复活行。</p>
     */
    @Test
    public void test15_rollbackToPreviousOnAddSignChainIsForbidden() {
        ProcessInstance inst = startToReview(ADD_SIGN_ON);
        Long iid = inst.getId();
        ProcessTask a = doing(iid, "review").get(0);
        engine.executeProcessTask(a.getId(), "userA", agree("userB"));
        ProcessTask b = doing(iid, "review").get(0);
        assertServiceThrows("无法驳回至上一步处理，请确认上一步骤并非fork、join、suprocess以及会签任务",
                () -> engine.executeAndJumpTask(b.getId(), "userB", plain(ROLLBACK), null));

        List<ProcessTask> stillDoing = doing(iid, "review");
        assertEquals("报错零写入：本节点必须还留着报错那一条待办（修前这里读到 0 条）",
                1, stillDoing.size());
        assertEquals("待办还是报错那一条 b，不是新建的复活行", b.getId(), stillDoing.get(0).getId());
        assertEquals("b 的行状态不得被这次失败的调用改写", ProcessTaskStateEnum.DOING.getCode(),
                row(b.getId()).getTaskState());
        assertEquals("review 上不许多出第三条行", 2, rows(iid, "review"));
        assertTrue("令牌不得流出本节点", doing(iid, "final").isEmpty());
        assertEquals("实例状态不受这次失败影响", ProcessInstanceStateEnum.DOING.getCode(),
                memory.instances.get(iid).getState());
    }

    /**
     * 命名跳转（submitType=4）的节点名写错 ⇒ 报"根据节点名称[X]无法找到节点模型"，
     * 且<b>报错零写入</b>（issues/243 §8-2）。这一档从前排在 {@code finishProcessTask} 之后：
     * 本类夹具是内存 {@code Memory} 仓储且没装 txTemplate ⇒ 修前节点名写错一次就把待办弄丢。
     */
    @Test
    public void test17_jumpToUnknownNodeNameIsRejectedWithZeroWrite() {
        ProcessInstance inst = startToReview(ADD_SIGN_ON);
        Long iid = inst.getId();
        ProcessTask a = doing(iid, "review").get(0);
        assertServiceThrows("无法找到节点模型",
                () -> engine.executeAndJumpTask(a.getId(), "userA",
                        plain(ProcessSubmitTypeEnum.JUMP.getCode()), "no-such-node"));

        List<ProcessTask> stillDoing = doing(iid, "review");
        assertEquals("报错零写入：待办必须还是那条 a（修前这里读到 0 条）", 1, stillDoing.size());
        assertEquals("还是同一条行，不是新建的", a.getId(), stillDoing.get(0).getId());
        assertEquals("final 节点一条都不许多", 0, rows(iid, "final"));
        assertEquals("实例状态不变", ProcessInstanceStateEnum.DOING.getCode(),
                memory.instances.get(iid).getState());
    }

    /**
     * 根因守卫：控制类 {@code tf_*} 参数不得进实例变量（跨请求复活的病根），
     * 但任务行留痕必须完整——两者是同一枚判据的两面。
     */
    @Test
    public void test16_controlKeysNeverEnterInstanceVariables() {
        ProcessInstance inst = startToReview(ADD_SIGN_ON);
        Long iid = inst.getId();
        ProcessTask a = doing(iid, "review").get(0);
        engine.executeProcessTask(a.getId(), "userA",
                agree("userB").set(FlowConst.APPROVAL_COMMENT, "请 B 复核"));

        Dict instanceVars = instanceVars(iid);
        assertNull("tf_addSignOperators 不得进实例变量", instanceVars.get(FlowConst.ADD_SIGN_OPERATORS));
        assertNull("tf_approvalComment 不得进实例变量", instanceVars.get(FlowConst.APPROVAL_COMMENT));
        for (String key : instanceVars.keySet()) {
            assertFalse("实例变量里不应有任何 tf_ 键: " + key,
                    key.startsWith(FlowConst.TASK_FORM_DATA_PREFIX));
        }
        // 留痕仍在任务行上（修根因不得把审计信息一起改掉）；boot3 先 plainValue 拆 hutool6 包装
        Dict rowVars = varsOf(a.getId());
        assertEquals("请 B 复核", AddSignSupport.plainValue(rowVars.get(FlowConst.APPROVAL_COMMENT)));
        assertEquals("userB", String.valueOf(AddSignSupport.plainValue(rowVars.get(FlowConst.ADD_SIGN_OPERATORS))));
        assertEquals(1, AddSignSupport.historyOf(row(a.getId())).size());
    }

    /**
     * 复活守卫（内置线特有形状）：{@code createProcessInstance} 会把<b>整包启动参数</b>存进实例变量，
     * 所以混进启动参数的 {@code tf_addSignOperators} 确实会跨请求可读。判据腿只认
     * {@code Execution#addSignOperators}（当次请求）⇒ 后续办结不得凭空多建一条本节点待办。
     */
    @Test
    public void test17_staleControlKeyInInstanceVariablesMustNotResurrect() {
        ProcessInstance inst = startToReview(ADD_SIGN_ON);
        Long iid = inst.getId();
        // 人为把控制键塞进实例变量（＝"上一轮的 tf_ 键活到了实例上"这个最坏前提）
        Dict polluted = instanceVars(iid);
        polluted.set(FlowConst.ADD_SIGN_OPERATORS, "userZ");
        memory.instances.get(iid).setVariable(JSONUtil.toJsonStr(polluted));

        ProcessTask a = doing(iid, "review").get(0);
        engine.executeProcessTask(a.getId(), "userA", plain(AGREE));

        assertEquals("脏实例变量不得凭空多建本节点待办", 0, doingCount(iid, "review"));
        assertEquals("应当正常放行到终审", 1, doingCount(iid, "final"));
        assertEquals("终审参与者是节点配置的 userF，不是脏键里的 userZ", "userF",
                firstActor(doing(iid, "final").get(0)));
    }

    // ═══ 内存仓储替身 ═══

    /** 反射代理：只实现本轮判据用到的那几个方法，其余一律抛出不来——防"替身偷偷兜住一切"。 */
    private static Object proxy(Class<?> iface, InvocationHandler handler) {
        return Proxy.newProxyInstance(iface.getClassLoader(), new Class<?>[]{iface}, handler);
    }

    private static class Memory {
        final Map<Long, ProcessTask> tasks = new LinkedHashMap<>();
        final Map<Long, ProcessInstance> instances = new LinkedHashMap<>();
        final Map<Long, ProcessDefine> defines = new LinkedHashMap<>();
        final List<ProcessTaskActor> actors = new ArrayList<>();
        long taskSeq = 1000L;
        long instanceSeq = 500L;
        long defineSeq = 10L;

        synchronized long nextTaskId() {
            return ++taskSeq;
        }

        synchronized long nextInstanceId() {
            return ++instanceSeq;
        }

        synchronized long nextDefineId() {
            return ++defineSeq;
        }

        static ProcessTask copy(ProcessTask t) {
            return t == null ? null : BeanUtil.toBean(t, ProcessTask.class);
        }

        List<String> actorIdsOf(Long taskId) {
            return actors.stream().filter(a -> a.getProcessTaskId().equals(taskId))
                    .map(ProcessTaskActor::getActorId).collect(Collectors.toList());
        }

        /** 纯查询腿：生产把条件拼进 SQL，内存替身直接按同一判据筛（不参与本轮判据，只作读数）。 */
        List<ProcessTask> doingSnapshot(Long instanceId, String[] taskNames) {
            return tasks.values().stream()
                    .filter(t -> instanceId.equals(t.getProcessInstanceId()))
                    .filter(t -> ProcessTaskStateEnum.DOING.getCode().equals(t.getTaskState()))
                    .filter(t -> taskNames == null || taskNames.length == 0 || Arrays.asList(taskNames).contains(t.getTaskName()))
                    .map(Memory::copy)
                    .collect(Collectors.toList());
        }

        List<ProcessTask> doneSnapshot(Long instanceId, String[] taskNames) {
            return tasks.values().stream()
                    .filter(t -> instanceId.equals(t.getProcessInstanceId()))
                    .filter(t -> !ProcessTaskStateEnum.DOING.getCode().equals(t.getTaskState()))
                    .filter(t -> taskNames == null || taskNames.length == 0 || Arrays.asList(taskNames).contains(t.getTaskName()))
                    .map(Memory::copy)
                    .collect(Collectors.toList());
        }

        static Long asLong(Object v) {
            if (v == null) {
                return null;
            }
            return v instanceof Long ? (Long) v : Long.valueOf(String.valueOf(v));
        }

        /** 只登记"非空字段并回"，模拟 MyBatis-Plus updateById 的忽略空值语义。 */
        void mergeIntoStore(ProcessTask incoming) {
            ProcessTask row = tasks.get(incoming.getId());
            if (row == null) {
                return;
            }
            for (java.lang.reflect.Field f : ReflectUtil.getFields(ProcessTask.class)) {
                if (java.lang.reflect.Modifier.isStatic(f.getModifiers())) {
                    continue;
                }
                Object v = ReflectUtil.getFieldValue(incoming, f);
                if (v != null) {
                    ReflectUtil.setFieldValue(row, f, v);
                }
            }
        }

        Object taskService() {
            ProcessTaskMapper taskMapper = (ProcessTaskMapper) proxy(ProcessTaskMapper.class, this::taskMapper);
            ProcessTaskActorMapper actorMapper = (ProcessTaskActorMapper) proxy(ProcessTaskActorMapper.class,
                    this::actorMapper);
            ProcessInstanceMapper instanceMapper = (ProcessInstanceMapper) proxy(ProcessInstanceMapper.class,
                    (p, m, a) -> unsupported(m));
            return new MemoryTaskService(this, taskMapper, actorMapper, instanceMapper);
        }

        /** wf_process_task 的内存实现：insert 发号、selectById/updateById 走拷贝，update 复刻 DOING→FINISHED 原子认领。 */
        Object taskMapper(Object proxy, Method m, Object[] a) {
            switch (m.getName()) {
                case "insert": {
                    ProcessTask t = (ProcessTask) a[0];
                    if (t.getId() == null) {
                        t.setId(nextTaskId());
                    }
                    tasks.put(t.getId(), copy(t));
                    return 1;
                }
                case "selectById": {
                    ProcessTask row = tasks.get(asLong(a[0]));
                    return copy(row);
                }
                case "updateById": {
                    ProcessTask incoming = (ProcessTask) a[0];
                    if (incoming.getId() == null) {
                        return 0;
                    }
                    mergeIntoStore(incoming);
                    return 1;
                }
                case "update": {
                    // 生产里这条腿只有一处调用，WHERE 恒为 "id = ? AND task_state = 10"
                    // （并发原子认领）。内存替身按同一判据实现：行不存在或状态不是 DOING 即 0 行受影响，
                    // 于是"同一行被办第二次"必然落进 {@code finishProcessTask} 的"已被处理"分支。
                    // （Wrapper 的内容读不出来——LambdaUpdateWrapper 取列名要先有 MyBatis 的 TableInfo 缓存，
                    //   脱离 SqlSession 就炸，所以这里不解释 Wrapper，只按上面那一处调用的语义实现。）
                    ProcessTask incoming = (ProcessTask) a[0];
                    ProcessTask row = tasks.get(incoming.getId());
                    if (row == null || !ProcessTaskStateEnum.DOING.getCode().equals(row.getTaskState())) {
                        return 0;
                    }
                    mergeIntoStore(incoming);
                    return 1;
                }
                case "selectList":
                    return new ArrayList<ProcessTask>();
                default:
                    return unsupported(m);
            }
        }

        Object actorMapper(Object proxy, Method m, Object[] a) {
            switch (m.getName()) {
                case "insert": {
                    ProcessTaskActor actor = (ProcessTaskActor) a[0];
                    if (actor.getId() == null) {
                        actor.setId(nextTaskId());
                    }
                    actors.add(actor);
                    return 1;
                }
                case "delete":
                    return 0;
                default:
                    return unsupported(m);
            }
        }

        Object define(Object proxy, Method m, Object[] a) {
            switch (m.getName()) {
                case "getById":
                    return defines.get(Memory.asLong(a[0]));
                case "processDefineToModel": {
                    ProcessDefine d = (ProcessDefine) a[0];
                    return d == null ? null : ModelParser.parse(d.getContent());
                }
                case "getProcessModel": {
                    ProcessDefine d = defines.get(Memory.asLong(a[0]));
                    return d == null ? null : ModelParser.parse(d.getContent());
                }
                default:
                    return unsupported(m);
            }
        }

        /** 流程实例服务：createProcessInstance 照生产把整包启动参数存进实例变量（内置线的真实形状）。 */
        Object instance(Object proxy, Method m, Object[] a) {
            switch (m.getName()) {
                case "createProcessInstance": {
                    ProcessDefine d = (ProcessDefine) a[0];
                    String operator = (String) a[1];
                    Dict args = (Dict) a[2];
                    FlowUtil.addUserInfoToArgs(operator, args);
                    FlowUtil.addAutoGenTitle(d.getDisplayName(), args);
                    ProcessInstance inst = new ProcessInstance();
                    inst.setId(nextInstanceId());
                    inst.setProcessDefineId(d.getId());
                    inst.setOperator(operator);
                    inst.setState(ProcessInstanceStateEnum.DOING.getCode());
                    inst.setBusinessNo(args.getStr(FlowConst.BUSINESS_NO));
                    inst.setVariable(JSONUtil.toJsonStr(args));
                    if (a.length > 3) {
                        inst.setParentId((Long) a[3]);
                        inst.setParentNodeName((String) a[4]);
                    }
                    instances.put(inst.getId(), inst);
                    return inst;
                }
                case "getById":
                    return instances.get(Memory.asLong(a[0]));
                case "addVariable": {
                    ProcessInstance inst = instances.get(Memory.asLong(a[0]));
                    Dict merged = Dict.create();
                    merged.putAll(FlowUtil.variableToDict(inst.getVariable()));
                    merged.putAll((Dict) a[1]);
                    inst.setVariable(JSONUtil.toJsonStr(merged));
                    return null;
                }
                case "removeVariable": {
                    ProcessInstance inst = instances.get(Memory.asLong(a[0]));
                    Dict vars = FlowUtil.variableToDict(inst.getVariable());
                    for (Object key : (Object[]) a[1]) {
                        vars.remove(key);
                    }
                    inst.setVariable(JSONUtil.toJsonStr(vars));
                    return null;
                }
                case "rejectProcessInstance":
                    instances.get(Memory.asLong(a[0]))
                            .setState(ProcessInstanceStateEnum.REJECT.getCode());
                    return null;
                case "finishProcessInstance":
                    instances.get(Memory.asLong(a[0]))
                            .setState(ProcessInstanceStateEnum.FINISHED.getCode());
                    return null;
                case "updateProcessInstance":
                    return null;
                case "createCCInstance":
                case "updateCountersignVariable":
                    return null;
                default:
                    return unsupported(m);
            }
        }

        Object userApi(Object proxy, Method m, Object[] a) {
            String userId = a.length > 0 ? String.valueOf(a[0]) : "";
            switch (m.getName()) {
                case "getRealName":
                    return "用户" + userId;
                case "getDeptId":
                    return "D01";
                case "getDeptName":
                    return "测试部门";
                case "getPostId":
                    return "P01";
                case "getPostName":
                    return "测试岗位";
                default:
                    return unsupported(m);
            }
        }

        private Object unsupported(Method m) {
            throw new UnsupportedOperationException("内存替身未实现该腿，测试不该走到这里：" + m.getName());
        }
    }

    /** 生产建单/办结/废弃/血缘逻辑全部沿用，只把三个"把条件拼进 SQL"的纯查询腿改成读内存。 */
    private static class MemoryTaskService extends ProcessTaskServiceImpl {

        private final Memory store;

        MemoryTaskService(Memory store, ProcessTaskMapper taskMapper,
                          ProcessTaskActorMapper actorMapper, ProcessInstanceMapper instanceMapper) {
            super(actorMapper, instanceMapper, (UserApi) null);
            this.store = store;
            this.baseMapper = taskMapper;
        }

        @Override
        public List<ProcessTask> getDoingTaskList(Long processInstanceId, String[] taskNames) {
            return store.doingSnapshot(processInstanceId, taskNames);
        }

        @Override
        public List<ProcessTask> getDoneTaskList(Long processInstanceId, String[] taskNames) {
            return store.doneSnapshot(processInstanceId, taskNames);
        }

        @Override
        public List<String> getTaskActors(Long processTaskId) {
            return store.actorIdsOf(processTaskId);
        }
    }
}
