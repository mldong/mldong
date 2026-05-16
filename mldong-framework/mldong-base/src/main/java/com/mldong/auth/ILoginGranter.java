package com.mldong.auth;

import cn.hutool.core.lang.Dict;

/**
 * 登录授权接口
 * @author mldong
 * @date 2024/8/19
 */
public interface ILoginGranter {
    /***
     * 登录授权
     * @param param 用户名、密码等登录参数
     * @return 用户信息，即sys_user表信息
     */
    Dict grant(Dict param);
    
    /**
     * 构建 OAuth2 授权 URL（可选实现）
     * 仅当该 Granter 支持 OAuth2 授权时需要实现此方法
     * 
     * @param state 状态参数（用于传递前端跳转地址）
     * @param redirectUri 后端回调地址
     * @return 授权 URL，如果返回 null 则表示不支持 OAuth2 授权
     */
    default String buildAuthorizeUrl(String state, String redirectUri) {
        return null;
    }
}
