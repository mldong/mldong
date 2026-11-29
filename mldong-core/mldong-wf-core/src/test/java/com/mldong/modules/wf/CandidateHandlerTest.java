package com.mldong.modules.wf;

import cn.hutool.core.lang.Dict;
import org.dromara.hutool.extra.spring.SpringUtil;
import com.mldong.dict.model.DictItemModel;
import com.mldong.dict.model.DictModel;
import com.mldong.modules.sys.api.DeptApi;
import com.mldong.modules.sys.api.PostApi;
import com.mldong.modules.sys.api.UserApi;
import com.mldong.modules.wf.engine.CandidateHandler;
import com.mldong.modules.wf.engine.cfg.Configuration;
import com.mldong.modules.wf.engine.core.Execution;
import com.mldong.modules.wf.engine.core.ServiceContext;
import com.mldong.modules.wf.engine.core.TaskActorSupport;
import com.mldong.modules.wf.engine.model.ForkModel;
import com.mldong.modules.wf.engine.model.JoinModel;
import com.mldong.modules.wf.engine.model.ProcessModel;
import com.mldong.modules.wf.engine.model.TaskModel;
import com.mldong.modules.wf.engine.model.TransitionModel;
import com.mldong.modules.wf.engine.model.logicflow.LfNode;
import com.mldong.modules.wf.engine.parser.impl.TaskParser;
import com.mldong.modules.wf.entity.Candidate;
import com.mldong.modules.wf.entity.ProcessInstance;
import com.mldong.modules.wf.enums.FlowConst;
import com.mldong.modules.wf.flow.handlers.CandidateHandlerScanner;
import com.mldong.modules.wf.flow.handlers.CandidateSupport;
import com.mldong.modules.wf.flow.handlers.DeptLeaderCandidateHandler;
import com.mldong.modules.wf.flow.handlers.DeptMainLeaderCandidateHandler;
import com.mldong.modules.wf.flow.handlers.FormFieldCandidateHandler;
import com.mldong.modules.wf.flow.handlers.GlobalCandidateHandler;
import com.mldong.modules.wf.flow.handlers.OperatorAssignmentHandler;
import com.mldong.modules.wf.flow.handlers.PostCandidateHandler;
import com.mldong.modules.wf.flow.handlers.SameAsAssigneeCandidateHandler;
import com.mldong.web.LoginUserHolder;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.springframework.beans.factory.NoSuchBeanDefinitionException;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.core.io.DefaultResourceLoader;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

/**
 * issues/260 boot3 内置候选人处理类验收。
 *
 * <p>纯单测夹具：岗位、部门、角色 API 均走代理，不启动 Spring 容器、不连数据库。</p>
 *
 * @author mldong
 */
public class CandidateHandlerTest {
    private static final Map<String, List<String>> POST_MEMBERS = new HashMap<>();
    private static final Map<Long, Dict> DEPTS = new HashMap<>();
    private static final Map<String, List<Dict>> ROLE_MEMBERS = new HashMap<>();
    private static final List<String> POST_LOOKUPS = new ArrayList<>();
    private static final List<Long> DEPT_LOOKUPS = new ArrayList<>();
    private static final List<String> ROLE_LOOKUPS = new ArrayList<>();

    static {
        POST_MEMBERS.put("P1", Arrays.asList("post1", "shared"));
        POST_MEMBERS.put("P2", Arrays.asList("shared", "post2"));
        POST_MEMBERS.put("P3", Arrays.asList(" post3 ", "", null, "post3"));
        POST_MEMBERS.put("0", Collections.singletonList("zeroPostUser"));
        POST_MEMBERS.put("empty", Collections.emptyList());
        POST_MEMBERS.put("null", null);

        DEPTS.put(101L, Dict.create().set("leaderIds", "leader1,shared,leader1").set("mainLeaderId", 9001L));
        DEPTS.put(102L, Dict.create().set("leaderIds", "shared,leader2").set("mainLeaderId", 9002L));
        DEPTS.put(103L, Dict.create().set("leaderIds", Arrays.asList("leader3", "shared")).set("mainLeaderId", 9001L));
        DEPTS.put(0L, Dict.create().set("leaderIds", "zeroLeader").set("mainLeaderId", 9000L));
        DEPTS.put(104L, Dict.create());

        ROLE_MEMBERS.put("R1", Arrays.asList(Dict.create().set("id", 801L), Dict.create().set("id", 802L)));
        ROLE_MEMBERS.put("R2", Arrays.asList(Dict.create().set("id", "802"), Dict.create().set("id", 803L)));
    }

    private UserApi userApi;

    @Before
    public void setUp() {
        POST_LOOKUPS.clear();
        DEPT_LOOKUPS.clear();
        ROLE_LOOKUPS.clear();
        new Configuration();
        PostApi postApi = proxy(PostApi.class, (p, m, a) -> {
            if ("findUserIdsByPostCode".equals(m.getName())) {
                String code = (String) a[0];
                POST_LOOKUPS.add(code);
                if ("BAD".equals(code)) {
                    throw new IllegalStateException("simulated post failure");
                }
                return POST_MEMBERS.get(code);
            }
            return null;
        });
        DeptApi deptApi = proxy(DeptApi.class, (p, m, a) -> {
            if ("findById".equals(m.getName())) {
                Long id = (Long) a[0];
                DEPT_LOOKUPS.add(id);
                if (Long.valueOf(998L).equals(id)) {
                    throw new IllegalStateException("simulated dept failure");
                }
                return DEPTS.get(id);
            }
            return null;
        });
        userApi = proxy(UserApi.class, (p, m, a) -> {
            if ("selectUserListByRoleCode".equals(m.getName())) {
                String code = (String) a[0];
                ROLE_LOOKUPS.add(code);
                if ("BAD".equals(code)) {
                    throw new IllegalStateException("simulated role failure");
                }
                return ROLE_MEMBERS.get(code);
            }
            return null;
        });
        installContext(postApi, deptApi, userApi);
        ServiceContext.put("globalCandidateHandler", new GlobalCandidateHandler(userApi));
    }

    @After
    public void tearDown() {
        new SpringUtil().initialize(null);
        LoginUserHolder.remove();
    }

    @Test
    public void t01_globalMergesUsersAndRolesWithOrderedDedup() {
        TaskModel model = model("review");
        model.setCandidateUsers(" u1, u2,u1,0, ");
        model.setCandidateGroups("R1,R2,BAD");
        assertEquals(Arrays.asList("u1", "u2", "0", "801", "802", "803"),
                ids(new GlobalCandidateHandler().handle(model)));
        assertEquals(Arrays.asList("R1", "R2", "BAD"), ROLE_LOOKUPS);
    }

    @Test
    public void t02_globalMissingProviderAndEmptyValuesAreSafe() {
        installContext(null, null, null);
        TaskModel model = model("review");
        model.setCandidateGroups("R1");
        assertTrue(new GlobalCandidateHandler().handle(model).isEmpty());
        model.setCandidateUsers("0,u1");
        assertEquals(Arrays.asList("0", "u1"), ids(new GlobalCandidateHandler().handle(model)));
        assertTrue(new GlobalCandidateHandler().handle(null).isEmpty());
    }

    @Test
    public void t03_postMergesArraysSkipsFailureAndDeduplicates() {
        TaskModel model = model("review");
        model.setCandidatePosts(new String[]{"P1", "P2", "P1", "BAD", "P3"});
        assertEquals(Arrays.asList("post1", "shared", "post2", "post3"),
                ids(new PostCandidateHandler().handle(model)));
        assertEquals(Arrays.asList("P1", "P2", "BAD", "P3"), POST_LOOKUPS);
        assertEquals(120, new PostCandidateHandler().getOrder());
        assertEquals("指定岗位候选人", new PostCandidateHandler().getMessage());
    }

    @Test
    public void t04_postZeroEmptyAndMissingProvider() {
        TaskModel model = model("review");
        model.setCandidatePosts(0);
        assertEquals(Collections.singletonList("zeroPostUser"), ids(new PostCandidateHandler().handle(model)));
        model.setCandidatePosts(" , ");
        assertTrue(new PostCandidateHandler().handle(model).isEmpty());
        model.setCandidatePosts(Arrays.asList("P1, P2", "P3"));
        assertEquals(Collections.singletonList("post3"), ids(new PostCandidateHandler().handle(model)));
        installContext(null, null, null);
        model.setCandidatePosts("P1");
        assertTrue(new PostCandidateHandler().handle(model).isEmpty());
    }

    @Test
    public void t05_departmentHandlersRespectLeaderTypeAndIsolateFailures() {
        TaskModel model = model("review");
        model.setCandidateDeptIds(new Long[]{101L, 102L, 998L, 101L, 103L});
        assertEquals(Arrays.asList("leader1", "shared", "leader2", "leader3"),
                ids(new DeptLeaderCandidateHandler().handle(model)));
        assertEquals(Arrays.asList(101L, 102L, 998L, 103L), DEPT_LOOKUPS);
        DEPT_LOOKUPS.clear();
        assertEquals(Arrays.asList("9001", "9002"),
                ids(new DeptMainLeaderCandidateHandler().handle(model)));
        assertEquals(Arrays.asList(101L, 102L, 998L, 103L), DEPT_LOOKUPS);
        assertEquals(130, new DeptLeaderCandidateHandler().getOrder());
        assertEquals(140, new DeptMainLeaderCandidateHandler().getOrder());
    }

    @Test
    public void t06_departmentZeroInvalidEmptyAndMissingProvider() {
        TaskModel model = model("review");
        model.setCandidateDeptIds("0,bad,104,999");
        assertEquals(Collections.singletonList("zeroLeader"), ids(new DeptLeaderCandidateHandler().handle(model)));
        model.setCandidateDeptIds(Collections.emptyList());
        assertTrue(new DeptLeaderCandidateHandler().handle(model).isEmpty());
        installContext(null, null, null);
        model.setCandidateDeptIds("101");
        assertTrue(new DeptLeaderCandidateHandler().handle(model).isEmpty());
        assertTrue(new DeptMainLeaderCandidateHandler().handle(model).isEmpty());
    }

    @Test
    public void t07_formFieldFourTierPriorityAndKeyExistence() {
        TaskModel model = model("task_01");
        assertEquals(Arrays.asList("u1", "u2"), ids(form(model, Dict.create()
                .set("f_task_01", "u1,u2").set("task_01", "wrong")
                .set("f_task", "wrong2").set("task", "wrong3"))));
        assertEquals(Collections.singletonList("u3"), ids(form(model("review"),
                Dict.create().set("review", "u3"))));
        assertEquals(Collections.singletonList("u4"), ids(form(model("a#b#approver"),
                Dict.create().set("approver", "u4").set("f_approver", "wrong"))));
        assertEquals(Collections.singletonList("u5"), ids(form(model("manager#approver"),
                Dict.create().set("f_approver", "u5"))));
        assertEquals(Collections.singletonList("u6"), ids(form(model("a_b_01"),
                Dict.create().set("f_a_b", "u6").set("a_b", "wrong").set("a", "wrong2"))));
        assertTrue(form(model("review"), Dict.create().set("f_review", null).set("review", "wrong")).isEmpty());
        assertTrue(form(model("_01"), Dict.create().set("f_", "wrong")).isEmpty());
    }

    @Test
    public void t08_formFieldSplitRulesKeepZeroAndDoNotResplitArrayElements() {
        assertEquals(Arrays.asList("u1", "u2", "0"), ids(form(model("review"),
                Dict.create().set("f_review", " u1,u2, ,u1,0 "))));
        assertEquals(Arrays.asList("u1,u2", "u3"), ids(form(model("review"),
                Dict.create().set("f_review", Arrays.asList("u1,u2", " u3 ")))));
        assertEquals(Arrays.asList("u1,u2", "u3"), ids(form(model("review"),
                Dict.create().set("f_review", new String[]{"u1,u2", "u3"}))));
        assertEquals(Arrays.asList("0", "1"), ids(form(model("review"),
                Dict.create().set("f_review", new long[]{0L, 1L, 0L}))));
        assertTrue(new FormFieldCandidateHandler().handle(model("review")).isEmpty());
        assertTrue(new FormFieldCandidateHandler().handle(null, execution(Dict.create())).isEmpty());
    }

    @Test
    public void t09_sameAsAssigneeUsesDefaultResolutionAndIgnoresNextNodeOperator() {
        TaskModel model = model("review");
        model.setAssignee("applicant,leader,fixed");
        Execution execution = execution(Dict.create()
                .set(FlowConst.NEXT_NODE_OPERATOR, "wrong")
                .set("leader", "u2"));
        assertEquals(Arrays.asList("applicant1", "u2", "fixed"),
                ids(new SameAsAssigneeCandidateHandler().handle(model, execution)));
        assertEquals(Arrays.asList("wrong"), TaskActorSupport.resolveActors(model, execution));
        execution.getArgs().set(FlowConst.NEXT_NODE_OPERATOR, 0);
        assertEquals(Collections.singletonList("0"), TaskActorSupport.resolveActors(model, execution));
        execution.getArgs().set(FlowConst.NEXT_NODE_OPERATOR, new String[]{"0", " u1 ", "0"});
        assertEquals(Arrays.asList("0", "u1"), TaskActorSupport.resolveActors(model, execution));
        execution.getArgs().set(FlowConst.NEXT_NODE_OPERATOR, "wrong");

        model.setAssignee(null);
        model.setAssignmentHandler(OperatorAssignmentHandler.class.getName());
        assertEquals(Collections.singletonList("applicant1"),
                ids(new SameAsAssigneeCandidateHandler().handle(model, execution)));
        model.setAssignee("fixedOnly");
        assertEquals(Collections.singletonList("fixedOnly"),
                ids(new SameAsAssigneeCandidateHandler().handle(model, execution)));
        model.setAssignee(null);
        model.setAssignmentHandler(null);
        assertTrue(new SameAsAssigneeCandidateHandler().handle(model, execution).isEmpty());
        assertEquals(150, new SameAsAssigneeCandidateHandler().getOrder());
    }

    @Test
    public void t10_legacyCandidateHandlerStillRunsThroughContextOverload() {
        CandidateHandler legacy = new CandidateHandler() {
            @Override
            public List<Candidate> handle(TaskModel model) {
                return Collections.singletonList(Candidate.builder().userId("legacy").build());
            }
        };
        ServiceContext.put("legacyCandidateHandler", legacy);
        TaskModel model = model("review");
        assertEquals(Collections.singletonList("legacy"), ids(new ProcessModel().getCandidates(model)));
    }

    @Test
    public void t11_processModelUnionsGlobalNodeAndInlineSources() {
        TaskModel model = model("review");
        model.setCandidateHandler(PostCandidateHandler.class.getName());
        model.setCandidateUsers("u1");
        model.setCandidateGroups("R1");
        model.setCandidatePosts("P1,P2");
        assertEquals(Arrays.asList("u1", "801", "802", "post1", "shared", "post2"),
                ids(new ProcessModel().getCandidates(model, execution(Dict.create()))));
    }

    @Test
    public void t12_processModelSetsTargetNodeAndRestoresExecution() {
        TaskModel target = model("review");
        TaskModel other = model("other");
        Execution execution = execution(Dict.create().set("f_review", "u1"));
        execution.setNodeModel(other);
        ServiceContext.put("contextCapture", new CandidateHandler() {
            @Override
            public List<Candidate> handle(TaskModel model) {
                return Collections.emptyList();
            }

            @Override
            public List<Candidate> handle(TaskModel model, Execution context) {
                assertSame(target, context.getNodeModel());
                assertEquals("u1", context.getArgs().getStr("f_review"));
                return Collections.emptyList();
            }
        });
        new ProcessModel().getCandidates(target, execution);
        assertSame(other, execution.getNodeModel());
    }

    @Test
    public void t13_nextTaskTraversalStillPassesForkAndJoin() {
        TaskModel current = model("apply");
        ForkModel fork = new ForkModel();
        fork.setName("fork");
        JoinModel join = new JoinModel();
        join.setName("join");
        TaskModel next = model("review");
        connect(current, fork);
        connect(fork, join);
        connect(join, next);
        ProcessModel processModel = new ProcessModel();
        processModel.getNodes().addAll(Arrays.asList(current, fork, join, next));
        assertEquals(Collections.singletonList(next), processModel.getNextTaskModels("apply"));
    }

    @Test
    public void t14_taskParserReadsNewCandidateSourcesFromPropertiesAndField() {
        LfNode node = new LfNode();
        node.setId("review");
        node.setProperties(Dict.create()
                .set("candidatePosts", Arrays.asList("P1", "P2"))
                .set("candidateDeptIds", "101,102")
                .set("candidateUsers", Arrays.asList("u1", "u2"))
                .set("candidateGroups", Arrays.asList("R1"))
                .set("field", Dict.create().set("candidatePosts", "wrong").set("candidateDeptIds", "wrong")));
        TaskParser parser = new TaskParser();
        parser.parse(node, Collections.emptyList());
        TaskModel model = (TaskModel) parser.getModel();
        assertEquals(Arrays.asList("P1", "P2"), model.getCandidatePosts());
        assertEquals("101,102", model.getCandidateDeptIds());
        assertEquals(Arrays.asList("u1", "u2", "801", "802"),
                ids(new GlobalCandidateHandler().handle(model)));

        node.setProperties(Dict.create().set("field", Dict.create()
                .set("candidatePosts", new String[]{"P3"}).set("candidateDeptIds", Arrays.asList(103L, 104L))
                .set("candidateUsers", new String[]{"u3", "u4"}).set("candidateGroups", "R2")));
        parser.parse(node, Collections.emptyList());
        model = (TaskModel) parser.getModel();
        assertEquals(Arrays.asList("P3"), CandidateSupport.splitValues(model.getCandidatePosts()));
        assertEquals(Arrays.asList(103L, 104L), model.getCandidateDeptIds());
        assertEquals(Arrays.asList("u3", "u4", "802", "803"),
                ids(new GlobalCandidateHandler().handle(model)));
    }

    @Test
    public void t15_candidateSourceDetectionDistinguishesEmptyCollectionsAndZero() {
        TaskModel model = model("review");
        assertFalse(CandidateSupport.hasCandidateSource(model));
        model.setCandidateUsers(" ");
        model.setCandidatePosts(Collections.singletonList(" "));
        model.setCandidateDeptIds(new String[0]);
        assertFalse(CandidateSupport.hasCandidateSource(model));
        model.setCandidatePosts(0);
        assertTrue(CandidateSupport.hasCandidateSource(model));
        model.setCandidatePosts(null);
        model.setCandidateDeptIds("0");
        assertTrue(CandidateSupport.hasCandidateSource(model));
        model.setCandidateDeptIds(null);
        model.setCandidateHandler(GlobalCandidateHandler.class.getName());
        assertTrue(CandidateSupport.hasCandidateSource(model));
    }

    @Test
    public void t16_scannerRegistersSixLoadableHandlersAndDictionary() throws Exception {
        CandidateHandlerScanner scanner = new CandidateHandlerScanner();
        scanner.setResourceLoader(new DefaultResourceLoader());
        Method init = CandidateHandlerScanner.class.getDeclaredMethod("init");
        init.setAccessible(true);
        init.invoke(scanner);

        List<String> expectedNames = Arrays.asList(
                GlobalCandidateHandler.class.getName(),
                PostCandidateHandler.class.getName(),
                DeptLeaderCandidateHandler.class.getName(),
                DeptMainLeaderCandidateHandler.class.getName(),
                SameAsAssigneeCandidateHandler.class.getName(),
                FormFieldCandidateHandler.class.getName());
        List<String> actualNames = new ArrayList<>();
        Map<String, Integer> orders = new LinkedHashMap<>();
        for (CandidateHandler handler : scanner.getCandidateHandlerList()) {
            actualNames.add(handler.getClass().getName());
            orders.put(handler.getClass().getName(), handler.getOrder());
            assertTrue(Class.forName(handler.getClass().getName()).newInstance() instanceof CandidateHandler);
        }
        assertEquals(expectedNames, actualNames);
        assertEquals(Arrays.asList(-9999, 120, 130, 140, 150, 160),
                new ArrayList<>(orders.values()));

        DictModel dict = scanner.getDictModel();
        assertEquals("wf_candidate_handler", dict.getDictKey());
        assertEquals(Integer.valueOf(DictModel.DATA_TYPE_STRING), dict.getDataType());
        assertEquals(expectedNames.size(), dict.getItems().size());
        Map<String, String> labels = new LinkedHashMap<>();
        for (DictItemModel item : dict.getItems()) {
            labels.put((String) item.getDictItemValue(), item.getName());
            assertEquals(item.getDictItemValue(), item.getDictItemKey());
        }
        assertEquals("指定用户和角色候选人", labels.get(GlobalCandidateHandler.class.getName()));
        assertEquals("表单字段候选人", labels.get(FormFieldCandidateHandler.class.getName()));
        assertSame(dict, scanner.getByDictKey(Dict.create().set("dictType", "wf_candidate_handler")));
    }

    private static TaskModel model(String name) {
        TaskModel model = new TaskModel();
        model.setName(name);
        return model;
    }

    private static Execution execution(Dict args) {
        ProcessInstance instance = new ProcessInstance();
        instance.setOperator("applicant1");
        Execution execution = new Execution();
        execution.setProcessInstance(instance);
        execution.setArgs(args);
        execution.setOperator("operator1");
        return execution;
    }

    private static List<Candidate> form(TaskModel model, Dict args) {
        return new FormFieldCandidateHandler().handle(model, execution(args));
    }

    private static List<String> ids(List<Candidate> candidates) {
        List<String> result = new ArrayList<>();
        for (Candidate candidate : candidates) {
            result.add(candidate.getUserId());
        }
        return result;
    }

    private static void connect(com.mldong.modules.wf.engine.model.NodeModel source,
                                com.mldong.modules.wf.engine.model.NodeModel target) {
        TransitionModel transition = new TransitionModel();
        transition.setSource(source);
        transition.setTarget(target);
        transition.setTo(target.getName());
        source.getOutputs().add(transition);
    }

    private static void installContext(PostApi postApi, DeptApi deptApi, UserApi userApi) {
        new SpringUtil().initialize((ConfigurableApplicationContext) proxy(ConfigurableApplicationContext.class,
                (p, m, a) -> {
                    if ("getBean".equals(m.getName()) && a != null && a.length == 1) {
                        if (a[0] == PostApi.class) {
                            if (postApi == null) throw new NoSuchBeanDefinitionException(PostApi.class);
                            return postApi;
                        }
                        if (a[0] == DeptApi.class) {
                            if (deptApi == null) throw new NoSuchBeanDefinitionException(DeptApi.class);
                            return deptApi;
                        }
                        if (a[0] == UserApi.class) {
                            if (userApi == null) throw new NoSuchBeanDefinitionException(UserApi.class);
                            return userApi;
                        }
                    }
                    return null;
                }));
    }

    private static <T> T proxy(Class<T> type, InvocationHandler handler) {
        return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type}, handler));
    }
}
