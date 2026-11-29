package com.mldong.modules.wf;

import cn.hutool.core.lang.Dict;
import org.dromara.hutool.extra.spring.SpringUtil;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.mldong.base.CommonPage;
import com.mldong.modules.sys.api.DeptApi;
import com.mldong.modules.sys.api.PostApi;
import com.mldong.modules.sys.api.UserApi;
import com.mldong.modules.wf.engine.CandidateHandler;
import com.mldong.modules.wf.engine.cfg.Configuration;
import com.mldong.modules.wf.engine.core.Execution;
import com.mldong.modules.wf.engine.core.ServiceContext;
import com.mldong.modules.wf.engine.model.ProcessModel;
import com.mldong.modules.wf.engine.model.TaskModel;
import com.mldong.modules.wf.engine.model.TransitionModel;
import com.mldong.modules.wf.entity.Candidate;
import com.mldong.modules.wf.entity.ProcessInstance;
import com.mldong.modules.wf.entity.ProcessTask;
import com.mldong.modules.wf.flow.handlers.FormFieldCandidateHandler;
import com.mldong.modules.wf.flow.handlers.GlobalCandidateHandler;
import com.mldong.modules.wf.flow.handlers.PostCandidateHandler;
import com.mldong.modules.wf.flow.handlers.SameAsAssigneeCandidateHandler;
import com.mldong.modules.wf.mapper.ProcessInstanceMapper;
import com.mldong.modules.wf.mapper.ProcessTaskActorMapper;
import com.mldong.modules.wf.mapper.ProcessTaskMapper;
import com.mldong.modules.wf.service.ProcessDefineService;
import com.mldong.modules.wf.service.impl.ProcessTaskServiceImpl;
import com.mldong.web.LoginUserHolder;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.springframework.context.ConfigurableApplicationContext;

import java.lang.reflect.Field;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

/**
 * issues/260 boot3 candidatePage 空结果语义与执行上下文验收。
 *
 * @author mldong
 */
public class CandidatePageFallbackTest {
    private static final Long TASK_ID = 1001L;
    private static final Long INSTANCE_ID = 2001L;
    private static final Long DEFINE_ID = 3001L;

    private ProcessTaskServiceImpl service;
    private ProcessTask task;
    private ProcessInstance instance;
    private ProcessModel processModel;
    private TaskModel next;
    private UserApi userApi;
    private int userSearches;

    @Before
    public void setUp() throws Exception {
        userSearches = 0;
        new Configuration();
        task = new ProcessTask();
        task.setId(TASK_ID);
        task.setProcessInstanceId(INSTANCE_ID);
        task.setTaskName("apply");
        task.setCreateUser("creator");

        instance = new ProcessInstance();
        instance.setId(INSTANCE_ID);
        instance.setProcessDefineId(DEFINE_ID);
        instance.setOperator("applicant1");
        instance.setVariable("{\"f_review\":\"101,102\",\"instanceOnly\":\"yes\"}");

        TaskModel current = taskModel("apply");
        next = taskModel("review");
        TransitionModel transition = new TransitionModel();
        transition.setSource(current);
        transition.setTarget(next);
        transition.setTo(next.getName());
        current.getOutputs().add(transition);
        processModel = new ProcessModel();
        processModel.getNodes().addAll(Arrays.asList(current, next));

        ProcessTaskMapper taskMapper = proxy(ProcessTaskMapper.class, (p, m, a) -> {
            if ("selectById".equals(m.getName())) {
                return task;
            }
            return null;
        });
        ProcessInstanceMapper instanceMapper = proxy(ProcessInstanceMapper.class, (p, m, a) -> {
            if ("selectById".equals(m.getName())) {
                return instance;
            }
            return null;
        });
        ProcessTaskActorMapper actorMapper = proxy(ProcessTaskActorMapper.class, (p, m, a) -> {
            if ("selectList".equals(m.getName())) {
                return Collections.emptyList();
            }
            return null;
        });
        userApi = proxy(UserApi.class, (p, m, a) -> {
            if ("selectUserListByRoleCode".equals(m.getName())) {
                return Collections.singletonList(Dict.create().set("id", 102L));
            }
            if ("findById".equals(m.getName())) {
                Long id = (Long) a[0];
                if (Long.valueOf(101L).equals(id)) {
                    return Dict.create().set("id", id).set("realName", "用户101")
                            .set("userName", "user101").set("deptName", "部门A");
                }
                if (Long.valueOf(102L).equals(id)) {
                    return Dict.create().set("id", id).set("realName", "用户102");
                }
                if (Long.valueOf(103L).equals(id)) {
                    return Dict.create().set("id", id).set("realName", "用户103");
                }
                return null;
            }
            if ("page".equals(m.getName())) {
                userSearches++;
                CommonPage<Map<String, Object>> page = new CommonPage<>();
                page.setPageNum(1);
                page.setPageSize(10);
                page.setRecordCount(1);
                page.setTotalPage(1);
                page.setRows(Collections.singletonList(Collections.singletonMap("id", "all-user")));
                return page;
            }
            return null;
        });
        PostApi postApi = proxy(PostApi.class, (p, m, a) -> {
            if ("findUserIdsByPostCode".equals(m.getName())) {
                if ("BAD".equals(a[0])) {
                    throw new IllegalStateException("simulated post failure");
                }
                if ("P1".equals(a[0])) {
                    return Collections.singletonList("102");
                }
                return Collections.emptyList();
            }
            return null;
        });
        DeptApi deptApi = proxy(DeptApi.class, (p, m, a) -> null);
        ProcessDefineService defineService = proxy(ProcessDefineService.class, (p, m, a) -> {
            if ("getProcessModel".equals(m.getName())) {
                return processModel;
            }
            return null;
        });
        installContext(postApi, deptApi, userApi, defineService);
        service = new ProcessTaskServiceImpl(actorMapper, instanceMapper, userApi);
        Field baseMapper = ServiceImpl.class.getDeclaredField("baseMapper");
        baseMapper.setAccessible(true);
        baseMapper.set(service, taskMapper);
        ServiceContext.put("globalCandidateHandler", new GlobalCandidateHandler(userApi));
    }

    @After
    public void tearDown() {
        new SpringUtil().initialize(null);
        LoginUserHolder.remove();
        CapturingCandidateHandler.captured = null;
    }

    @Test
    public void t01_configuredButEmptyDoesNotFallbackToAllUsers() {
        next.setCandidateHandler(PostCandidateHandler.class.getName());
        next.setCandidatePosts("missing");
        CommonPage<Map<String, Object>> page = service.candidatePage(query());
        assertTrue(page.getRows().isEmpty());
        assertEquals(0, page.getRecordCount());
        assertEquals(0, page.getTotalPage());
        assertEquals(0, userSearches);
    }

    @Test
    public void t02_unconfiguredStillFallsBackToUserSearch() {
        CommonPage<Map<String, Object>> page = service.candidatePage(query());
        assertEquals(1, userSearches);
        assertEquals(1, page.getRecordCount());
        assertEquals("all-user", page.getRows().get(0).get("id"));
    }

    @Test
    public void t03_configuredSourcesUnionAndRowsUseFrontendContract() {
        next.setCandidateHandler(FormFieldCandidateHandler.class.getName());
        next.setCandidateUsers("101");
        next.setCandidateGroups("R1");
        Dict request = query().set("f_review", "103,102");
        CommonPage<Map<String, Object>> page = service.candidatePage(request);
        assertEquals(0, userSearches);
        assertEquals(3, page.getRecordCount());
        assertEquals(Arrays.asList("101", "102", "103"), rowIds(page));
        Map<String, Object> first = page.getRows().get(0);
        assertEquals("用户101", first.get("realName"));
        assertEquals("user101", first.get("userName"));
        assertEquals("部门A", first.get("deptName"));
        assertTrue(first.containsKey("id"));
        assertTrue(!first.containsKey("userId"));
    }

    @Test
    public void t04_partialSourceFailureKeepsSuccessfulUnion() {
        next.setCandidateHandler(PostCandidateHandler.class.getName());
        next.setCandidateUsers("101");
        next.setCandidatePosts("BAD,P1");
        CommonPage<Map<String, Object>> page = service.candidatePage(query());
        assertEquals(Arrays.asList("101", "102"), rowIds(page));
        assertEquals(0, userSearches);
    }

    @Test
    public void t05_sameAsAssigneeIgnoresRequestNextNodeOperator() {
        next.setCandidateHandler(SameAsAssigneeCandidateHandler.class.getName());
        next.setAssignee("applicant");
        CommonPage<Map<String, Object>> page = service.candidatePage(
                query().set("tf_nextNodeOperator", "999"));
        assertEquals(Collections.singletonList("applicant1"), rowIds(page));
        assertEquals(0, userSearches);
    }

    @Test
    public void t06_invalidConfiguredHandlerReturnsEmptyWithoutFallback() {
        next.setCandidateHandler("com.mldong.modules.wf.MissingCandidateHandler");
        CommonPage<Map<String, Object>> page = service.candidatePage(query());
        assertTrue(page.getRows().isEmpty());
        assertEquals(0, userSearches);
    }

    @Test
    public void t07_candidatePageBuildsLightweightExecutionWithMergedArgs() {
        next.setCandidateHandler(CapturingCandidateHandler.class.getName());
        service.candidatePage(query().set("requestOnly", "yes").set("f_review", "103"));
        Execution execution = CapturingCandidateHandler.captured;
        assertSame(instance, execution.getProcessInstance());
        assertSame(task, execution.getProcessTask());
        assertSame(processModel, execution.getProcessModel());
        assertEquals(INSTANCE_ID, execution.getProcessInstanceId());
        assertEquals(TASK_ID, execution.getProcessTaskId());
        assertEquals("requestOperator", execution.getOperator());
        assertEquals("yes", execution.getArgs().getStr("instanceOnly"));
        assertEquals("yes", execution.getArgs().getStr("requestOnly"));
        assertEquals("103", execution.getArgs().getStr("f_review"));
    }

    private static Dict query() {
        return Dict.create().set("processTaskId", TASK_ID).set("pageNum", 1).set("pageSize", 10)
                .set("operator", "requestOperator");
    }

    private static TaskModel taskModel(String name) {
        TaskModel model = new TaskModel();
        model.setName(name);
        return model;
    }

    private static List<String> rowIds(CommonPage<Map<String, Object>> page) {
        List<String> ids = new ArrayList<>();
        for (Map<String, Object> row : page.getRows()) {
            ids.add(String.valueOf(row.get("id")));
        }
        return ids;
    }

    private static void installContext(PostApi postApi, DeptApi deptApi, UserApi userApi,
                                       ProcessDefineService defineService) {
        new SpringUtil().initialize((ConfigurableApplicationContext) proxy(ConfigurableApplicationContext.class,
                (p, m, a) -> {
                    if ("getBean".equals(m.getName()) && a != null && a.length == 1) {
                        if (a[0] == PostApi.class) return postApi;
                        if (a[0] == DeptApi.class) return deptApi;
                        if (a[0] == UserApi.class) return userApi;
                        if (a[0] == ProcessDefineService.class) return defineService;
                    }
                    return null;
                }));
    }

    private static <T> T proxy(Class<T> type, InvocationHandler handler) {
        return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type}, handler));
    }

    public static class CapturingCandidateHandler implements CandidateHandler {
        private static Execution captured;

        @Override
        public List<Candidate> handle(TaskModel model) {
            return Collections.emptyList();
        }

        @Override
        public List<Candidate> handle(TaskModel model, Execution execution) {
            assertSame(model, execution.getNodeModel());
            captured = execution;
            return Collections.emptyList();
        }
    }
}
