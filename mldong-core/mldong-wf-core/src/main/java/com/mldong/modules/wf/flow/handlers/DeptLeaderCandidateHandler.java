package com.mldong.modules.wf.flow.handlers;

import cn.hutool.core.convert.Convert;
import cn.hutool.core.lang.Dict;
import org.dromara.hutool.extra.spring.SpringUtil;
import com.mldong.modules.sys.api.DeptApi;
import com.mldong.modules.wf.engine.CandidateHandler;
import com.mldong.modules.wf.engine.model.TaskModel;
import com.mldong.modules.wf.entity.Candidate;

import java.util.ArrayList;
import java.util.List;

/**
 * 指定部门负责人候选人。
 *
 * @author mldong
 */
public class DeptLeaderCandidateHandler implements CandidateHandler {
    @Override
    public List<Candidate> handle(TaskModel model) {
        return resolve(model, false);
    }

    static List<Candidate> resolve(TaskModel model, boolean mainLeader) {
        List<Candidate> result = new ArrayList<>();
        if (model == null) {
            return result;
        }
        DeptApi deptApi;
        try {
            deptApi = SpringUtil.getBean(DeptApi.class);
        } catch (RuntimeException ignored) {
            return result;
        }
        if (deptApi == null) {
            return result;
        }
        for (String rawDeptId : CandidateSupport.splitValues(model.getCandidateDeptIds())) {
            try {
                Long deptId = Long.valueOf(rawDeptId);
                Dict dept = deptApi.findById(deptId);
                if (dept == null) {
                    continue;
                }
                if (mainLeader) {
                    result.addAll(CandidateSupport.toCandidates(CandidateSupport.splitValues(
                            Convert.toStr(dept.get("mainLeaderId"), ""))));
                } else {
                    result.addAll(CandidateSupport.toCandidates(
                            CandidateSupport.splitValues(dept.get("leaderIds"))));
                }
            } catch (RuntimeException ignored) {
                // 非法部门 ID、单部门查询异常只跳过该部门。
            }
        }
        return distinct(result);
    }

    @Override
    public String getMessage() {
        return "指定部门负责人候选人";
    }

    @Override
    public int getOrder() {
        return 130;
    }

    private static List<Candidate> distinct(List<Candidate> candidates) {
        List<Candidate> result = new ArrayList<>();
        for (Candidate candidate : candidates) {
            if (!result.contains(candidate)) {
                result.add(candidate);
            }
        }
        return result;
    }
}
