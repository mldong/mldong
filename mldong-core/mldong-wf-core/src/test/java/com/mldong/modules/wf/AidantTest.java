package com.mldong.modules.wf;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.lang.Dict;
import cn.hutool.core.util.ReflectUtil;
import org.dromara.hutool.extra.spring.SpringUtil;
import org.dromara.hutool.json.JSONUtil;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.AbstractWrapper;
import com.baomidou.mybatisplus.core.config.GlobalConfig;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.core.toolkit.GlobalConfigUtils;
import com.mldong.auth.LoginUser;
import com.mldong.exception.ServiceException;
import com.mldong.modules.sys.api.UserApi;
import com.mldong.modules.wf.api.WfUserApi;
import com.mldong.modules.wf.engine.cfg.Configuration;
import com.mldong.modules.wf.engine.core.AddSignSupport;
import com.mldong.modules.wf.engine.core.AidantSupport;
import com.mldong.modules.wf.engine.core.DynamicCountersignSupport;
import com.mldong.modules.wf.engine.core.Execution;
import com.mldong.modules.wf.engine.core.FlowEngineImpl;
import com.mldong.modules.wf.engine.core.ServiceContext;
import com.mldong.modules.wf.engine.event.ProcessEvent;
import com.mldong.modules.wf.engine.event.ProcessEventListener;
import com.mldong.modules.wf.engine.impl.SurrogateInterceptor;
import com.mldong.modules.wf.engine.model.TaskModel;
import com.mldong.modules.wf.engine.parser.ModelParser;
import com.mldong.modules.wf.entity.ProcessDefine;
import com.mldong.modules.wf.entity.ProcessInstance;
import com.mldong.modules.wf.entity.ProcessTask;
import com.mldong.modules.wf.entity.ProcessTaskActor;
import com.mldong.modules.wf.enums.FlowConst;
import com.mldong.modules.wf.enums.ProcessEventTypeEnum;
import com.mldong.modules.wf.enums.ProcessInstanceStateEnum;
import com.mldong.modules.wf.enums.ProcessSubmitTypeEnum;
import com.mldong.modules.wf.enums.ProcessTaskPerformTypeEnum;
import com.mldong.modules.wf.enums.ProcessTaskStateEnum;
import com.mldong.modules.wf.enums.ProcessTaskTypeEnum;
import com.mldong.modules.wf.mapper.ProcessInstanceMapper;
import com.mldong.modules.wf.mapper.ProcessTaskActorMapper;
import com.mldong.modules.wf.mapper.ProcessTaskMapper;
import com.mldong.modules.wf.service.ProcessDefineService;
import com.mldong.modules.wf.service.ProcessInstanceService;
import com.mldong.modules.wf.service.ProcessSurrogateService;
import com.mldong.modules.wf.service.ProcessTaskService;
import com.mldong.modules.wf.service.impl.ProcessTaskServiceImpl;
import com.mldong.modules.wf.engine.util.FlowUtil;
import com.mldong.modules.wf.vo.ProcessInstanceVO;
import com.mldong.modules.wf.vo.ProcessTaskVO;
import com.mldong.web.LoginUserHolder;
import org.junit.After;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;
import org.springframework.context.ConfigurableApplicationContext;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

/**
 * 「动态协办（aidant，issues/253）」内置引擎线验收——语义照 jeeflow 参考实现
 * {@code AidantSupport}／{@code JeeflowEngineImpl#aidantTask} 与 spec 04 · 动态协办／
 * spec 06 §processTask/aidant 逐条移植。
 *
 * <p>覆盖：派生形状（task_type=1／parent＝主办行／同节点同名／performType=NORMAL／expire 同尺／
 * 委托并入／码 3 既有腿）、推进闸四入口（execute/jump/reject/rollbackToOperator）、等待闸两档、
 * 两跳账本存活、投影形状、负向六文案＋越权＋非 DOING、回归（会签票齐即推进／与征询并存两闸各数／
 * 撤回清场／实例撤回清场／transfer·surrogate·addCandidate 不变／节点级禁配不放宽）。</p>
 *
 * <p>夹具与仓储替身沿 {@code TransferTest} 的 {@code Memory}／{@code MemoryTaskService} 形状
 * （生产建单/办结/废弃/血缘/转办逻辑全沿用，纯查询腿读内存），本类相对那份替身只补三处
 * <b>测试侧</b>能力，不改任何既有测试的期望值：</p>
 * <ol>
 *   <li>{@code taskMapper.findById}／{@code instanceMapper.findById}（detail 投影集成腿要读 VO）；</li>
 *   <li>实例 {@code withdraw} 的内存解释（照生产批量 DOING→WITHDRAW 语义，实例撤回清场回归腿）；</li>
 *   <li>委托并入腿用<b>真</b> {@code SurrogateInterceptor}＋ proxied {@code ProcessSurrogateService}
 *       （只在 expire 用例注册，其余用例不挂拦截器）。</li>
 * </ol>
 *
 * <p>boot3 差异（照 {@code .qoder/rules/version-diff.md}，判据语义与 boot2 逐字一致）：
 * JSON 走 {@code org.dromara.hutool.json.JSONUtil}、账本读回经 {@code AddSignSupport.plainValue}
 * 拆 hutool6 包装、会签簿记列表走 {@code FlowUtil.toStringList}、SpringUtil 注入口是
 * {@code initialize(ConfigurableApplicationContext)}（hutool6 是 ApplicationContextInitializer）。</p>
 *
 * @author mldong
 */
public class AidantTest {

    private FlowEngineImpl engine;
    private ProcessTaskService taskService;
    private Memory memory;
    private final List<ProcessEvent> events = new ArrayList<>();
    private static int seq;

    private static final int AGREE = ProcessSubmitTypeEnum.AGREE.getCode();
    private static final int REJECT = ProcessSubmitTypeEnum.REJECT.getCode();
    private static final int APPLY = ProcessSubmitTypeEnum.APPLY.getCode();
    private static final int JUMP = ProcessSubmitTypeEnum.JUMP.getCode();
    private static final int ROLLBACK = ProcessSubmitTypeEnum.ROLLBACK.getCode();
    private static final int TO_OPERATOR = ProcessSubmitTypeEnum.ROLLBACK_TO_OPERATOR.getCode();
    private static final int DOING = ProcessTaskStateEnum.DOING.getCode();
    private static final int FINISHED = ProcessTaskStateEnum.FINISHED.getCode();
    private static final int ABANDON = ProcessTaskStateEnum.ABANDON.getCode();
    private static final int WITHDRAW = ProcessTaskStateEnum.WITHDRAW.getCode();

    private static final String APPLY_HANDLER =
            "\"assignmentHandler\":\"com.mldong.modules.wf.flow.handlers.OperatorAssignmentHandler\"";
    private static final String COLLECT_ON = "\"dynamicCountersign\":true";
    private static final String RECALL_ON = "\"allowRecall\":true";

    /** 账本六键的契约键序（spec 06 §2.7 动态协办协议键） */
    private static final List<String> ENTRY_KEYS =
            Arrays.asList("round", "fromActor", "toActors", "reason", "time", "operator");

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
        events.clear();
        Configuration config = new Configuration();
        Object defineProxy = proxy(ProcessDefineService.class, memory::define);
        Object instanceProxy = proxy(ProcessInstanceService.class, memory::instance);
        taskService = (ProcessTaskService) memory.taskService();
        ServiceContext.put("processDefineService", defineProxy);
        ServiceContext.put("processInstanceService", instanceProxy);
        ServiceContext.put("processTaskService", taskService);
        ServiceContext.put("wfUserApi", proxy(WfUserApi.class, memory::userApi));
        ServiceContext.put("aidantTestListener", (ProcessEventListener) events::add);
        // boot3：hutool6 SpringUtil 是 ApplicationContextInitializer，注入口是 initialize(ConfigurableApplicationContext)
        new SpringUtil().initialize((ConfigurableApplicationContext) proxy(ConfigurableApplicationContext.class,
                (p, m, a) -> {
                    if ("getBean".equals(m.getName()) && a != null && a.length >= 1 && a[0] instanceof Class) {
                        Class<?> want = (Class<?>) a[0];
                        if (want.isInstance(instanceProxy)) {
                            return instanceProxy;
                        }
                        if (want.isInstance(taskService)) {
                            return taskService;
                        }
                        if (want.isInstance(defineProxy)) {
                            return defineProxy;
                        }
                    }
                    return null;
                }));
        engine = new FlowEngineImpl();
        engine.configure(config);
        // detail 投影集成腿：findById 读登录态（executable 判定）
        LoginUser user = new LoginUser();
        user.setId(1L);
        user.setUserName("tester");
        user.setRealName("测试员");
        LoginUserHolder.set(user);
    }

    @After
    public void tearDown() {
        new SpringUtil().initialize(null);
        LoginUserHolder.remove();
    }

    // ═══ 夹具（沿 TransferTest 形状）═══

    private static String node(String id, String type, String props, String text) {
        return "{\"id\":\"" + id + "\",\"type\":\"" + type + "\",\"x\":0,\"y\":0,"
                + "\"properties\":{" + props + "},\"text\":{\"value\":\"" + text + "\"}}";
    }

    private static String edge(String id, String from, String to) {
        return "{\"id\":\"" + id + "\",\"type\":\"snaker:transition\",\"sourceNodeId\":\"" + from
                + "\",\"targetNodeId\":\"" + to + "\",\"properties\":{}}";
    }

    private static String applyNode() {
        return node("apply", "snaker:task",
                "\"form\":\"apply-form\",\"taskType\":0,\"performType\":0," + APPLY_HANDLER, "发起申请");
    }

    private static String taskNode(String id, String assignee, String props, String text) {
        String p = props.isEmpty() ? "" : "," + props;
        return node(id, "snaker:task", "\"form\":\"form-" + id + "\",\"assignee\":\"" + assignee
                + "\",\"taskType\":0,\"performType\":0" + p, text);
    }

    private static String countersignNode(String id, String assignee, String text) {
        return node(id, "snaker:task", "\"form\":\"form-" + id + "\",\"assignee\":\"" + assignee
                + "\",\"taskType\":0,\"performType\":1,\"countersignType\":\"PARALLEL\"", text);
    }

    /** start → apply → review → final → end；reviewProps 控制 review 的附加 properties。 */
    private String chain(String reviewProps) {
        return "{\"name\":\"ad-" + (++seq) + "\",\"displayName\":\"动态协办夹具\",\"type\":\"approval\","
                + "\"nodes\":["
                + node("start", "snaker:start", "", "开始") + ","
                + applyNode() + ","
                + taskNode("review", "userA", reviewProps, "审批") + ","
                + taskNode("final", "userF", "", "终审") + ","
                + node("end", "snaker:end", "", "结束")
                + "],\"edges\":["
                + edge("e1", "start", "apply") + ","
                + edge("e2", "apply", "review") + ","
                + edge("e3", "review", "final") + ","
                + edge("e4", "final", "end")
                + "]}";
    }

    /** start → apply → review(并行会签 userA,userB) → final → end */
    private String countersignChain() {
        return "{\"name\":\"ad-" + (++seq) + "\",\"displayName\":\"协办×会签夹具\",\"type\":\"approval\","
                + "\"nodes\":["
                + node("start", "snaker:start", "", "开始") + ","
                + applyNode() + ","
                + countersignNode("review", "userA,userB", "会签审批") + ","
                + taskNode("final", "userF", "", "终审") + ","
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
        define.setName("ad-" + seq);
        define.setDisplayName("动态协办夹具");
        define.setType("approval");
        define.setState(1);
        define.setVersion(1);
        define.setContent(jsonStr.getBytes(StandardCharsets.UTF_8));
        memory.defines.put(define.getId(), define);
        return define;
    }

    /** 发起并办结申请节点，返回停在 review 的实例。 */
    private ProcessInstance startToReview(String flowJson) {
        ProcessDefine def = registerFlowJson(flowJson);
        ProcessInstance inst = engine.startProcessInstanceById(def.getId(), "applicant", Dict.create());
        for (ProcessTask t : doing(inst.getId(), "apply")) {
            engine.executeProcessTask(t.getId(), "applicant", plain(APPLY));
        }
        return memory.instances.get(inst.getId());
    }

    // ═══ 驱动助手 ═══

    private List<ProcessTask> aidant(ProcessTask host, String operator, List<String> actorIds,
                                     String reason, Boolean wait) {
        return engine.aidantTask(host.getId(), actorIds, reason, wait != null && wait, operator);
    }

    private List<ProcessTask> doing(Long instanceId, String name) {
        return memory.tasks.values().stream()
                .filter(t -> instanceId.equals(t.getProcessInstanceId()))
                .filter(t -> DOING == t.getTaskState())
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

    private ProcessTask row(Long taskId) {
        return memory.tasks.get(taskId);
    }

    private ProcessTask rowOfActor(Long instanceId, String name, String actor) {
        return doing(instanceId, name).stream()
                .filter(t -> memory.actorIdsOf(t.getId()).contains(actor))
                .findFirst().get();
    }

    private List<ProcessTask> instanceRows(Long instanceId) {
        return memory.tasks.values().stream()
                .filter(t -> instanceId.equals(t.getProcessInstanceId()))
                .map(Memory::copy)
                .collect(Collectors.toList());
    }

    private List<ProcessTask> aidantRowsOf(Long instanceId, ProcessTask host) {
        return AidantSupport.aidantRows(instanceRows(instanceId), row(host.getId()));
    }

    private Dict varsOf(Long taskId) {
        ProcessTask t = row(taskId);
        return t == null ? Dict.create() : FlowUtil.variableToDict(t.getVariable());
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> ledgerOf(Long taskId) {
        // boot3：hutool6 JSON 读回是 JSONPrimitive/JSONObject 包装，经引擎 plainValue 拆成纯 Java 值
        Object v = AddSignSupport.plainValue(varsOf(taskId).get(FlowConst.AIDANT_HISTORY));
        return v instanceof List ? (List<Map<String, Object>>) v : new ArrayList<>();
    }

    private Dict plain(int submitType) {
        return Dict.create().set(FlowConst.SUBMIT_TYPE, submitType);
    }

    private List<ProcessEvent> eventsOf(ProcessEventTypeEnum type) {
        return events.stream().filter(e -> type.equals(e.getEventType())).collect(Collectors.toList());
    }

    private List<Integer> codes() {
        return events.stream().map(e -> e.getEventType().getCode()).collect(Collectors.toList());
    }

    /** 逐字文案断言：msg 一字不差 + 引擎失败码恒 99999999（spec 06 失败文案表） */
    private void assertMsg(String expected, Runnable body) {
        try {
            body.run();
            fail("应报错：" + expected);
        } catch (ServiceException e) {
            assertEquals("逐字文案不得改一字", expected, e.getMessage());
            assertEquals(Integer.valueOf(99999999), e.getCode());
        }
    }

    private void assertTimeFormat(Object time) {
        assertTrue("账本 time 一律 yyyy-MM-dd HH:mm:ss：" + time,
                String.valueOf(time).matches("\\d{4}-\\d{2}-\\d{2} \\d{2}:\\d{2}:\\d{2}"));
    }

    // ═══ 正向：派生形状 ═══

    /** 格1 派生：每人一行、task_type=1、parent＝主办行、同节点同名、performType=NORMAL、主办保留 DOING、账本键序、码 3 既有腿。 */
    @Test
    public void test01_deriveShapesSecondaryRowsAndKeepsHostDoing() {
        ProcessInstance inst = startToReview(chain(""));
        Long iid = inst.getId();
        ProcessTask host = doing(iid, "review").get(0);
        int rowsBefore = memory.tasks.size();
        events.clear();

        List<ProcessTask> created = aidant(host, "userA", Arrays.asList("userX", "userY"), "需两部门协办", null);
        assertEquals(2, created.size());

        // 主办行原样保留 DOING，名册不动，严禁覆写 operator 列
        assertEquals(Integer.valueOf(DOING), row(host.getId()).getTaskState());
        assertEquals(Arrays.asList("userA"), memory.actorIdsOf(host.getId()));
        assertNull("严禁覆写任务 operator 列（转办那条 ⚠️ 同尺）", row(host.getId()).getOperator());
        assertEquals("审计由 updateUser 承载", "userA", row(host.getId()).getUpdateUser());
        assertNotNull(row(host.getId()).getUpdateTime());

        List<ProcessTask> aidantRows = aidantRowsOf(iid, host);
        assertEquals("多人每人一行", 2, aidantRows.size());
        assertEquals(rowsBefore + 2, memory.tasks.size());
        List<String> actors = new ArrayList<>();
        for (ProcessTask r : aidantRows) {
            assertEquals(Integer.valueOf(DOING), r.getTaskState());
            assertEquals("task_type=1", ProcessTaskTypeEnum.SECONDARY.getCode(), r.getTaskType());
            assertEquals(host.getId(), r.getTaskParentId());
            assertEquals("同节点", host.getTaskName(), r.getTaskName());
            assertEquals("同名", host.getDisplayName(), r.getDisplayName());
            assertEquals("performType=NORMAL", ProcessTaskPerformTypeEnum.NORMAL.getCode(), r.getPerformType());
            assertEquals("需两部门协办", varsOf(r.getId()).getStr(FlowConst.AIDANT_REASON));
            assertNull("协办行不占 tf_approvalComment", varsOf(r.getId()).get(FlowConst.APPROVAL_COMMENT));
            assertNull("进行中任务 operator 列恒无值", r.getOperator());
            actors.add(memory.actorIdsOf(r.getId()).get(0));
            assertEquals("参与者表真落库", 1, memory.actorIdsOf(r.getId()).size());
        }
        assertEquals(Arrays.asList("userX", "userY"), actors);

        // 账本：一条、六键锁定键序、time 为 §2.4 字符串
        List<Map<String, Object>> ledger = ledgerOf(host.getId());
        assertEquals(1, ledger.size());
        Map<String, Object> e0 = ledger.get(0);
        assertEquals(ENTRY_KEYS, new ArrayList<>(e0.keySet()));
        assertEquals(1, ((Number) e0.get("round")).intValue());
        assertEquals("userA", e0.get("fromActor"));
        assertEquals(Arrays.asList("userX", "userY"), e0.get("toActors"));
        assertEquals("需两部门协办", e0.get("reason"));
        assertEquals("userA", e0.get("operator"));
        assertTimeFormat(e0.get("time"));
        assertNull("主办行也不占审批意见", varsOf(host.getId()).get(FlowConst.APPROVAL_COMMENT));

        // 事件：只走既有码 3（逐协办行一次），不新增事件码
        assertEquals(Arrays.asList(3, 3), codes());
        assertEquals(Integer.valueOf(3), ProcessEventTypeEnum.PROCESS_TASK_START.getCode());
    }

    /** 格2 reason 选填：空串兜底进账本，协办行不盖空戳。 */
    @Test
    public void test02_reasonOptionalFallsBackToEmptyString() {
        ProcessInstance inst = startToReview(chain(""));
        ProcessTask host = doing(inst.getId(), "review").get(0);
        aidant(host, "userA", Arrays.asList("userX"), null, null);
        assertEquals("", ledgerOf(host.getId()).get(0).get("reason"));
        ProcessTask child = aidantRowsOf(inst.getId(), host).get(0);
        assertNull(varsOf(child.getId()).get(FlowConst.AIDANT_REASON));
        assertNull(varsOf(host.getId()).get(FlowConst.APPROVAL_COMMENT));
    }

    /** 格3 actorIds 归一：逗号串与数组两形共用 §2.11 单点；空白元素丢弃、trim 落库。 */
    @Test
    public void test03_actorIdsAcceptsCommaStringAndArray() {
        ProcessInstance inst = startToReview(chain(""));
        ProcessTask host = doing(inst.getId(), "review").get(0);
        // 控制器腿：逗号串经 normalizeActorArg 归一后入引擎（与数组形同判据）
        engine.aidantTask(host.getId(), AddSignSupport.normalizeActorArg(" userX , userY ,"),
                null, false, "userA");
        List<ProcessTask> aidantRows = aidantRowsOf(inst.getId(), host);
        assertEquals(2, aidantRows.size());
        assertEquals(Arrays.asList("userX"), memory.actorIdsOf(aidantRows.get(0).getId()));
        assertEquals(Arrays.asList("userY"), memory.actorIdsOf(aidantRows.get(1).getId()));
        // 纯函数腿：两形同归一
        assertEquals(Arrays.asList("userX", "userY"),
                AddSignSupport.normalizeActorArg(Arrays.asList(" userX ", "userY", "", null)));
    }

    /** 格4 expire_time 同尺重算（节点表达式），委托照既有腿（真 SurrogateInterceptor）并入协办行名册。 */
    @Test
    public void test04_expireTimeRecomputedAndSurrogateMerged() {
        // 只在本用例注册委托拦截器：userX 的代理人是 userS（真生产拦截器＋proxied 委托服务）
        ProcessSurrogateService surrogateProxy = (ProcessSurrogateService) proxy(ProcessSurrogateService.class,
                (p, m, a) -> {
                    if ("getSurrogate".equals(m.getName())) {
                        return "userX".equals(a[0]) ? "userS" : null;
                    }
                    return null;
                });
        ServiceContext.put("aidantSurrogateInterceptor", new SurrogateInterceptor(surrogateProxy, taskService));

        ProcessInstance inst = startToReview(chain("\"expireTime\":\"2d\""));
        ProcessTask host = doing(inst.getId(), "review").get(0);
        aidant(host, "userA", Arrays.asList("userX"), null, null);
        ProcessTask child = aidantRowsOf(inst.getId(), host).get(0);
        assertNotNull("expire_time 按节点表达式同尺重算", child.getExpireTime());
        assertTrue(child.getExpireTime().after(new Date(System.currentTimeMillis() + 47L * 3600 * 1000)));
        assertTrue("委托并入不摘原人", memory.actorIdsOf(child.getId()).contains("userX"));
        assertTrue("委托照既有腿并入", memory.actorIdsOf(child.getId()).contains("userS"));
        assertEquals(2, memory.actorIdsOf(child.getId()).size());
    }

    // ═══ 正向：推进闸四入口 ═══

    /** 格5 协办行办结不产生执行对象、不跑输出变迁；主办行仍 DOING；只 fire 既有结束码。 */
    @Test
    public void test05_aidantCompletionDoesNotDrive() {
        ProcessInstance inst = startToReview(chain(""));
        Long iid = inst.getId();
        ProcessTask host = doing(iid, "review").get(0);
        aidant(host, "userA", Arrays.asList("userX"), null, null);
        ProcessTask child = aidantRowsOf(iid, host).get(0);
        events.clear();

        List<ProcessTask> created = engine.executeProcessTask(child.getId(), "userX", plain(AGREE));
        assertTrue("协办办结不产生执行对象（无新任务）", created.isEmpty());
        assertEquals(Integer.valueOf(FINISHED), row(child.getId()).getTaskState());
        assertEquals("主办行保留 DOING", Integer.valueOf(DOING), row(host.getId()).getTaskState());
        assertEquals("不跑输出变迁：下游节点无待办", 0, doingCount(iid, "final"));
        assertEquals(ProcessInstanceStateEnum.DOING.getCode(), memory.instances.get(iid).getState());
        assertEquals("只走既有结束码，不新增事件码", Arrays.asList(11), codes());
        assertEquals(Integer.valueOf(11), ProcessEventTypeEnum.PROCESS_TASK_END.getCode());
    }

    /** 格6 两路同闸：executeAndJumpTask（JUMP／ROLLBACK）对协办行同样不驱动。 */
    @Test
    public void test06_aidantJumpPathAlsoGated() {
        ProcessInstance inst = startToReview(chain(""));
        Long iid = inst.getId();
        ProcessTask host = doing(iid, "review").get(0);
        aidant(host, "userA", Arrays.asList("userX", "userY"), null, null);
        List<ProcessTask> aidantRows = aidantRowsOf(iid, host);

        // JUMP 路（命名跳转）
        List<ProcessTask> created = engine.executeAndJumpTask(aidantRows.get(0).getId(), "userX",
                plain(JUMP).set(FlowConst.TASK_NAME, "final"), "final");
        assertTrue(created.isEmpty());
        assertEquals(Integer.valueOf(FINISHED), row(aidantRows.get(0).getId()).getTaskState());
        assertEquals("跳转路同闸：不得凭空建出 final 待办", 0, doingCount(iid, "final"));

        // ROLLBACK 路（血缘退回，nodeName=null）——闸必须排在血缘守卫之前
        created = engine.executeAndJumpTask(aidantRows.get(1).getId(), "userY", plain(ROLLBACK), null);
        assertTrue(created.isEmpty());
        assertEquals(Integer.valueOf(FINISHED), row(aidantRows.get(1).getId()).getTaskState());
        assertEquals("主办行仍在", Integer.valueOf(DOING), row(host.getId()).getTaskState());
        assertEquals(1, doingCount(iid, "review"));
    }

    /** 格7 协办行拒绝／退回发起人同样不驱动（任何 submitType 都只办结自己那一行）。 */
    @Test
    public void test07_aidantRejectAndReturnDoNotDrive() {
        ProcessInstance inst = startToReview(chain(""));
        Long iid = inst.getId();
        ProcessTask host = doing(iid, "review").get(0);
        aidant(host, "userA", Arrays.asList("userX", "userY"), null, null);
        List<ProcessTask> aidantRows = aidantRowsOf(iid, host);

        engine.executeAndJumpToEnd(aidantRows.get(0).getId(), "userX", plain(REJECT));
        assertEquals("拒绝不得结束整单", ProcessInstanceStateEnum.DOING.getCode(),
                memory.instances.get(iid).getState());
        engine.executeAndJumpToFirstTaskNode(aidantRows.get(1).getId(), "userY", plain(TO_OPERATOR));
        assertEquals(ProcessInstanceStateEnum.DOING.getCode(), memory.instances.get(iid).getState());
        assertEquals(Integer.valueOf(DOING), row(host.getId()).getTaskState());
        assertEquals("退回发起人路同闸：申请节点不得复活", 0, doingCount(iid, "apply"));
    }

    /** 格8 主办再办结照常驱动（协办已办结）。 */
    @Test
    public void test08_hostCompletionAfterAidantDrives() {
        ProcessInstance inst = startToReview(chain(""));
        Long iid = inst.getId();
        ProcessTask host = doing(iid, "review").get(0);
        aidant(host, "userA", Arrays.asList("userX"), null, null);
        ProcessTask child = aidantRowsOf(iid, host).get(0);
        engine.executeProcessTask(child.getId(), "userX", plain(AGREE));
        engine.executeProcessTask(host.getId(), "userA", plain(AGREE));
        assertEquals("主办办结才推进", 1, doingCount(iid, "final"));
        assertEquals(Integer.valueOf(FINISHED), row(host.getId()).getTaskState());
    }

    // ═══ 正向／负向：等待闸两档 ═══

    /** 格9 waitCompletion=true：未齐 ⇒ 逐字文案＋零写入；齐了 ⇒ 放行推进。 */
    @Test
    public void test09_waitCompletionTrueBlocksHostUntilAidantDone() {
        ProcessInstance inst = startToReview(chain(""));
        Long iid = inst.getId();
        ProcessTask host = doing(iid, "review").get(0);
        aidant(host, "userA", Arrays.asList("userX", "userY"), null, true);
        List<ProcessTask> aidantRows = aidantRowsOf(iid, host);
        int ledgerBefore = ledgerOf(host.getId()).size();
        int rowsBefore = memory.tasks.size();

        assertMsg("节点[review]协办未办结（已办结 0/2），不能办理",
                () -> engine.executeProcessTask(host.getId(), "userA", plain(AGREE)));
        // 零写入：主办仍 DOING、无下游待办、账本不增、协办行不动
        assertEquals(Integer.valueOf(DOING), row(host.getId()).getTaskState());
        assertEquals(0, doingCount(iid, "final"));
        assertEquals(ledgerBefore, ledgerOf(host.getId()).size());
        assertEquals(rowsBefore, memory.tasks.size());
        for (ProcessTask r : aidantRowsOf(iid, host)) {
            assertEquals(Integer.valueOf(DOING), r.getTaskState());
        }

        // 办结一条 ⇒ 计数 1/2，仍拦
        engine.executeProcessTask(aidantRows.get(0).getId(), "userX", plain(AGREE));
        assertMsg("节点[review]协办未办结（已办结 1/2），不能办理",
                () -> engine.executeProcessTask(host.getId(), "userA", plain(AGREE)));

        // 全办结 ⇒ 放行
        engine.executeProcessTask(aidantRows.get(1).getId(), "userY", plain(AGREE));
        engine.executeProcessTask(host.getId(), "userA", plain(AGREE));
        assertEquals(1, doingCount(iid, "final"));
    }

    /** 格10 等待闸挡全部 submitType（含拒绝／退回／退回上一步），不只挡同意。 */
    @Test
    public void test10_waitGateBlocksEverySubmitType() {
        ProcessInstance inst = startToReview(chain(""));
        Long iid = inst.getId();
        ProcessTask host = doing(iid, "review").get(0);
        aidant(host, "userA", Arrays.asList("userX"), null, true);
        String expected = "节点[review]协办未办结（已办结 0/1），不能办理";
        assertMsg(expected, () -> engine.executeProcessTask(host.getId(), "userA", plain(AGREE)));
        assertMsg(expected, () -> engine.executeAndJumpToEnd(host.getId(), "userA", plain(REJECT)));
        assertMsg(expected, () -> engine.executeAndJumpToFirstTaskNode(host.getId(), "userA", plain(TO_OPERATOR)));
        assertMsg(expected, () -> engine.executeAndJumpTask(host.getId(), "userA", plain(ROLLBACK), null));
        assertEquals(Integer.valueOf(DOING), row(host.getId()).getTaskState());
        assertEquals(ProcessInstanceStateEnum.DOING.getCode(), memory.instances.get(iid).getState());
    }

    /** 格11 waitCompletion 缺省 false：主办可随时推进，未办结协办行随废弃腿清场＋账本记废弃。 */
    @Test
    public void test11_waitDefaultFalseCleansPendingAidantOnLeave() {
        ProcessInstance inst = startToReview(chain(""));
        Long iid = inst.getId();
        ProcessTask host = doing(iid, "review").get(0);
        aidant(host, "userA", Arrays.asList("userX", "userY"), null, null);
        List<ProcessTask> aidantRows = aidantRowsOf(iid, host);
        // 只办结一条，另一条仍 DOING
        engine.executeProcessTask(aidantRows.get(0).getId(), "userX", plain(AGREE));

        engine.executeProcessTask(host.getId(), "userA", plain(AGREE));
        assertEquals("缺省 false 主办可随时推进", 1, doingCount(iid, "final"));
        assertEquals("未办结协办行清场为废弃(99)", Integer.valueOf(ABANDON),
                row(aidantRows.get(1).getId()).getTaskState());
        assertEquals("已办结那条不改写", Integer.valueOf(FINISHED),
                row(aidantRows.get(0).getId()).getTaskState());
        // 账本记废弃：末条带 abandoned 标记、toActors＝被废弃的人、清场不消耗轮次
        List<Map<String, Object>> ledger = ledgerOf(host.getId());
        assertEquals(2, ledger.size());
        Map<String, Object> last = ledger.get(1);
        assertEquals(Boolean.TRUE, last.get("abandoned"));
        assertEquals(Arrays.asList("userY"), last.get("toActors"));
        assertEquals(1, ((Number) last.get("round")).intValue());
        assertEquals("不留孤儿待办", 0, doingCount(iid, "review"));
    }

    /** 格12 waitCompletion 解析：布尔与 "true" 字符串两形都认；非法值按缺省 false（不加第七行文案）。 */
    @Test
    public void test12_waitCompletionAcceptsStringForm() {
        assertFalse(AidantSupport.parseWaitCompletion(null));
        assertTrue(AidantSupport.parseWaitCompletion(Boolean.TRUE));
        assertFalse(AidantSupport.parseWaitCompletion(Boolean.FALSE));
        assertTrue(AidantSupport.parseWaitCompletion("true"));
        assertTrue(AidantSupport.parseWaitCompletion(" TRUE "));
        assertFalse(AidantSupport.parseWaitCompletion("false"));
        assertFalse(AidantSupport.parseWaitCompletion("yes"));
        assertFalse(AidantSupport.parseWaitCompletion(123));

        ProcessInstance inst = startToReview(chain(""));
        ProcessTask host = doing(inst.getId(), "review").get(0);
        engine.aidantTask(host.getId(), Arrays.asList("userX"), null,
                AidantSupport.parseWaitCompletion("true"), "userA");
        assertMsg("节点[review]协办未办结（已办结 0/1），不能办理",
                () -> engine.executeProcessTask(host.getId(), "userA", plain(AGREE)));
        // 非法值按缺省 false：主办可直接推进
        ProcessInstance inst2 = startToReview(chain(""));
        ProcessTask host2 = doing(inst2.getId(), "review").get(0);
        engine.aidantTask(host2.getId(), Arrays.asList("userX"), null,
                AidantSupport.parseWaitCompletion("yes"), "userA");
        engine.executeProcessTask(host2.getId(), "userA", plain(AGREE));
        assertEquals(1, doingCount(inst2.getId(), "final"));
    }

    /** 格13 拒绝／退回发起人离开节点：协办行同样清场（废弃腿覆盖）。 */
    @Test
    public void test13_rejectAndReturnToOperatorCleanAidant() {
        ProcessInstance inst1 = startToReview(chain(""));
        ProcessTask h1 = doing(inst1.getId(), "review").get(0);
        aidant(h1, "userA", Arrays.asList("userX"), null, null);
        ProcessTask c1 = aidantRowsOf(inst1.getId(), h1).get(0);
        engine.executeAndJumpToEnd(h1.getId(), "userA", plain(REJECT));
        assertEquals(Integer.valueOf(ABANDON), row(c1.getId()).getTaskState());
        assertEquals(Boolean.TRUE, ledgerOf(h1.getId()).get(1).get("abandoned"));

        ProcessInstance inst2 = startToReview(chain(""));
        ProcessTask h2 = doing(inst2.getId(), "review").get(0);
        aidant(h2, "userA", Arrays.asList("userX"), null, null);
        ProcessTask c2 = aidantRowsOf(inst2.getId(), h2).get(0);
        engine.executeAndJumpToFirstTaskNode(h2.getId(), "userA", plain(TO_OPERATOR));
        assertEquals(Integer.valueOf(ABANDON), row(c2.getId()).getTaskState());
        assertEquals("退回发起人后申请节点复活", 1, doingCount(inst2.getId(), "apply"));
    }

    // ═══ 正向：账本与投影 ═══

    /** 格14 两跳账本＝2，且主办办结后仍在（变量合并序保证存活）。 */
    @Test
    public void test14_twoRoundsLedgerSurvivesHostFinish() {
        ProcessInstance inst = startToReview(chain(""));
        Long iid = inst.getId();
        ProcessTask host = doing(iid, "review").get(0);
        aidant(host, "userA", Arrays.asList("userX"), "第一轮", false);
        ProcessTask first = aidantRowsOf(iid, host).get(0);
        engine.executeProcessTask(first.getId(), "userX", plain(AGREE));
        aidant(host, "userA", Arrays.asList("userY"), "第二轮", false);

        List<Map<String, Object>> ledger = ledgerOf(host.getId());
        assertEquals("两跳账本＝2", 2, ledger.size());
        assertEquals(1, ((Number) ledger.get(0).get("round")).intValue());
        assertEquals(2, ((Number) ledger.get(1).get("round")).intValue());
        assertEquals("第一轮", ledger.get(0).get("reason"));
        assertEquals("第二轮", ledger.get(1).get("reason"));
        assertEquals(Arrays.asList("userX"), ledger.get(0).get("toActors"));
        assertEquals(Arrays.asList("userY"), ledger.get(1).get("toActors"));

        ProcessTask second = aidantRowsOf(iid, host).get(1);
        engine.executeProcessTask(second.getId(), "userY", plain(AGREE));
        engine.executeProcessTask(host.getId(), "userA", plain(AGREE));
        assertEquals(Integer.valueOf(FINISHED), row(host.getId()).getTaskState());
        assertEquals("办结后账本仍在", 2, ledgerOf(host.getId()).size());
    }

    /** 格15 投影 ext.aidant＝{active, round, total, submitted, actors, wait}，从 parent＋task_type 现算；detail 出口集成。 */
    @Test
    @SuppressWarnings("unchecked")
    public void test15_detailProjectionShape() {
        ProcessInstance inst = startToReview(chain(""));
        Long iid = inst.getId();
        ProcessTask host = doing(iid, "review").get(0);
        aidant(host, "userA", Arrays.asList("userX", "userY"), "协办原因", true);
        List<ProcessTask> aidantRows = aidantRowsOf(iid, host);

        // 纯函数腿：键序锁定
        Map<String, Object> p = AidantSupport.buildProjection(instanceRows(iid), row(host.getId()), taskService);
        assertNotNull(p);
        assertEquals(Arrays.asList("active", "round", "total", "submitted", "actors", "wait"),
                new ArrayList<>(p.keySet()));
        assertEquals(Boolean.TRUE, p.get("active"));
        assertEquals(1, ((Number) p.get("round")).intValue());
        assertEquals(2, ((Number) p.get("total")).intValue());
        assertEquals(0, ((Number) p.get("submitted")).intValue());
        assertEquals(Boolean.TRUE, p.get("wait"));
        List<Map<String, Object>> actors = (List<Map<String, Object>>) p.get("actors");
        assertEquals(2, actors.size());
        assertEquals(Arrays.asList("actor", "taskId", "state"), new ArrayList<>(actors.get(0).keySet()));
        assertEquals("userX", actors.get(0).get("actor"));
        assertEquals(aidantRows.get(0).getId(), actors.get(0).get("taskId"));
        assertEquals(Integer.valueOf(DOING), actors.get(0).get("state"));

        // detail 出口集成腿：findById 输出 ext.aidant（boot3：plainValue 拆 hutool6 包装）
        ProcessTaskVO vo = taskService.findById(host.getId());
        assertNotNull(vo.getExt());
        Map<String, Object> extP = (Map<String, Object>) AddSignSupport.plainValue(vo.getExt().get("aidant"));
        assertNotNull("主办行 detail 输出 ext.aidant", extP);
        assertEquals(2, ((Number) extP.get("total")).intValue());
        assertEquals(Boolean.TRUE, extP.get("wait"));

        // 办结一条 ⇒ submitted 现算推进
        engine.executeProcessTask(aidantRows.get(0).getId(), "userX", plain(AGREE));
        Map<String, Object> p2 = AidantSupport.buildProjection(instanceRows(iid), row(host.getId()), taskService);
        assertEquals(1, ((Number) p2.get("submitted")).intValue());
        assertEquals(Boolean.TRUE, p2.get("active"));
        ProcessTaskVO vo2 = taskService.findById(host.getId());
        assertEquals(1, ((Number) ((Map<String, Object>) AddSignSupport.plainValue(vo2.getExt().get("aidant")))
                .get("submitted")).intValue());

        // 无协办行的普通任务不输出该投影
        ProcessInstance other = startToReview(chain(""));
        ProcessTask plainHost = doing(other.getId(), "review").get(0);
        assertNull(AidantSupport.buildProjection(instanceRows(other.getId()), row(plainHost.getId()), taskService));
        ProcessTaskVO vo3 = taskService.findById(plainHost.getId());
        assertNull(vo3.getExt() == null ? null : vo3.getExt().get("aidant"));
    }

    // ═══ 负向：六文案＋越权＋非 DOING（全部零写入）═══

    /** 格16 actorIds 必填：null／空表／纯空白元素 → 逐字文案，零写入。 */
    @Test
    public void test16_negativeActorIdsRequired() {
        ProcessInstance inst = startToReview(chain(""));
        ProcessTask host = doing(inst.getId(), "review").get(0);
        int rowsBefore = memory.tasks.size();
        assertMsg("actorIds 必填", () -> aidant(host, "userA", null, null, null));
        assertMsg("actorIds 必填", () -> aidant(host, "userA", new ArrayList<>(), null, null));
        assertMsg("actorIds 必填", () -> aidant(host, "userA", Arrays.asList("  ", ""), null, null));
        assertEquals("零写入", rowsBefore, memory.tasks.size());
        assertEquals(0, aidantRowsOf(inst.getId(), host).size());
        assertTrue(ledgerOf(host.getId()).isEmpty());
    }

    /** 格17 operator 必填（硬必填，不接受缺省）。 */
    @Test
    public void test17_negativeOperatorRequired() {
        ProcessInstance inst = startToReview(chain(""));
        ProcessTask host = doing(inst.getId(), "review").get(0);
        assertMsg("operator 必填", () -> aidant(host, null, Arrays.asList("userX"), null, null));
        assertMsg("operator 必填", () -> aidant(host, "   ", Arrays.asList("userX"), null, null));
        assertEquals(0, aidantRowsOf(inst.getId(), host).size());
    }

    /** 格18 任务不存在。 */
    @Test
    public void test18_negativeTaskNotFound() {
        startToReview(chain(""));
        assertMsg("任务不存在", () -> engine.aidantTask(999999L, Arrays.asList("userX"), null, false, "userA"));
        assertMsg("任务不存在", () -> engine.aidantTask(null, Arrays.asList("userX"), null, false, "userA"));
    }

    /** 格19 越权：非名册参与人 → 无权限派生协办任务（零写入）；名册内（含加签进来的）与 auto/admin 放行。 */
    @Test
    public void test19_negativeUnauthorizedOperator() {
        ProcessInstance inst = startToReview(chain(""));
        Long iid = inst.getId();
        ProcessTask host = doing(iid, "review").get(0);
        int rowsBefore = memory.tasks.size();
        assertMsg("无权限派生协办任务", () -> aidant(host, "userZ", Arrays.asList("userX"), null, null));
        assertEquals("零写入", rowsBefore, memory.tasks.size());
        assertEquals(Integer.valueOf(DOING), row(host.getId()).getTaskState());
        assertTrue(ledgerOf(host.getId()).isEmpty());

        // 加签进来的第二参与人同样在名册内
        taskService.addTaskActor(host.getId(), Arrays.asList("userB"));
        aidant(host, "userB", Arrays.asList("userX"), null, null);
        aidant(host, FlowConst.AUTO_ID, Arrays.asList("userY"), null, null);
        aidant(host, FlowConst.ADMIN_ID, Arrays.asList("userZ"), null, null);
        assertEquals(3, aidantRowsOf(iid, host).size());
    }

    /** 格20 非 DOING：已办结主办行不可派生（特权也不行）。 */
    @Test
    public void test20_negativeHostNotDoing() {
        ProcessInstance inst = startToReview(chain(""));
        ProcessTask host = doing(inst.getId(), "review").get(0);
        engine.executeProcessTask(host.getId(), "userA", plain(AGREE));
        assertEquals(Integer.valueOf(FINISHED), row(host.getId()).getTaskState());
        assertMsg("任务非进行中，不可派生协办",
                () -> aidant(host, "userA", Arrays.asList("userX"), null, null));
        assertMsg("任务非进行中，不可派生协办",
                () -> aidant(host, FlowConst.ADMIN_ID, Arrays.asList("userX"), null, null));
    }

    /** 格21 去重：该人已有未办结协办行 → 报错零写入；已办结的那位可以再派生。 */
    @Test
    public void test21_negativeDuplicateActor() {
        ProcessInstance inst = startToReview(chain(""));
        Long iid = inst.getId();
        ProcessTask host = doing(iid, "review").get(0);
        aidant(host, "userA", Arrays.asList("userX"), null, null);
        assertMsg("该人已有未办结的协办任务",
                () -> aidant(host, "userA", Arrays.asList("userX"), null, null));
        assertEquals("零写入：不重复建行", 1, aidantRowsOf(iid, host).size());
        assertEquals(1, ledgerOf(host.getId()).size());

        ProcessTask child = aidantRowsOf(iid, host).get(0);
        engine.executeProcessTask(child.getId(), "userX", plain(AGREE));
        aidant(host, "userA", Arrays.asList("userX"), null, null);
        assertEquals("去重只认未办结", 2, aidantRowsOf(iid, host).size());
    }

    /** 格22 禁递归：协办行携带派生参数 → 报错零写入。 */
    @Test
    public void test22_negativeRecursionForbidden() {
        ProcessInstance inst = startToReview(chain(""));
        Long iid = inst.getId();
        ProcessTask host = doing(iid, "review").get(0);
        aidant(host, "userA", Arrays.asList("userX"), null, null);
        ProcessTask child = aidantRowsOf(iid, host).get(0);
        assertMsg("协办任务不能再派生协办",
                () -> aidant(child, "userX", Arrays.asList("userY"), null, null));
        assertEquals("零写入", 1, aidantRowsOf(iid, host).size());
        assertEquals(0, AidantSupport.aidantRows(instanceRows(iid), row(child.getId())).size());
    }

    // ═══ 协办行能力边界 ═══

    /** 格23 协办行可加/摘参与人、可被转办（走既有 actor 写腿／transfer，不造特例）；转办后仍不驱动。 */
    @Test
    public void test23_aidantRowSupportsActorWritesAndTransfer() {
        ProcessInstance inst = startToReview(chain(""));
        Long iid = inst.getId();
        ProcessTask host = doing(iid, "review").get(0);
        aidant(host, "userA", Arrays.asList("userX"), null, null);
        ProcessTask child = aidantRowsOf(iid, host).get(0);
        Long cid = child.getId();

        // 加参与人（surrogate 同一腿：只追加）
        taskService.addTaskActor(cid, Arrays.asList("userK"));
        assertTrue(memory.actorIdsOf(cid).contains("userK"));
        // 摘参与人（只摘自己那一票）
        taskService.removeTaskActor(cid, Arrays.asList("userK"));
        assertFalse(memory.actorIdsOf(cid).contains("userK"));

        // 转办（摘原人＋换新参与人，同一行不新建）
        taskService.transferTask(cid, "userX", "userT", "协办转办", "userX");
        assertFalse(memory.actorIdsOf(cid).contains("userX"));
        assertTrue(memory.actorIdsOf(cid).contains("userT"));
        assertEquals("转办不新建任务行", cid, row(cid).getId());
        assertEquals(Integer.valueOf(DOING), row(cid).getTaskState());
        assertEquals(ProcessTaskTypeEnum.SECONDARY.getCode(), row(cid).getTaskType());
        // 转办后新办理人可办结，且仍不驱动流程
        engine.executeProcessTask(cid, "userT", plain(AGREE));
        assertEquals(Integer.valueOf(DOING), row(host.getId()).getTaskState());
        assertEquals(0, doingCount(iid, "final"));
    }

    // ═══ 回归：会签合并 ═══

    /** 格24 会签票齐即推进，不被协办行挡（合并判据显式排除 task_type=1）；协办行随合并清场记账。 */
    @Test
    public void test24_countersignMergeNotBlockedByAidant() {
        ProcessInstance inst = startToReview(countersignChain());
        Long iid = inst.getId();
        assertEquals("并行会签一人一行", 2, doingCount(iid, "review"));
        ProcessTask rowA = rowOfActor(iid, "review", "userA");
        ProcessTask rowB = rowOfActor(iid, "review", "userB");
        // 在会签成员行上派生协办（协办行同节点同名，但 task_type=1）
        aidant(rowA, "userA", Arrays.asList("userX"), null, null);
        ProcessTask child = aidantRowsOf(iid, rowA).get(0);
        assertEquals(Integer.valueOf(DOING), row(child.getId()).getTaskState());
        assertEquals("review", child.getTaskName());

        // 两票齐 ⇒ 推进（改前协办行会被当第三张票，永远合并不了）
        engine.executeProcessTask(rowA.getId(), "userA", plain(AGREE));
        engine.executeProcessTask(rowB.getId(), "userB", plain(AGREE));
        assertEquals("票齐即推进", 1, doingCount(iid, "final"));
        assertEquals("协办行随离开节点清场", Integer.valueOf(ABANDON), row(child.getId()).getTaskState());
        assertEquals(Boolean.TRUE, ledgerOf(rowA.getId()).get(1).get("abandoned"));
        engine.executeProcessTask(doing(iid, "final").get(0).getId(), "userF", plain(AGREE));
        assertEquals(ProcessInstanceStateEnum.FINISHED.getCode(), memory.instances.get(iid).getState());
        assertEquals(0, doingCount(iid, "review"));
    }

    /** 格25 会签未齐时协办行办结也不得推进（推进闸＋合并判据两头都守住）。 */
    @Test
    public void test25_aidantOnCountersignDoesNotAdvanceEarly() {
        ProcessInstance inst = startToReview(countersignChain());
        Long iid = inst.getId();
        ProcessTask rowA = rowOfActor(iid, "review", "userA");
        aidant(rowA, "userA", Arrays.asList("userX"), null, null);
        ProcessTask child = aidantRowsOf(iid, rowA).get(0);
        engine.executeProcessTask(child.getId(), "userX", plain(AGREE));
        assertEquals("协办办结不推进", ProcessInstanceStateEnum.DOING.getCode(),
                memory.instances.get(iid).getState());
        assertEquals(2, doingCount(iid, "review"));
    }

    // ═══ 回归：与征询并存 ═══

    /** 格26 与征询同节点并存：两族子行靠 task_type 分辨，等待闸与收齐闸各数各的行。 */
    @Test
    public void test26_coexistWithCollectTwoGatesCountOwnRows() {
        ProcessInstance inst = startToReview(chain(COLLECT_ON));
        Long iid = inst.getId();
        ProcessTask host = doing(iid, "review").get(0);
        // 征询拉一人（成员行 task_type=0）
        engine.tryDynamicCountersign(host.getId(), "userA",
                Dict.create().set(FlowConst.ADD_SIGN_OPERATORS, "userC"));
        // 协办派生一人（协办行 task_type=1），等待闸开
        aidant(host, "userA", Arrays.asList("userX"), null, true);

        List<ProcessTask> all = instanceRows(iid);
        ProcessTask hostRow = row(host.getId());
        assertEquals("征询收齐闸只数成员行", 1, DynamicCountersignSupport.countMembers(all, hostRow)[0]);
        assertEquals("协办等待闸只数协办行", 1, AidantSupport.countAidant(all, hostRow)[0]);
        assertEquals(1, DynamicCountersignSupport.memberRows(all, hostRow).size());
        assertEquals(1, AidantSupport.aidantRows(all, hostRow).size());
        assertFalse("协办行不是征询成员行",
                DynamicCountersignSupport.isMemberRow(all, AidantSupport.aidantRows(all, hostRow).get(0)));

        // 协办先办结 ⇒ 征询闸仍拦（各数各的行），文案是征询那一族
        ProcessTask aidantRow = AidantSupport.aidantRows(all, hostRow).get(0);
        engine.executeProcessTask(aidantRow.getId(), "userX", plain(AGREE));
        assertMsg("节点[review]动态会签意见未收齐（已提交 0/1），不能办理",
                () -> engine.executeProcessTask(host.getId(), "userA", plain(AGREE)));

        // 征询成员交意见 ⇒ 两闸齐过，主办推进
        ProcessTask member = DynamicCountersignSupport.memberRows(instanceRows(iid), row(host.getId())).get(0);
        engine.executeProcessTask(member.getId(), "userC", plain(AGREE));
        engine.executeProcessTask(host.getId(), "userA", plain(AGREE));
        assertEquals(1, doingCount(iid, "final"));
    }

    /** 格27 反向：征询已收齐、协办未办结 ⇒ 报协办那一族文案（证明两闸不串味）。 */
    @Test
    public void test27_collectDoneButAidantPendingReportsAidantMessage() {
        ProcessInstance inst = startToReview(chain(COLLECT_ON));
        Long iid = inst.getId();
        ProcessTask host = doing(iid, "review").get(0);
        engine.tryDynamicCountersign(host.getId(), "userA",
                Dict.create().set(FlowConst.ADD_SIGN_OPERATORS, "userC"));
        aidant(host, "userA", Arrays.asList("userX"), null, true);
        ProcessTask member = DynamicCountersignSupport.memberRows(instanceRows(iid), row(host.getId())).get(0);
        engine.executeProcessTask(member.getId(), "userC", plain(AGREE));
        assertMsg("节点[review]协办未办结（已办结 0/1），不能办理",
                () -> engine.executeProcessTask(host.getId(), "userA", plain(AGREE)));
    }

    /** 格28 征询节点上 waitCompletion=false：主办收齐后可推进，未办结协办行清场（加签闸不被协办行挡）。 */
    @Test
    public void test28_collectNodeWaitFalseNotBlockedByAidant() {
        ProcessInstance inst = startToReview(chain(COLLECT_ON));
        Long iid = inst.getId();
        ProcessTask host = doing(iid, "review").get(0);
        engine.tryDynamicCountersign(host.getId(), "userA",
                Dict.create().set(FlowConst.ADD_SIGN_OPERATORS, "userC"));
        aidant(host, "userA", Arrays.asList("userX"), null, false);
        ProcessTask member = DynamicCountersignSupport.memberRows(instanceRows(iid), row(host.getId())).get(0);
        engine.executeProcessTask(member.getId(), "userC", plain(AGREE));
        engine.executeProcessTask(host.getId(), "userA", plain(AGREE));
        assertEquals("缺省不等协办：收齐即推进", 1, doingCount(iid, "final"));
        ProcessTask aidantRow = AidantSupport.aidantRows(instanceRows(iid), row(host.getId())).get(0);
        assertEquals(Integer.valueOf(ABANDON), row(aidantRow.getId()).getTaskState());
    }

    // ═══ 回归：撤回清场 ═══

    /** 格29 已办撤回：下游 DOING 协办行一并废弃（血缘自然覆盖），复活行是唯一活待办。 */
    @Test
    public void test29_recallCleansAidantRows() {
        ProcessInstance inst = startToReview(chain(RECALL_ON));
        Long iid = inst.getId();
        ProcessTask host = doing(iid, "review").get(0);
        engine.executeProcessTask(host.getId(), "userA", plain(AGREE));
        ProcessTask finalRow = doing(iid, "final").get(0);
        // 在下游 final 行上派生协办 ⇒ 它是 review 行的血缘后代
        aidant(finalRow, "userF", Arrays.asList("userX"), null, null);
        ProcessTask child = aidantRowsOf(iid, finalRow).get(0);
        assertEquals(Integer.valueOf(DOING), row(child.getId()).getTaskState());

        ProcessTask resurrected = engine.recallTask(host.getId(), "userA");
        assertEquals(Integer.valueOf(DOING), row(resurrected.getId()).getTaskState());
        assertEquals("review", resurrected.getTaskName());
        assertEquals("下游协办行废弃", Integer.valueOf(ABANDON), row(child.getId()).getTaskState());
        assertEquals("下游主办行废弃", Integer.valueOf(ABANDON), row(finalRow.getId()).getTaskState());
        assertEquals("唯一活待办", 1, doingCount(iid, "review") + doingCount(iid, "final"));
    }

    /** 格30 实例撤回：DOING 协办行随整单置 WITHDRAW(30)，不留孤儿待办。 */
    @Test
    public void test30_instanceWithdrawCleansAidantRows() {
        ProcessInstance inst = startToReview(chain(""));
        Long iid = inst.getId();
        ProcessTask host = doing(iid, "review").get(0);
        aidant(host, "userA", Arrays.asList("userX"), null, null);
        ProcessTask child = aidantRowsOf(iid, host).get(0);
        engine.processInstanceService().withdraw(iid, "applicant");
        assertEquals(Integer.valueOf(WITHDRAW), row(child.getId()).getTaskState());
        assertEquals(ProcessInstanceStateEnum.WITHDRAW.getCode(), memory.instances.get(iid).getState());
        assertEquals(0, doingCount(iid, "review"));
    }

    // ═══ 回归：既有 actor 写腿不变 ═══

    /** 格31 transfer／surrogate 在主办行上行为不变（协办存在也不影响）；新办理人办结照常推进。 */
    @Test
    public void test31_transferSurrogateUnchanged() {
        ProcessInstance inst = startToReview(chain(""));
        Long iid = inst.getId();
        ProcessTask host = doing(iid, "review").get(0);
        Long hid = host.getId();
        aidant(host, "userA", Arrays.asList("userX"), null, null);

        // surrogate：只追加，原人保留
        taskService.addTaskActor(hid, Arrays.asList("userB"));
        assertEquals(Arrays.asList("userA", "userB"), memory.actorIdsOf(hid));
        // transfer：摘原人换新参与人，同一行不新建，留痕照旧
        taskService.transferTask(hid, "userA", "userD", "转办原因", "userA");
        assertFalse(memory.actorIdsOf(hid).contains("userA"));
        assertTrue(memory.actorIdsOf(hid).contains("userD"));
        assertEquals(hid, row(hid).getId());
        assertEquals(Integer.valueOf(7), varsOf(hid).getInt(FlowConst.SUBMIT_TYPE));
        assertNotNull(varsOf(hid).get(FlowConst.TRANSFER_HISTORY));
        assertNull("转办不写 operator 列", row(hid).getOperator());
        // 协办行不受主办转办影响，仍 DOING 且不驱动
        assertEquals(1, aidantRowsOf(iid, host).size());
        assertEquals(Integer.valueOf(DOING), aidantRowsOf(iid, host).get(0).getTaskState());
        // 新办理人办结照常推进
        engine.executeProcessTask(hid, "userD", plain(AGREE));
        assertEquals(1, doingCount(iid, "final"));
    }

    /** 格32 addCandidate（会签加签）仍只追加——新建成员行、原行名册不动；协办行不挡合并。 */
    @Test
    public void test32_addCandidateStillAppendOnly() {
        ProcessInstance inst = startToReview(countersignChain());
        Long iid = inst.getId();
        ProcessTask rowA = rowOfActor(iid, "review", "userA");
        ProcessTask rowB = rowOfActor(iid, "review", "userB");
        aidant(rowA, "userA", Arrays.asList("userX"), null, null);

        taskService.addCandidateActor(rowA.getId(), Arrays.asList("userC"));
        assertEquals("加签追加一行（协办行另算）", 4, rows(iid, "review"));
        assertEquals("原行名册不动", Arrays.asList("userA"), memory.actorIdsOf(rowA.getId()));
        assertEquals("兄弟行名册不动", Arrays.asList("userB"), memory.actorIdsOf(rowB.getId()));
        ProcessTask rowC = rowOfActor(iid, "review", "userC");
        assertEquals(Arrays.asList("userC"), memory.actorIdsOf(rowC.getId()));
        Dict instVars = FlowUtil.variableToDict(memory.instances.get(iid).getVariable());
        assertEquals("实例会签簿记追加不覆盖", Arrays.asList("userA", "userB", "userC"),
                FlowUtil.toStringList(instVars.get(FlowConst.COUNTERSIGN_VARIABLE_PREFIX + "review_"
                        + FlowConst.COUNTERSIGN_OPERATOR_LIST)));

        // 三票齐 ⇒ 推进（协办行不算票），协办行清场
        engine.executeProcessTask(rowA.getId(), "userA", plain(AGREE));
        engine.executeProcessTask(rowB.getId(), "userB", plain(AGREE));
        engine.executeProcessTask(rowC.getId(), "userC", plain(AGREE));
        assertEquals(1, doingCount(iid, "final"));
        ProcessTask child = aidantRowsOf(iid, rowA).get(0);
        assertEquals(Integer.valueOf(ABANDON), row(child.getId()).getTaskState());
    }

    /** 格33 节点级 taskType=1 仍解析期禁配（issues/252 不因本轮运行期派生而放宽）。 */
    @Test
    public void test33_nodeLevelSecondaryStillBanned() {
        try {
            ModelParser.parse(chain("\"taskType\":1").getBytes(StandardCharsets.UTF_8));
            fail("节点级协办配置必须解析期报错");
        } catch (ServiceException e) {
            assertTrue(e.getMessage(), e.getMessage().contains("不允许配置协办任务类型"));
        }
    }

    // ═══ 内存仓储替身（沿 TransferTest 形状，补 findById/withdraw 三处测试侧能力）═══

    private static Object proxy(Class<?> iface, InvocationHandler handler) {
        return Proxy.newProxyInstance(iface.getClassLoader(), new Class<?>[]{iface}, handler);
    }

    private static class Memory {
        final Map<Long, ProcessTask> tasks = new LinkedHashMap<>();
        final Map<Long, ProcessInstance> instances = new LinkedHashMap<>();
        final Map<Long, ProcessDefine> defines = new LinkedHashMap<>();
        final List<ProcessTaskActor> actors = new ArrayList<>();
        long taskSeq = 2000L;
        long instanceSeq = 1500L;
        long defineSeq = 110L;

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

        List<ProcessTask> doingSnapshot(Long instanceId, String[] taskNames) {
            return tasks.values().stream()
                    .filter(t -> instanceId.equals(t.getProcessInstanceId()))
                    .filter(t -> DOING == t.getTaskState())
                    .filter(t -> taskNames == null || taskNames.length == 0 || Arrays.asList(taskNames).contains(t.getTaskName()))
                    .map(Memory::copy)
                    .collect(Collectors.toList());
        }

        List<ProcessTask> doneSnapshot(Long instanceId, String[] taskNames) {
            return tasks.values().stream()
                    .filter(t -> instanceId.equals(t.getProcessInstanceId()))
                    .filter(t -> DOING != t.getTaskState())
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

        void mergeInstanceVariable(Long instanceId, Dict add) {
            ProcessInstance inst = instances.get(instanceId);
            if (inst == null) {
                return;
            }
            Dict merged = Dict.create();
            merged.putAll(FlowUtil.variableToDict(inst.getVariable()));
            merged.putAll(add);
            inst.setVariable(JSONUtil.toJsonStr(merged));
        }

        Object taskService() {
            ProcessTaskMapper taskMapper = (ProcessTaskMapper) proxy(ProcessTaskMapper.class, this::taskMapper);
            ProcessTaskActorMapper actorMapper = (ProcessTaskActorMapper) proxy(ProcessTaskActorMapper.class,
                    this::actorMapper);
            ProcessInstanceMapper instanceMapper = (ProcessInstanceMapper) proxy(ProcessInstanceMapper.class,
                    this::instanceMapper);
            return new MemoryTaskService(this, taskMapper, actorMapper, instanceMapper);
        }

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
                case "findById": {
                    // detail 投影集成腿：生产 findById 返回 VO（测试侧能力①）
                    ProcessTask row = tasks.get(asLong(a[0]));
                    return row == null ? null : BeanUtil.toBean(row, ProcessTaskVO.class);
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
                    ProcessTask incoming = (ProcessTask) a[0];
                    ProcessTask row = tasks.get(incoming.getId());
                    if (row == null || DOING != row.getTaskState()) {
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
                case "delete": {
                    AbstractWrapper<?, ?, ?> wrapper = (AbstractWrapper<?, ?, ?>) a[0];
                    String segment = wrapper.getSqlSegment();
                    if (!segment.contains("process_task_id") || !segment.contains("actor_id")) {
                        return unsupported(m);
                    }
                    Map<String, Object> pairs = wrapper.getParamNameValuePairs();
                    List<String> keys = new ArrayList<>(pairs.keySet());
                    keys.sort(Comparator.comparingInt(k -> Integer.parseInt(k.replaceAll("[^0-9]", ""))));
                    List<Object> values = keys.stream().map(pairs::get).collect(Collectors.toList());
                    Long taskId = asLong(values.get(0));
                    List<String> actorIds = values.subList(1, values.size()).stream()
                            .map(String::valueOf).collect(Collectors.toList());
                    int before = actors.size();
                    actors.removeIf(x -> taskId.equals(x.getProcessTaskId()) && actorIds.contains(x.getActorId()));
                    return before - actors.size();
                }
                case "selectList":
                    return new ArrayList<ProcessTaskActor>();
                default:
                    return unsupported(m);
            }
        }

        Object instanceMapper(Object proxy, Method m, Object[] a) {
            switch (m.getName()) {
                case "selectById":
                    return instances.get(asLong(a[0]));
                case "findById": {
                    // detail 投影集成腿要读实例的 processDefineId（测试侧能力①）
                    ProcessInstance inst = instances.get(asLong(a[0]));
                    return inst == null ? null : BeanUtil.toBean(inst, ProcessInstanceVO.class);
                }
                case "updateById": {
                    ProcessInstance incoming = (ProcessInstance) a[0];
                    ProcessInstance row = instances.get(incoming.getId());
                    if (row == null) {
                        return 0;
                    }
                    if (incoming.getVariable() != null) {
                        row.setVariable(incoming.getVariable());
                    }
                    if (incoming.getState() != null) {
                        row.setState(incoming.getState());
                    }
                    return 1;
                }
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

        @SuppressWarnings("unchecked")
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
                    mergeInstanceVariable(Memory.asLong(a[0]), (Dict) a[1]);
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
                case "updateCountersignVariable": {
                    TaskModel taskModel = (TaskModel) a[0];
                    Execution execution = (Execution) a[1];
                    List<String> taskActors = (List<String>) a[2];
                    String prefix = FlowConst.COUNTERSIGN_VARIABLE_PREFIX + taskModel.getName() + "_";
                    Dict add = Dict.create();
                    add.put(prefix + FlowConst.NR_OF_INSTANCES, taskActors.size());
                    add.put(prefix + FlowConst.NR_OF_ACTIVATE_INSTANCES, execution.getDoingTaskList().size());
                    add.put(prefix + FlowConst.NR_OF_COMPLETED_INSTANCES,
                            execution.getArgs().get(prefix + FlowConst.NR_OF_COMPLETED_INSTANCES));
                    add.put(prefix + FlowConst.COUNTERSIGN_OPERATOR_LIST, taskActors);
                    mergeInstanceVariable(execution.getProcessInstanceId(), add);
                    return null;
                }
                case "withdraw": {
                    // 测试侧能力②：照生产 ProcessInstanceServiceImpl#withdraw 的批量语义解释——
                    // 实例 DOING→WITHDRAW(30)（守卫），全部 DOING 任务行→WITHDRAW(30)＋operator 记撤回人。
                    // 协办行就是实例上的 DOING 行，结构性被覆盖；本解释只为内存夹具能跑该回归腿。
                    Long iid = Memory.asLong(a[0]);
                    String op = (String) a[1];
                    ProcessInstance inst = instances.get(iid);
                    if (inst != null && ProcessInstanceStateEnum.DOING.getCode().equals(inst.getState())) {
                        inst.setState(ProcessInstanceStateEnum.WITHDRAW.getCode());
                        inst.setUpdateUser(op);
                        for (ProcessTask t : tasks.values()) {
                            if (iid.equals(t.getProcessInstanceId()) && DOING == t.getTaskState()) {
                                t.setTaskState(WITHDRAW);
                                t.setOperator(op);
                                t.setUpdateUser(op);
                            }
                        }
                    }
                    return null;
                }
                case "rejectProcessInstance":
                    instances.get(Memory.asLong(a[0])).setState(ProcessInstanceStateEnum.REJECT.getCode());
                    return null;
                case "finishProcessInstance":
                    instances.get(Memory.asLong(a[0])).setState(ProcessInstanceStateEnum.FINISHED.getCode());
                    return null;
                case "updateProcessInstance":
                case "createCCInstance":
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

    /** 生产建单/办结/废弃/血缘/转办逻辑全部沿用，只把三个"把条件拼进 SQL"的纯查询腿改成读内存。 */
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