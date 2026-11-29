package com.mldong.modules.wf.flow.handlers;

import cn.hutool.core.lang.Dict;
import org.dromara.hutool.extra.spring.SpringUtil;
import com.mldong.modules.sys.api.UserApi;
import com.mldong.modules.wf.engine.CandidateHandler;
import com.mldong.modules.wf.engine.model.TaskModel;
import com.mldong.modules.wf.entity.Candidate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * 全局的候选人处理类：指定用户与角色候选人并集。
 *
 * @author mldong
 * @date 2023/11/21
 */
@Component
public class GlobalCandidateHandler implements CandidateHandler {
    private final UserApi userApi;

    @Autowired
    public GlobalCandidateHandler(UserApi userApi) {
        this.userApi = userApi;
    }

    /**
     * 扫描器只实例化用于元数据，不执行查询；运行时回退到 Spring 中的 UserApi。
     */
    public GlobalCandidateHandler() {
        this(null);
    }

    @Override
    public List<Candidate> handle(TaskModel model) {
        List<Candidate> result = new ArrayList<>();
        if (model == null) {
            return result;
        }
        result.addAll(CandidateSupport.toCandidates(CandidateSupport.splitValues(model.getCandidateUsersValue())));
        UserApi provider = findUserApi();
        if (provider == null) {
            return result;
        }
        for (String roleCode : CandidateSupport.splitValues(model.getCandidateGroupsValue())) {
            try {
                List<Dict> users = provider.selectUserListByRoleCode(roleCode);
                if (users != null) {
                    for (Dict user : users) {
                        if (user != null) {
                            result.addAll(CandidateSupport.toCandidates(
                                    CandidateSupport.splitValues(user.get("id"))));
                        }
                    }
                }
            } catch (RuntimeException ignored) {
                // 单角色失败只跳过该角色，用户与其他角色仍按并集返回。
            }
        }
        return distinct(result);
    }

    @Override
    public String getMessage() {
        return "指定用户和角色候选人";
    }

    @Override
    public int getOrder() {
        return -9999;
    }

    private UserApi findUserApi() {
        if (userApi != null) {
            return userApi;
        }
        try {
            return SpringUtil.getBean(UserApi.class);
        } catch (RuntimeException ignored) {
            return null;
        }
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
