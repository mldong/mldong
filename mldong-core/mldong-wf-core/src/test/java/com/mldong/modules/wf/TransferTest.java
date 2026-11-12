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
import com.mldong.exception.ServiceException;
import com.mldong.modules.sys.api.UserApi;
import com.mldong.modules.wf.api.WfUserApi;
import com.mldong.modules.wf.engine.cfg.Configuration;
import com.mldong.modules.wf.engine.core.AddSignSupport;
import com.mldong.modules.wf.engine.core.Execution;
import com.mldong.modules.wf.engine.core.FlowEngineImpl;
import com.mldong.modules.wf.engine.core.ServiceContext;
import com.mldong.modules.wf.engine.core.TransferSupport;
import com.mldong.modules.wf.engine.event.ProcessEvent;
import com.mldong.modules.wf.engine.event.ProcessEventListener;
import com.mldong.modules.wf.engine.model.TaskModel;
import com.mldong.modules.wf.entity.ProcessDefine;
import com.mldong.modules.wf.entity.ProcessInstance;
import com.mldong.modules.wf.entity.ProcessTask;
import com.mldong.modules.wf.entity.ProcessTaskActor;
import com.mldong.modules.wf.enums.FlowConst;
import com.mldong.modules.wf.enums.ProcessEventTypeEnum;
import com.mldong.modules.wf.enums.ProcessInstanceStateEnum;
import com.mldong.modules.wf.enums.ProcessSubmitTypeEnum;
import com.mldong.modules.wf.enums.ProcessTaskStateEnum;
import com.mldong.modules.wf.mapper.ProcessInstanceMapper;
import com.mldong.modules.wf.mapper.ProcessTaskActorMapper;
import com.mldong.modules.wf.mapper.ProcessTaskMapper;
import com.mldong.modules.wf.service.ProcessDefineService;
import com.mldong.modules.wf.service.ProcessInstanceService;
import com.mldong.modules.wf.service.ProcessTaskService;
import com.mldong.modules.wf.service.impl.ProcessTaskServiceImpl;
import com.mldong.modules.wf.engine.util.FlowUtil;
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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

/**
 * 「转办（transfer，issues/115）」内置引擎线验收——语义照 jeeflow 参考实现
 * {@code JeeflowFacade#taskTransfer} 与 spec 06 §processTask/transfer 逐条移植，
 * 八条行为契约（校验序与逐字文案／摘原人加新人／同一 taskId 不新建／三件留痕／
 * 严禁覆写 operator 列／枚举 TRANSFER(7,"转办")／事件 TASK_TRANSFER(13)／权限码 OR）各落一格以上。
 *
 * <p>夹具与仓储替身沿 {@code RecallCollectTest} 的 {@code Memory}／{@code MemoryTaskService} 形状
 * （生产建单/办结/废弃/血缘/转办逻辑全沿用，纯查询腿读内存）。本类相对那份替身只补三处
 * <b>测试侧</b>能力，不改任何既有测试的期望值：</p>
 * <ol>
 *   <li>{@code actorMapper.delete} 真解释 {@code removeTaskActor} 拼的 LambdaQueryWrapper
 *       （那份替身恒返 0＝不删，撤回腿用不到删除，转办腿必须真删）；</li>
 *   <li>{@code instanceMapper.selectById/updateById} 与 {@code updateCountersignVariable} 簿记
 *       （addCandidate 加签回归腿要读实例变量）；</li>
 *   <li>{@code SpringUtil} 播一个只认 getBean 的 ApplicationContext 替身
 *       （生产 createCountersignTask 末尾走 SpringUtil.getBean，会签夹具需要）。</li>
 * </ol>
 *
 * <p>boot3 差异（照 {@code .qoder/rules/version-diff.md}，判据语义与 boot2 逐字一致）：
 * JSON 走 {@code org.dromara.hutool.json.JSONUtil}、账本读回经 {@code AddSignSupport.plainValue}
 * 拆 hutool6 包装、会签簿记列表走 {@code FlowUtil.toStringList}、SpringUtil 注入口是
 * {@code initialize(ConfigurableApplicationContext)}（hutool6 是 ApplicationContextInitializer）。</p>
 *
 * @author mldong
 */
public class TransferTest {

    private FlowEngineImpl engine;
    private ProcessTaskService taskService;
    private Memory memory;
    private final List<ProcessEvent> events = new ArrayList<>();
    private static int seq;

    private static final int AGREE = ProcessSubmitTypeEnum.AGREE.getCode();
    private static final int TRANSFER = ProcessSubmitTypeEnum.TRANSFER.getCode();
    private static final int DOING = ProcessTaskStateEnum.DOING.getCode();
    private static final int FINISHED = ProcessTaskStateEnum.FINISHED.getCode();

    private static final String APPLY_HANDLER =
            "\"assignmentHandler\":\"com.mldong.modules.wf.flow.handlers.OperatorAssignmentHandler\"";

    /** 账本六键的契约键序（spec 06 §processTask/transfer 条款 4） */
    private static final List<String> HOP_KEYS =
            Arrays.asList("submitType", "fromActor", "toActor", "reason", "time", "operator");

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
        // Configuration 会新建 SimpleContext 并注册各节点解析器，必须先跑它再往里放服务
        Configuration config = new Configuration();
        Object defineProxy = proxy(ProcessDefineService.class, memory::define);
        Object instanceProxy = proxy(ProcessInstanceService.class, memory::instance);
        taskService = (ProcessTaskService) memory.taskService();
        ServiceContext.put("processDefineService", defineProxy);
        ServiceContext.put("processInstanceService", instanceProxy);
        ServiceContext.put("processTaskService", taskService);
        ServiceContext.put("wfUserApi", proxy(WfUserApi.class, memory::userApi));
        // 事件捕获：ProcessPublisher 从上下文 findList(ProcessEventListener.class) 取监听器
        ServiceContext.put("transferTestListener", (ProcessEventListener) events::add);
        // 生产 createCountersignTask 末尾 SpringUtil.getBean(ProcessInstanceService.class)，
        // 内存夹具给它一个只认 getBean 的上下文替身（@After 清掉，不外溢到别的测试类）。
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
    }

    @After
    public void tearDown() {
        new SpringUtil().initialize(null);
    }

    // ═══ 夹具（沿 RecallCollectTest 形状）═══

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

    private static String taskNode(String id, String assignee, String text) {
        return node(id, "snaker:task", "\"form\":\"form-" + id + "\",\"assignee\":\"" + assignee
                + "\",\"taskType\":0,\"performType\":0", text);
    }

    /** 并行会签节点：一个参与者一行（内置引擎会签形状），转办只该摘本人那一行 */
    private static String countersignNode(String id, String assignee, String text) {
        return node(id, "snaker:task", "\"form\":\"form-" + id + "\",\"assignee\":\"" + assignee
                + "\",\"taskType\":0,\"performType\":1,\"countersignType\":\"PARALLEL\"", text);
    }

    /** start → apply → review → final → end */
    private String chain() {
        return chain(taskNode("review", "userA", "审批"));
    }

    private String chain(String reviewNode) {
        return "{\"name\":\"tf-" + (++seq) + "\",\"displayName\":\"转办夹具\",\"type\":\"approval\","
                + "\"nodes\":["
                + node("start", "snaker:start", "", "开始") + ","
                + applyNode() + ","
                + reviewNode + ","
                + taskNode("final", "userF", "终审") + ","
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
        return chain(countersignNode("review", "userA,userB", "会签审批"));
    }

    private ProcessDefine registerFlowJson(String jsonStr) {
        ProcessDefine define = new ProcessDefine();
        define.setId(memory.nextDefineId());
        define.setName("tf-" + seq);
        define.setDisplayName("转办夹具");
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
            engine.executeProcessTask(t.getId(), "applicant", plain(ProcessSubmitTypeEnum.APPLY.getCode()));
        }
        return memory.instances.get(inst.getId());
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

    /** 会签夹具里按参与者挑本人那一行 */
    private ProcessTask rowOfActor(Long instanceId, String name, String actor) {
        return doing(instanceId, name).stream()
                .filter(t -> memory.actorIdsOf(t.getId()).contains(actor))
                .findFirst().get();
    }

    private ProcessTask row(Long taskId) {
        return memory.tasks.get(taskId);
    }

    private Dict varsOf(Long taskId) {
        ProcessTask t = row(taskId);
        return t == null ? Dict.create() : FlowUtil.variableToDict(t.getVariable());
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> ledgerOf(Long taskId) {
        // boot3：hutool6 JSON 读回是 JSONPrimitive/JSONObject 包装，经引擎 plainValue 拆成纯 Java 值
        Object v = AddSignSupport.plainValue(varsOf(taskId).get(FlowConst.TRANSFER_HISTORY));
        return v instanceof List ? (List<Map<String, Object>>) v : new ArrayList<>();
    }

    private Dict plain(int submitType) {
        return Dict.create().set(FlowConst.SUBMIT_TYPE, submitType);
    }

    private List<ProcessEvent> eventsOf(ProcessEventTypeEnum type) {
        return events.stream().filter(e -> type.equals(e.getEventType())).collect(Collectors.toList());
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

    /** 报错即零写入：行数／名册／账本／事件四面都不动 */
    private void assertZeroWrite(Long taskId, int rowsBefore, List<String> actorsBefore) {
        assertEquals("报错不得新增/删除任何任务行", rowsBefore, memory.tasks.size());
        assertEquals("报错不得改动参与者名册", actorsBefore, memory.actorIdsOf(taskId));
        assertTrue("报错不得留账本", ledgerOf(taskId).isEmpty());
        assertEquals("报错不得 fire 转办事件", 0, eventsOf(ProcessEventTypeEnum.TASK_TRANSFER).size());
    }

    /** 账本六键键序（纯函数腿：LinkedHashMap 锁定，与契约同序） */
    private void assertHopKeyOrder(Map<String, Object> hop) {
        assertEquals(HOP_KEYS, new ArrayList<>(hop.keySet()));
    }

    /**
     * 账本六键键序（序列化腿）：直接在落库 JSON 串上比六键首次出现的先后，
     * 不依赖 JSON 解析器是否保序——契约要的是"与契约同序序列化"。
     */
    private void assertHopKeyOrderInJson(Long taskId) {
        String json = row(taskId).getVariable();
        int from = json.indexOf("\"" + FlowConst.TRANSFER_HISTORY + "\"");
        assertTrue("落库 JSON 应含账本键", from >= 0);
        String ledgerJson = json.substring(from);
        int prev = -1;
        for (String key : HOP_KEYS) {
            int at = ledgerJson.indexOf("\"" + key + "\"");
            assertTrue("账本键 " + key + " 应在序列化里出现", at >= 0);
            assertTrue("账本键序应为 " + HOP_KEYS + "，实际 " + key + " 位置 " + at + " 未按序", at > prev);
            prev = at;
        }
    }

    private void assertTimeFormat(Object time) {
        assertTrue("账本 time 一律 yyyy-MM-dd HH:mm:ss（不得 ISO 方言）：" + time,
                String.valueOf(time).matches("\\d{4}-\\d{2}-\\d{2} \\d{2}:\\d{2}:\\d{2}"));
    }

    // ═══ 正向 ═══

    /**
     * 格1 正向核心：名册 swap（只摘 fromActor 一行）＋同一 taskId 不新建任务＋三件留痕齐
     * ＋严禁覆写 operator 列（updateUser/updateTime 承载办理人）＋落库后 fire 码 13 带直传载荷。
     */
    @Test
    public void test01_transferSwapsRosterOnSameTask() {
        ProcessInstance inst = startToReview(chain());
        Long iid = inst.getId();
        ProcessTask a = doing(iid, "review").get(0);
        assertEquals(Arrays.asList("userA"), memory.actorIdsOf(a.getId()));
        int rowsBefore = memory.tasks.size();
        int taskStartBefore = eventsOf(ProcessEventTypeEnum.PROCESS_TASK_START).size();

        taskService.transferTask(a.getId(), "userA", "userB", "出差", "userA");

        // 名册 swap：A 那一行被摘、B 追加，同一 taskId
        assertEquals(Arrays.asList("userB"), memory.actorIdsOf(a.getId()));
        assertEquals("同一 taskId 不新建任务", rowsBefore, memory.tasks.size());
        assertEquals("本节点仍只有一行", 1, rows(iid, "review"));
        assertEquals("任务仍进行中（转办不是办结）", Integer.valueOf(DOING), row(a.getId()).getTaskState());
        assertEquals("令牌不得流出", 0, doingCount(iid, "final"));
        assertEquals(ProcessInstanceStateEnum.DOING.getCode(), memory.instances.get(iid).getState());
        // ⚠️ 严禁覆写 operator/actor_id 列：进行中任务该列恒无值是家族不变量
        assertNull("不得把被摘走的人写进 operator 列（否则污染其「我已办」）", row(a.getId()).getOperator());
        assertEquals("办理人由 updateUser 承载", "userA", row(a.getId()).getUpdateUser());
        assertNotNull(row(a.getId()).getUpdateTime());
        // 留痕①当前槽位 submitType=7
        assertEquals(Integer.valueOf(TRANSFER), varsOf(a.getId()).getInt(FlowConst.SUBMIT_TYPE));
        assertEquals("枚举 message 必须是「转办」", "转办", ProcessSubmitTypeEnum.TRANSFER.getMessage());
        // 留痕②账本一条＋六键键序＋时间格式
        List<Map<String, Object>> ledger = ledgerOf(a.getId());
        assertEquals(1, ledger.size());
        Map<String, Object> hop = ledger.get(0);
        assertHopKeyOrder(hop);
        assertHopKeyOrderInJson(a.getId());
        assertEquals(Integer.valueOf(TRANSFER), hop.get("submitType"));
        assertEquals("userA", hop.get("fromActor"));
        assertEquals("userB", hop.get("toActor"));
        assertEquals("出差", hop.get("reason"));
        assertEquals("userA", hop.get("operator"));
        assertTimeFormat(hop.get("time"));
        // 留痕②的单跳便捷键 + ③末跳可读文案
        assertEquals("userB", varsOf(a.getId()).getStr(FlowConst.TRANSFER_TO));
        assertEquals("出差", varsOf(a.getId()).getStr(FlowConst.TRANSFER_REASON));
        assertEquals("userA 转办给 userB（出差）", varsOf(a.getId()).getStr(FlowConst.APPROVAL_COMMENT));
        // 事件：落库后 fire 一次码 13，载荷带 fromActor/toActor/operator；不新建任务 ⇒ 不伴随码 3
        List<ProcessEvent> fired = eventsOf(ProcessEventTypeEnum.TASK_TRANSFER);
        assertEquals(1, fired.size());
        assertEquals(a.getId(), fired.get(0).getSourceId());
        assertEquals(Integer.valueOf(13), ProcessEventTypeEnum.TASK_TRANSFER.getCode());
        Dict data = fired.get(0).getData();
        assertNotNull("转办事件应带直传载荷", data);
        assertEquals("userA", data.getStr("fromActor"));
        assertEquals("userB", data.getStr("toActor"));
        assertEquals("userA", data.getStr("operator"));
        assertEquals(a.getId(), data.getLong("taskId"));
        assertEquals(iid, data.getLong("instanceId"));
        assertEquals("转办不新建任务行 ⇒ 不伴随任务开始事件",
                taskStartBefore, eventsOf(ProcessEventTypeEnum.PROCESS_TASK_START).size());
    }

    /**
     * 格2 正向：两跳转办账本＝2 条（只追加不覆盖、末跳便捷键只留末跳），
     * B 办结后账本仍在（变量合并语义），submitType 槽位由办理动作覆盖属预期。
     */
    @Test
    public void test02_twoHopsLedgerSurvivesFinish() {
        ProcessInstance inst = startToReview(chain());
        Long iid = inst.getId();
        ProcessTask a = doing(iid, "review").get(0);
        int rowsBefore = memory.tasks.size();

        taskService.transferTask(a.getId(), "userA", "userB", "第一跳", "userA");
        taskService.transferTask(a.getId(), "userB", "userC", null, "userB");

        List<Map<String, Object>> ledger = ledgerOf(a.getId());
        assertEquals("两跳账本＝2 条", 2, ledger.size());
        assertEquals("userA", ledger.get(0).get("fromActor"));
        assertEquals("userB", ledger.get(0).get("toActor"));
        assertEquals("第一跳", ledger.get(0).get("reason"));
        assertEquals("userA", ledger.get(0).get("operator"));
        assertEquals("userB", ledger.get(1).get("fromActor"));
        assertEquals("userC", ledger.get(1).get("toActor"));
        assertEquals("reason 无值写 \"\" 不写 null", "", ledger.get(1).get("reason"));
        assertEquals("userB", ledger.get(1).get("operator"));
        assertHopKeyOrder(ledger.get(1));
        assertEquals("末跳便捷键只留末跳", "userC", varsOf(a.getId()).getStr(FlowConst.TRANSFER_TO));
        assertEquals("", varsOf(a.getId()).getStr(FlowConst.TRANSFER_REASON));
        assertEquals("userB 转办给 userC", varsOf(a.getId()).getStr(FlowConst.APPROVAL_COMMENT));
        assertEquals(Arrays.asList("userC"), memory.actorIdsOf(a.getId()));
        assertEquals("两跳都不新建任务", rowsBefore, memory.tasks.size());
        assertEquals(2, eventsOf(ProcessEventTypeEnum.TASK_TRANSFER).size());

        // C 办结：账本必须活到办结之后（实例变量 ← 任务既有变量 ← 本次提交参数，合并非替换）
        engine.executeProcessTask(a.getId(), "userC", plain(AGREE).set(FlowConst.APPROVAL_COMMENT, "C的意见"));
        assertEquals(Integer.valueOf(FINISHED), row(a.getId()).getTaskState());
        assertEquals("办结后账本仍在", 2, ledgerOf(a.getId()).size());
        assertEquals("userA", ledgerOf(a.getId()).get(0).get("fromActor"));
        assertEquals("submitType 槽位由 C 的办理动作覆盖（契约预期）",
                Integer.valueOf(AGREE), varsOf(a.getId()).getInt(FlowConst.SUBMIT_TYPE));
        assertEquals("C的意见", varsOf(a.getId()).getStr(FlowConst.APPROVAL_COMMENT));
        assertEquals(1, doingCount(iid, "final"));
        assertEquals("办结不得新增转办事件", 2, eventsOf(ProcessEventTypeEnum.TASK_TRANSFER).size());
    }

    /** 格3 正向：reason 选填——不传／纯空白都写 ""，末跳文案不带括号。 */
    @Test
    public void test03_reasonOptional() {
        ProcessInstance inst = startToReview(chain());
        ProcessTask a = doing(inst.getId(), "review").get(0);
        taskService.transferTask(a.getId(), "userA", "userB", null, "userA");
        assertEquals("", varsOf(a.getId()).getStr(FlowConst.TRANSFER_REASON));
        assertEquals("", ledgerOf(a.getId()).get(0).get("reason"));
        assertEquals("userA 转办给 userB", varsOf(a.getId()).getStr(FlowConst.APPROVAL_COMMENT));

        ProcessInstance inst2 = startToReview(chain());
        ProcessTask b = doing(inst2.getId(), "review").get(0);
        taskService.transferTask(b.getId(), "userA", "userB", "   ", "userA");
        assertEquals("纯空白原因兜底空串", "", varsOf(b.getId()).getStr(FlowConst.TRANSFER_REASON));
        assertEquals("", ledgerOf(b.getId()).get(0).get("reason"));
        assertEquals("userA 转办给 userB", varsOf(b.getId()).getStr(FlowConst.APPROVAL_COMMENT));
    }

    /** 格4 正向：fromActor/toActor 先 trim 归一再落库与比较（issues/142 B 批硬要求②）。 */
    @Test
    public void test04_actorTrimNormalization() {
        ProcessInstance inst = startToReview(chain());
        ProcessTask a = doing(inst.getId(), "review").get(0);
        taskService.transferTask(a.getId(), " userA ", "  userB  ", "出差", "userA");
        assertEquals("落库取 trim 后的值", Arrays.asList("userB"), memory.actorIdsOf(a.getId()));
        assertEquals("userA", ledgerOf(a.getId()).get(0).get("fromActor"));
        assertEquals("userB", ledgerOf(a.getId()).get(0).get("toActor"));
        assertEquals("userB", varsOf(a.getId()).getStr(FlowConst.TRANSFER_TO));
        assertEquals("userA 转办给 userB（出差）", varsOf(a.getId()).getStr(FlowConst.APPROVAL_COMMENT));
        // 归一后 B 已是参与人 ⇒ 再转给 " userB " 判重命中（不是错开成两行）
        assertMsg(TransferSupport.MSG_TO_ALREADY_ACTOR,
                () -> taskService.transferTask(a.getId(), "userB", " userB ", null, "userB"));
    }

    /** 格5 正向：特权 operator（flow.admin / flow.auto，忽略大小写）可转他人待办。 */
    @Test
    public void test05_privilegedOperator() {
        for (String privileged : Arrays.asList(FlowConst.ADMIN_ID, FlowConst.AUTO_ID, "FLOW.ADMIN", "Flow.Auto")) {
            ProcessInstance inst = startToReview(chain());
            ProcessTask a = doing(inst.getId(), "review").get(0);
            taskService.transferTask(a.getId(), "userA", "userB", "管理员代转", privileged);
            assertEquals(Arrays.asList("userB"), memory.actorIdsOf(a.getId()));
            assertEquals(privileged, ledgerOf(a.getId()).get(0).get("operator"));
            assertEquals(privileged, row(a.getId()).getUpdateUser());
            assertNull("特权转办同样不得覆写 operator 列", row(a.getId()).getOperator());
        }
    }

    // ═══ 负向（四条必填/存在文案＋越权＋非 DOING＋参与人两条，全部零写入）═══

    /** 格6 负向：operator 必填 → fromActor 必填 → toActor 必填 → 任务不存在（校验序与逐字文案）。 */
    @Test
    public void test06_requiredGuardsInOrder() {
        ProcessInstance inst = startToReview(chain());
        ProcessTask a = doing(inst.getId(), "review").get(0);
        int rowsBefore = memory.tasks.size();
        List<String> actorsBefore = memory.actorIdsOf(a.getId());

        assertMsg("operator 必填", () -> taskService.transferTask(a.getId(), "userA", "userB", null, null));
        assertMsg("operator 必填", () -> taskService.transferTask(a.getId(), "userA", "userB", null, "   "));
        // operator 有值后才轮到归属值必填（先 trim 归一再判）
        assertMsg("fromActor 必填", () -> taskService.transferTask(a.getId(), null, "userB", null, "userA"));
        assertMsg("fromActor 必填", () -> taskService.transferTask(a.getId(), "  ", "userB", null, "userA"));
        assertMsg("toActor 必填", () -> taskService.transferTask(a.getId(), "userA", null, null, "userA"));
        assertMsg("toActor 必填", () -> taskService.transferTask(a.getId(), "userA", "  ", null, "userA"));
        assertMsg("任务不存在", () -> taskService.transferTask(999999L, "userA", "userB", null, "userA"));
        assertMsg("任务不存在", () -> taskService.transferTask(null, "userA", "userB", null, "userA"));

        assertZeroWrite(a.getId(), rowsBefore, actorsBefore);
        assertEquals(Integer.valueOf(DOING), row(a.getId()).getTaskState());
    }

    /** 格7 负向：非特权且 operator != fromActor → 无权限转办该任务（零写入）。 */
    @Test
    public void test07_permissionGuard() {
        ProcessInstance inst = startToReview(chain());
        ProcessTask a = doing(inst.getId(), "review").get(0);
        int rowsBefore = memory.tasks.size();
        List<String> actorsBefore = memory.actorIdsOf(a.getId());

        assertMsg("无权限转办该任务", () -> taskService.transferTask(a.getId(), "userA", "userB", null, "userF"));
        // 归属判据是 operator==fromActor，不是"operator 是参与人就行"
        assertMsg("无权限转办该任务", () -> taskService.transferTask(a.getId(), "userA", "userB", null, "applicant"));

        assertZeroWrite(a.getId(), rowsBefore, actorsBefore);
    }

    /** 格8 负向：任务非 DOING(10) → 任务非进行中，不可转办（已办结行零写入）。 */
    @Test
    public void test08_notDoingGuard() {
        ProcessInstance inst = startToReview(chain());
        Long iid = inst.getId();
        ProcessTask a = doing(iid, "review").get(0);
        engine.executeProcessTask(a.getId(), "userA", plain(AGREE));
        assertEquals(Integer.valueOf(FINISHED), row(a.getId()).getTaskState());
        int rowsBefore = memory.tasks.size();
        List<String> actorsBefore = memory.actorIdsOf(a.getId());

        assertMsg("任务非进行中，不可转办",
                () -> taskService.transferTask(a.getId(), "userA", "userB", null, "userA"));
        // 特权也不能转已办结的行
        assertMsg("任务非进行中，不可转办",
                () -> taskService.transferTask(a.getId(), "userA", "userB", null, FlowConst.ADMIN_ID));

        assertZeroWrite(a.getId(), rowsBefore, actorsBefore);
        assertEquals("下游待办不受影响", 1, doingCount(iid, "final"));
    }

    /** 格9 负向：参与者表不含 fromActor / 已含 toActor → 各自逐字文案（零写入）。 */
    @Test
    public void test09_participantGuards() {
        ProcessInstance inst = startToReview(chain());
        ProcessTask a = doing(inst.getId(), "review").get(0);
        int rowsBefore = memory.tasks.size();
        List<String> actorsBefore = memory.actorIdsOf(a.getId());

        // 归属判据过（operator==fromActor）但人不在名册
        assertMsg("原办理人不是该任务参与人",
                () -> taskService.transferTask(a.getId(), "userX", "userB", null, "userX"));
        assertZeroWrite(a.getId(), rowsBefore, actorsBefore);

        // 加签把 B 加进来（只追加，A 保留）⇒ 转给 B 命中判重
        taskService.addTaskActor(a.getId(), Arrays.asList("userB"));
        assertEquals(Arrays.asList("userA", "userB"), memory.actorIdsOf(a.getId()));
        assertMsg("目标人已是该任务参与人",
                () -> taskService.transferTask(a.getId(), "userA", "userB", null, "userA"));
        assertEquals("判重报错不得改动名册", Arrays.asList("userA", "userB"), memory.actorIdsOf(a.getId()));
        assertEquals(rowsBefore, memory.tasks.size());
        assertTrue(ledgerOf(a.getId()).isEmpty());
        assertEquals(0, eventsOf(ProcessEventTypeEnum.TASK_TRANSFER).size());
        // 转给名册外的 C 仍然放行
        taskService.transferTask(a.getId(), "userA", "userC", null, "userA");
        assertEquals(Arrays.asList("userB", "userC"), memory.actorIdsOf(a.getId()));
    }

    // ═══ 回归（加签只追加 / 会签只摘本人一行）═══

    /** 格10 回归：surrogate（addTaskActor）仍只追加——转办后原人保留可办、不新建行、零留痕。 */
    @Test
    public void test10_surrogateStillAppendOnly() {
        ProcessInstance inst = startToReview(chain());
        Long iid = inst.getId();
        ProcessTask a = doing(iid, "review").get(0);
        taskService.transferTask(a.getId(), "userA", "userB", "出差", "userA");
        int rowsBefore = memory.tasks.size();
        int ledgerBefore = ledgerOf(a.getId()).size();

        taskService.addTaskActor(a.getId(), Arrays.asList("userC"));
        assertEquals("加签只追加：B 保留可办", Arrays.asList("userB", "userC"), memory.actorIdsOf(a.getId()));
        assertEquals("加签不新建任务行", rowsBefore, memory.tasks.size());
        assertEquals("加签零留痕（不写转办账本）", ledgerBefore, ledgerOf(a.getId()).size());
        assertEquals("加签不改 submitType 槽位", Integer.valueOf(TRANSFER),
                varsOf(a.getId()).getInt(FlowConst.SUBMIT_TYPE));
        // 重复加同一人不产生第二行
        taskService.addTaskActor(a.getId(), Arrays.asList("userB"));
        assertEquals(Arrays.asList("userB", "userC"), memory.actorIdsOf(a.getId()));
        assertEquals(0, eventsOf(ProcessEventTypeEnum.TASK_TRANSFER).size() - 1);
    }

    /** 格11 回归：addCandidate（会签加签）仍只追加——新建成员行、原两行名册不动、实例簿记追加。 */
    @Test
    public void test11_addCandidateStillAppendOnly() {
        ProcessInstance inst = startToReview(countersignChain());
        Long iid = inst.getId();
        assertEquals("并行会签一人一行", 2, rows(iid, "review"));
        ProcessTask rowA = rowOfActor(iid, "review", "userA");
        ProcessTask rowB = rowOfActor(iid, "review", "userB");

        taskService.addCandidateActor(rowA.getId(), Arrays.asList("userC"));

        assertEquals("加签追加一行", 3, rows(iid, "review"));
        assertEquals("原行名册不动", Arrays.asList("userA"), memory.actorIdsOf(rowA.getId()));
        assertEquals("兄弟行名册不动", Arrays.asList("userB"), memory.actorIdsOf(rowB.getId()));
        ProcessTask rowC = rowOfActor(iid, "review", "userC");
        assertEquals(Arrays.asList("userC"), memory.actorIdsOf(rowC.getId()));
        Dict instVars = FlowUtil.variableToDict(memory.instances.get(iid).getVariable());
        assertEquals("实例会签簿记追加不覆盖", Arrays.asList("userA", "userB", "userC"),
                FlowUtil.toStringList(instVars.get(FlowConst.COUNTERSIGN_VARIABLE_PREFIX + "review_"
                        + FlowConst.COUNTERSIGN_OPERATOR_LIST)));
        assertTrue("加签零转办留痕", ledgerOf(rowA.getId()).isEmpty());

        // 转办只摘本人那一行：A→D，B/C 两行不动
        taskService.transferTask(rowA.getId(), "userA", "userD", "换人", "userA");
        assertEquals(Arrays.asList("userD"), memory.actorIdsOf(rowA.getId()));
        assertEquals(Arrays.asList("userB"), memory.actorIdsOf(rowB.getId()));
        assertEquals(Arrays.asList("userC"), memory.actorIdsOf(rowC.getId()));
        assertEquals("转办不新建行", 3, rows(iid, "review"));
    }

    /**
     * 格12 回归：会签节点转办只摘 fromActor 自己那行参与者，其余成员不动；
     * 并行会签收齐后照常合并推进（转办不破坏会签完成判据）。
     */
    @Test
    public void test12_countersignTransferOnlyOwnRow() {
        ProcessInstance inst = startToReview(countersignChain());
        Long iid = inst.getId();
        ProcessTask rowA = rowOfActor(iid, "review", "userA");
        ProcessTask rowB = rowOfActor(iid, "review", "userB");
        int rowsBefore = memory.tasks.size();

        taskService.transferTask(rowA.getId(), "userA", "userC", "自己那一票转给C", "userA");

        assertEquals("只摘本人一行", Arrays.asList("userC"), memory.actorIdsOf(rowA.getId()));
        assertEquals("其余成员不受影响", Arrays.asList("userB"), memory.actorIdsOf(rowB.getId()));
        assertEquals("会签转办同样不新建任务", rowsBefore, memory.tasks.size());
        assertEquals(Integer.valueOf(DOING), row(rowA.getId()).getTaskState());
        assertEquals(Integer.valueOf(DOING), row(rowB.getId()).getTaskState());
        assertEquals("账本只落被转的那一行", 1, ledgerOf(rowA.getId()).size());
        assertTrue("兄弟行不得被写账本", ledgerOf(rowB.getId()).isEmpty());
        assertNull("兄弟行 operator 列不动", row(rowB.getId()).getOperator());

        // C 顶 A 的那一票办结 → 会签未收齐，不推进
        engine.executeProcessTask(rowA.getId(), "userC", plain(AGREE).set(FlowConst.APPROVAL_COMMENT, "C的意见"));
        assertEquals(Integer.valueOf(FINISHED), row(rowA.getId()).getTaskState());
        assertEquals("B 未办 ⇒ 令牌不流出", 0, doingCount(iid, "final"));
        assertEquals("办结后账本仍在", 1, ledgerOf(rowA.getId()).size());
        // B 办结 → 收齐合并推进
        engine.executeProcessTask(rowB.getId(), "userB", plain(AGREE));
        assertEquals(1, doingCount(iid, "final"));
        assertEquals(0, doingCount(iid, "review"));
        engine.executeProcessTask(doing(iid, "final").get(0).getId(), "userF", plain(AGREE));
        assertEquals(ProcessInstanceStateEnum.FINISHED.getCode(), memory.instances.get(iid).getState());
    }

    /** 格13 纯函数：账本追加不重排不裁剪既往各跳，六键键序与时间格式由 TransferSupport 锁定。 */
    @Test
    public void test13_ledgerAppendIsPureAppend() {
        Dict vars = Dict.create();
        List<Map<String, Object>> first = TransferSupport.appendTransferHistory(vars, "userA", "userB", "一跳", "userA");
        vars.set(FlowConst.TRANSFER_HISTORY, first);
        List<Map<String, Object>> second = TransferSupport.appendTransferHistory(vars, "userB", "userC", "", "userB");
        assertEquals(2, second.size());
        assertEquals("既往各跳原样带过来", "userA", second.get(0).get("fromActor"));
        assertEquals("一跳", second.get(0).get("reason"));
        assertHopKeyOrder(second.get(0));
        assertHopKeyOrder(second.get(1));
        assertTimeFormat(second.get(1).get("time"));
        assertEquals("文案「转办」取自枚举 message", "userB 转办给 userC",
                TransferSupport.comment("userB", "userC", null));
        assertEquals("userA 转办给 userB（出差）", TransferSupport.comment("userA", "userB", "出差"));
        assertEquals("", TransferSupport.reasonOrEmpty(null));
        assertEquals("", TransferSupport.reasonOrEmpty("   "));
        assertEquals("出差", TransferSupport.reasonOrEmpty("出差"));
        // 账本非 List（脏值）时不炸，从空账本起追加
        Dict dirty = Dict.create().set(FlowConst.TRANSFER_HISTORY, "not-a-list");
        assertEquals(1, TransferSupport.appendTransferHistory(dirty, "userA", "userB", null, "userA").size());
        assertEquals(1, TransferSupport.appendTransferHistory(null, "userA", "userB", null, "userA").size());
    }

    // ═══ 内存仓储替身（沿 RecallCollectTest 形状）═══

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

        /** 实例变量合并（addVariable 与 updateCountersignVariable 共用同一把尺） */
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

        /**
         * 参与者表替身：insert 追加；delete 真解释 {@code removeTaskActor} 拼的
         * LambdaQueryWrapper（{@code eq(process_task_id)} 在前、{@code in(actor_id)} 在后，
         * 按 MPGENVAL 序号取值）——生产删除腿原样跑，只把"条件拼进 SQL"换成内存删除。
         * 形状不符就响亮报错，绝不静默不删（否则转办测试会假绿）。
         */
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

        /** 实例表替身：addCandidateActor 要读实例变量并写回会签簿记 */
        Object instanceMapper(Object proxy, Method m, Object[] a) {
            switch (m.getName()) {
                case "selectById":
                    return instances.get(asLong(a[0]));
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
                    return d == null ? null : com.mldong.modules.wf.engine.parser.ModelParser.parse(d.getContent());
                }
                case "getProcessModel": {
                    ProcessDefine d = defines.get(Memory.asLong(a[0]));
                    return d == null ? null : com.mldong.modules.wf.engine.parser.ModelParser.parse(d.getContent());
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
                    // 照生产 ProcessInstanceServiceImpl#updateCountersignVariable 同形写会签簿记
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