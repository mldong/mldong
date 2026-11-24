package com.mldong.modules.wf;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.lang.Dict;
import cn.hutool.core.util.ReflectUtil;
import cn.hutool.extra.spring.SpringUtil;
import cn.hutool.json.JSONUtil;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.config.GlobalConfig;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.core.toolkit.GlobalConfigUtils;
import com.mldong.auth.LoginUser;
import com.mldong.modules.wf.api.WfUserApi;
import com.mldong.modules.wf.engine.cfg.Configuration;
import com.mldong.modules.wf.engine.core.Execution;
import com.mldong.modules.wf.engine.core.FlowEngineImpl;
import com.mldong.modules.wf.engine.core.ServiceContext;
import com.mldong.modules.wf.engine.event.ProcessEvent;
import com.mldong.modules.wf.engine.event.ProcessEventListener;
import com.mldong.modules.wf.engine.ex.JFlowException;
import com.mldong.modules.wf.engine.handlers.impl.EndProcessHandler;
import com.mldong.modules.wf.engine.handlers.impl.StartSubProcessHandler;
import com.mldong.modules.wf.engine.model.EndModel;
import com.mldong.modules.wf.engine.model.NodeModel;
import com.mldong.modules.wf.engine.model.ProcessModel;
import com.mldong.modules.wf.engine.model.SubProcessModel;
import com.mldong.modules.wf.engine.model.TaskModel;
import com.mldong.modules.wf.engine.parser.ModelParser;
import com.mldong.modules.wf.engine.util.FlowUtil;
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
import com.mldong.modules.wf.mapper.ProcessCcInstanceMapper;
import com.mldong.modules.wf.mapper.ProcessDefineMapper;
import com.mldong.modules.wf.mapper.ProcessInstanceMapper;
import com.mldong.modules.wf.mapper.ProcessTaskActorMapper;
import com.mldong.modules.wf.mapper.ProcessTaskMapper;
import com.mldong.modules.wf.service.ProcessDefineService;
import com.mldong.modules.wf.service.ProcessInstanceService;
import com.mldong.modules.wf.service.ProcessTaskService;
import com.mldong.modules.wf.service.impl.ProcessDefineServiceImpl;
import com.mldong.modules.wf.service.impl.ProcessInstanceServiceImpl;
import com.mldong.modules.wf.service.impl.ProcessTaskServiceImpl;
import com.mldong.web.LoginUserHolder;
import org.junit.After;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;
import org.springframework.context.ApplicationContext;

import java.lang.reflect.Field;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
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
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

/**
 * issues/257 §3：boot2 内置子流程定向验收。
 *
 * <p>只把 Mapper 换成内存替身，服务、解析、执行、事件与自办腿全部走生产代码；
 * 不起 Spring Boot、不连数据库。覆盖 processName 选版、初始任务自办、父子闭环、
 * 拒绝/协办收尾、回退边界与事件/任务不重复。</p>
 */
public class SubProcessTest {
    private static final String APPLICANT = "1001";
    private static final int AGREE = ProcessSubmitTypeEnum.AGREE.getCode();
    private static final int APPLY = ProcessSubmitTypeEnum.APPLY.getCode();
    private static final int REJECT = ProcessSubmitTypeEnum.REJECT.getCode();

    private FlowEngineImpl engine;
    private Memory memory;
    private ProcessInstanceServiceImpl instanceService;
    private ProcessTaskService taskService;
    private final List<ProcessEvent> events = new ArrayList<>();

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
        TableInfoHelper.initTableInfo(assistant, ProcessDefine.class);
    }

    @Before
    public void setUp() {
        memory = new Memory();
        events.clear();
        Configuration config = new Configuration();
        ProcessTaskMapper taskMapper = (ProcessTaskMapper) proxy(ProcessTaskMapper.class, memory::taskMapper);
        ProcessTaskActorMapper actorMapper = (ProcessTaskActorMapper) proxy(ProcessTaskActorMapper.class, memory::actorMapper);
        ProcessInstanceMapper instanceMapper = (ProcessInstanceMapper) proxy(ProcessInstanceMapper.class, memory::instanceMapper);
        ProcessDefineMapper defineMapper = (ProcessDefineMapper) proxy(ProcessDefineMapper.class, memory::defineMapper);
        ProcessCcInstanceMapper ccMapper = (ProcessCcInstanceMapper) proxy(ProcessCcInstanceMapper.class,
                (p, m, a) -> unsupported(m));

        ProcessDefineServiceImpl defineService = new MemoryDefineService(defineMapper, instanceMapper);
        taskService = new MemoryTaskService(memory, taskMapper, actorMapper, instanceMapper);
        instanceService = new MemoryInstanceService(taskMapper, ccMapper, instanceMapper);
        ServiceContext.put("processDefineService", defineService);
        ServiceContext.put("processInstanceService", instanceService);
        ServiceContext.put("processTaskService", taskService);
        ServiceContext.put("wfUserApi", proxy(WfUserApi.class, memory::userApi));
        ServiceContext.put("subProcessTestListener", (ProcessEventListener) events::add);

        engine = new FlowEngineImpl();
        engine.configure(config);

        LoginUser loginUser = new LoginUser();
        loginUser.setId(Long.valueOf(APPLICANT));
        loginUser.setUserName(APPLICANT);
        loginUser.setRealName("申请人");
        LoginUserHolder.set(loginUser);
        new SpringUtil().setApplicationContext((ApplicationContext) proxy(ApplicationContext.class,
                (p, m, a) -> {
                    if ("getBean".equals(m.getName()) && a != null && a.length >= 1
                            && a[0] instanceof Class) {
                        Class<?> want = (Class<?>) a[0];
                        if (want.isInstance(defineService)) {
                            return defineService;
                        }
                        if (want.isInstance(instanceService)) {
                            return instanceService;
                        }
                        if (want.isInstance(taskService)) {
                            return taskService;
                        }
                        if (want.isInstance(engine)) {
                            return engine;
                        }
                    }
                    return null;
                }));
    }

    @After
    public void tearDown() {
        new SpringUtil().setApplicationContext(null);
        LoginUserHolder.remove();
    }

    // ═══ 夹具 ═══

    private static String node(String id, String type, String props, String text) {
        return "{\"id\":\"" + id + "\",\"type\":\"" + type + "\",\"x\":0,\"y\":0,"
                + "\"properties\":{" + props + "},\"text\":{\"value\":\"" + text + "\"}}";
    }

    private static String edge(String id, String from, String to) {
        return "{\"id\":\"" + id + "\",\"type\":\"snaker:transition\",\"sourceNodeId\":\""
                + from + "\",\"targetNodeId\":\"" + to + "\",\"properties\":{}}";
    }

    private static String task(String id, String assignee) {
        return node(id, "snaker:task", "\"form\":\"form-" + id + "\",\"assignee\":\""
                + assignee + "\",\"taskType\":0,\"performType\":0", id);
    }

    private static String childFlow(String name, boolean hasApply, String reviewActor) {
        String first = hasApply ? "apply" : "first";
        return "{\"name\":\"" + name + "\",\"displayName\":\"子流程\",\"type\":\"approval\",\"nodes\":["
                + node("start", "snaker:start", "", "开始") + ","
                + task(first, "userA") + ","
                + task("childReview", reviewActor) + ","
                + node("end", "snaker:end", "", "结束")
                + "],\"edges\":[" + edge("e1", "start", first) + ","
                + edge("e2", first, "childReview") + ","
                + edge("e3", "childReview", "end") + "]}";
    }

    private static String parentFlow(String name, String childName,
                                     String versionJson, boolean withGate) {
        String gateNode = withGate ? task("gate", "userB") + "," : "";
        String gateEdges = withGate
                ? edge("eg", "apply", "gate") + "," + edge("es", "gate", "sub-node") + ","
                : edge("es", "apply", "sub-node") + ",";
        String subProps = "\"processName\":\"" + childName
                + "\",\"name\":\"legacy-wrong\",\"form\":\"wrong-form\"" + versionJson;
        return "{\"name\":\"" + name + "\",\"displayName\":\"父流程\",\"type\":\"approval\",\"nodes\":["
                + node("start", "snaker:start", "", "开始") + ","
                + task("apply", "userZ") + "," + gateNode
                + node("sub-node", "snaker:subProcess", subProps, "子流程节点") + ","
                + task("parentReview", "userP") + ","
                + node("end", "snaker:end", "", "结束")
                + "],\"edges\":[" + edge("e1", "start", "apply") + ","
                + gateEdges + edge("e2", "sub-node", "parentReview") + ","
                + edge("e3", "parentReview", "end") + "]}";
    }

    private static String simpleFlow(String name) {
        return "{\"name\":\"" + name + "\",\"displayName\":\"普通流程\",\"type\":\"approval\",\"nodes\":["
                + node("start", "snaker:start", "", "开始") + ","
                + task("apply", "userA") + "," + task("review", "userB") + ","
                + node("end", "snaker:end", "", "结束")
                + "],\"edges\":[" + edge("e1", "start", "apply") + ","
                + edge("e2", "apply", "review") + "," + edge("e3", "review", "end") + "]}";
    }

    private ProcessDefine register(String name, String json, int version) {
        return register(name, json, memory.nextDefineId(), version, 1);
    }

    private ProcessDefine register(String name, String json, long id, int version, int state) {
        ProcessDefine define = new ProcessDefine();
        define.setId(id);
        define.setName(name);
        define.setDisplayName(name);
        define.setType("approval");
        define.setState(state);
        define.setVersion(version);
        define.setContent(json.getBytes(StandardCharsets.UTF_8));
        memory.defines.put(id, define);
        return define;
    }

    private Long startParent(ProcessDefine parent) {
        return startParent(parent, Dict.create());
    }

    private Long startParent(ProcessDefine parent, Dict args) {
        Dict result = instanceService.startAndExecute(parent.getId(), args);
        return result.getLong(FlowConst.PROCESS_INSTANCE_ID_KEY);
    }

    private ProcessTask doing(long instanceId, String nodeName) {
        List<ProcessTask> rows = memory.doingSnapshot(instanceId, new String[]{nodeName});
        assertEquals("节点[" + nodeName + "]应恰有一条 DOING 任务", 1, rows.size());
        return rows.get(0);
    }

    private ProcessTask task(Long instanceId, String nodeName) {
        List<ProcessTask> rows = tasks(instanceId).stream()
                .filter(t -> nodeName.equals(t.getTaskName())).collect(Collectors.toList());
        assertEquals("节点[" + nodeName + "]应恰有一条任务", 1, rows.size());
        return rows.get(0);
    }

    private int doingCount(long instanceId, String nodeName) {
        return memory.doingSnapshot(instanceId, new String[]{nodeName}).size();
    }

    private List<ProcessTask> tasks(Long instanceId) {
        return memory.tasks.values().stream()
                .filter(t -> instanceId.equals(t.getProcessInstanceId()))
                .sorted(Comparator.comparing(ProcessTask::getId))
                .map(Memory::copyTask)
                .collect(Collectors.toList());
    }

    private ProcessInstance onlyChild(Long parentId) {
        List<ProcessInstance> children = memory.instances.values().stream()
                .filter(i -> parentId.equals(i.getParentId()))
                .map(Memory::copyInstance)
                .collect(Collectors.toList());
        assertEquals("应恰有一个子实例", 1, children.size());
        return children.get(0);
    }

    private Dict vars(ProcessTask task) {
        return FlowUtil.variableToDict(task.getVariable());
    }

    private Dict instanceVars(ProcessInstance instance) {
        return FlowUtil.variableToDict(instance.getVariable());
    }

    private Dict agree() {
        return Dict.create().set(FlowConst.SUBMIT_TYPE, AGREE);
    }

    private int eventCount(ProcessEventTypeEnum type, long sourceId) {
        return (int) events.stream().filter(e -> e.getEventType() == type
                && Long.valueOf(sourceId).equals(e.getSourceId())).count();
    }

    private Execution childExecution(ProcessInstance child, int submitType) {
        Execution execution = new Execution();
        execution.setEngine(engine);
        execution.setProcessInstanceId(child.getId());
        execution.setProcessInstance(child);
        execution.setProcessModel(engine.processDefineService().getProcessModel(child.getProcessDefineId()));
        execution.setOperator(FlowConst.AUTO_ID);
        execution.setArgs(instanceVars(child).set(FlowConst.SUBMIT_TYPE, submitType));
        return execution;
    }

    // ═══ 定向验收 ═══

    /** 格1：processName → properties.name → 节点 id；form 只保留，subProcessName 不是新契约键。 */
    @Test
    public void test01_parserPrecedenceAndFormPreserved() {
        assertParsedSub("snaker:subProcess",
                "\"processName\":\"target\",\"name\":\"legacy\",\"form\":\"wrong-form\",\"version\":2",
                "target", "wrong-form", Integer.valueOf(2));
        assertParsedSub("snaker:wfSubProcess",
                "\"processName\":\"  \",\"name\":\"legacy\",\"form\":\"kept\"",
                "legacy", "kept", null);
        assertParsedSub("snaker:subProcess",
                "\"processName\":\"\",\"name\":\"\",\"form\":\"kept\"",
                "sub-node", "kept", null);
        assertParsedSub("snaker:subProcess",
                "\"subProcessName\":\"not-contract\",\"form\":\"kept\"",
                "sub-node", "kept", null);
    }

    private void assertParsedSub(String type, String props, String processName,
                                 String form, Integer version) {
        String json = "{\"name\":\"parse-sub\",\"displayName\":\"解析\",\"type\":\"approval\",\"nodes\":["
                + node("start", "snaker:start", "", "开始") + ","
                + node("sub-node", type, props, "子流程") + ","
                + node("end", "snaker:end", "", "结束")
                + "],\"edges\":[" + edge("e1", "start", "sub-node") + ","
                + edge("e2", "sub-node", "end") + "]}";
        ProcessModel model = ModelParser.parse(json.getBytes(StandardCharsets.UTF_8));
        SubProcessModel sub = (SubProcessModel) model.getNode("sub-node");
        assertEquals(processName, sub.getProcessName());
        assertEquals("节点 id 仍是回父定位键", "sub-node", sub.getName());
        assertEquals(form, sub.getForm());
        assertEquals(version, sub.getVersion());
    }

    /** 格2：null 取 version desc/id desc；显式版本精确匹配；不额外过滤 state。 */
    @Test
    public void test02_defineSelectionOrderAndNoStateFilter() {
        ProcessDefine v1 = register("child", childFlow("child", true, "userOld"), 100L, 1, 1);
        register("child", childFlow("child", true, "userTieLow"), 20L, 2, 1);
        ProcessDefine latest = register("child", childFlow("child", true, "userNew"), 30L, 2, 0);

        assertEquals(latest.getId(), engine.processDefineService()
                .getProcessDefineByVersion("child", null).getId());
        LambdaQueryWrapper<?> query = (LambdaQueryWrapper<?>) memory.lastDefineQuery;
        String sql = query.getSqlSegment().replaceAll("\\s+", "");
        assertTrue(sql, sql.contains("ORDERBYversionDESC,idDESC"));
        assertFalse("不得追加 state 过滤", sql.toLowerCase().contains("state"));

        assertEquals(v1.getId(), engine.processDefineService()
                .getProcessDefineByVersion("child", 1).getId());
        assertTrue(((LambdaQueryWrapper<?>) memory.lastDefineQuery).getSqlSegment()
                .replaceAll("\\s+", "").contains("version="));
        assertEquals(latest.getId(), engine.processDefineService()
                .getProcessDefineByVersion("child", 2).getId());
        assertNull(engine.processDefineService().getProcessDefineByVersion("missing", null));
    }

    /** 格3：最新版父子闭环；两入口自办；控制键不串子；子任务不并父；父子事件各一次。 */
    @Test
    public void test03_parentChildClosedLoopWithoutDuplicateTasks() {
        register("child", childFlow("child", true, "userOld"), 1);
        ProcessDefine childDefine = register("child", childFlow("child", true, "userC"), 2);
        ProcessDefine parentDefine = register("parent", parentFlow("parent", "child", "", false), 1);
        Dict args = Dict.create().set("f_business", "BIZ-257")
                .set(FlowConst.SUBMIT_TYPE, REJECT)
                .set("tf_parentOnly", "secret")
                .set(FlowConst.PROCESS_START_NEXT_NODE_OPERATOR, "userZ");

        Long parentId = startParent(parentDefine, args);
        ProcessInstance child = onlyChild(parentId);
        assertEquals(childDefine.getId(), child.getProcessDefineId());
        assertEquals(parentId, child.getParentId());
        assertEquals("sub-node", child.getParentNodeName());
        assertEquals(APPLICANT, child.getOperator());
        assertEquals("父实例仍是 DOING", ProcessInstanceStateEnum.DOING.getCode(),
                memory.instances.get(parentId).getState());

        ProcessTask parentApply = tasks(parentId).get(0);
        assertEquals(ProcessTaskStateEnum.FINISHED.getCode(), parentApply.getTaskState());
        assertTrue(memory.actorIdsOf(parentApply.getId()).contains(APPLICANT));
        assertEquals(1, tasks(parentId).size());

        ProcessTask childApply = task(child.getId(), "apply");
        assertEquals(ProcessTaskStateEnum.FINISHED.getCode(), childApply.getTaskState());
        assertEquals(FlowConst.AUTO_ID, childApply.getOperator());
        assertTrue(memory.actorIdsOf(childApply.getId()).contains(APPLICANT));
        ProcessTask childReview = doing(child.getId(), "childReview");
        assertEquals(Arrays.asList("userC"), memory.actorIdsOf(childReview.getId()));
        assertEquals(2, tasks(child.getId()).size());
        assertEquals("子任务不得重复并入父实例", 3, memory.tasks.size());

        Dict childVars = instanceVars(child);
        assertEquals("BIZ-257", childVars.getStr("f_business"));
        assertFalse(childVars.containsKey(FlowConst.SUBMIT_TYPE));
        assertFalse(childVars.containsKey("tf_parentOnly"));
        assertFalse(childVars.containsKey(FlowConst.PROCESS_START_NEXT_NODE_OPERATOR));
        assertFalse(vars(childReview).containsKey(FlowConst.NEXT_NODE_OPERATOR));
        assertEquals(1, eventCount(ProcessEventTypeEnum.PROCESS_INSTANCE_START, parentId));
        assertEquals(1, eventCount(ProcessEventTypeEnum.PROCESS_INSTANCE_START, child.getId()));
        assertEquals(3, (int) events.stream().filter(e -> e.getEventType()
                == ProcessEventTypeEnum.PROCESS_TASK_START).count());
        assertEquals(2, (int) events.stream().filter(e -> e.getEventType()
                == ProcessEventTypeEnum.PROCESS_TASK_END).count());

        engine.executeProcessTask(childReview.getId(), "userC", agree());
        assertEquals(ProcessInstanceStateEnum.FINISHED.getCode(),
                memory.instances.get(child.getId()).getState());
        assertEquals(1, doingCount(parentId, "parentReview"));
        assertEquals(1, eventCount(ProcessEventTypeEnum.PROCESS_INSTANCE_END, child.getId()));
        assertEquals(4, memory.tasks.size());

        ProcessTask parentReview = doing(parentId, "parentReview");
        engine.executeProcessTask(parentReview.getId(), "userP", agree());
        assertEquals(ProcessInstanceStateEnum.FINISHED.getCode(),
                memory.instances.get(parentId).getState());
        assertEquals(1, eventCount(ProcessEventTypeEnum.PROCESS_INSTANCE_END, parentId));
        assertEquals(1, eventCount(ProcessEventTypeEnum.PROCESS_INSTANCE_END, child.getId()));
        assertEquals("任务行不得因回父重复", 4, memory.tasks.size());
    }

    /** 格4：无 apply 子流程同样自办第一个 DOING 任务，原参与者保留。 */
    @Test
    public void test04_noApplyFirstTaskSelfHandled() {
        register("child", childFlow("child", false, "userC"), 1);
        ProcessDefine parent = register("parent", parentFlow("parent", "child", "", false), 1);
        Long parentId = startParent(parent);
        ProcessInstance child = onlyChild(parentId);
        ProcessTask first = tasks(child.getId()).stream().filter(t -> "first".equals(t.getTaskName()))
                .findFirst().orElseThrow(() -> new AssertionError("缺少首任务"));
        assertEquals(ProcessTaskStateEnum.FINISHED.getCode(), first.getTaskState());
        assertEquals(FlowConst.AUTO_ID, first.getOperator());
        assertTrue(memory.actorIdsOf(first.getId()).containsAll(Arrays.asList(APPLICANT, "userA")));
        assertEquals(1, doingCount(child.getId(), "childReview"));
    }

    /** 格5：显式 version 精确钉版，不取更新版本。 */
    @Test
    public void test05_explicitVersionPinsChildDefinition() {
        ProcessDefine old = register("child", childFlow("child", true, "userOld"), 1);
        register("child", childFlow("child", true, "userNew"), 2);
        ProcessDefine parent = register("parent", parentFlow("parent", "child", ",\"version\":1", false), 1);
        Long parentId = startParent(parent);
        ProcessInstance child = onlyChild(parentId);
        assertEquals(old.getId(), child.getProcessDefineId());
        assertEquals(Arrays.asList("userOld"), memory.actorIdsOf(doing(child.getId(), "childReview").getId()));
    }

    /** 格6：flow.admin 触发时子发起人回退父 operator。 */
    @Test
    public void test06_adminTriggerFallsBackToParentOperator() {
        assertGateTrigger(FlowConst.ADMIN_ID, APPLICANT);
    }

    /** 格7：真实办理人触发时子发起人取真实 trigger，而非父 operator。 */
    @Test
    public void test07_realTriggerOperatorWins() {
        assertGateTrigger("userB", "userB");
    }

    private void assertGateTrigger(String trigger, String expectedChildOperator) {
        register("child", childFlow("child", true, "userC"), 1);
        String suffix = trigger.replace(".", "-");
        ProcessDefine parent = register("parent-" + suffix,
                parentFlow("parent-" + suffix, "child", "", true), 1);
        Long parentId = startParent(parent);
        ProcessTask gate = doing(parentId, "gate");
        engine.executeProcessTask(gate.getId(), trigger, agree());
        ProcessInstance child = onlyChild(parentId);
        assertEquals(expectedChildOperator, child.getOperator());
        assertTrue(memory.actorIdsOf(task(child.getId(), "apply").getId())
                .contains(expectedChildOperator));
    }

    /** 格8：缺失定义逐字报错，handler 不创建子实例/任务、不发事件。 */
    @Test
    public void test08_missingDefinitionHasZeroChildWrites() {
        SubProcessModel model = new SubProcessModel();
        model.setName("sub-node");
        model.setProcessName("missing");
        ProcessInstance parent = new ProcessInstance();
        parent.setId(999L);
        parent.setOperator(APPLICANT);
        Execution execution = new Execution();
        execution.setEngine(engine);
        execution.setProcessInstanceId(parent.getId());
        execution.setProcessInstance(parent);
        execution.setOperator(FlowConst.AUTO_ID);
        execution.setArgs(Dict.create().set("f_business", "BIZ"));
        try {
            new StartSubProcessHandler(model).handle(execution);
            fail("缺失子流程定义应抛错");
        } catch (JFlowException e) {
            assertEquals("子流程missing定义不存在", e.getMessage());
        }
        assertTrue(memory.instances.isEmpty());
        assertTrue(memory.tasks.isEmpty());
        assertTrue(events.isEmpty());
    }

    /** 格9：结束前有未完成主办任务则拒绝结束，父子状态与事件零推进。 */
    @Test
    public void test09_endRejectsUnfinishedMajor() {
        register("child", childFlow("child", true, "userC"), 1);
        ProcessDefine parent = register("parent", parentFlow("parent", "child", "", false), 1);
        Long parentId = startParent(parent);
        ProcessInstance child = onlyChild(parentId);
        ProcessTask major = doing(child.getId(), "childReview");
        int taskRows = memory.tasks.size();
        try {
            new EndProcessHandler(new EndModel()).handle(childExecution(child, AGREE));
            fail("存在未完成主办任务时不得结束");
        } catch (JFlowException e) {
            assertEquals("存在未完成的主办任务,请确认.", e.getMessage());
        }
        assertEquals(ProcessInstanceStateEnum.DOING.getCode(), memory.instances.get(child.getId()).getState());
        assertEquals(ProcessTaskStateEnum.DOING.getCode(), memory.tasks.get(major.getId()).getTaskState());
        assertEquals(0, doingCount(parentId, "parentReview"));
        assertEquals(0, eventCount(ProcessEventTypeEnum.PROCESS_INSTANCE_END, child.getId()));
        assertEquals(taskRows, memory.tasks.size());
    }

    /** 格10：协办自动完成；子结束只回父一次，父上下文与新建任务真实落库。 */
    @Test
    public void test10_endCompletesSecondaryAndReturnsParentOnce() {
        register("child", childFlow("child", true, "userC"), 1);
        ProcessDefine parent = register("parent", parentFlow("parent", "child", "", false), 1);
        Dict args = Dict.create().set("f_business", "BIZ-257");
        Long parentId = startParent(parent, args);
        ProcessInstance child = onlyChild(parentId);
        ProcessTask major = doing(child.getId(), "childReview");
        taskService.finishProcessTask(major.getId(), "userC", agree());
        ProcessTask secondary = memory.addTask(child.getId(), "childReview",
                ProcessTaskTypeEnum.SECONDARY.getCode());
        taskService.addTaskActor(secondary.getId(), Arrays.asList("userA"));

        Execution execution = childExecution(child, AGREE);
        new EndProcessHandler(new EndModel()).handle(execution);
        ProcessTask secondaryAfter = memory.tasks.get(secondary.getId());
        assertEquals(ProcessTaskStateEnum.FINISHED.getCode(), secondaryAfter.getTaskState());
        assertEquals(FlowConst.AUTO_ID, secondaryAfter.getOperator());
        assertEquals(1, eventCount(ProcessEventTypeEnum.PROCESS_TASK_END, secondary.getId()));
        assertEquals(ProcessInstanceStateEnum.FINISHED.getCode(), memory.instances.get(child.getId()).getState());
        assertEquals(1, eventCount(ProcessEventTypeEnum.PROCESS_INSTANCE_END, child.getId()));
        assertEquals(1, doingCount(parentId, "parentReview"));
        assertEquals("回父产生的新任务应随 execution 返回", 1, execution.getProcessTaskList().size());
        ProcessTask parentReview = execution.getProcessTaskList().get(0);
        assertEquals(parentId, parentReview.getProcessInstanceId());
        assertEquals("BIZ-257", vars(parentReview).getStr("f_business"));
        assertEquals("父任务只建一次", 1, tasks(parentId).stream()
                .filter(t -> "parentReview".equals(t.getTaskName())).count());
    }

    /** 格11：子流程拒绝也回父推进，子 INSTANCE_END 只发一次。 */
    @Test
    public void test11_childRejectReturnsParentOnce() {
        register("child", childFlow("child", true, "userC"), 1);
        ProcessDefine parent = register("parent", parentFlow("parent", "child", "", false), 1);
        Long parentId = startParent(parent);
        ProcessInstance child = onlyChild(parentId);
        ProcessTask review = doing(child.getId(), "childReview");
        engine.executeAndJumpToEnd(review.getId(), "userC",
                Dict.create().set(FlowConst.SUBMIT_TYPE, REJECT));
        assertEquals(ProcessInstanceStateEnum.REJECT.getCode(), memory.instances.get(child.getId()).getState());
        assertEquals(1, doingCount(parentId, "parentReview"));
        assertEquals(1, eventCount(ProcessEventTypeEnum.PROCESS_INSTANCE_END, child.getId()));
        assertEquals(0, eventCount(ProcessEventTypeEnum.PROCESS_INSTANCE_END, parentId));
    }

    /** 格12：驳回不穿越子流程；会签父节点同样不可退；普通直连回归可退。 */
    @Test
    public void test12_canRejectedBoundariesAndNormalRegression() {
        ProcessModel normal = ModelParser.parse(simpleFlow("normal").getBytes(StandardCharsets.UTF_8));
        assertTrue(NodeModel.canRejected(normal.getNode("review"), normal.getNode("apply")));
        ((TaskModel) normal.getNode("apply")).setPerformType(ProcessTaskPerformTypeEnum.COUNTERSIGN);
        assertFalse(NodeModel.canRejected(normal.getNode("review"), normal.getNode("apply")));

        ProcessModel parent = ModelParser.parse(parentFlow("parent", "child", "", false)
                .getBytes(StandardCharsets.UTF_8));
        assertFalse("回溯遇到 SubProcessModel 必须跳过",
                NodeModel.canRejected(parent.getNode("parentReview"), parent.getNode("apply")));
    }

    /** 格13：顶层 startAndExecute 同样先 addTaskActor，再以 flow.auto 自办。 */
    @Test
    public void test13_topLevelStartAndExecuteAddsApplicant() {
        ProcessDefine define = register("simple", simpleFlow("simple"), 1);
        Long instanceId = startParent(define);
        ProcessTask apply = tasks(instanceId).stream().filter(t -> "apply".equals(t.getTaskName()))
                .findFirst().orElseThrow(() -> new AssertionError("缺少申请任务"));
        assertEquals(ProcessTaskStateEnum.FINISHED.getCode(), apply.getTaskState());
        assertEquals(FlowConst.AUTO_ID, apply.getOperator());
        assertTrue(memory.actorIdsOf(apply.getId()).contains(APPLICANT));
        assertEquals(Arrays.asList("userB"), memory.actorIdsOf(doing(instanceId, "review").getId()));
    }

    // ═══ 内存仓储替身 ═══

    private static Object proxy(Class<?> iface, InvocationHandler handler) {
        return Proxy.newProxyInstance(iface.getClassLoader(), new Class<?>[]{iface}, handler);
    }

    private static Object unsupported(Method method) {
        throw new UnsupportedOperationException("内存替身未实现该腿，测试不该走到这里：" + method.getName());
    }

    private static class Memory {
        final Map<Long, ProcessDefine> defines = new LinkedHashMap<>();
        final Map<Long, ProcessInstance> instances = new LinkedHashMap<>();
        final Map<Long, ProcessTask> tasks = new LinkedHashMap<>();
        final List<ProcessTaskActor> actors = new ArrayList<>();
        Wrapper<ProcessDefine> lastDefineQuery;
        long defineSeq = 100L;
        long instanceSeq = 5000L;
        long taskSeq = 10000L;
        long actorSeq = 20000L;

        synchronized long nextDefineId() {
            return ++defineSeq;
        }

        synchronized long nextInstanceId() {
            return ++instanceSeq;
        }

        synchronized long nextTaskId() {
            return ++taskSeq;
        }

        static ProcessDefine copyDefine(ProcessDefine value) {
            return value == null ? null : BeanUtil.toBean(value, ProcessDefine.class);
        }

        static ProcessInstance copyInstance(ProcessInstance value) {
            return value == null ? null : BeanUtil.toBean(value, ProcessInstance.class);
        }

        static ProcessTask copyTask(ProcessTask value) {
            return value == null ? null : BeanUtil.toBean(value, ProcessTask.class);
        }

        static Long asLong(Object value) {
            return value == null ? null : Long.valueOf(String.valueOf(value));
        }

        List<String> actorIdsOf(Long taskId) {
            return actors.stream().filter(a -> taskId.equals(a.getProcessTaskId()))
                    .map(ProcessTaskActor::getActorId).collect(Collectors.toList());
        }

        List<ProcessTask> doingSnapshot(Long instanceId, String[] taskNames) {
            return snapshot(instanceId, taskNames, true);
        }

        List<ProcessTask> doneSnapshot(Long instanceId, String[] taskNames) {
            return snapshot(instanceId, taskNames, false);
        }

        private List<ProcessTask> snapshot(Long instanceId, String[] taskNames, boolean doing) {
            return tasks.values().stream()
                    .filter(t -> instanceId.equals(t.getProcessInstanceId()))
                    .filter(t -> ProcessTaskStateEnum.DOING.getCode().equals(t.getTaskState()) == doing)
                    .filter(t -> taskNames == null || taskNames.length == 0
                            || Arrays.asList(taskNames).contains(t.getTaskName()))
                    .map(Memory::copyTask).collect(Collectors.toList());
        }

        ProcessTask addTask(Long instanceId, String nodeName, int taskType) {
            ProcessTask task = new ProcessTask();
            task.setId(nextTaskId());
            task.setProcessInstanceId(instanceId);
            task.setTaskName(nodeName);
            task.setDisplayName(nodeName);
            task.setTaskType(taskType);
            task.setPerformType(ProcessTaskPerformTypeEnum.NORMAL.getCode());
            task.setTaskState(ProcessTaskStateEnum.DOING.getCode());
            task.setVariable(JSONUtil.toJsonStr(Dict.create().set("f_business", "BIZ-257")));
            tasks.put(task.getId(), copyTask(task));
            return copyTask(task);
        }

        Object taskMapper(Object proxy, Method method, Object[] args) {
            switch (method.getName()) {
                case "insert": {
                    ProcessTask task = (ProcessTask) args[0];
                    if (task.getId() == null) {
                        task.setId(nextTaskId());
                    }
                    tasks.put(task.getId(), copyTask(task));
                    return 1;
                }
                case "selectById":
                    return copyTask(tasks.get(asLong(args[0])));
                case "updateById": {
                    ProcessTask incoming = (ProcessTask) args[0];
                    ProcessTask stored = tasks.get(asLong(incoming.getId()));
                    if (stored != null) {
                        mergeNonNull(incoming, stored);
                    }
                    return stored == null ? 0 : 1;
                }
                case "update": {
                    ProcessTask incoming = (ProcessTask) args[0];
                    ProcessTask stored = tasks.get(asLong(incoming.getId()));
                    if (stored == null || !ProcessTaskStateEnum.DOING.getCode().equals(stored.getTaskState())) {
                        return 0;
                    }
                    mergeNonNull(incoming, stored);
                    return 1;
                }
                default:
                    return unsupported(method);
            }
        }

        Object actorMapper(Object proxy, Method method, Object[] args) {
            if ("insert".equals(method.getName())) {
                ProcessTaskActor actor = (ProcessTaskActor) args[0];
                if (actor.getId() == null) {
                    actor.setId(++actorSeq);
                }
                actors.add(BeanUtil.toBean(actor, ProcessTaskActor.class));
                return 1;
            }
            return unsupported(method);
        }

        Object instanceMapper(Object proxy, Method method, Object[] args) {
            switch (method.getName()) {
                case "insert": {
                    ProcessInstance instance = (ProcessInstance) args[0];
                    if (instance.getId() == null) {
                        instance.setId(nextInstanceId());
                    }
                    instances.put(instance.getId(), copyInstance(instance));
                    return 1;
                }
                case "selectById":
                    return copyInstance(instances.get(asLong(args[0])));
                case "updateById": {
                    ProcessInstance incoming = (ProcessInstance) args[0];
                    ProcessInstance stored = instances.get(asLong(incoming.getId()));
                    if (stored != null) {
                        mergeNonNull(incoming, stored);
                    }
                    return stored == null ? 0 : 1;
                }
                default:
                    return unsupported(method);
            }
        }

        @SuppressWarnings("unchecked")
        Object defineMapper(Object proxy, Method method, Object[] args) {
            switch (method.getName()) {
                case "selectById":
                    return copyDefine(defines.get(asLong(args[0])));
                case "selectList": {
                    Wrapper<ProcessDefine> wrapper = (Wrapper<ProcessDefine>) args[0];
                    lastDefineQuery = wrapper;
                    // 真实 Mapper 在取参前会先生成 SQL 段；内存替身显式触发同一参数填充过程。
                    wrapper.getSqlSegment();
                    Map<String, Object> params = ((LambdaQueryWrapper<ProcessDefine>) wrapper)
                            .getParamNameValuePairs();
                    String name = String.valueOf(params.get("MPGENVAL1"));
                    Integer version = params.get("MPGENVAL2") == null ? null
                            : Integer.valueOf(String.valueOf(params.get("MPGENVAL2")));
                    return defines.values().stream()
                            .filter(d -> name.equals(d.getName()))
                            .filter(d -> version == null || version.equals(d.getVersion()))
                            .sorted(Comparator.comparing((ProcessDefine d) -> d.getVersion())
                                    .thenComparing(ProcessDefine::getId).reversed())
                            .map(Memory::copyDefine).collect(Collectors.toList());
                }
                default:
                    return unsupported(method);
            }
        }

        Object userApi(Object proxy, Method method, Object[] args) {
            String userId = args.length > 0 ? String.valueOf(args[0]) : "";
            switch (method.getName()) {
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
                    return unsupported(method);
            }
        }

        private static void mergeNonNull(Object incoming, Object stored) {
            for (Field field : ReflectUtil.getFields(incoming.getClass())) {
                if (Modifier.isStatic(field.getModifiers())) {
                    continue;
                }
                Object value = ReflectUtil.getFieldValue(incoming, field);
                if (value != null) {
                    ReflectUtil.setFieldValue(stored, field, value);
                }
            }
        }
    }

    private static class MemoryDefineService extends ProcessDefineServiceImpl {
        MemoryDefineService(ProcessDefineMapper mapper, ProcessInstanceMapper instanceMapper) {
            super(instanceMapper);
            this.baseMapper = mapper;
        }
    }

    private static class MemoryInstanceService extends ProcessInstanceServiceImpl {
        MemoryInstanceService(ProcessTaskMapper taskMapper, ProcessCcInstanceMapper ccMapper,
                              ProcessInstanceMapper instanceMapper) {
            super(taskMapper, ccMapper);
            this.baseMapper = instanceMapper;
        }
    }

    private static class MemoryTaskService extends ProcessTaskServiceImpl {
        private final Memory memory;

        MemoryTaskService(Memory memory, ProcessTaskMapper taskMapper,
                          ProcessTaskActorMapper actorMapper, ProcessInstanceMapper instanceMapper) {
            super(actorMapper, instanceMapper, null);
            this.baseMapper = taskMapper;
            this.memory = memory;
        }

        @Override
        public List<ProcessTask> getDoingTaskList(Long instanceId, String[] taskNames) {
            return memory.doingSnapshot(instanceId, taskNames);
        }

        @Override
        public List<ProcessTask> getDoneTaskList(Long instanceId, String[] taskNames) {
            return memory.doneSnapshot(instanceId, taskNames);
        }

        @Override
        public List<String> getTaskActors(Long taskId) {
            return memory.actorIdsOf(taskId);
        }
    }
}
