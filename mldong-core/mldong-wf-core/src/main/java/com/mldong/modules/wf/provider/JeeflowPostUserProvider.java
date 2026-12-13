package com.mldong.modules.wf.provider;

import cn.hutool.core.util.StrUtil;
import com.mldong.jeeflow.spi.IPostUserProvider;
import com.mldong.modules.sys.api.PostApi;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.List;

/**
 * jeeflow 岗位成员 SPI——按岗位编码取用户 ID（issues/259/260 的壳侧接线）
 *
 * <p>引擎的 PostCandidateHandler／TaskPostAssigneeHandler／FormPostAssignmentHandler
 * 经 {@code ServiceContext.find(IPostUserProvider.class)} 取数，未注册时岗位档静默为空，
 * 故必须在 WfHandlerRegistryConfig 里 put 进引擎上下文（约定键名 "post"，同引擎单测）。</p>
 *
 * @author mldong
 */
@Component
@RequiredArgsConstructor
public class JeeflowPostUserProvider implements IPostUserProvider {
    private final PostApi postApi;

    @Override
    public List<String> findByPost(String postCode) {
        if (StrUtil.isBlank(postCode)) {
            return Collections.emptyList();
        }
        List<String> userIds = postApi.findUserIdsByPostCode(postCode);
        return userIds == null ? Collections.<String>emptyList() : userIds;
    }
}
