package com.mldong.captcha;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 图片验证码入参
 * @author mldong
 * @date 2024/2/28
 */
@Data
public class CaptchaParam {
    @Schema(description = "图片宽度")
    private Integer width;
    @Schema(description = "图片高度")
    private Integer height;
    @Schema(description = "字符长度")
    private Integer len;
    @Schema(description = "字符类型")
    private Integer charType;
}
