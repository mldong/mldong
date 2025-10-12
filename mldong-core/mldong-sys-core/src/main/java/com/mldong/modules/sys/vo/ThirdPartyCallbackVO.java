package com.mldong.modules.sys.vo;

import com.mldong.modules.sys.entity.ThirdPartyCallback;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * <p>
 * 第三方回调处理
 * </p>
 *
 * @author mldong
 * @since 2025-10-12
 */
@Data
@Schema(name = "ThirdPartyCallbackVO对象", description = "第三方回调处理VO")
public class ThirdPartyCallbackVO extends ThirdPartyCallback {
}
