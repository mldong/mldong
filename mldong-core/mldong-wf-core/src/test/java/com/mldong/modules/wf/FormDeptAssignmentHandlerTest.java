package com.mldong.modules.wf;

import cn.hutool.core.lang.Dict;
import org.dromara.hutool.extra.spring.SpringUtil;
import com.mldong.modules.sys.api.DeptApi;
import com.mldong.modules.wf.engine.core.Execution;
import com.mldong.modules.wf.engine.model.TaskModel;
import com.mldong.modules.wf.flow.handlers.FormDeptLeaderAssignmentHandler;
import com.mldong.modules.wf.flow.handlers.FormDeptMainLeaderAssignmentHandler;
import com.mldong.modules.wf.flow.handlers.FormFieldAssigneeHandler;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.springframework.context.ConfigurableApplicationContext;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * issues/258「表单指定部门负责人／分管领导」内置引擎验收。
 *
 * <p>夹具：101→leaderA/shared、mainA；102→leaderB/shared、mainB；103→leaderC1/leaderC2、mainA；
 * 0→zeroLeader、zeroMain；104 存在但无领导；998 查询时模拟部门 API 异常。
 * 部门查询按输入顺序记录，重复部门只允许查询一次。</p>
 *
 * @author mldong
 */
public class FormDeptAssignmentHandlerTest {
    private static final Map<Long, Dict> DEPTS = new HashMap<Long, Dict>();
    private static final List<Long> LOOKUPS = new ArrayList<Long>();

    static {
        DEPTS.put(101L, Dict.create().set("leaderIds", " leaderA , shared,leaderA ").set("mainLeaderId", 9001L));
        DEPTS.put(102L, Dict.create().set("leaderIds", "leaderB,shared").set("mainLeaderId", 9002L));
        DEPTS.put(103L, Dict.create().set("leaderIds", "leaderC1,leaderC2").set("mainLeaderId", 9001L));
        DEPTS.put(0L, Dict.create().set("leaderIds", "zeroLeader").set("mainLeaderId", 9000L));
        DEPTS.put(104L, Dict.create());
    }

    @Before
    public void setUp() {
        LOOKUPS.clear();
        final Object deptApi = proxy(DeptApi.class, new InvocationHandler() {
            @Override
            public Object invoke(Object p, java.lang.reflect.Method m, Object[] a) {
                if ("findById".equals(m.getName())) {
                    Long deptId = (Long) a[0];
                    LOOKUPS.add(deptId);
                    if (Long.valueOf(998L).equals(deptId)) {
                        throw new IllegalStateException("simulated dept lookup failure");
                    }
                    return DEPTS.get(deptId);
                }
                return null;
            }
        });
        installDeptApi(deptApi);
    }

    @After
    public void tearDown() {
        new SpringUtil().initialize(null);
    }

    private static void installDeptApi(final Object deptApi) {
        new SpringUtil().initialize((ConfigurableApplicationContext) proxy(ConfigurableApplicationContext.class,
                new InvocationHandler() {
                    @Override
                    public Object invoke(Object p, java.lang.reflect.Method m, Object[] a) {
                        if ("getBean".equals(m.getName()) && a != null && a.length == 1 && a[0] == DeptApi.class) {
                            return deptApi;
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

    private static List<String> leaders(String taskName, Dict args) {
        return new FormDeptLeaderAssignmentHandler().assign(modelOf(taskName), exec(args));
    }

    private static List<String> mainLeaders(String taskName, Dict args) {
        return new FormDeptMainLeaderAssignmentHandler().assign(modelOf(taskName), exec(args));
    }

    @Test
    public void t01_prefixedWinsOverBare() {
        Dict args = Dict.create().set("f_depts", "101").set("depts", "102");
        assertEquals(Arrays.asList("leaderA", "shared"), leaders("depts", args));
    }

    @Test
    public void t02_bareFallbackAndMiss() {
        assertEquals(Arrays.asList("leaderB", "shared"), leaders("depts", Dict.create().set("depts", "102")));
        assertTrue(leaders("depts", Dict.create().set("other", "102")).isEmpty());
    }

    @Test
    public void t03_hashRightHalfBareThenPrefixed() {
        Dict bareFirst = Dict.create().set("deptIds", "101").set("f_deptIds", "102");
        assertEquals(Arrays.asList("leaderA", "shared"), leaders("manager#deptIds", bareFirst));
        assertEquals(Arrays.asList("leaderB", "shared"),
                leaders("manager#deptIds", Dict.create().set("f_deptIds", "102")));
    }

    @Test
    public void t04_hashTierUsesLastHash() {
        assertEquals(Arrays.asList("leaderA", "shared"),
                leaders("a#b#deptIds", Dict.create().set("deptIds", "101")));
    }

    @Test
    public void t05_numberSuffixBasePrefixedThenBare() {
        Dict prefixed = Dict.create().set("f_depts", "101").set("depts", "102");
        assertEquals(Arrays.asList("leaderA", "shared"), leaders("depts_01", prefixed));
        assertEquals(Arrays.asList("leaderA", "shared"), leaders("depts_01", Dict.create().set("depts", "101")));
    }

    @Test
    public void t06_numberSuffixTierMatchesLazyRegexAndGuards() {
        Dict args = Dict.create().set("a_b", "101").set("a", "102");
        assertEquals(Arrays.asList("leaderA", "shared"), leaders("a_b_01", args));
        assertTrue(leaders("_01", Dict.create().set("f_", "101")).isEmpty());
        assertTrue(leaders("depts_01x", Dict.create().set("depts", "101")).isEmpty());
        assertTrue(leaders("manager#", Dict.create().set("f_", "101").set("", "101")).isEmpty());
    }

    @Test
    public void t07_keyExistenceNotTruthiness() {
        Dict args = Dict.create().set("f_depts", null).set("depts", "102");
        assertTrue(leaders("depts", args).isEmpty());
        Dict blank = Dict.create().set("f_depts", "").set("depts", "102");
        assertTrue(leaders("depts", blank).isEmpty());
    }

    @Test
    public void t08_commaStringResolvesAllDepartmentsInOrder() {
        assertEquals(Arrays.asList("leaderA", "shared", "leaderB"),
                leaders("depts", Dict.create().set("depts", "101,102")));
        assertEquals(Arrays.asList(101L, 102L), LOOKUPS);
    }

    @Test
    public void t09_listResolvesAllDepartmentsInOrder() {
        assertEquals(Arrays.asList("leaderA", "shared", "leaderB"),
                leaders("depts", Dict.create().set("depts", Arrays.asList("101", "102"))));
    }

    @Test
    public void t10_arrayResolvesAllDepartmentsInOrder() {
        assertEquals(Arrays.asList("leaderA", "shared", "leaderB"),
                leaders("depts", Dict.create().set("depts", new String[]{"101", "102"})));
    }

    @Test
    public void t11_arrayElementIsNotResplit() {
        assertTrue(leaders("depts", Dict.create().set("depts", Arrays.asList("101,102"))).isEmpty());
        assertTrue(leaders("depts", Dict.create().set("depts", new String[]{"101,102"})).isEmpty());
    }

    @Test
    public void t12_trimAndDropEmptyTokens() {
        assertEquals(Arrays.asList("leaderA", "shared", "leaderB"),
                leaders("depts", Dict.create().set("depts", " , 101, ,102, ")));
        assertEquals(Arrays.asList("leaderA", "shared", "leaderB"), leaders("depts",
                Dict.create().set("depts", Arrays.asList(null, " ", " 101 ", "", "102"))));
    }

    @Test
    public void t13_duplicateDepartmentsAndLeadersAreDeduped() {
        assertEquals(Arrays.asList("leaderA", "shared", "leaderB"),
                leaders("depts", Dict.create().set("depts", "101,102,101")));
        assertEquals(Arrays.asList(101L, 102L), LOOKUPS);
    }

    @Test
    public void t14_zeroDeptIdIsLegal() {
        assertEquals(Arrays.asList("zeroLeader"), leaders("depts", Dict.create().set("depts", 0)));
        assertEquals(Arrays.asList("zeroLeader"), leaders("depts", Dict.create().set("depts", "0")));
        assertEquals(Arrays.asList(0L, 0L), LOOKUPS);
    }

    @Test
    public void t15_mainLeaderVariantMergesAndDedupesInOrder() {
        assertEquals(Arrays.asList("9001", "9002"),
                mainLeaders("depts", Dict.create().set("depts", "101,102,103")));
        assertEquals(Arrays.asList(101L, 102L, 103L), LOOKUPS);
    }

    @Test
    public void t20_invalidDepartmentIsSkipped() {
        assertEquals(Arrays.asList("leaderB", "shared"),
                leaders("depts", Dict.create().set("depts", "ghost,999,102")));
        assertEquals(Arrays.asList(999L, 102L), LOOKUPS);
    }

    @Test
    public void t21_departmentApiFailureIsSkippedWithoutThrowing() {
        assertEquals(Arrays.asList("leaderB", "shared"),
                leaders("depts", Dict.create().set("depts", "998,102")));
        assertEquals(Arrays.asList(998L, 102L), LOOKUPS);
    }

    @Test
    public void t22_emptyNullAndMissingValuesAreEmpty() {
        assertTrue(leaders("depts", Dict.create().set("depts", "")).isEmpty());
        assertTrue(leaders("depts", Dict.create().set("depts", " , ")).isEmpty());
        assertTrue(leaders("depts", Dict.create().set("depts", (Object) null)).isEmpty());
        assertTrue(leaders("depts", Dict.create().set("other", "101")).isEmpty());
        assertTrue(mainLeaders("depts", Dict.create().set("depts", (Object) null)).isEmpty());
    }

    @Test
    public void t23_nullArgsExecutionModelAndBlankNodeAreEmpty() {
        assertTrue(leaders("depts", null).isEmpty());
        assertTrue(new FormDeptLeaderAssignmentHandler().assign(modelOf("depts"), null).isEmpty());
        assertTrue(new FormDeptLeaderAssignmentHandler().assign(null, exec(Dict.create().set("f_", "101"))).isEmpty());
        assertTrue(leaders("", Dict.create().set("f_", "101").set("", "101")).isEmpty());
        assertTrue(mainLeaders("", Dict.create().set("f_", "101").set("", "101")).isEmpty());
    }

    @Test
    public void t24_missingDeptApiIsEmpty() {
        installDeptApi(null);
        assertTrue(leaders("depts", Dict.create().set("depts", "101")).isEmpty());
        assertTrue(mainLeaders("depts", Dict.create().set("depts", "101")).isEmpty());
    }

    @Test
    public void t25_allDepartmentsWithoutLeadersAreEmpty() {
        assertTrue(leaders("depts", Dict.create().set("depts", "104,999")).isEmpty());
        assertTrue(mainLeaders("depts", Dict.create().set("depts", "104,999")).isEmpty());
    }

    @Test
    public void t26_nonScalarValueIsEmpty() {
        assertTrue(leaders("depts", Dict.create().set("depts", new HashMap<Object, Object>())).isEmpty());
    }

    @Test
    public void t27_metadataShape() {
        FormDeptLeaderAssignmentHandler leader = new FormDeptLeaderAssignmentHandler();
        FormDeptMainLeaderAssignmentHandler main = new FormDeptMainLeaderAssignmentHandler();
        assertEquals("表单指定部门负责人", leader.getMessage());
        assertEquals("表单指定部门分管领导", main.getMessage());
        assertEquals(90, leader.getOrder());
        assertEquals(100, main.getOrder());
        assertFalse(leader.getClass().getName().contains("$"));
        assertFalse(main.getClass().getName().contains("$"));
        assertEquals("com.mldong.modules.wf.flow.handlers.FormDeptLeaderAssignmentHandler", leader.getClass().getName());
        assertEquals("com.mldong.modules.wf.flow.handlers.FormDeptMainLeaderAssignmentHandler", main.getClass().getName());
    }

    @Test
    public void rf01_formFieldHandlerKeepsExactAndSuffixOnly() {
        FormFieldAssigneeHandler old = new FormFieldAssigneeHandler();
        assertEquals(Arrays.asList("u1", "u2"), old.assign(modelOf("leader"), exec(Dict.create().set("leader", "u1,u2"))));
        assertEquals(Arrays.asList("u1"), old.assign(modelOf("leader_01"), exec(Dict.create().set("leader", "u1"))));
        assertTrue(old.assign(modelOf("manager#userId"), exec(Dict.create().set("userId", "u1"))).isEmpty());
        assertTrue(old.assign(modelOf("leader"), exec(Dict.create().set("f_leader", "u1"))).isEmpty());
    }
}
