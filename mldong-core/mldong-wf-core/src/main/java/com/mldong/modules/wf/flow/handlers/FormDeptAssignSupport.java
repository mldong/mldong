package com.mldong.modules.wf.flow.handlers;

import cn.hutool.core.convert.Convert;
import cn.hutool.core.lang.Dict;
import org.dromara.hutool.extra.spring.SpringUtil;
import com.mldong.modules.sys.api.DeptApi;
import com.mldong.modules.wf.engine.core.Execution;
import com.mldong.modules.wf.engine.model.TaskModel;

import java.lang.reflect.Array;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 「表单指定部门」两支处理类专用的字段解析与部门领导合并档（issues/258）。
 *
 * <p>四档字段查找与 {@link FormUserAssignSupport} 完全一致；部门 ID 支持逗号串、集合和数组，
 * 数组元素不再二次拆逗号。部门 ID 与最终 userId 均去重并保留首次出现顺序。
 * 字段缺失、节点缺失、部门 API 未注册、部门不存在或无领导时返回空列表，不抛异常。</p>
 *
 * @author mldong
 * @date 2026-11-26
 */
public final class FormDeptAssignSupport {
    private static final Pattern NUMBER_SUFFIX_PATTERN = Pattern.compile("^(.+?)_(\\d+)$");

    private FormDeptAssignSupport() {
    }

    /**
     * 按表单中的 1–N 个部门依次取负责人或分管领导，并按 userId 去重。
     *
     * @param model      当前任务节点
     * @param execution  当前执行上下文
     * @param mainLeader true 取分管领导，false 取负责人
     * @return 有序且去重的用户 ID 列表；失败时为空列表
     */
    public static List<String> resolve(TaskModel model, Execution execution, boolean mainLeader) {
        List<String> result = new ArrayList<>();
        if (model == null || execution == null) {
            return result;
        }
        String taskName = model.getName();
        if (taskName == null || taskName.isEmpty()) {
            return result;
        }
        List<Long> deptIds = deptIds(findFieldValue(execution.getArgs(), taskName));
        if (deptIds.isEmpty()) {
            return result;
        }
        DeptApi deptApi = findDeptApi();
        if (deptApi == null) {
            return result;
        }
        Set<String> seenUserIds = new LinkedHashSet<>();
        for (Long deptId : deptIds) {
            Dict dept = findDept(deptApi, deptId);
            if (dept == null) {
                continue;
            }
            if (mainLeader) {
                addUserId(Convert.toStr(dept.get("mainLeaderId"), ""), seenUserIds, result);
            } else {
                String leaderIds = Convert.toStr(dept.get("leaderIds"), "");
                for (String token : leaderIds.split(",")) {
                    addUserId(token, seenUserIds, result);
                }
            }
        }
        return result;
    }

    /**
     * 四档并集查找，顺序即优先级；键存在即命中，值为 null 也不回退下一档。
     *
     * @param args     表单数据
     * @param taskName 任务节点唯一编码
     * @return 命中的字段值，全档未命中返回 null
     */
    public static Object findFieldValue(Dict args, String taskName) {
        if (args == null || args.isEmpty() || taskName == null || taskName.isEmpty()) {
            return null;
        }
        if (args.containsKey("f_" + taskName)) {
            return args.get("f_" + taskName);
        }
        if (args.containsKey(taskName)) {
            return args.get(taskName);
        }
        int hash = taskName.lastIndexOf('#');
        if (hash >= 0 && hash + 1 < taskName.length()) {
            String field = taskName.substring(hash + 1);
            if (args.containsKey(field)) {
                return args.get(field);
            }
            if (args.containsKey("f_" + field)) {
                return args.get("f_" + field);
            }
        }
        Matcher matcher = NUMBER_SUFFIX_PATTERN.matcher(taskName);
        if (matcher.matches()) {
            String baseName = matcher.group(1);
            if (args.containsKey("f_" + baseName)) {
                return args.get("f_" + baseName);
            }
            if (args.containsKey(baseName)) {
                return args.get(baseName);
            }
        }
        return null;
    }

    private static List<Long> deptIds(Object value) {
        List<Long> result = new ArrayList<>();
        if (value == null) {
            return result;
        }
        Set<Long> seen = new LinkedHashSet<>();
        if (value instanceof Collection) {
            for (Object item : (Collection<?>) value) {
                addDeptId(item, seen, result);
            }
        } else if (value.getClass().isArray()) {
            int length = Array.getLength(value);
            for (int i = 0; i < length; i++) {
                addDeptId(Array.get(value, i), seen, result);
            }
        } else {
            for (String token : Convert.toStr(value, "").split(",")) {
                addDeptId(token, seen, result);
            }
        }
        return result;
    }

    private static void addDeptId(Object value, Set<Long> seen, List<Long> result) {
        if (value == null) {
            return;
        }
        String id = Convert.toStr(value, "").trim();
        if (id.isEmpty()) {
            return;
        }
        try {
            Long deptId = Long.valueOf(id);
            if (seen.add(deptId)) {
                result.add(deptId);
            }
        } catch (NumberFormatException ignored) {
            // 非法部门 ID 跳过，不影响后续部门。
        }
    }

    private static DeptApi findDeptApi() {
        try {
            return SpringUtil.getBean(DeptApi.class);
        } catch (RuntimeException ignored) {
            return null;
        }
    }

    private static Dict findDept(DeptApi deptApi, Long deptId) {
        try {
            return deptApi.findById(deptId);
        } catch (RuntimeException ignored) {
            return null;
        }
    }

    private static void addUserId(String value, Set<String> seen, List<String> result) {
        if (value == null) {
            return;
        }
        String userId = value.trim();
        if (!userId.isEmpty() && seen.add(userId)) {
            result.add(userId);
        }
    }
}
