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
import com.mldong.modules.wf.engine.core.DynamicCountersignSupport;
import com.mldong.modules.wf.engine.core.FlowEngineImpl;
import com.mldong.modules.wf.engine.core.RecallSupport;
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
import com.mldong.modules.wf.vo.ProcessTaskVO;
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
import java.util.stream.Collectors;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

/**
 * 「已办撤回（recall，issues/246）＋动态会签（征询模式，issues/247）」内置引擎线验收
 * ——语义照 jeeflow 参考实现移植，用例表照两卡 §5／§8 各八格落进内置套件
 * （246 格 7 拆进格 2/3，247 格 7 由实例 withdraw 的全实例 DOING 批量置 WITHDRAW
 * 结构性覆盖——成员行就是实例上的 DOING 行，内存替身不解释那条 Wrapper，不在本类复刻）。
 *
 * <p>夹具走内联 JSON，<b>不碰共享 flows 目录</b>；仓储替身沿 {@code AddSignAfterTest} 的
 * {@code Memory} 形状（生产建单/办结/废弃/血缘逻辑全沿用，纯查询腿读内存）。</p>
 *
 * @author mldong
 */
public class RecallCollectTest {

    private FlowEngineImpl engine;
    private Memory memory;
    private static int seq;

    private static final int AGREE = ProcessSubmitTypeEnum.AGREE.getCode();
    private static final int REJECT = ProcessSubmitTypeEnum.REJECT.getCode();
    private static final int ROLLBACK = ProcessSubmitTypeEnum.ROLLBACK.getCode();

    private static final String RECALL_ON = "\"allowRecall\":true";
    private static final String COLLECT_ON = "\"dynamicCountersign\":true";
    private static final String APPLY_HANDLER =
            "\"assignmentHandler\":\"com.mldong.modules.wf.flow.handlers.OperatorAssignmentHandler\"";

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

    private static String applyNode(String applyProps) {
        String a = applyProps.isEmpty() ? APPLY_HANDLER : applyProps;
        return node("apply", "snaker:task", "\"form\":\"apply-form\",\"taskType\":0,\"performType\":0," + a, "发起申请");
    }

    private static String taskNode(String id, String assignee, String props, String text) {
        String p = props.isEmpty() ? "" : "," + props;
        return node(id, "snaker:task", "\"form\":\"form-" + id + "\",\"assignee\":\"" + assignee
                + "\",\"taskType\":0,\"performType\":0" + p, text);
    }

    /** start → apply → review → final → end */
    private String chain(String applyProps, String reviewProps) {
        return "{\"name\":\"rc-" + (++seq) + "\",\"displayName\":\"撤回会签夹具\",\"type\":\"approval\","
                + "\"nodes\":["
                + node("start", "snaker:start", "", "开始") + ","
                + applyNode(applyProps) + ","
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

    /** start → apply → review → mid → final → end（窗口判据要两步下游） */
    private String chainMid(String reviewProps) {
        return "{\"name\":\"rc-" + (++seq) + "\",\"displayName\":\"撤回夹具·长链\",\"type\":\"approval\","
                + "\"nodes\":["
                + node("start", "snaker:start", "", "开始") + ","
                + applyNode("") + ","
                + taskNode("review", "userA", reviewProps, "审批") + ","
                + taskNode("mid", "userM", "", "复核") + ","
                + taskNode("final", "userF", "", "终审") + ","
                + node("end", "snaker:end", "", "结束")
                + "],\"edges\":["
                + edge("e1", "start", "apply") + ","
                + edge("e2", "apply", "review") + ","
                + edge("e3", "review", "mid") + ","
                + edge("e4", "mid", "final") + ","
                + edge("e5", "final", "end")
                + "]}";
    }

    /** start → apply → review → (finalA, finalB) → end（办结触发两支的并行分支） */
    private String forkChain(String reviewProps) {
        return "{\"name\":\"rc-" + (++seq) + "\",\"displayName\":\"撤回夹具·并行\",\"type\":\"approval\","
                + "\"nodes\":["
                + node("start", "snaker:start", "", "开始") + ","
                + applyNode("") + ","
                + taskNode("review", "userA", reviewProps, "审批") + ","
                + taskNode("finalA", "userFA", "", "甲支") + ","
                + taskNode("finalB", "userFB", "", "乙支") + ","
                + node("end", "snaker:end", "", "结束")
                + "],\"edges\":["
                + edge("e1", "start", "apply") + ","
                + edge("e2", "apply", "review") + ","
                + edge("e3", "review", "finalA") + ","
                + edge("e4", "review", "finalB") + ","
                + edge("e5", "finalA", "end") + ","
                + edge("e6", "finalB", "end")
                + "]}";
    }

    private ProcessDefine registerFlowJson(String jsonStr, String name) {
        ProcessDefine define = new ProcessDefine();
        define.setId(memory.nextDefineId());
        define.setName(name);
        define.setDisplayName("撤回会签夹具");
        define.setType("approval");
        define.setState(1);
        define.setVersion(1);
        define.setContent(jsonStr.getBytes(StandardCharsets.UTF_8));
        memory.defines.put(define.getId(), define);
        return define;
    }

    /** 发起并办结申请节点，返回停在 review 的实例。 */
    private ProcessInstance startToReview(String flowJson) {
        ProcessDefine def = registerFlowJson(flowJson, "rc-" + seq);
        ProcessInstance inst = engine.startProcessInstanceById(def.getId(), "applicant", Dict.create());
        for (ProcessTask t : doing(inst.getId(), "apply")) {
            engine.executeProcessTask(t.getId(), "applicant", plain(APPLY()));
        }
        return memory.instances.get(inst.getId());
    }

    private static int APPLY() {
        return ProcessSubmitTypeEnum.APPLY.getCode();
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

    /** collect 场景下本节点的 DOING 行含主办行＋成员行——取主办之外的成员行（征询主办不办结，恒在场）。 */
    private ProcessTask memberOf(Long instanceId, ProcessTask host) {
        return doing(instanceId, host.getTaskName()).stream()
                .filter(t -> !host.getId().equals(t.getId()))
                .findFirst().get();
    }

    private int rows(Long instanceId, String name) {
        return (int) memory.tasks.values().stream()
                .filter(t -> instanceId.equals(t.getProcessInstanceId()))
                .filter(t -> name.equals(t.getTaskName())).count();
    }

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

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> ledgerOf(Long taskId, String key) {
        // boot3：hutool6 JSON 读回是 JSONPrimitive/JSONObject 包装，经引擎 plainValue 拆成纯 Java 值
        Object v = AddSignSupport.plainValue(varsOf(taskId).get(key));
        return v instanceof List ? (List<Map<String, Object>>) v : new ArrayList<>();
    }

    private List<ProcessTask> instanceRows(Long instanceId) {
        return memory.tasks.values().stream()
                .filter(t -> instanceId.equals(t.getProcessInstanceId()))
                .map(Memory::copy)
                .collect(Collectors.toList());
    }

    private Dict plain(int submitType) {
        return Dict.create().set(FlowConst.SUBMIT_TYPE, submitType);
    }

    private Dict collect(String operators) {
        return Dict.create().set(FlowConst.ADD_SIGN_OPERATORS, operators);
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

    private void assertParseFails(String flowJson, String expectedFragment) {
        try {
            ModelParser.parse(flowJson.getBytes(StandardCharsets.UTF_8));
            fail("应报解析期配置错误：" + expectedFragment);
        } catch (ServiceException e) {
            assertTrue(e.getMessage(), e.getMessage() != null && e.getMessage().contains(expectedFragment));
        }
    }

    // ═══ 246 已办撤回（卡 §5 八格）═══

    /** 格1 正向：办结→撤回——原行留 FINISHED＋tf_recallHistory、新行 DOING（名册同原）、下游行废弃、实例 10。 */
    @Test
    public void test01_recallResurrectsFreshRow() {
        ProcessInstance inst = startToReview(chain(APPLY_HANDLER, RECALL_ON));
        Long iid = inst.getId();
        ProcessTask a = doing(iid, "review").get(0);
        Long aParent = a.getTaskParentId();
        engine.executeProcessTask(a.getId(), "userA", plain(AGREE).set(FlowConst.APPROVAL_COMMENT, "第一轮意见"));
        assertEquals(1, doingCount(iid, "final"));
        Long finalRowId = doing(iid, "final").isEmpty()
                ? null
                : doing(iid, "final").get(0).getId();

        ProcessTask resurrected = engine.recallTask(a.getId(), "userA");
        // 原行不改写：仍是 FINISHED，第一轮意见还在
        assertEquals(ProcessTaskStateEnum.FINISHED.getCode(), row(a.getId()).getTaskState());
        assertEquals("第一轮意见", varsOf(a.getId()).getStr(FlowConst.APPROVAL_COMMENT));
        // 下游行废弃
        assertEquals("下游待办应全部废弃", 0, doingCount(iid, "final"));
        assertEquals("下游那条应留废弃态", ProcessTaskStateEnum.ABANDON.getCode(), row(finalRowId).getTaskState());
        // 新行复活：DOING、同节点、名册同原、血缘接原行的父（不是原行自己）
        assertNotNull(resurrected);
        assertEquals(ProcessTaskStateEnum.DOING.getCode(), resurrected.getTaskState());
        assertEquals("review", resurrected.getTaskName());
        assertEquals("userA", firstActor(resurrected));
        assertEquals(aParent, resurrected.getTaskParentId());
        assertEquals("本节点唯一活待办就是复活行", 1, doingCount(iid, "review"));
        // 账本：recalledTaskId 指向复活行、时间全生态格式
        List<Map<String, Object>> ledger = ledgerOf(a.getId(), FlowConst.RECALL_HISTORY);
        assertEquals(1, ledger.size());
        assertEquals("userA", ledger.get(0).get("operator"));
        assertEquals(resurrected.getId(), Long.valueOf(String.valueOf(ledger.get(0).get("recalledTaskId"))));
        assertTrue(String.valueOf(ledger.get(0).get("time"))
                .matches("\\d{4}-\\d{2}-\\d{2} \\d{2}:\\d{2}:\\d{2}"));
        assertEquals(ProcessInstanceStateEnum.DOING.getCode(), memory.instances.get(iid).getState());
    }

    /** 格2 负向：下一手已办结 → 统一文案报错且零写入。 */
    @Test
    public void test02_windowClosedWhenDownstreamFinished() {
        ProcessInstance inst = startToReview(chainMid(RECALL_ON));
        Long iid = inst.getId();
        ProcessTask a = doing(iid, "review").get(0);
        engine.executeProcessTask(a.getId(), "userA", plain(AGREE));
        ProcessTask m = doing(iid, "mid").get(0);
        engine.executeProcessTask(m.getId(), "userM", plain(AGREE));
        assertEquals(1, doingCount(iid, "final"));
        int rowsBefore = memory.tasks.size();

        assertServiceThrows(String.format(RecallSupport.MSG_WINDOW, "review"),
                () -> engine.recallTask(a.getId(), "userA"));

        assertEquals("报错时不得新增/废弃任何行", rowsBefore, memory.tasks.size());
        assertEquals(ProcessTaskStateEnum.FINISHED.getCode(), row(a.getId()).getTaskState());
        assertEquals(1, doingCount(iid, "final"));
        assertTrue("旧行上不得留账本", ledgerOf(a.getId(), FlowConst.RECALL_HISTORY).isEmpty());
        assertEquals(ProcessInstanceStateEnum.DOING.getCode(), memory.instances.get(iid).getState());
    }

    /** 格3 负向：非办理人／开关未开／非已完成行／已废弃行／实例已结束 → 各自报错。 */
    @Test
    public void test03_recallGuards() {
        ProcessInstance inst = startToReview(chain(APPLY_HANDLER, RECALL_ON));
        Long iid = inst.getId();
        ProcessTask a = doing(iid, "review").get(0);
        engine.executeProcessTask(a.getId(), "userA", plain(AGREE));
        // 非办理人（不在原行名册）
        assertServiceThrows(RecallSupport.MSG_NO_PERMISSION, () -> engine.recallTask(a.getId(), "userF"));
        // 开关未开
        ProcessInstance inst2 = startToReview(chain(APPLY_HANDLER, ""));
        ProcessTask a2 = doing(inst2.getId(), "review").get(0);
        engine.executeProcessTask(a2.getId(), "userA", plain(AGREE));
        assertServiceThrows(String.format(RecallSupport.MSG_SWITCH_OFF, "review"),
                () -> engine.recallTask(a2.getId(), "userA"));
        // 非已完成行（行还 DOING）
        ProcessTask doingFinal = doing(iid, "final").get(0);
        assertServiceThrows(RecallSupport.MSG_NOT_FINISHED,
                () -> engine.recallTask(doingFinal.getId(), "userF"));
        // 撤回成功一次，制造一条已废弃行，撤它 → 不可撤回
        engine.recallTask(a.getId(), "userA");
        Long abandonedId = memory.tasks.values().stream()
                .filter(t -> iid.equals(t.getProcessInstanceId()))
                .filter(t -> ProcessTaskStateEnum.ABANDON.getCode().equals(t.getTaskState()))
                .findFirst().get().getId();
        assertServiceThrows(RecallSupport.MSG_NOT_FINISHED, () -> engine.recallTask(abandonedId, "userA"));
        // 实例已结束
        ProcessTask resurrected = doing(iid, "review").get(0);
        engine.executeProcessTask(resurrected.getId(), "userA", plain(AGREE));
        engine.executeProcessTask(doing(iid, "final").get(0).getId(), "userF", plain(AGREE));
        assertEquals(ProcessInstanceStateEnum.FINISHED.getCode(), memory.instances.get(iid).getState());
        assertServiceThrows(RecallSupport.MSG_INSTANCE_NOT_DOING, () -> engine.recallTask(a.getId(), "userA"));
    }

    /** 格4 正向：撤回后重办——复活行是干净新行（不背旧轮意见），重办照常推进；两轮意见各自留痕。 */
    @Test
    public void test04_recallThenRedoChain() {
        ProcessInstance inst = startToReview(chain(APPLY_HANDLER, RECALL_ON));
        Long iid = inst.getId();
        ProcessTask a = doing(iid, "review").get(0);
        engine.executeProcessTask(a.getId(), "userA", plain(AGREE).set(FlowConst.APPROVAL_COMMENT, "第一轮意见"));
        ProcessTask resurrected = engine.recallTask(a.getId(), "userA");
        assertNull("复活行不得带旧轮意见", varsOf(resurrected.getId()).get(FlowConst.APPROVAL_COMMENT));
        engine.executeProcessTask(resurrected.getId(), "userA",
                plain(AGREE).set(FlowConst.APPROVAL_COMMENT, "第二轮意见"));
        assertEquals("旧轮意见留在原 FINISHED 行（审批历史出证）",
                "第一轮意见", varsOf(a.getId()).getStr(FlowConst.APPROVAL_COMMENT));
        assertEquals("第二轮意见", varsOf(resurrected.getId()).getStr(FlowConst.APPROVAL_COMMENT));
        assertEquals(1, doingCount(iid, "final"));
        assertEquals("review 两行＝同意→撤回→重办链", 2, rows(iid, "review"));
        engine.executeProcessTask(doing(iid, "final").get(0).getId(), "userF", plain(AGREE));
        assertEquals(ProcessInstanceStateEnum.FINISHED.getCode(), memory.instances.get(iid).getState());
    }

    /** 格5 正向：后加签链中撤回——加签行连带废弃，无孤儿待办。 */
    @Test
    public void test05_recallAbandonsAddSignChain() {
        ProcessInstance inst = startToReview(chain(APPLY_HANDLER,
                RECALL_ON + ",\"allowAddSign\":true"));
        Long iid = inst.getId();
        ProcessTask a = doing(iid, "review").get(0);
        engine.executeProcessTask(a.getId(), "userA", plain(AGREE).set(FlowConst.ADD_SIGN_OPERATORS, "userB"));
        ProcessTask b = doing(iid, "review").get(0);
        assertEquals(a.getId(), b.getTaskParentId());

        ProcessTask resurrected = engine.recallTask(a.getId(), "userA");
        assertEquals("加签行连带废弃", ProcessTaskStateEnum.ABANDON.getCode(), row(b.getId()).getTaskState());
        assertEquals("无孤儿待办：本节点只剩复活行", 1, doingCount(iid, "review"));
        assertEquals("userA", firstActor(resurrected));
        assertEquals("复活行不接加签链的血缘（接原行的父）", a.getTaskParentId(), resurrected.getTaskParentId());
        assertEquals(0, doingCount(iid, "final"));
    }

    /** 格6 正向：并行分支（办结触发两支）→ 两支下游行全废弃。 */
    @Test
    public void test06_recallAbandonsParallelBranches() {
        ProcessInstance inst = startToReview(forkChain(RECALL_ON));
        Long iid = inst.getId();
        ProcessTask a = doing(iid, "review").get(0);
        engine.executeProcessTask(a.getId(), "userA", plain(AGREE));
        assertEquals(1, doingCount(iid, "finalA"));
        assertEquals(1, doingCount(iid, "finalB"));

        engine.recallTask(a.getId(), "userA");
        assertEquals("甲支废弃", 0, doingCount(iid, "finalA"));
        assertEquals("乙支废弃", 0, doingCount(iid, "finalB"));
        assertEquals("复活行落在本节点", 1, doingCount(iid, "review"));
    }

    // ═══ 247 动态会签（卡 §8 八格）═══

    /** 格1 正向：征询模式发起——主办行仍 DOING、成员行各自 DOING、账本一条、行戳（parent/round/reason）齐。 */
    @Test
    public void test11_collectStartKeepsHostDoing() {
        ProcessInstance inst = startToReview(chain(APPLY_HANDLER, COLLECT_ON));
        Long iid = inst.getId();
        ProcessTask a = doing(iid, "review").get(0);

        Dict marker = engine.tryDynamicCountersign(a.getId(), "userA",
                collect("userB").set(FlowConst.ADD_SIGN_REASON, "请B复核"));
        assertNotNull("征询＋带人应走分流返回 marker", marker);
        @SuppressWarnings("unchecked")
        Dict dc = (Dict) marker.get("dynamicCountersign");
        assertEquals(1, dc.getInt("round").intValue());
        assertEquals(1, dc.getInt("total").intValue());
        assertEquals(0, dc.getInt("submitted").intValue());

        assertEquals("主办行不得被办结", ProcessTaskStateEnum.DOING.getCode(), row(a.getId()).getTaskState());
        assertEquals("令牌不得流出", 0, doingCount(iid, "final"));
        ProcessTask b = memberOf(iid, a);
        assertEquals("成员行血缘＝主办行", a.getId(), b.getTaskParentId());
        assertEquals("成员行参与者＝被拉人", "userB", firstActor(b));
        assertEquals("轮次戳", Integer.valueOf(1),
                varsOf(b.getId()).getInt(FlowConst.ADD_SIGN_ROUND + "_review"));
        assertEquals("原因戳", "请B复核", varsOf(b.getId()).getStr(FlowConst.ADD_SIGN_REASON));
        List<Map<String, Object>> ledger = ledgerOf(a.getId(), FlowConst.ADD_SIGN_HISTORY);
        assertEquals("账本一条", 1, ledger.size());
        assertEquals("userA", ledger.get(0).get("fromActor"));
        assertEquals(Arrays.asList("userB"), ledger.get(0).get("toActors"));
        assertEquals("请B复核", ledger.get(0).get("reason"));
    }

    /** 格2 负向：pending 时主办按各 submitType 办结 → 统一文案报错且零写入（闸门在引擎汇合点挂一处，覆盖全部分叉）。 */
    @Test
    public void test12_gateBlocksEverySubmitType() {
        ProcessInstance inst = startToReview(chain(APPLY_HANDLER, COLLECT_ON));
        Long iid = inst.getId();
        ProcessTask a = doing(iid, "review").get(0);
        engine.tryDynamicCountersign(a.getId(), "userA", collect("userB"));
        int rowsBefore = memory.tasks.size();
        String expected = String.format(DynamicCountersignSupport.MSG_PENDING, "review", 0, 1);

        // 默认同意路
        assertServiceThrows(expected, () -> engine.executeProcessTask(a.getId(), "userA", plain(AGREE)));
        // 拒绝路
        assertServiceThrows(expected, () -> engine.executeAndJumpToEnd(a.getId(), "userA", plain(REJECT)));
        // 退回上一步路
        assertServiceThrows(expected, () -> engine.executeAndJumpTask(a.getId(), "userA", plain(ROLLBACK), null));

        assertEquals("三次报错零写入", rowsBefore, memory.tasks.size());
        assertEquals(ProcessTaskStateEnum.DOING.getCode(), row(a.getId()).getTaskState());
        assertEquals("主办＋成员都在办（主办行不办结）", 2, doingCount(iid, "review"));
        assertEquals(0, rows(iid, "final"));
    }

    /** 格3 正向：成员逐个办结（意见落各自行）→ 投影 submitted 递增；全员齐后主办办结放行、节点推进。 */
    @Test
    public void test13_membersSubmitThenHostDecides() {
        ProcessInstance inst = startToReview(chain(APPLY_HANDLER, COLLECT_ON));
        Long iid = inst.getId();
        ProcessTask a = doing(iid, "review").get(0);
        engine.tryDynamicCountersign(a.getId(), "userA", collect("userB"));
        ProcessTask b = memberOf(iid, a);
        // 收齐前投影
        Map<String, Object> before = DynamicCountersignSupport.buildProjection(
                instanceRows(iid), row(a.getId()), engine.processTaskService());
        assertNotNull(before);
        assertEquals(Boolean.TRUE, before.get("active"));
        assertEquals(1, ((Number) before.get("total")).intValue());
        assertEquals(0, ((Number) before.get("submitted")).intValue());

        engine.executeProcessTask(b.getId(), "userB",
                plain(AGREE).set(FlowConst.APPROVAL_COMMENT, "B的意见"));
        assertEquals("意见落成员行自己", "B的意见", varsOf(b.getId()).getStr(FlowConst.APPROVAL_COMMENT));
        Map<String, Object> after = DynamicCountersignSupport.buildProjection(
                instanceRows(iid), row(a.getId()), engine.processTaskService());
        assertEquals(Boolean.FALSE, after.get("active"));
        assertEquals(1, ((Number) after.get("submitted")).intValue());
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> actors = (List<Map<String, Object>>) after.get("actors");
        assertEquals("userB", actors.get(0).get("actor"));

        // 收齐后主办拍板：闸门放行、节点推进
        engine.executeProcessTask(a.getId(), "userA", plain(AGREE));
        assertEquals(1, doingCount(iid, "final"));
        assertEquals("review 两行（主办＋成员）都已完成", 2, rows(iid, "review"));
        assertEquals(0, doingCount(iid, "review"));
    }

    /** 格4 正向：再拉一轮 round+1、闸门重闭；跨轮意见互不覆盖。 */
    @Test
    public void test14_secondRoundKeepsOpinions() {
        ProcessInstance inst = startToReview(chain(APPLY_HANDLER, COLLECT_ON));
        Long iid = inst.getId();
        ProcessTask a = doing(iid, "review").get(0);
        engine.tryDynamicCountersign(a.getId(), "userA", collect("userB"));
        ProcessTask b = memberOf(iid, a);
        engine.executeProcessTask(b.getId(), "userB",
                plain(AGREE).set(FlowConst.APPROVAL_COMMENT, "第一轮B意见"));

        Dict marker = engine.tryDynamicCountersign(a.getId(), "userA", collect("userC"));
        @SuppressWarnings("unchecked")
        Dict dc = (Dict) marker.get("dynamicCountersign");
        assertEquals("轮次+1", 2, dc.getInt("round").intValue());
        assertEquals("在册＝两轮全部成员行（废弃档才剔除）", 2, dc.getInt("total").intValue());
        assertEquals(1, dc.getInt("submitted").intValue());

        // 闸门重闭
        assertServiceThrows(String.format(DynamicCountersignSupport.MSG_PENDING, "review", 1, 2),
                () -> engine.executeProcessTask(a.getId(), "userA", plain(AGREE)));
        // 第二位办结后放行；第一轮意见不受影响
        ProcessTask c = memberOf(iid, a);
        engine.executeProcessTask(c.getId(), "userC",
                plain(AGREE).set(FlowConst.APPROVAL_COMMENT, "第二轮C意见"));
        assertEquals("第一轮B意见", varsOf(b.getId()).getStr(FlowConst.APPROVAL_COMMENT));
        assertEquals(2, ledgerOf(a.getId(), FlowConst.ADD_SIGN_HISTORY).size());
        engine.executeProcessTask(a.getId(), "userA", plain(AGREE));
        assertEquals(1, doingCount(iid, "final"));
    }

    /** 格5 负向：成员行带拉人参数／把会签加给主办自己／重复拉 pending 中的人 → 各自报错。 */
    @Test
    public void test15_memberPullSelfDuplicate() {
        ProcessInstance inst = startToReview(chain(APPLY_HANDLER, COLLECT_ON));
        Long iid = inst.getId();
        ProcessTask a = doing(iid, "review").get(0);
        engine.tryDynamicCountersign(a.getId(), "userA", collect("userB"));
        ProcessTask b = memberOf(iid, a);

        // 成员行带拉人参数（零写入）
        assertServiceThrows(DynamicCountersignSupport.MSG_MEMBER_PULL,
                () -> engine.executeProcessTask(b.getId(), "userB", collect("userD")));
        assertEquals(ProcessTaskStateEnum.DOING.getCode(), row(b.getId()).getTaskState());
        // 把会签加给主办自己
        assertServiceThrows(AddSignSupport.MSG_SELF,
                () -> engine.tryDynamicCountersign(a.getId(), "userA", collect("userA")));
        // 重复拉 pending 中的人
        assertServiceThrows(String.format(DynamicCountersignSupport.MSG_DUPLICATE, "userB", "review"),
                () -> engine.tryDynamicCountersign(a.getId(), "userA", collect("userB")));
    }

    /** 格6 正向：撤回——未答成员行废弃、账本记撤回、已交意见行保留、闸门恢复、轮次不消耗。 */
    @Test
    public void test16_revokeKeepsSubmittedRows() {
        ProcessInstance inst = startToReview(chain(APPLY_HANDLER, COLLECT_ON));
        Long iid = inst.getId();
        ProcessTask a = doing(iid, "review").get(0);
        engine.tryDynamicCountersign(a.getId(), "userA", collect("userB,userC"));
        ProcessTask b = memberOf(iid, a);
        engine.executeProcessTask(b.getId(), "userB",
                plain(AGREE).set(FlowConst.APPROVAL_COMMENT, "B交了"));

        // 非名册撤回
        assertServiceThrows(DynamicCountersignSupport.MSG_NO_PERMISSION_REVOKE,
                () -> engine.revokeDynamicCountersign(a.getId(), "userF", null));
        // 名册撤回
        List<String> revoked = engine.revokeDynamicCountersign(a.getId(), "userA", "意见够了");
        assertEquals(Arrays.asList("userC"), revoked);
        // 已交意见行保留，未答行废弃
        assertEquals("B交了", varsOf(b.getId()).getStr(FlowConst.APPROVAL_COMMENT));
        assertEquals(ProcessTaskStateEnum.FINISHED.getCode(), row(b.getId()).getTaskState());
        Long cId = memory.tasks.values().stream()
                .filter(t -> iid.equals(t.getProcessInstanceId()))
                .filter(t -> "userC".equals(firstActor(t)))
                .findFirst().get().getId();
        assertEquals(ProcessTaskStateEnum.ABANDON.getCode(), row(cId).getTaskState());
        // 账本两条：发起＋撤回（revoked=true、round 同轮不消耗）
        List<Map<String, Object>> ledger = ledgerOf(a.getId(), FlowConst.ADD_SIGN_HISTORY);
        assertEquals(2, ledger.size());
        assertEquals(Boolean.TRUE, ledger.get(1).get("revoked"));
        assertEquals(1, ((Number) ledger.get(1).get("round")).intValue());
        assertEquals("意见够了", ledger.get(1).get("reason"));
        assertEquals("主办行轮次戳不消耗", Integer.valueOf(1),
                varsOf(a.getId()).getInt(FlowConst.ADD_SIGN_ROUND + "_review"));
        // 闸门恢复：主办可拍板推进
        engine.executeProcessTask(a.getId(), "userA", plain(AGREE));
        assertEquals(1, doingCount(iid, "final"));
        // 无待答成员行后再撤 → 报错不空转
        assertServiceThrows(String.format(DynamicCountersignSupport.MSG_NO_PENDING, "review"),
                () -> engine.revokeDynamicCountersign(a.getId(), "userA", null));
    }

    /** 格8 负向：双开定义／会签节点配置／申请节点配置／非法值 → 解析期报错（246 两格＋247 三格＋非法值）。 */
    @Test
    public void test17_parseBans() {
        // 247：双开
        assertParseFails(chain(APPLY_HANDLER, "\"allowAddSign\":true,\"dynamicCountersign\":true"),
                "不允许同时配置 allowAddSign 与 dynamicCountersign");
        // 247：会签节点
        assertParseFails(chain(APPLY_HANDLER,
                        COLLECT_ON + ",\"performType\":1,\"countersignType\":\"PARALLEL\""),
                "会签节点[review]不允许配置 dynamicCountersign");
        // 247：申请节点
        assertParseFails(chain(APPLY_HANDLER + "," + COLLECT_ON, ""),
                "申请节点[apply]不允许配置 dynamicCountersign");
        // 246：会签节点
        assertParseFails(chain(APPLY_HANDLER,
                        RECALL_ON + ",\"performType\":1,\"countersignType\":\"PARALLEL\""),
                "会签节点[review]不允许配置 allowRecall");
        // 246：申请节点
        assertParseFails(chain(APPLY_HANDLER + "," + RECALL_ON, ""),
                "首任务节点[apply]不允许配置 allowRecall");
        // 非法值响亮报错（属性名进文案）
        assertParseFails(chain(APPLY_HANDLER, "\"dynamicCountersign\":\"yes\""),
                "dynamicCountersign 配置非法");
        assertParseFails(chain(APPLY_HANDLER, "\"allowRecall\":\"yes\""),
                "allowRecall 配置非法");
    }

    // ═══ issues/251：办理时快照 tf_allowRecall ═══

    /**
     * 办理时盖键四档：① 快照两态——review(allowRecall=true) 行 true、final(未配置) 行 false、
     * apply(发起腿禁配) 行 false；② 不传播——实例变量无 tf_allowRecall；
     * ③ 待办行办理前无快照键；④ VO 出口派生三态（true/false/null，null=无键退回可点）。
     */
    @Test
    public void test18_stampAllowRecallSnapshot() {
        ProcessInstance inst = startToReview(chain("", RECALL_ON));
        // ③ 待办行带上一手残留键（内置线建单灌 execution.args，与 jeeflow 线建单只写
        // _branchCtx 不同形）——出口侧对 DOING 行统一投 null 无害化（见 VO 派生段）
        ProcessTask review = doing(inst.getId(), "review").get(0);
        assertEquals("待办行残留上一手快照（建单灌 args，内置线形状）",
                Boolean.FALSE, varsOf(review.getId()).get(FlowConst.ALLOW_RECALL));
        // 办结 review → final
        engine.executeProcessTask(review.getId(), "userA", plain(AGREE));
        assertEquals("allowRecall=true 节点 ⇒ 行变量快照 true",
                Boolean.TRUE, varsOf(review.getId()).get(FlowConst.ALLOW_RECALL));
        ProcessTask finalRow = doing(inst.getId(), "final").get(0);
        engine.executeProcessTask(finalRow.getId(), "userF", plain(AGREE));
        assertEquals("未配置节点 ⇒ 快照 false（缺省档）",
                Boolean.FALSE, varsOf(finalRow.getId()).get(FlowConst.ALLOW_RECALL));
        // apply 历史行（发起腿办结，禁配档）
        ProcessTask applyRow = memory.tasks.values().stream()
                .filter(t -> inst.getId().equals(t.getProcessInstanceId()))
                .filter(t -> "apply".equals(t.getTaskName()))
                .findFirst().get();
        assertEquals("申请节点禁配 ⇒ 快照 false",
                Boolean.FALSE, varsOf(applyRow.getId()).get(FlowConst.ALLOW_RECALL));
        // ② 不传播：实例变量无 tf_allowRecall
        assertNull("实例变量不得含快照键",
                FlowUtil.variableToDict(memory.instances.get(inst.getId()).getVariable())
                        .get(FlowConst.ALLOW_RECALL));
        // ④ VO 出口派生三态＋DOING 守卫（待办行残留键无害化）
        ProcessTaskVO voTrue = new ProcessTaskVO();
        voTrue.setVariable("{\"tf_allowRecall\":true,\"submitType\":1}");
        voTrue.setTaskState(ProcessTaskStateEnum.FINISHED.getCode());
        assertEquals(Boolean.TRUE, voTrue.getAllowRecall());
        ProcessTaskVO voFalse = new ProcessTaskVO();
        voFalse.setVariable("{\"tf_allowRecall\":false}");
        voFalse.setTaskState(ProcessTaskStateEnum.FINISHED.getCode());
        assertEquals(Boolean.FALSE, voFalse.getAllowRecall());
        ProcessTaskVO voTodo = new ProcessTaskVO();
        voTodo.setVariable("{\"tf_allowRecall\":false}");
        voTodo.setTaskState(ProcessTaskStateEnum.DOING.getCode());
        assertNull("待办行出口不投（残留键无害化，两线同形）", voTodo.getAllowRecall());
        voTodo.setTaskState(ProcessTaskStateEnum.FINISHED.getCode());
        assertEquals(Boolean.FALSE, voTodo.getAllowRecall());
        ProcessTaskVO voNone = new ProcessTaskVO();
        voNone.setVariable("{\"f_days\":3}");
        voNone.setTaskState(ProcessTaskStateEnum.FINISHED.getCode());
        assertNull("无键 ⇒ null（前端退回可点）", voNone.getAllowRecall());
        ProcessTaskVO voNoVar = new ProcessTaskVO();
        voNoVar.setVariable(null);
        assertNull(voNoVar.getAllowRecall());
    }

    // ═══ 内存仓储替身（沿 AddSignAfterTest 形状）═══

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
                    instances.get(Memory.asLong(a[0])).setState(ProcessInstanceStateEnum.REJECT.getCode());
                    return null;
                case "finishProcessInstance":
                    instances.get(Memory.asLong(a[0])).setState(ProcessInstanceStateEnum.FINISHED.getCode());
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
