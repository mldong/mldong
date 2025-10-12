package com.mldong.modules.sys.dto;

import cn.hutool.core.lang.Dict;
import lombok.Data;

/**
 * 第三方处理结果返回实体
 * @author mldong
 * @date 2025/10/12
 */
@Data
public class ThirdPartyCallbackResult {
    // 回调记录id
    private Long thirdPartyCallbackId;
    // 是否成功
    private boolean success;
    // 业务ID
    private String serviceId;
    // 返回第三方的结果
    private String result;
    // 处理结果数据
    private String handleResult;
    // 业务处理需要到的参数
    private Dict args = Dict.create();
}
