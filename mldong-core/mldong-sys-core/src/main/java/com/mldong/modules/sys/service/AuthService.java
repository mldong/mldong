package com.mldong.modules.sys.service;

import com.mldong.auth.LoginToken;
import com.mldong.auth.LoginUser;
import com.mldong.modules.sys.dto.LoginParam;
import com.mldong.modules.sys.entity.User;

/**
 * 权限服务
 * @author mldong
 * @date 2023/9/20
 */
public interface AuthService {

    /**
     * 登录
     * @param param
     * @return
     */
    LoginToken login(LoginParam param);

    /**
     * 退出
     * @param token
     */
    void logout(String token);

    /**
     * 刷新 token（UC-0113 全量轮转：旧 access + 旧 refresh 同时失效，返回新凭证对）
     * @param refreshToken 登录返回的刷新凭证
     * @return 新 (token, refreshToken) 对
     */
    LoginToken refreshToken(String refreshToken);

    /**
     * user转成LoginUser
     * @param user
     * @return
     */
    LoginUser toLoginUser(User user);

    /**
     * 扮演某个用户
     * @param userId
     * @return
     */
    LoginToken playUser(Long userId);

    /**
     * 退出扮演
     * @return
     */
    LoginToken unPlayUser();
    /**
     * 绑定第三方账号
     * @param userId
     * @param code
     * @param relType
     */
    void relThirdAccountByCode(Long userId,String code,String relType);
    /**
     * 取消绑定第三方账号
     * @param userId
     * @param relType
     */
    void unRelThirdAccount(Long userId, String relType);

    /**
     * 关联第三方账号
     * @param userId 用户ID
     * @param thirdType 类型
     * @param thirdAccount 账号
     */
    void relThirdAccount(Long userId,String thirdType,String thirdAccount);
}
