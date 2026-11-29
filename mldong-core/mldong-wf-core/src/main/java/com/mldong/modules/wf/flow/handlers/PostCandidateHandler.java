package com.mldong.modules.wf.flow.handlers;

import org.dromara.hutool.extra.spring.SpringUtil;
import com.mldong.modules.sys.api.PostApi;
import com.mldong.modules.wf.engine.CandidateHandler;
import com.mldong.modules.wf.engine.model.TaskModel;
import com.mldong.modules.wf.entity.Candidate;

import java.util.ArrayList;
import java.util.List;

/**
 * 指定岗位候选人。
 *
 * @author mldong
 */
public class PostCandidateHandler implements CandidateHandler {
    @Override
    public List<Candidate> handle(TaskModel model) {
        List<Candidate> result = new ArrayList<>();
        if (model == null) {
            return result;
        }
        PostApi postApi;
        try {
            postApi = SpringUtil.getBean(PostApi.class);
        } catch (RuntimeException ignored) {
            return result;
        }
        if (postApi == null) {
            return result;
        }
        for (String postCode : CandidateSupport.splitValues(model.getCandidatePosts())) {
            try {
                List<String> userIds = postApi.findUserIdsByPostCode(postCode);
                if (userIds != null) {
                    result.addAll(CandidateSupport.toCandidates(userIds));
                }
            } catch (RuntimeException ignored) {
                // 单岗位失败只跳过该岗位，其余岗位继续合并。
            }
        }
        return distinct(result);
    }

    @Override
    public String getMessage() {
        return "指定岗位候选人";
    }

    @Override
    public int getOrder() {
        return 120;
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
