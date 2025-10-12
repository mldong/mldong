package com.mldong.modules.sys.handler;

import com.mldong.modules.sys.dto.ThirdPartyCallbackResult;

/**
 *
 * 第三方回调后置处理接口
 * @author mldong
 * @date 2025/10/12
 */
public interface ThirdPartyCallbackPostHandler {
    void handle(ThirdPartyCallbackResult thirdPartyCallbackResult);
}
