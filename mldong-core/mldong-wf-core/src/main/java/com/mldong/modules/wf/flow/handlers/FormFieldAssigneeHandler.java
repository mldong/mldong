package com.mldong.modules.wf.flow.handlers;

import cn.hutool.core.convert.Convert;
import cn.hutool.core.lang.Dict;
import cn.hutool.core.util.ObjectUtil;
import com.mldong.modules.wf.engine.AssignmentHandler;
import com.mldong.modules.wf.engine.core.Execution;
import com.mldong.modules.wf.engine.model.TaskModel;
import com.mldong.modules.wf.engine.util.FlowUtil;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 根据表单字段值分配参与者
 * 支持以下匹配规则：
 * 1. 精确匹配：节点名称与表单字段名完全一致（如 approval → approver字段）
 * 2. 编号匹配：节点名称以"_数字"结尾时，去除后缀后匹配表单字段（如 approval_01 → approver字段, approval_02 → approver字段）
 *
 * @author mldong
 * @date 2026/4/19
 */
public class FormFieldAssigneeHandler implements AssignmentHandler {

    private static final Pattern NUMBER_SUFFIX_PATTERN = Pattern.compile("^(.+?)_(\\d+)$");

    @Override
    public List<String> assign(TaskModel model, Execution execution) {
        List<String> ids = new ArrayList<>();

        String currentTaskName = model.getName();

        Dict args = execution.getArgs();
        if (ObjectUtil.isEmpty(args)) {
            return new ArrayList<>();
        }

        Object fieldValue = findFieldValue(args, currentTaskName);

        if (fieldValue == null) {
            return new ArrayList<>();
        }

        parseFieldValue(fieldValue, ids);

        return ids;
    }

    /**
     * 查找表单字段值
     * 1. 优先尝试用节点名称精确匹配表单字段
     * 2. 如果节点名称带数字后缀（如 approval_01），则去除后缀后用基础名称匹配（如 approval）
     * @param args 表单数据
     * @param taskName 任务节点名称
     * @return 字段值
     */
    private Object findFieldValue(Dict args, String taskName) {
        // 1. 优先尝试精确匹配
        if (args.containsKey(taskName)) {
            return args.get(taskName);
        }

        // 2. 如果节点名称带数字后缀，去除后缀后再匹配
        Matcher matcher = NUMBER_SUFFIX_PATTERN.matcher(taskName);
        if (matcher.matches()) {
            String baseName = matcher.group(1);
            if (args.containsKey(baseName)) {
                return args.get(baseName);
            }
        }

        return null;
    }

    /**
     * 解析字段值为参与者ID列表
     * @param fieldValue 字段值
     * @param ids 结果列表
     */
    private void parseFieldValue(Object fieldValue, List<String> ids) {
        // hutool6：JSON 解析后的值可能为 JSONPrimitive/JSONArray，先解包避免字符串值被加 JSON 引号
        fieldValue = FlowUtil.unwrapJsonValue(fieldValue);
        if (fieldValue instanceof String) {
            String strValue = (String) fieldValue;
            if (ObjectUtil.isNotEmpty(strValue)) {
                String[] userIds = strValue.split(",");
                for (String userId : userIds) {
                    String trimmedId = userId.trim();
                    if (ObjectUtil.isNotEmpty(trimmedId)) {
                        ids.add(trimmedId);
                    }
                }
            }
        } else if (fieldValue instanceof List) {
            List<?> listValue = (List<?>) fieldValue;
            for (Object item : listValue) {
                if (item != null) {
                    ids.add(Convert.toStr(FlowUtil.unwrapJsonValue(item)));
                }
            }
        } else if (fieldValue instanceof Number) {
            ids.add(Convert.toStr(fieldValue));
        } else {
            ids.add(Convert.toStr(fieldValue));
        }
    }

    @Override
    public String getMessage() {
        return "根据表单字段值分配参与者";
    }

    @Override
    public int getOrder() {
        return 50;
    }
}
