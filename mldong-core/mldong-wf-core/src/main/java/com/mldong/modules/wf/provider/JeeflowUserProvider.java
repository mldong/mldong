package com.mldong.modules.wf.provider;

import cn.hutool.core.lang.Dict;
import cn.hutool.core.util.StrUtil;
import com.mldong.jeeflow.spi.IUserProvider;
import com.mldong.modules.sys.api.UserApi;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * jeeflow 用户 SPI——映射到 mldong 系统用户
 * 覆盖 starter 默认的 DefaultUserProvider（@ConditionalOnMissingBean）
 * @author mldong
 */
@Component
@RequiredArgsConstructor
public class JeeflowUserProvider implements IUserProvider {
    private final UserApi userApi;

    @Override
    public UserInfo getUser(String userId) {
        if (StrUtil.isBlank(userId)) {
            return null;
        }
        UserInfo userInfo = UserInfo.of(userId);
        Dict user = userApi.findById(Long.valueOf(userId));
        if (user == null || user.isEmpty()) {
            return userInfo;
        }
        userInfo.setRealName(user.getStr("realName"));
        userInfo.setDeptId(StrUtil.toStringOrNull(user.get("deptId")));
        userInfo.setDeptName(user.getStr("deptName"));
        userInfo.setPostId(StrUtil.toStringOrNull(user.get("postId")));
        userInfo.setPostName(user.getStr("postName"));
        return userInfo;
    }
}
