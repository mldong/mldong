package com.mldong.modules.wf.flow.handlers;

import cn.hutool.core.lang.Dict;
import com.mldong.modules.wf.engine.model.TaskModel;
import com.mldong.modules.wf.entity.Candidate;

import java.lang.reflect.Array;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * 候选人处理类共用的值解析、字段查找与候选源判据（issues/260）。
 *
 * @author mldong
 */
public final class CandidateSupport {
    private CandidateSupport() {
    }

    /**
     * 用户 ID 列表转候选人；trim 后丢弃空值，并按用户 ID 去重保序。
     */
    public static List<Candidate> toCandidates(List<String> userIds) {
        List<Candidate> result = new ArrayList<>();
        if (userIds == null) {
            return result;
        }
        Set<String> seen = new LinkedHashSet<>();
        for (String userId : userIds) {
            String id = trim(userId);
            if (!id.isEmpty() && seen.add(id)) {
                result.add(Candidate.builder().userId(id).userName(id).build());
            }
        }
        return result;
    }

    /**
     * 字符串按英文逗号拆分；集合／数组逐元素读取，元素不再二次拆逗号。
     * 返回 trim、丢弃空值并去重后的值，保留首次出现顺序。
     */
    public static List<String> splitValues(Object value) {
        List<String> result = new ArrayList<>();
        if (value == null) {
            return result;
        }
        if (value instanceof String) {
            for (String item : ((String) value).split(",")) {
                add(result, item);
            }
        } else if (value instanceof Collection) {
            for (Object item : (Collection<?>) value) {
                add(result, item);
            }
        } else if (value.getClass().isArray()) {
            int length = Array.getLength(value);
            for (int i = 0; i < length; i++) {
                add(result, Array.get(value, i));
            }
        } else {
            add(result, value);
        }
        return distinct(result);
    }

    /**
     * 四档字段查找，顺序即优先级；键存在即命中，值为 null 也不回退下一档。
     */
    public static Object findFieldValue(Dict args, String nodeKey) {
        return FormDeptAssignSupport.findFieldValue(args, nodeKey);
    }

    /**
     * 是否配置了候选源。空串（trim 后）不算配置，数字 0 与字符串 "0" 算配置。
     */
    public static boolean hasCandidateSource(TaskModel model) {
        if (model == null) {
            return false;
        }
        return isNotBlank(model.getCandidateUsersValue())
                || isNotBlank(model.getCandidateGroupsValue())
                || isNotBlank(model.getCandidateHandler())
                || !splitValues(model.getCandidatePosts()).isEmpty()
                || !splitValues(model.getCandidateDeptIds()).isEmpty();
    }

    private static void add(List<String> values, Object value) {
        if (value == null) {
            return;
        }
        String text = trim(value);
        if (!text.isEmpty()) {
            values.add(text);
        }
    }

    private static List<String> distinct(List<String> values) {
        Set<String> seen = new LinkedHashSet<>();
        List<String> result = new ArrayList<>();
        for (String value : values) {
            if (seen.add(value)) {
                result.add(value);
            }
        }
        return result;
    }

    private static String trim(Object value) {
        return value == null ? "" : value.toString().trim();
    }

    private static boolean isNotBlank(Object value) {
        if (value == null) {
            return false;
        }
        if (value instanceof Collection) {
            return !((Collection<?>) value).isEmpty();
        }
        if (value.getClass().isArray()) {
            return Array.getLength(value) > 0;
        }
        return !trim(value).isEmpty();
    }
}
