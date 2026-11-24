package com.mldong.modules.wf;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.lang.Dict;
import cn.hutool.core.util.ReflectUtil;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.config.GlobalConfig;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.core.toolkit.GlobalConfigUtils;
import com.mldong.modules.sys.api.UserApi;
import com.mldong.modules.wf.api.WfUserApi;
import com.mldong.modules.wf.engine.cfg.Configuration;
import com.mldong.modules.wf.engine.core.AddSignSupport;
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
import com.mldong.modules.wf.engine.model.TransitionModel;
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
import com.mldong.modules.wf.mapper.ProcessDefineMapper;
import com.mldong.modules.wf.mapper.ProcessInstanceMapper;
import com.mldong.modules.wf.mapper.ProcessTaskActorMapper;
import com.mldong.modules.wf.mapper.ProcessTaskMapper;
import com.mldong.modules.wf.service.ProcessDefineService;
import com.mldong.modules.wf.service.ProcessInstanceService;
import com.mldong.modules.wf.service.ProcessTaskService;
import com.mldong.modules.wf.service.impl.ProcessDefineServiceImpl;
import com.mldong.modules.wf.service.impl.ProcessTaskServiceImpl;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;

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
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Collectors;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

/**
 * issue257 内置子流程定向验收。
 *
 * <p>全程使用内存 Mapper/服务替身，不启动 Spring、不起服务、不连数据库。生产建单、办结、
 * 事件与父子推进逻辑仍走真实 {@link FlowEngineImpl}/{@link ProcessTaskServiceImpl}；仅把 SQL
 * 存取替换为内存实现。重点钉住：processName 解析与选版、子首次申请自办、控制键剥离、
 * 父子各一次事件、结束主办守卫/协办清场、回父一次以及驳回边界。</p>
 */
public class SubProcessTest {
    private FlowEngineImpl engine;
    private Memory memory;
    private RecordingListener listener;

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
        listener = new RecordingListener();
        Configuration config = new Configuration();
        ServiceContext.put("processDefineService", proxy(ProcessDefineService.class, memory::define));
        ServiceContext.put("processInstanceService", proxy(ProcessInstanceService.class, memory::instance));
        ServiceContext.put("processTaskService", memory.taskService());
        ServiceContext.put("wfUserApi", proxy(WfUserApi.class, memory::userApi));
        ServiceContext.put("subProcessTestEventListener", listener);
        engine = new FlowEngineImpl();
        engine.configure(config);
    }

    // ═══ 解析与选版 ═══

    @Test
    public void test01_processNamePrecedenceAndFormNotUsed() {
        SubProcessModel explicit = parseSub("\"processName\":\"child-explicit\",\"name\":\"child-legacy\","
                + "\"subProcessName\":\"child-ignored\",\"form\":\"wrong-form\",\"version\":3");
        assertEquals("sub-node", explicit.getName());
        assertEquals("child-explicit", explicit.getProcessName());
        assertEquals("wrong-form", explicit.getForm());
        assertEquals(Integer.valueOf(3), explicit.getVersion());

        SubProcessModel legacy = parseSub("\"processName\":\"  \",\"name\":\"child-legacy\",\"form\":\"wrong-form\"");
        assertEquals("child-legacy", legacy.getProcessName());

        SubProcessModel fallback = parseSub("\"subProcessName\":\"child-ignored\",\"form\":\"wrong-form\"");
        assertEquals("sub-node", fallback.getProcessName());
    }

    @Test
    public void test02_lookupOrdersVersionThenIdWithoutStateFilter() {
        AtomicReference<Wrapper<ProcessDefine>> captured = new AtomicReference<>();
        java.util.concurrent.atomic.AtomicBoolean explicitVersion = new java.util.concurrent.atomic.AtomicBoolean();
        ProcessDefine disabledLatest = memory.register("child", 2, 0, "{}");
        ProcessDefine older = memory.register("child", 1, 1, "{}");
        ProcessDefineMapper mapper = (ProcessDefineMapper) proxy(ProcessDefineMapper.class, (p, m, a) -> {
            if("selectList".equals(m.getName())) {
                @SuppressWarnings("unchecked")
                Wrapper<ProcessDefine> wrapper = (Wrapper<ProcessDefine>) a[0];
                captured.set(wrapper);
                return explicitVersion.get() ? java.util.Collections.singletonList(older)
                        : Arrays.asList(disabledLatest, older);
            }
            return unsupported(m);
        });
        ProcessDefineServiceImpl service = new MemoryDefineService(mapper);

        assertSame(disabledLatest, service.getProcessDefineByVersion("child", null));
        String latestSql = captured.get().getSqlSegment();
        assertTrue(latestSql, latestSql.contains("name ="));
        assertTrue(latestSql, latestSql.contains("version =") == false);
        assertTrue(latestSql, latestSql.contains("ORDER BY version DESC,id DESC"));
        assertFalse("子流程选版不得额外过滤 state", latestSql.contains("state"));

        explicitVersion.set(true);
        assertSame(older, service.getProcessDefineByVersion("child", 1));
        String explicitSql = captured.get().getSqlSegment();
        assertTrue(explicitSql, explicitSql.contains("version ="));
        assertFalse("显式版本同样不得额外过滤 state", explicitSql.contains("state"));
    }

    // ═══ 父子主链 ═══

    @Test
    public void test03_childApplyAutoCompletesAndParentWaits() {
        ProcessDefine childV1 = register("child-main", 1, childFlow(true, "oldReviewer"));
        ProcessDefine childV2 = register("child-main", 2, childFlow(true, "reviewer"));
        ProcessDefine parent = register("parent-main", 1,
                parentFlow("child-main", null, "\"form\":\"wrong-form\""));

        ProcessInstance parentInstance = engine.startProcessInstanceById(parent.getId(), "applicant", Dict.create());
        engine.autoExecuteInitialTasks(parentInstance, Dict.create());

        ProcessInstance child = onlyChild(parentInstance.getId());
        assertEquals(childV2.getId(), child.getProcessDefineId());
        assertEquals("applicant", child.getOperator());
        assertEquals(parentInstance.getId(), child.getParentId());
        assertEquals("sub-node", child.getParentNodeName());
        assertEquals("child-main#null", memory.lookups.get(memory.lookups.size() - 1));

        assertEquals(1, rows(child.getId(), "apply"));
        assertEquals(ProcessTaskStateEnum.FINISHED.getCode(), row(child.getId(), "apply").getTaskState());
        assertEquals(FlowConst.AUTO_ID, row(child.getId(), "apply").getOperator());
        assertEquals(1, doingCount(child.getId(), "review"));
        assertEquals("reviewer", firstActor(doing(child.getId(), "review").get(0)));
        assertEquals("父流程必须等待子流程", 0, doingCount(parentInstance.getId(), "final"));
        assertEquals(1, listener.count(ProcessEventTypeEnum.PROCESS_INSTANCE_START, child.getId()));
        assertEquals(1, listener.count(ProcessEventTypeEnum.PROCESS_TASK_START, row(child.getId(), "apply").getId()));

        List<ProcessTask> returned = engine.executeProcessTask(
                doing(child.getId(), "review").get(0).getId(), "reviewer", agree());
        assertEquals("回父新任务只返回一次", 1, returned.size());
        assertEquals(parentInstance.getId(), returned.get(0).getProcessInstanceId());
        assertEquals(ProcessInstanceStateEnum.FINISHED.getCode(), memory.instances.get(child.getId()).getState());
        assertEquals(1, rows(parentInstance.getId(), "final"));
        assertEquals(1, doingCount(parentInstance.getId(), "final"));
        assertEquals(1, listener.count(ProcessEventTypeEnum.PROCESS_INSTANCE_END, child.getId()));
        assertEquals(1, listener.count(ProcessEventTypeEnum.PROCESS_TASK_START, returned.get(0).getId()));
        assertEquals("旧版本不得被选中", 0, memory.instances.values().stream()
                .filter(i -> childV1.getId().equals(i.getProcessDefineId())).count());
    }

    @Test
    public void test04_noApplySynchronousChildReturnsParentExactlyOnce() {
        register("child-no-apply", 1, childFlow(false, "fixedReviewer"));
        ProcessDefine parent = register("parent-no-apply", 1,
                parentFlow("child-no-apply", null, "\"form\":\"wrong-form\""));
        Dict args = Dict.create().set(FlowConst.PROCESS_START_NEXT_NODE_OPERATOR, "parentPreset");

        ProcessInstance parentInstance = engine.startProcessInstanceById(parent.getId(), "applicant", args);
        engine.autoExecuteInitialTasks(parentInstance, args);

        ProcessInstance child = onlyChild(parentInstance.getId());
        assertEquals(ProcessInstanceStateEnum.FINISHED.getCode(), memory.instances.get(child.getId()).getState());
        assertEquals(1, rows(child.getId(), "review"));
        assertEquals(ProcessTaskStateEnum.FINISHED.getCode(), row(child.getId(), "review").getTaskState());
        assertTrue(memory.actorIdsOf(row(child.getId(), "review").getId()).contains("applicant"));
        assertFalse(memory.actorIdsOf(row(child.getId(), "review").getId()).contains("parentPreset"));
        assertEquals("同步自办后父出边只能执行一次", 1, rows(parentInstance.getId(), "final"));
        assertEquals(1, doingCount(parentInstance.getId(), "final"));
        assertEquals(1, listener.count(ProcessEventTypeEnum.PROCESS_INSTANCE_END, child.getId()));
    }

    @Test
    public void test05_childArgsStripControlsAndKeepBusinessData() {
        register("child-args", 1, childFlow(true, "reviewer"));
        ProcessDefine parent = register("parent-args", 1,
                parentFlow("child-args", null, "\"form\":\"wrong-form\""));
        Dict args = Dict.create()
                .set("f_business", "keep")
                .set(FlowConst.SUBMIT_TYPE, ProcessSubmitTypeEnum.AGREE.getCode())
                .set(FlowConst.APPROVAL_COMMENT, "parent-comment")
                .set(FlowConst.NEXT_NODE_OPERATOR, "parentNext")
                .set(FlowConst.PROCESS_START_NEXT_NODE_OPERATOR, "parentStartNext");

        ProcessInstance parentInstance = engine.startProcessInstanceById(parent.getId(), "realUser", args);
        ProcessTask parentApply = doing(parentInstance.getId(), "apply").get(0);
        engine.processTaskService().addTaskActor(parentApply.getId(), java.util.Collections.singletonList("realUser"));
        List<ProcessTask> returned = engine.executeProcessTask(parentApply.getId(), "realUser", args);
        assertTrue("子任务不得并回父 execution 重复持久化", returned.isEmpty());

        ProcessInstance child = onlyChild(parentInstance.getId());
        assertEquals("realUser", child.getOperator());
        Dict childVars = FlowUtil.variableToDict(child.getVariable());
        assertEquals("keep", AddSignSupport.plainValue(childVars.get("f_business")));
        assertNull(childVars.get(FlowConst.SUBMIT_TYPE));
        assertNull(childVars.get(FlowConst.APPROVAL_COMMENT));
        assertNull(childVars.get(FlowConst.NEXT_NODE_OPERATOR));
        assertNull(childVars.get(FlowConst.PROCESS_START_NEXT_NODE_OPERATOR));
        for(String key : childVars.keySet()) {
            assertFalse("子参数不得含 tf_ 控制键: " + key, key.startsWith(FlowConst.TASK_FORM_DATA_PREFIX));
        }
        assertEquals("父 execution 参数不得被子流程剥离动作修改",
                "parent-comment", args.getStr(FlowConst.APPROVAL_COMMENT));
        assertEquals("reviewer", firstActor(doing(child.getId(), "review").get(0)));
    }

    @Test
    public void test06_adminExecutionFallsBackToParentOperator() {
        register("child-admin", 1, childFlow(true, "reviewer"));
        ProcessDefine parent = register("parent-admin", 1,
                parentFlow("child-admin", null, "\"form\":\"wrong-form\""));
        ProcessInstance parentInstance = engine.startProcessInstanceById(parent.getId(), "applicant", Dict.create());
        engine.executeProcessTask(doing(parentInstance.getId(), "apply").get(0).getId(),
                FlowConst.ADMIN_ID, agree());

        assertEquals("applicant", onlyChild(parentInstance.getId()).getOperator());
    }

    @Test
    public void test07_explicitVersionAndLatestTieBreak() {
        ProcessDefine versionTwoOlderId = register("child-versioned", 2, childFlow(true, "reviewerTwo"));
        ProcessDefine versionOneNewerId = register("child-versioned", 1, childFlow(true, "reviewerOne"));
        ProcessDefine versionTwoNewerId = register("child-versioned", 2, childFlow(true, "reviewerTwoNewer"));
        ProcessDefine latestParent = register("parent-latest", 1,
                parentFlow("child-versioned", null, "\"form\":\"wrong-form\""));
        ProcessInstance latestParentInstance = engine.startProcessInstanceById(latestParent.getId(), "applicant", Dict.create());
        engine.autoExecuteInitialTasks(latestParentInstance, Dict.create());
        assertEquals(versionTwoNewerId.getId(), onlyChild(latestParentInstance.getId()).getProcessDefineId());

        ProcessDefine explicitParent = register("parent-explicit", 1,
                parentFlow("child-versioned", 1, "\"form\":\"wrong-form\""));
        ProcessInstance explicitParentInstance = engine.startProcessInstanceById(explicitParent.getId(), "applicant", Dict.create());
        engine.autoExecuteInitialTasks(explicitParentInstance, Dict.create());
        assertEquals(versionOneNewerId.getId(), onlyChild(explicitParentInstance.getId()).getProcessDefineId());
        assertTrue(versionTwoOlderId.getId() < versionOneNewerId.getId());
    }

    @Test
    public void test08_missingDefinitionHasExactMessageAndZeroChildWrites() {
        ProcessDefine parent = register("parent-missing", 1, simpleFlow("missing-parent"));
        ProcessInstance parentInstance = engine.startProcessInstanceById(parent.getId(), "applicant", Dict.create());
        int instanceCount = memory.instances.size();
        int taskCount = memory.tasks.size();
        SubProcessModel model = new SubProcessModel();
        model.setName("sub-node");
        model.setProcessName("missing-child");
        model.setVersion(7);
        Execution execution = new Execution();
        execution.setEngine(engine);
        execution.setProcessInstance(parentInstance);
        execution.setProcessInstanceId(parentInstance.getId());
        execution.setOperator("applicant");
        execution.setArgs(Dict.create().set("f_business", "keep"));

        try {
            new StartSubProcessHandler(model).handle(execution);
            fail("缺失定义应报错");
        } catch (JFlowException e) {
            assertEquals("子流程missing-child定义不存在", e.getMessage());
        }
        assertEquals(instanceCount, memory.instances.size());
        assertEquals(taskCount, memory.tasks.size());
        assertEquals("missing-child#7", memory.lookups.get(memory.lookups.size() - 1));
    }

    // ═══ 结束与回父 ═══

    @Test
    public void test09_endRejectsUnfinishedMajorBeforeCompletingAidant() {
        Fixture f = endFixture();
        ProcessTask major = f.addSynthetic(ProcessTaskTypeEnum.MAJOR);
        ProcessTask aidant = f.addSynthetic(ProcessTaskTypeEnum.SECONDARY);
        long childEndEvents = listener.count(ProcessEventTypeEnum.PROCESS_INSTANCE_END, f.child.getId());

        try {
            new EndProcessHandler(new EndModel()).handle(f.execution);
            fail("存在未完成主办任务时不得结束");
        } catch (JFlowException e) {
            assertEquals("存在未完成的主办任务,请确认.", e.getMessage());
        }
        assertEquals(ProcessTaskStateEnum.DOING.getCode(), memory.tasks.get(major.getId()).getTaskState());
        assertEquals(ProcessTaskStateEnum.DOING.getCode(), memory.tasks.get(aidant.getId()).getTaskState());
        assertEquals(ProcessInstanceStateEnum.DOING.getCode(), memory.instances.get(f.child.getId()).getState());
        assertEquals(0, rows(f.parent.getId(), "final"));
        assertEquals(childEndEvents, listener.count(ProcessEventTypeEnum.PROCESS_INSTANCE_END, f.child.getId()));
    }

    @Test
    public void test10_endCompletesAidantAndResumesParentOnceWithContext() {
        Fixture f = endFixture();
        ProcessTask aidant = f.addSynthetic(ProcessTaskTypeEnum.SECONDARY);
        f.execution.getArgs().set("f_endMarker", "parent-context");

        List<ProcessTask> returned = f.childExecutionTasks();
        assertEquals(1, returned.size());
        assertEquals(f.parent.getId(), returned.get(0).getProcessInstanceId());
        assertEquals("final", returned.get(0).getTaskName());
        assertEquals("父新任务不得挂到跨实例子任务血缘", Long.valueOf(0L), returned.get(0).getTaskParentId());
        assertEquals(ProcessTaskStateEnum.FINISHED.getCode(), memory.tasks.get(aidant.getId()).getTaskState());
        assertEquals(FlowConst.AUTO_ID, memory.tasks.get(aidant.getId()).getOperator());
        assertEquals(ProcessInstanceStateEnum.FINISHED.getCode(), memory.instances.get(f.child.getId()).getState());
        assertEquals(1, rows(f.parent.getId(), "final"));
        assertEquals(1, listener.count(ProcessEventTypeEnum.PROCESS_INSTANCE_END, f.child.getId()));
        assertEquals(1, listener.count(ProcessEventTypeEnum.PROCESS_TASK_END, aidant.getId()));
        Dict parentVars = FlowUtil.variableToDict(returned.get(0).getVariable());
        assertEquals("parent-context", AddSignSupport.plainValue(parentVars.get("f_endMarker")));
    }

    @Test
    public void test11_childRejectAlsoReturnsParentOnce() {
        register("child-reject", 1, childFlow(true, "reviewer"));
        ProcessDefine parent = register("parent-reject", 1,
                parentFlow("child-reject", null, "\"form\":\"wrong-form\""));
        ProcessInstance parentInstance = engine.startProcessInstanceById(parent.getId(), "applicant", Dict.create());
        engine.autoExecuteInitialTasks(parentInstance, Dict.create());
        ProcessInstance child = onlyChild(parentInstance.getId());

        List<ProcessTask> returned = engine.executeAndJumpToEnd(
                doing(child.getId(), "review").get(0).getId(), "reviewer", reject());
        assertEquals(1, returned.size());
        assertEquals(ProcessInstanceStateEnum.REJECT.getCode(), memory.instances.get(child.getId()).getState());
        assertEquals(1, rows(parentInstance.getId(), "final"));
        assertEquals(1, listener.count(ProcessEventTypeEnum.PROCESS_INSTANCE_END, child.getId()));
    }

    // ═══ 驳回边界与回归 ═══

    @Test
    public void test12_canRejectedSkipsSubProcessAndCountersignParent() {
        TaskModel parent = new TaskModel();
        parent.setName("parent");
        parent.setPerformType(ProcessTaskPerformTypeEnum.NORMAL);
        SubProcessModel sub = new SubProcessModel();
        sub.setName("sub");
        TaskModel current = new TaskModel();
        current.setName("current");
        link(parent, sub);
        link(sub, current);
        assertFalse(NodeModel.canRejected(current, parent));

        parent.setPerformType(ProcessTaskPerformTypeEnum.COUNTERSIGN);
        assertFalse("会签父节点不可退", NodeModel.canRejected(current, parent));

        parent.setPerformType(ProcessTaskPerformTypeEnum.NORMAL);
        TaskModel direct = new TaskModel();
        direct.setName("direct");
        link(parent, direct);
        assertTrue("普通直属父节点仍可退", NodeModel.canRejected(direct, parent));
    }

    @Test
    public void test13_autoExecuteInitialTasksAddsRealApplicant() {
        ProcessDefine define = register("top-auto", 1,
                "{\"name\":\"top-auto\",\"displayName\":\"顶层自办\",\"type\":\"approval\",\"nodes\":["
                        + node("start", "snaker:start", "", "开始") + ","
                        + node("apply", "snaker:task", "\"assignee\":\"fixedUser\",\"taskType\":0,\"performType\":0", "申请") + ","
                        + node("review", "snaker:task", "\"assignee\":\"reviewer\",\"taskType\":0,\"performType\":0", "审批") + ","
                        + node("end", "snaker:end", "", "结束")
                        + "],\"edges\":[" + edge("e1", "start", "apply") + ","
                        + edge("e2", "apply", "review") + "," + edge("e3", "review", "end") + "]}");
        ProcessInstance instance = engine.startProcessInstanceById(define.getId(), "applicant", Dict.create());
        engine.autoExecuteInitialTasks(instance, Dict.create());

        ProcessTask apply = row(instance.getId(), "apply");
        assertEquals(ProcessTaskStateEnum.FINISHED.getCode(), apply.getTaskState());
        assertTrue(memory.actorIdsOf(apply.getId()).contains("applicant"));
        assertTrue(memory.actorIdsOf(apply.getId()).contains("fixedUser"));
        assertEquals(1, doingCount(instance.getId(), "review"));
    }

    // ═══ 夹具 ═══

    private SubProcessModel parseSub(String props) {
        String json = "{\"name\":\"parse-sub\",\"displayName\":\"解析\",\"type\":\"approval\",\"nodes\":["
                + node("start", "snaker:start", "", "开始") + ","
                + node("sub-node", "snaker:subProcess", props, "子流程") + ","
                + node("end", "snaker:end", "", "结束")
                + "],\"edges\":[" + edge("e1", "start", "sub-node") + ","
                + edge("e2", "sub-node", "end") + "]}";
        return (SubProcessModel) ModelParser.parse(json.getBytes(StandardCharsets.UTF_8)).getNode("sub-node");
    }

    private String childFlow(boolean withApply, String reviewer) {
        String apply = withApply
                ? node("apply", "snaker:task", "\"assignee\":\"applicant\",\"taskType\":0,\"performType\":0", "申请") + ","
                : "";
        String firstEdge = withApply ? edge("e1", "start", "apply") + "," + edge("e2", "apply", "review")
                : edge("e1", "start", "review");
        return "{\"name\":\"child\",\"displayName\":\"子流程\",\"type\":\"approval\",\"nodes\":["
                + node("start", "snaker:start", "", "开始") + "," + apply
                + node("review", "snaker:task", "\"assignee\":\"" + reviewer + "\",\"taskType\":0,\"performType\":0", "子审批") + ","
                + node("end", "snaker:end", "", "结束")
                + "],\"edges\":[" + firstEdge + "," + edge("e3", "review", "end") + "]}";
    }

    private String parentFlow(String processName, Integer version, String extraProps) {
        return "{\"name\":\"parent\",\"displayName\":\"父流程\",\"type\":\"approval\",\"nodes\":["
                + node("start", "snaker:start", "", "开始") + ","
                + node("apply", "snaker:task", "\"assignee\":\"applicant\",\"taskType\":0,\"performType\":0", "父申请") + ","
                + node("sub-node", "snaker:subProcess", "\"processName\":\"" + processName + "\","
                + (version == null ? "" : "\"version\":" + version + ",") + extraProps, "子流程节点") + ","
                + node("final", "snaker:task", "\"assignee\":\"finalUser\",\"taskType\":0,\"performType\":0", "父终审") + ","
                + node("end", "snaker:end", "", "结束")
                + "],\"edges\":[" + edge("e1", "start", "apply") + ","
                + edge("e2", "apply", "sub-node") + "," + edge("e3", "sub-node", "final") + ","
                + edge("e4", "final", "end") + "]}";
    }

    private String simpleFlow(String name) {
        return "{\"name\":\"" + name + "\",\"displayName\":\"简单流程\",\"type\":\"approval\",\"nodes\":["
                + node("start", "snaker:start", "", "开始") + ","
                + node("apply", "snaker:task", "\"assignee\":\"applicant\",\"taskType\":0,\"performType\":0", "申请") + ","
                + node("end", "snaker:end", "", "结束")
                + "],\"edges\":[" + edge("e1", "start", "apply") + ","
                + edge("e2", "apply", "end") + "]}";
    }

    private static String node(String id, String type, String props, String text) {
        return "{\"id\":\"" + id + "\",\"type\":\"" + type + "\",\"x\":0,\"y\":0,"
                + "\"properties\":{" + props + "},\"text\":{\"value\":\"" + text + "\"}}";
    }

    private static String edge(String id, String from, String to) {
        return "{\"id\":\"" + id + "\",\"type\":\"snaker:transition\",\"sourceNodeId\":\"" + from
                + "\",\"targetNodeId\":\"" + to + "\",\"properties\":{}}";
    }

    private ProcessDefine register(String name, int version, String json) {
        return memory.register(name, version, 1, json);
    }

    private ProcessInstance onlyChild(Long parentId) {
        List<ProcessInstance> children = memory.instances.values().stream()
                .filter(i -> parentId.equals(i.getParentId())).collect(Collectors.toList());
        assertEquals("父实例只能有一个子实例", 1, children.size());
        return children.get(0);
    }

    private List<ProcessTask> doing(Long instanceId, String name) {
        return memory.tasks.values().stream()
                .filter(t -> instanceId.equals(t.getProcessInstanceId()))
                .filter(t -> ProcessTaskStateEnum.DOING.getCode().equals(t.getTaskState()))
                .filter(t -> name.equals(t.getTaskName()))
                .map(Memory::copy).collect(Collectors.toList());
    }

    private int doingCount(Long instanceId, String name) {
        return doing(instanceId, name).size();
    }

    private int rows(Long instanceId, String name) {
        return (int) memory.tasks.values().stream()
                .filter(t -> instanceId.equals(t.getProcessInstanceId()))
                .filter(t -> name.equals(t.getTaskName())).count();
    }

    private ProcessTask row(Long instanceId, String name) {
        List<ProcessTask> rows = memory.tasks.values().stream()
                .filter(t -> instanceId.equals(t.getProcessInstanceId()))
                .filter(t -> name.equals(t.getTaskName()))
                .map(Memory::copy).collect(Collectors.toList());
        assertEquals("任务行数:" + name, 1, rows.size());
        return rows.get(0);
    }

    private String firstActor(ProcessTask task) {
        List<String> actors = memory.actorIdsOf(task.getId());
        return actors.isEmpty() ? null : actors.get(0);
    }

    private Dict agree() {
        return Dict.create().set(FlowConst.SUBMIT_TYPE, ProcessSubmitTypeEnum.AGREE.getCode());
    }

    private Dict reject() {
        return Dict.create().set(FlowConst.SUBMIT_TYPE, ProcessSubmitTypeEnum.REJECT.getCode());
    }

    private Fixture endFixture() {
        register("child-end", 1, childFlow(true, "reviewer"));
        ProcessDefine parent = register("parent-end", 1,
                parentFlow("child-end", null, "\"form\":\"wrong-form\""));
        ProcessInstance parentInstance = engine.startProcessInstanceById(parent.getId(), "applicant", Dict.create());
        ProcessTask parentApply = doing(parentInstance.getId(), "apply").get(0);
        engine.processTaskService().finishProcessTask(parentApply.getId(), "applicant", Dict.create());
        ProcessInstance child = engine.startProcessInstanceById(
                memory.defines.values().stream().filter(d -> "child-end".equals(d.getName())).findFirst().get().getId(),
                "applicant", Dict.create(), parentInstance.getId(), "sub-node");
        ProcessTask childApply = doing(child.getId(), "apply").get(0);
        engine.processTaskService().finishProcessTask(childApply.getId(), FlowConst.AUTO_ID, Dict.create());
        Execution execution = new Execution();
        execution.setEngine(engine);
        execution.setProcessModel(engine.processDefineService().getProcessModel(child.getProcessDefineId()));
        execution.setProcessInstance(child);
        execution.setProcessInstanceId(child.getId());
        execution.setProcessTask(childApply);
        execution.setProcessTaskId(childApply.getId());
        execution.setOperator("reviewer");
        execution.setArgs(Dict.create());
        return new Fixture(parentInstance, child, childApply, execution);
    }

    private static void link(NodeModel from, NodeModel to) {
        TransitionModel transition = new TransitionModel();
        transition.setSource(from);
        transition.setTarget(to);
        transition.setTo(to.getName());
        from.getOutputs().add(transition);
        to.getInputs().add(transition);
    }

    private final class Fixture {
        final ProcessInstance parent;
        final ProcessInstance child;
        final ProcessTask childTask;
        final Execution execution;

        Fixture(ProcessInstance parent, ProcessInstance child, ProcessTask childTask, Execution execution) {
            this.parent = parent;
            this.child = child;
            this.childTask = childTask;
            this.execution = execution;
        }

        ProcessTask addSynthetic(ProcessTaskTypeEnum type) {
            ProcessTask task = new ProcessTask();
            task.setProcessInstanceId(child.getId());
            task.setTaskName("synthetic-" + type.name().toLowerCase());
            task.setDisplayName(task.getTaskName());
            task.setTaskType(type.getCode());
            task.setPerformType(ProcessTaskPerformTypeEnum.NORMAL.getCode());
            task.setTaskState(ProcessTaskStateEnum.DOING.getCode());
            task.setTaskParentId(childTask.getId());
            engine.processTaskService().saveProcessTask(task);
            engine.processTaskService().addTaskActor(task.getId(), Arrays.asList("actor-" + type.name().toLowerCase()));
            return task;
        }

        List<ProcessTask> childExecutionTasks() {
            new EndProcessHandler(new EndModel()).handle(execution);
            return execution.getProcessTaskList();
        }
    }

    private static class RecordingListener implements ProcessEventListener {
        final List<ProcessEvent> events = new ArrayList<>();

        @Override
        public void onEvent(ProcessEvent event) {
            events.add(event);
        }

        long count(ProcessEventTypeEnum type, Long sourceId) {
            return events.stream().filter(e -> e.getEventType() == type && sourceId.equals(e.getSourceId())).count();
        }
    }

    private static class MemoryDefineService extends ProcessDefineServiceImpl {
        MemoryDefineService(ProcessDefineMapper mapper) {
            super((ProcessInstanceMapper) null);
            this.baseMapper = mapper;
        }
    }

    private static class Memory {
        final Map<Long, ProcessTask> tasks = new LinkedHashMap<>();
        final Map<Long, ProcessInstance> instances = new LinkedHashMap<>();
        final Map<Long, ProcessDefine> defines = new LinkedHashMap<>();
        final List<ProcessTaskActor> actors = new ArrayList<>();
        final List<String> lookups = new ArrayList<>();
        long taskSeq = 1000L;
        long instanceSeq = 500L;
        long defineSeq = 10L;
        long actorSeq = 2000L;

        ProcessDefine register(String name, int version, int state, String json) {
            ProcessDefine define = define(name, version, state, json);
            defines.put(define.getId(), define);
            return define;
        }

        private ProcessDefine define(String name, int version, int state, String json) {
            ProcessDefine define = new ProcessDefine();
            define.setId(++defineSeq);
            define.setName(name);
            define.setDisplayName(name);
            define.setType("approval");
            define.setState(state);
            define.setVersion(version);
            define.setContent(json.getBytes(StandardCharsets.UTF_8));
            return define;
        }

        static ProcessTask copy(ProcessTask task) {
            return task == null ? null : BeanUtil.toBean(task, ProcessTask.class);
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
                    .filter(t -> doing == ProcessTaskStateEnum.DOING.getCode().equals(t.getTaskState()))
                    .filter(t -> taskNames == null || taskNames.length == 0 || Arrays.asList(taskNames).contains(t.getTaskName()))
                    .map(Memory::copy).collect(Collectors.toList());
        }

        ProcessTaskService taskService() {
            ProcessTaskMapper taskMapper = (ProcessTaskMapper) proxy(ProcessTaskMapper.class, this::taskMapper);
            ProcessTaskActorMapper actorMapper = (ProcessTaskActorMapper) proxy(ProcessTaskActorMapper.class,
                    this::actorMapper);
            ProcessInstanceMapper instanceMapper = (ProcessInstanceMapper) proxy(ProcessInstanceMapper.class,
                    (p, m, a) -> unsupported(m));
            return new MemoryTaskService(this, taskMapper, actorMapper, instanceMapper);
        }

        Object taskMapper(Object p, Method m, Object[] a) {
            switch(m.getName()) {
                case "insert": {
                    ProcessTask task = (ProcessTask) a[0];
                    if(task.getId() == null) task.setId(++taskSeq);
                    tasks.put(task.getId(), copy(task));
                    return 1;
                }
                case "selectById":
                    return copy(tasks.get(asLong(a[0])));
                case "updateById": {
                    ProcessTask incoming = (ProcessTask) a[0];
                    if(incoming.getId() == null || !tasks.containsKey(incoming.getId())) return 0;
                    mergeIntoStore(incoming);
                    return 1;
                }
                case "update": {
                    ProcessTask incoming = (ProcessTask) a[0];
                    ProcessTask stored = tasks.get(incoming.getId());
                    if(stored == null || !ProcessTaskStateEnum.DOING.getCode().equals(stored.getTaskState())) return 0;
                    mergeIntoStore(incoming);
                    return 1;
                }
                case "selectList":
                    return new ArrayList<ProcessTask>();
                default:
                    return unsupported(m);
            }
        }

        Object actorMapper(Object p, Method m, Object[] a) {
            switch(m.getName()) {
                case "insert":
                    actors.add((ProcessTaskActor) a[0]);
                    return 1;
                case "delete":
                    return 0;
                default:
                    return unsupported(m);
            }
        }

        void mergeIntoStore(ProcessTask incoming) {
            ProcessTask stored = tasks.get(incoming.getId());
            for(java.lang.reflect.Field field : ReflectUtil.getFields(ProcessTask.class)) {
                if(java.lang.reflect.Modifier.isStatic(field.getModifiers())) continue;
                Object value = ReflectUtil.getFieldValue(incoming, field);
                if(value != null) ReflectUtil.setFieldValue(stored, field, value);
            }
        }

        Object define(Object p, Method m, Object[] a) {
            switch(m.getName()) {
                case "getById":
                    return defines.get(asLong(a[0]));
                case "getProcessModel":
                    return processDefineToModel(defines.get(asLong(a[0])));
                case "processDefineToModel":
                    return processDefineToModel((ProcessDefine) a[0]);
                case "getProcessDefineByVersion": {
                    String name = (String) a[0];
                    Integer version = (Integer) a[1];
                    lookups.add(name + "#" + version);
                    return defines.values().stream()
                            .filter(d -> name.equals(d.getName()))
                            .filter(d -> version == null || version.equals(d.getVersion()))
                            .max(Comparator.comparingInt(ProcessDefine::getVersion)
                                    .thenComparingLong(ProcessDefine::getId)).orElse(null);
                }
                default:
                    return unsupported(m);
            }
        }

        private ProcessModel processDefineToModel(ProcessDefine define) {
            return define == null ? null : ModelParser.parse(define.getContent());
        }

        Object instance(Object p, Method m, Object[] a) {
            switch(m.getName()) {
                case "createProcessInstance": {
                    ProcessDefine define = (ProcessDefine) a[0];
                    String operator = (String) a[1];
                    Dict args = (Dict) a[2];
                    FlowUtil.addUserInfoToArgs(operator, args);
                    FlowUtil.addAutoGenTitle(define.getDisplayName(), args);
                    ProcessInstance instance = new ProcessInstance();
                    instance.setId(++instanceSeq);
                    instance.setProcessDefineId(define.getId());
                    instance.setOperator(operator);
                    instance.setState(ProcessInstanceStateEnum.DOING.getCode());
                    instance.setBusinessNo(args.getStr(FlowConst.BUSINESS_NO));
                    instance.setVariable(org.dromara.hutool.json.JSONUtil.toJsonStr(args));
                    if(a.length > 3) {
                        instance.setParentId((Long) a[3]);
                        instance.setParentNodeName((String) a[4]);
                    }
                    instances.put(instance.getId(), instance);
                    return instance;
                }
                case "getById":
                    return instances.get(asLong(a[0]));
                case "addVariable": {
                    ProcessInstance instance = instances.get(asLong(a[0]));
                    Dict merged = FlowUtil.variableToDict(instance.getVariable());
                    merged.putAll((Dict) a[1]);
                    instance.setVariable(org.dromara.hutool.json.JSONUtil.toJsonStr(merged));
                    return null;
                }
                case "removeVariable": {
                    ProcessInstance instance = instances.get(asLong(a[0]));
                    Dict vars = FlowUtil.variableToDict(instance.getVariable());
                    for(Object key : (Object[]) a[1]) vars.remove(key);
                    instance.setVariable(org.dromara.hutool.json.JSONUtil.toJsonStr(vars));
                    return null;
                }
                case "finishProcessInstance":
                    instances.get(asLong(a[0])).setState(ProcessInstanceStateEnum.FINISHED.getCode());
                    return null;
                case "rejectProcessInstance":
                    instances.get(asLong(a[0])).setState(ProcessInstanceStateEnum.REJECT.getCode());
                    return null;
                case "updateProcessInstance":
                case "createCCInstance":
                case "updateCountersignVariable":
                    return null;
                default:
                    return unsupported(m);
            }
        }

        Object userApi(Object p, Method m, Object[] a) {
            String userId = a.length == 0 ? "" : String.valueOf(a[0]);
            switch(m.getName()) {
                case "getRealName": return "用户" + userId;
                case "getDeptId": return "D01";
                case "getDeptName": return "测试部门";
                case "getPostId": return "P01";
                case "getPostName": return "测试岗位";
                default: return unsupported(m);
            }
        }

        private static Long asLong(Object value) {
            return value == null ? null : Long.valueOf(String.valueOf(value));
        }
    }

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

    private static Object proxy(Class<?> iface, InvocationHandler handler) {
        return Proxy.newProxyInstance(iface.getClassLoader(), new Class<?>[]{iface}, handler);
    }

    private static Object unsupported(Method method) {
        throw new UnsupportedOperationException("内存替身未实现该腿，测试不该走到这里：" + method.getName());
    }
}
