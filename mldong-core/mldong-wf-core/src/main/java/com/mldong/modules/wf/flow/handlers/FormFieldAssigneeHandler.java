package com.mldong.modules.wf.flow.handlers;

import cn.hutool.core.convert.Convert;
import cn.hutool.core.lang.Dict;
import cn.hutool.core.util.ObjectUtil;
import com.mldong.modules.wf.engine.AssignmentHandler;
import com.mldong.modules.wf.engine.core.Execution;
import com.mldong.modules.wf.engine.model.TaskModel;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 根据表单字段值分配参与者
 * @author mldong
 * @date 2026/4/19
 */
public class FormFieldAssigneeHandler implements AssignmentHandler {
    @Override
    public List<String> assign(TaskModel model, Execution execution) {
        List<String> ids = new ArrayList<>();

        String currentTaskName = model.getName();

        Dict args = execution.getArgs();
        if (ObjectUtil.isEmpty(args)) {
            return Collections.emptyList();
        }

        Object fieldValue = args.get(currentTaskName);

        if (fieldValue == null) {
            return Collections.emptyList();
        }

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
                    ids.add(Convert.toStr(item));
                }
            }
        } else if (fieldValue instanceof Number) {
            ids.add(Convert.toStr(fieldValue));
        } else {
            ids.add(Convert.toStr(fieldValue));
        }

        return ids;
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
