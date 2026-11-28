package com.mldong.modules.wf;

import com.mldong.dict.model.DictItemModel;
import com.mldong.dict.model.DictModel;
import com.mldong.modules.sys.api.DeptApi;
import com.mldong.modules.sys.api.PostApi;
import com.mldong.modules.sys.api.UserApi;
import com.mldong.modules.wf.api.WfUserApi;
import com.mldong.modules.wf.engine.AssignmentHandler;
import com.mldong.modules.wf.engine.cfg.Configuration;
import com.mldong.modules.wf.engine.core.Execution;
import com.mldong.modules.wf.engine.core.ServiceContext;
import com.mldong.modules.wf.engine.model.TaskModel;
import com.mldong.modules.wf.flow.handlers.AssignmentHandlerScanner;
import com.mldong.modules.wf.flow.handlers.FormDeptLeaderAssignmentHandler;
import com.mldong.modules.wf.flow.handlers.FormDeptMainLeaderAssignmentHandler;
import com.mldong.modules.wf.flow.handlers.FormFieldAssigneeHandler;
import com.mldong.modules.wf.flow.handlers.FormPostAssignmentHandler;
import com.mldong.modules.wf.flow.handlers.FormUserDeptLeaderAssignmentHandler;
import com.mldong.modules.wf.flow.handlers.FormUserDeptMainLeaderAssignmentHandler;
import com.mldong.modules.wf.flow.handlers.TaskPostAssigneeHandler;
import com.mldong.modules.wf.flow.handlers.TaskRoleAssigneeHandler;
import cn.hutool.core.lang.Dict;
import org.dromara.hutool.extra.spring.SpringUtil;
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
import static org.junit.Assert.assertTrue;

/**
 * issues/259「任务节点关联岗位／表单指定岗位」内置引擎验收。
 *
 * <p>纯单测夹具：岗位 API、部门 API、用户 API 与 WfUserApi 均走代理，不启动 Spring 容器、
 * 不连数据库。字段四档、编码解析、有序合并、异常隔离、扫描元数据与旧处理类回归分别钉住。</p>
 *
 * @author mldong
 */
public class FormPostAssignmentHandlerTest {
    private static final Map<String, List<String>> POST_MEMBERS = new HashMap<>();
    private static final Map<String, List<Dict>> ROLE_MEMBERS = new HashMap<>();
    private static final Map<String, String> DEPT_OF_USER = new HashMap<>();
    private static final Map<Long, Dict> DEPTS = new HashMap<>();
    private static final List<String> POST_LOOKUPS = new ArrayList<>();
    private static final List<String> ROLE_LOOKUPS = new ArrayList<>();

    static {
        POST_MEMBERS.put("postA", Arrays.asList("userA", "shared"));
        POST_MEMBERS.put("postB", Arrays.asList("userB", "shared"));
        POST_MEMBERS.put("postC", Arrays.asList("userC1", "userC2"));
        POST_MEMBERS.put("postOrder", Arrays.asList("userZ", "userA"));
        POST_MEMBERS.put("0", Collections.singletonList("zeroUser"));
        POST_MEMBERS.put("blankUsers", Arrays.asList(" userA ", "", null, "shared", "userA"));
        POST_MEMBERS.put("zeroUserId", Arrays.asList(" 0 ", "", null, "0"));
        POST_MEMBERS.put("emptyUsers", Collections.emptyList());
        POST_MEMBERS.put("nullUsers", null);

        ROLE_MEMBERS.put("roleA", Arrays.asList(Dict.create().set("id", 801L), Dict.create().set("id", 802L)));
        ROLE_MEMBERS.put("roleB", Collections.singletonList(Dict.create().set("id", 803L)));

        DEPT_OF_USER.put("u1", "101");
        DEPT_OF_USER.put("u2", "102");
        DEPT_OF_USER.put("u3", "103");
        DEPT_OF_USER.put("u4", "104");
        DEPT_OF_USER.put("0", "101");
        DEPTS.put(101L, Dict.create().set("leaderIds", "m101a,m101b").set("mainLeaderId", 1019L));
        DEPTS.put(102L, Dict.create().set("leaderIds", "m102"));
        DEPTS.put(103L, Dict.create());
        DEPTS.put(104L, Dict.create().set("leaderIds", " m1 , m1 ,  "));
    }

    @Before
    public void setUp() {
        POST_LOOKUPS.clear();
        ROLE_LOOKUPS.clear();
        final Object postApi = proxy(PostApi.class, new InvocationHandler() {
            @Override
            public Object invoke(Object p, Method m, Object[] a) {
                if ("findUserIdsByPostCode".equals(m.getName())) {
                    String postCode = (String) a[0];
                    POST_LOOKUPS.add(postCode);
                    if ("broken".equals(postCode)) {
                        throw new IllegalStateException("simulated post lookup failure");
                    }
                    return POST_MEMBERS.get(postCode);
                }
                return null;
            }
        });
        final Object deptApi = proxy(DeptApi.class, new InvocationHandler() {
            @Override
            public Object invoke(Object p, Method m, Object[] a) {
                if ("findById".equals(m.getName())) {
                    return DEPTS.get(a[0]);
                }
                return null;
            }
        });
        final Object userApi = proxy(UserApi.class, new InvocationHandler() {
            @Override
            public Object invoke(Object p, Method m, Object[] a) {
                if ("selectUserListByRoleCode".equals(m.getName())) {
                    String roleCode = (String) a[0];
                    ROLE_LOOKUPS.add(roleCode);
                    return ROLE_MEMBERS.get(roleCode);
                }
                return null;
            }
        });
        installContext(postApi, deptApi, userApi);
        new Configuration();
        ServiceContext.put("wfUserApi", proxy(WfUserApi.class, new InvocationHandler() {
            @Override
            public Object invoke(Object p, Method m, Object[] a) {
                if ("getDeptId".equals(m.getName())) {
                    return DEPT_OF_USER.get(a[0]);
                }
                return null;
            }
        }));
    }

    @After
    public void tearDown() {
        new SpringUtil().initialize(null);
    }

    private static void installContext(final Object postApi, final Object deptApi, final Object userApi) {
        new SpringUtil().initialize((ConfigurableApplicationContext) proxy(ConfigurableApplicationContext.class,
                new InvocationHandler() {
                    @Override
                    public Object invoke(Object p, Method m, Object[] a) {
                        if ("getBean".equals(m.getName()) && a != null && a.length == 1) {
                            if (a[0] == PostApi.class) {
                                if (postApi == null) {
                                    throw new NoSuchBeanDefinitionException(PostApi.class);
                                }
                                return postApi;
                            }
                            if (a[0] == DeptApi.class) {
                                return deptApi;
                            }
                            if (a[0] == UserApi.class) {
                                return userApi;
                            }
                        }
                        return null;
                    }
                }));
    }

    private static Object proxy(Class<?> iface, InvocationHandler handler) {
        return Proxy.newProxyInstance(iface.getClassLoader(), new Class<?>[]{iface}, handler);
    }

    private static Execution exec(Dict args) {
        Execution execution = new Execution();
        execution.setArgs(args);
        return execution;
    }

    private static TaskModel modelOf(String taskName) {
        TaskModel model = new TaskModel();
        model.setName(taskName);
        return model;
    }

    private static List<String> formPost(String taskName, Dict args) {
        return new FormPostAssignmentHandler().assign(modelOf(taskName), exec(args));
    }

    private static List<String> taskPost(String postCode) {
        return new TaskPostAssigneeHandler().assign(modelOf(postCode), null);
    }

    @Test
    public void t01_prefixedWinsOverBare() {
        Dict args = Dict.create().set("f_posts", "postA").set("posts", "postB");
        assertEquals(Arrays.asList("userA", "shared"), formPost("posts", args));
    }

    @Test
    public void t02_bareFallbackAndMiss() {
        assertEquals(Arrays.asList("userB", "shared"), formPost("posts", Dict.create().set("posts", "postB")));
        assertTrue(formPost("posts", Dict.create().set("other", "postB")).isEmpty());
    }

    @Test
    public void t03_hashRightHalfBareThenPrefixedAndLastHashWins() {
        Dict bareFirst = Dict.create().set("postCodes", "postA").set("f_postCodes", "postB");
        assertEquals(Arrays.asList("userA", "shared"), formPost("manager#postCodes", bareFirst));
        assertEquals(Arrays.asList("userB", "shared"),
                formPost("manager#postCodes", Dict.create().set("f_postCodes", "postB")));
        assertEquals(Arrays.asList("userA", "shared"),
                formPost("a#b#postCodes", Dict.create().set("postCodes", "postA")));
    }

    @Test
    public void t04_numberSuffixBasePrefixedThenBareAndLazyRegex() {
        Dict prefixed = Dict.create().set("f_posts", "postA").set("posts", "postB");
        assertEquals(Arrays.asList("userA", "shared"), formPost("posts_01", prefixed));
        assertEquals(Arrays.asList("userA", "shared"), formPost("posts_01", Dict.create().set("posts", "postA")));
        assertEquals(Arrays.asList("userA", "shared"), formPost("a_b_01",
                Dict.create().set("a_b", "postA").set("a", "postB")));
        assertTrue(formPost("_01", Dict.create().set("f_", "postA")).isEmpty());
        assertTrue(formPost("posts_01x", Dict.create().set("posts", "postA")).isEmpty());
        assertTrue(formPost("manager#", Dict.create().set("f_", "postA").set("", "postA")).isEmpty());
    }

    @Test
    public void t05_keyExistenceNotTruthiness() {
        Dict nil = Dict.create().set("f_posts", null).set("posts", "postB");
        assertTrue(formPost("posts", nil).isEmpty());
        Dict blank = Dict.create().set("f_posts", "").set("posts", "postB");
        assertTrue(formPost("posts", blank).isEmpty());
    }

    @Test
    public void t06_commaStringResolvesAllPostsInOrder() {
        assertEquals(Arrays.asList("userA", "shared", "userB"),
                formPost("posts", Dict.create().set("posts", "postA, postB")));
        assertEquals(Arrays.asList("postA", "postB"), POST_LOOKUPS);
    }

    @Test
    public void t07_collectionResolvesAllPostsInOrder() {
        assertEquals(Arrays.asList("userA", "shared", "userB"),
                formPost("posts", Dict.create().set("posts", Arrays.asList("postA", "postB"))));
        assertEquals(Arrays.asList("postA", "postB"), POST_LOOKUPS);
    }

    @Test
    public void t08_arrayResolvesAllPostsInOrder() {
        assertEquals(Arrays.asList("userA", "shared", "userB"),
                formPost("posts", Dict.create().set("posts", new String[]{"postA", "postB"})));
        assertEquals(Arrays.asList("postA", "postB"), POST_LOOKUPS);
    }

    @Test
    public void t09_arrayElementIsNotResplit() {
        assertTrue(formPost("posts", Dict.create().set("posts", Arrays.asList("postA,postB"))).isEmpty());
        assertEquals(Collections.singletonList("postA,postB"), POST_LOOKUPS);
        POST_LOOKUPS.clear();
        assertTrue(formPost("posts", Dict.create().set("posts", new String[]{"postA,postB"})).isEmpty());
        assertEquals(Collections.singletonList("postA,postB"), POST_LOOKUPS);
    }

    @Test
    public void t10_trimAndDropEmptyTokens() {
        assertEquals(Arrays.asList("userA", "shared", "userB"), formPost("posts",
                Dict.create().set("posts", " , postA, ,postB, ")));
        assertEquals(Arrays.asList("postA", "postB"), POST_LOOKUPS);
        POST_LOOKUPS.clear();
        assertEquals(Arrays.asList("userA", "shared", "userB"), formPost("posts",
                Dict.create().set("posts", Arrays.asList(null, " ", " postA ", "", "postB"))));
        assertEquals(Arrays.asList("postA", "postB"), POST_LOOKUPS);
    }

    @Test
    public void t11_duplicatePostsAndUsersAreDedupedInOrder() {
        assertEquals(Arrays.asList("userA", "shared", "userB"),
                formPost("posts", Dict.create().set("posts", "postA,postB,postA")));
        assertEquals(Arrays.asList("postA", "postB"), POST_LOOKUPS);
    }

    @Test
    public void t12_zeroPostCodeIsLegalAsStringAndNumber() {
        assertEquals(Collections.singletonList("zeroUser"), formPost("posts", Dict.create().set("posts", 0)));
        assertEquals(Collections.singletonList("zeroUser"), formPost("posts", Dict.create().set("posts", "0")));
        assertEquals(Collections.singletonList("zeroUser"),
                formPost("posts", Dict.create().set("posts", new long[]{0L})));
        assertEquals(Arrays.asList("0", "0", "0"), POST_LOOKUPS);
    }

    @Test
    public void t13_missingPostApiIsEmptyAndDoesNotThrow() {
        installContext(null, null, null);
        assertTrue(formPost("posts", Dict.create().set("posts", "postA")).isEmpty());
        assertTrue(taskPost("postA").isEmpty());
        assertTrue(POST_LOOKUPS.isEmpty());
    }

    @Test
    public void t14_nullModelExecutionArgsAndBlankNodeAreEmpty() {
        Dict args = Dict.create().set("f_posts", "postA");
        assertTrue(new FormPostAssignmentHandler().assign(null, exec(args)).isEmpty());
        assertTrue(new FormPostAssignmentHandler().assign(modelOf("posts"), null).isEmpty());
        assertTrue(formPost(null, args).isEmpty());
        assertTrue(formPost("", args).isEmpty());
        assertTrue(formPost("posts", null).isEmpty());
        assertTrue(new TaskPostAssigneeHandler().assign(null, null).isEmpty());
        assertTrue(taskPost(null).isEmpty());
        assertTrue(taskPost("").isEmpty());
    }

    @Test
    public void t15_emptyNullMissingAndMemberlessValuesAreEmpty() {
        assertTrue(formPost("posts", Dict.create().set("posts", "")).isEmpty());
        assertTrue(formPost("posts", Dict.create().set("posts", " , ")).isEmpty());
        assertTrue(formPost("posts", Dict.create().set("posts", (Object) null)).isEmpty());
        assertTrue(formPost("posts", Dict.create().set("other", "postA")).isEmpty());
        assertTrue(formPost("posts", Dict.create().set("posts", Collections.emptyList())).isEmpty());
        assertTrue(formPost("posts", Dict.create().set("posts", new String[0])).isEmpty());
        assertTrue(formPost("posts", Dict.create().set("posts", "ghost")).isEmpty());
        assertTrue(formPost("posts", Dict.create().set("posts", "emptyUsers")).isEmpty());
        assertTrue(formPost("posts", Dict.create().set("posts", "nullUsers")).isEmpty());
        assertTrue(taskPost("ghost").isEmpty());
        assertTrue(taskPost("emptyUsers").isEmpty());
    }

    @Test
    public void t16_singlePostFailureIsSkippedAndTaskPostFailureIsEmpty() {
        assertEquals(Arrays.asList("userB", "shared"),
                formPost("posts", Dict.create().set("posts", "broken,postB")));
        assertEquals(Arrays.asList("broken", "postB"), POST_LOOKUPS);
        assertTrue(formPost("posts", Dict.create().set("posts", "broken")).isEmpty());
        assertTrue(taskPost("broken").isEmpty());
    }

    @Test
    public void t17_taskPostUsesNodeCodeAndKeepsApiOrder() {
        assertEquals(Arrays.asList("userZ", "userA"), taskPost("postOrder"));
        assertEquals(Arrays.asList("userC1", "userC2"), taskPost("postC"));
        assertEquals(Collections.singletonList("zeroUser"), taskPost("0"));
        assertTrue(taskPost("ghost").isEmpty());
    }

    @Test
    public void t18_formPostTrimsSkipsBlankAndDedupesUserIds() {
        assertEquals(Arrays.asList("userA", "shared"),
                formPost("posts", Dict.create().set("posts", "blankUsers")));
        assertEquals(Collections.singletonList("0"),
                formPost("posts", Dict.create().set("posts", "zeroUserId")));
    }

    @Test
    public void t19_metadataShape() {
        TaskPostAssigneeHandler task = new TaskPostAssigneeHandler();
        FormPostAssignmentHandler form = new FormPostAssignmentHandler();
        assertEquals("根据任务节点唯一编码关联岗位分配参与者", task.getMessage());
        assertEquals("表单指定岗位分配参与者", form.getMessage());
        assertEquals(65, task.getOrder());
        assertEquals(110, form.getOrder());
        assertFalse(task.getClass().getName().contains("$"));
        assertFalse(form.getClass().getName().contains("$"));
        assertEquals("com.mldong.modules.wf.flow.handlers.TaskPostAssigneeHandler", task.getClass().getName());
        assertEquals("com.mldong.modules.wf.flow.handlers.FormPostAssignmentHandler", form.getClass().getName());
    }

    @Test
    public void t20_scannerRegistersThirteenHandlersWithStableMetadata() throws Exception {
        AssignmentHandlerScanner scanner = new AssignmentHandlerScanner();
        scanner.setResourceLoader(new DefaultResourceLoader());
        Method init = AssignmentHandlerScanner.class.getDeclaredMethod("init");
        init.setAccessible(true);
        init.invoke(scanner);

        Map<String, Integer> actualOrders = new LinkedHashMap<>();
        for (AssignmentHandler handler : scanner.getAssignmentHandlerList()) {
            actualOrders.put(handler.getClass().getSimpleName(), handler.getOrder());
        }
        Map<String, Integer> expectedOrders = new LinkedHashMap<>();
        expectedOrders.put("OperatorAssignmentHandler", -9999);
        expectedOrders.put("ApplicantDeptLeaderAssignmentHandler", 10);
        expectedOrders.put("ApplicantDeptMainLeaderAssignmentHandler", 20);
        expectedOrders.put("DeptLeaderAssignmentHandler", 30);
        expectedOrders.put("DeptMainLeaderAssignmentHandler", 40);
        expectedOrders.put("FormFieldAssigneeHandler", 50);
        expectedOrders.put("TaskRoleAssigneeHandler", 60);
        expectedOrders.put("TaskPostAssigneeHandler", 65);
        expectedOrders.put("FormUserDeptLeaderAssignmentHandler", 70);
        expectedOrders.put("FormUserDeptMainLeaderAssignmentHandler", 80);
        expectedOrders.put("FormDeptLeaderAssignmentHandler", 90);
        expectedOrders.put("FormDeptMainLeaderAssignmentHandler", 100);
        expectedOrders.put("FormPostAssignmentHandler", 110);
        assertEquals(expectedOrders, actualOrders);

        Map<String, String> expectedMessages = new LinkedHashMap<>();
        expectedMessages.put("OperatorAssignmentHandler", "流程发起人");
        expectedMessages.put("ApplicantDeptLeaderAssignmentHandler", "发起人所属部门经理");
        expectedMessages.put("ApplicantDeptMainLeaderAssignmentHandler", "发起人所属部门分管领导");
        expectedMessages.put("DeptLeaderAssignmentHandler", "当前用户所属部门经理");
        expectedMessages.put("DeptMainLeaderAssignmentHandler", "当前用户所属部门分管领导");
        expectedMessages.put("FormFieldAssigneeHandler", "根据表单字段值分配参与者");
        expectedMessages.put("TaskRoleAssigneeHandler", "根据任务节点唯一编码关联角色分配参与者");
        expectedMessages.put("TaskPostAssigneeHandler", "根据任务节点唯一编码关联岗位分配参与者");
        expectedMessages.put("FormUserDeptLeaderAssignmentHandler", "表单指定用户所属部门经理");
        expectedMessages.put("FormUserDeptMainLeaderAssignmentHandler", "表单指定用户所属部门分管领导");
        expectedMessages.put("FormDeptLeaderAssignmentHandler", "表单指定部门负责人");
        expectedMessages.put("FormDeptMainLeaderAssignmentHandler", "表单指定部门分管领导");
        expectedMessages.put("FormPostAssignmentHandler", "表单指定岗位分配参与者");
        for (AssignmentHandler handler : scanner.getAssignmentHandlerList()) {
            assertEquals(expectedMessages.get(handler.getClass().getSimpleName()), handler.getMessage());
        }

        DictModel dict = scanner.getDictModel();
        assertEquals("wf_assignment_handler", dict.getDictKey());
        Map<String, String> items = new HashMap<>();
        for (DictItemModel item : dict.getItems()) {
            items.put((String) item.getDictItemValue(), item.getName());
            assertEquals(item.getDictItemValue(), item.getDictItemKey());
        }
        assertEquals("根据任务节点唯一编码关联岗位分配参与者",
                items.get("com.mldong.modules.wf.flow.handlers.TaskPostAssigneeHandler"));
        assertEquals("表单指定岗位分配参与者",
                items.get("com.mldong.modules.wf.flow.handlers.FormPostAssignmentHandler"));
    }

    @Test
    public void rf01_formFieldHandlerKeepsExactAndSuffixOnly() {
        FormFieldAssigneeHandler old = new FormFieldAssigneeHandler();
        assertEquals(Arrays.asList("u1", "u2"), old.assign(modelOf("leader"), exec(Dict.create().set("leader", "u1,u2"))));
        assertEquals(Arrays.asList("u1"), old.assign(modelOf("leader_01"), exec(Dict.create().set("leader", "u1"))));
        assertTrue(old.assign(modelOf("manager#userId"), exec(Dict.create().set("userId", "u1"))).isEmpty());
        assertTrue(old.assign(modelOf("leader"), exec(Dict.create().set("f_leader", "u1"))).isEmpty());
    }

    @Test
    public void rf02_formUserHandlersKeepFirstUserIdAndFourTierLookup() {
        FormUserDeptLeaderAssignmentHandler leader = new FormUserDeptLeaderAssignmentHandler();
        FormUserDeptMainLeaderAssignmentHandler main = new FormUserDeptMainLeaderAssignmentHandler();
        assertEquals(Collections.singletonList("m102"), leader.assign(modelOf("leader"),
                exec(Dict.create().set("f_leader", "u2,u1"))));
        assertEquals(Collections.singletonList("1019"), main.assign(modelOf("manager#userId"),
                exec(Dict.create().set("userId", "u1"))));
        assertEquals(Collections.singletonList("m102"), leader.assign(modelOf("manager_01"),
                exec(Dict.create().set("f_manager", "u2"))));
    }

    @Test
    public void rf03_formDeptHandlersKeepOrderedMultiDeptMerge() {
        assertEquals(Arrays.asList("m101a", "m101b", "m102"), new FormDeptLeaderAssignmentHandler()
                .assign(modelOf("depts"), exec(Dict.create().set("f_depts", "101,102"))));
        assertEquals(Collections.singletonList("1019"), new FormDeptMainLeaderAssignmentHandler()
                .assign(modelOf("depts"), exec(Dict.create().set("depts", "101,102,103"))));
    }

    @Test
    public void rf04_taskRoleHandlerKeepsRoleApiLookup() {
        assertEquals(Arrays.asList("801", "802"), new TaskRoleAssigneeHandler()
                .assign(modelOf("roleA"), null));
        assertEquals(Collections.singletonList("roleA"), ROLE_LOOKUPS);
    }
}
