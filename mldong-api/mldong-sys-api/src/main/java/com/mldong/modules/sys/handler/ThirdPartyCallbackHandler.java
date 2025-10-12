package com.mldong.modules.sys.handler;


import com.mldong.modules.sys.dto.ThirdPartyCallbackResult;

/**
 * 第三方回调处理接口
 * @author mldong
 * @date 2025/10/12
 */
public interface ThirdPartyCallbackHandler {
    /**
     * 处理方法
     * @param body 第三方回调请求体
     * @return
     */
    ThirdPartyCallbackResult handle(String body);
}
