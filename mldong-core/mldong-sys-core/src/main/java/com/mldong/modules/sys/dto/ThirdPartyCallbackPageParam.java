package com.mldong.modules.sys.dto;

import com.mldong.base.PageParam;
import com.mldong.modules.sys.entity.ThirdPartyCallback;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Data
@Schema(name = "ThirdPartyCallbackPageParam", description = "第三方回调处理")
public class ThirdPartyCallbackPageParam extends PageParam<ThirdPartyCallback> {
}