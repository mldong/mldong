package com.mldong.modules.sys.provider;

import com.mldong.modules.sys.api.PostApi;
import com.mldong.modules.sys.mapper.PostMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * 岗位 API 提供者。
 *
 * @author mldong
 */
@Component
@RequiredArgsConstructor
public class PostProvider implements PostApi {
    private final PostMapper postMapper;

    @Override
    public List<String> findUserIdsByPostCode(String postCode) {
        List<Long> userIds = postMapper.selectUserIdsByPostCode(postCode);
        List<String> result = new ArrayList<>();
        if (userIds == null) {
            return result;
        }
        for (Long userId : userIds) {
            if (userId != null) {
                result.add(userId.toString());
            }
        }
        return result;
    }
}
