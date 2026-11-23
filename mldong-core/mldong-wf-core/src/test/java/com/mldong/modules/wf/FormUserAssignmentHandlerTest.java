package com.mldong.modules.wf;

import cn.hutool.core.lang.Dict;
import org.dromara.hutool.extra.spring.SpringUtil;
import com.mldong.modules.sys.api.DeptApi;
import com.mldong.modules.wf.api.WfUserApi;
import com.mldong.modules.wf.engine.cfg.Configuration;
import com.mldong.modules.wf.engine.core.Execution;
import com.mldong.modules.wf.engine.core.ServiceContext;
import com.mldong.modules.wf.engine.model.TaskModel;
import com.mldong.modules.wf.flow.handlers.FormFieldAssigneeHandler;
import com.mldong.modules.wf.flow.handlers.FormUserDeptLeaderAssignmentHandler;
import com.mldong.modules.wf.flow.handlers.FormUserDeptMainLeaderAssignmentHandler;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.springframework.context.ConfigurableApplicationContext;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * 「表单指定用户所属部门经理／分管领导」内置引擎验收（八语言契约 §3.2 四档并集 ／ §3.3 取人链 ／ §3.4 失败语义）。
 *
 * <p>夹具形状：四枚用户各钉一枚部门，部门读数唯一 ⇒ 命中哪一档一目了然。
 * u1→101（经理 m101a,m101b／分管 1019）；u2→102（经理 m102／分管未配）；u3→103（部门存在但两个键都没配）；
 * u4→104（经理串带空白与重复，验 §3.3 第 4 条）；"0"→101（零号 id 合法）；
 * nodept→空部门串（用户存在但无部门）；ghost 不在表里（用户不存在）。</p>
 *
 * <p>取数走替身：{@code WfUserApi} 经 ServiceContext 注册（内置侧既有惯例），
 * {@code DeptApi} 经 hutool6 SpringUtil 的注入口（boot3 侧是 {@code initialize(ConfigurableApplicationContext)}，
 * 与 AidantTest 同形）。纯字段解析档不起任何引擎链，既有 7 支处理类的行为由 {@code rf01} 一组回归钉子钉住。</p>
 *
 * @author mldong
 */
public class FormUserAssignmentHandlerTest {

    private static final Map<String, String> DEPT_OF_USER = new HashMap<String, String>();
    private static final Map<Long, Dict> DEPTS = new HashMap<Long, Dict>();

    static {
        DEPT_OF_USER.put("u1", "101");
        DEPT_OF_USER.put("u2", "102");
        DEPT_OF_USER.put("u3", "103");
        DEPT_OF_USER.put("u4", "104");
        DEPT_OF_USER.put("0", "101");
        DEPT_OF_USER.put("nodept", "");
        DEPTS.put(101L, Dict.create().set("leaderIds", "m101a,m101b").set("mainLeaderId", 1019L));
        DEPTS.put(102L, Dict.create().set("leaderIds", "m102"));
        DEPTS.put(103L, Dict.create());
        DEPTS.put(104L, Dict.create().set("leaderIds", " m1 , m1 ,  "));
    }

    @Before
    public void setUp() {
        new Configuration();
        ServiceContext.put("wfUserApi", proxy(WfUserApi.class, new InvocationHandler() {
            @Override
            public Object invoke(Object p, java.lang.reflect.Method m, Object[] a) {
                if ("getDeptId".equals(m.getName())) {
                    return DEPT_OF_USER.get((String) a[0]);
                }
                return null;
            }
        }));
        final Object deptApi = proxy(DeptApi.class, new InvocationHandler() {
            @Override
            public Object invoke(Object p, java.lang.reflect.Method m, Object[] a) {
                if ("findById".equals(m.getName())) {
                    return DEPTS.get(a[0]);
                }
                return null;
            }
        });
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

    @After
    public void tearDown() {
        new SpringUtil().initialize(null);
    }

    // ═══ 夹具 ═══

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
        return new FormUserDeptLeaderAssignmentHandler().assign(modelOf(taskName), exec(args));
    }

    private static List<String> mainLeaders(String taskName, Dict args) {
        return new FormUserDeptMainLeaderAssignmentHandler().assign(modelOf(taskName), exec(args));
    }

    // ═══ 正向：四档并集（顺序即优先级）═══

    @Test
    public void t01_tier1_prefixedWinsOverBare() {
        Dict args = Dict.create().set("f_leader", "u1").set("leader", "u2");
        assertEquals(Arrays.asList("m101a", "m101b"), leaders("leader", args));
    }

    @Test
    public void t02_tier2_bareFallback() {
        Dict args = Dict.create().set("leader", "u2");
        assertEquals(Arrays.asList("m102"), leaders("leader", args));
    }

    @Test
    public void t03_tier3_hashRightHalfBareThenPrefixed() {
        Dict bare = Dict.create().set("userId", "u1").set("f_userId", "u2");
        assertEquals(Arrays.asList("m101a", "m101b"), leaders("manager#userId", bare));
        Dict onlyPrefixed = Dict.create().set("f_userId", "u2");
        assertEquals(Arrays.asList("m102"), leaders("manager#userId", onlyPrefixed));
    }

    @Test
    public void t04_tier3_usesLastHash() {
        Dict args = Dict.create().set("userId", "u2");
        assertEquals(Arrays.asList("m102"), leaders("a#b#userId", args));
    }

    @Test
    public void t05_tier4_suffixBasePrefixedThenBare() {
        Dict prefixed = Dict.create().set("f_manager", "u1").set("manager", "u2");
        assertEquals(Arrays.asList("m101a", "m101b"), leaders("manager_01", prefixed));
        Dict bare = Dict.create().set("manager", "u2");
        assertEquals(Arrays.asList("m102"), leaders("manager_01", bare));
    }

    @Test
    public void t06_tier4_lazyBaseIsEarliestCut() {
        // a_b_01 的 base＝"a_b"；按第一个下划线切会得到 "a"（读成 u2⇒m102），必须不是那个
        Dict args = Dict.create().set("a_b", "u1").set("a", "u2");
        assertEquals(Arrays.asList("m101a", "m101b"), leaders("a_b_01", args));
    }

    @Test
    public void t07_mainLeaderBranch() {
        Dict args = Dict.create().set("f_leader", "u1");
        assertEquals(Arrays.asList("1019"), mainLeaders("leader", args));
    }

    @Test
    public void t08_leadersTrimmedDedupedInOrder() {
        Dict args = Dict.create().set("f_leader", "u4");
        assertEquals(Arrays.asList("m1"), leaders("leader", args));
    }

    // ═══ 正向：第一个非空 id ═══

    @Test
    public void t10_commaStringTakesFirst() {
        Dict args = Dict.create().set("f_leader", "u2,u1");
        assertEquals(Arrays.asList("m102"), leaders("leader", args));
    }

    @Test
    public void t11_listTakesFirstNonEmptyAndPadsAreTrimmed() {
        Dict list = Dict.create().set("k", Arrays.asList("", " u1 "));
        assertEquals(Arrays.asList("m101a", "m101b"), leaders("k", list));
    }

    @Test
    public void t12_zeroIdIsLegal() {
        Dict args = Dict.create().set("f_leader", 0);
        assertEquals(Arrays.asList("m101a", "m101b"), leaders("leader", args));
    }

    @Test
    public void t13_listItemNotResplitOnComma() {
        // 整枚元素当一个 id（与 Go/Node 同形）："u2,u1" 不是表里的用户 ⇒ 空
        Dict args = Dict.create().set("k", Arrays.asList("u2,u1"));
        assertTrue(leaders("k", args).isEmpty());
    }

    // ═══ 负向：一律空列表、不抛异常 ═══

    @Test
    public void t20_missingFieldIsEmpty() {
        Dict args = Dict.create().set("other", "u1");
        assertTrue(leaders("leader", args).isEmpty());
        assertTrue(mainLeaders("leader", args).isEmpty());
    }

    @Test
    public void t21_emptyValueIsEmpty() {
        Dict args = Dict.create().set("f_leader", "");
        assertTrue(leaders("leader", args).isEmpty());
    }

    @Test
    public void t22_nullValueIsEmpty() {
        Dict args = Dict.create().set("f_leader", null);
        assertTrue(leaders("leader", args).isEmpty());
    }

    @Test
    public void t23_nullArgsIsEmpty() {
        assertTrue(leaders("leader", null).isEmpty());
        assertTrue(mainLeaders("leader", null).isEmpty());
    }

    @Test
    public void t24_unknownUserIsEmpty() {
        Dict args = Dict.create().set("f_leader", "ghost");
        assertTrue(leaders("leader", args).isEmpty());
    }

    @Test
    public void t25_userWithoutDeptIsEmpty() {
        Dict args = Dict.create().set("f_leader", "nodept");
        assertTrue(leaders("leader", args).isEmpty());
    }

    @Test
    public void t26_deptNotFoundIsEmpty() {
        Dict args = Dict.create().set("f_leader", "u9");
        DEPT_OF_USER.put("u9", "999");
        try {
            assertTrue(leaders("leader", args).isEmpty());
        } finally {
            DEPT_OF_USER.remove("u9");
        }
    }

    @Test
    public void t27_deptWithoutLeaderKeysIsEmpty() {
        Dict args = Dict.create().set("f_leader", "u3");
        assertTrue(leaders("leader", args).isEmpty());
        assertTrue(mainLeaders("leader", args).isEmpty());
    }

    @Test
    public void t28_mainLeaderMissingWhileLeaderPresent() {
        Dict args = Dict.create().set("f_leader", "u2");
        assertEquals(Arrays.asList("m102"), leaders("leader", args));
        assertTrue(mainLeaders("leader", args).isEmpty());
    }

    @Test
    public void t29_blankTaskNameAndEmptyPrefixSuffixNotMatched() {
        // 节点名为空 ⇒ 不拿空前缀去撞变量表
        Dict byBlank = Dict.create().set("f_", "u1").set("", "u1");
        assertTrue(leaders("", byBlank).isEmpty());
        // "_01" 前缀为空 ⇒ 惰性正则不命中，退化成 f__01/__01 两档 ⇒ 全缺 ⇒ 空
        Dict byUnderscore = Dict.create().set("f_", "u1").set("", "u1");
        assertTrue(leaders("_01", byUnderscore).isEmpty());
    }

    // ═══ 元数据形状：注册名/显示名/排序（设计器下拉靠这三件）═══

    @Test
    public void t30_metadataShape() {
        FormUserDeptLeaderAssignmentHandler leader = new FormUserDeptLeaderAssignmentHandler();
        FormUserDeptMainLeaderAssignmentHandler main = new FormUserDeptMainLeaderAssignmentHandler();
        assertEquals("表单指定用户所属部门经理", leader.getMessage());
        assertEquals("表单指定用户所属部门分管领导", main.getMessage());
        assertEquals(70, leader.getOrder());
        assertEquals(80, main.getOrder());
        // 顶级类（不进内部类）⇒ 注册名里没有内部类分隔符
        assertFalse(leader.getClass().getName().contains("$"));
        assertFalse(main.getClass().getName().contains("$"));
        assertEquals("com.mldong.modules.wf.flow.handlers.FormUserDeptLeaderAssignmentHandler",
                leader.getClass().getName());
        assertEquals("com.mldong.modules.wf.flow.handlers.FormUserDeptMainLeaderAssignmentHandler",
                main.getClass().getName());
    }

    // ═══ 回归钉子：现存 FormFieldAssigneeHandler 查找行为一点没动 ═══

    @Test
    public void rf01_formFieldHandlerKeepsExactAndSuffixOnly() {
        FormFieldAssigneeHandler old = new FormFieldAssigneeHandler();
        Dict csv = Dict.create().set("leader", "u2,u1");
        // 旧支仍返回全量（新支只取第一个）
        assertEquals(Arrays.asList("u2", "u1"), old.assign(modelOf("leader"), exec(csv)));
        Dict suffix = Dict.create().set("manager", "u3");
        assertEquals(Arrays.asList("u3"), old.assign(modelOf("manager_01"), exec(suffix)));
        // # 档是新支专属，旧支不许跟着扩面
        Dict hash = Dict.create().set("userId", "u1");
        assertTrue(old.assign(modelOf("manager#userId"), exec(hash)).isEmpty());
        // 内置旧支本就不认 f_ 前缀（jeeflow 侧才有），本轮也没给它加
        Dict prefixed = Dict.create().set("f_leader", "u1");
        assertTrue(old.assign(modelOf("leader"), exec(prefixed)).isEmpty());
    }
}
