package com.mldong.modules.sys.vo;

import com.mldong.modules.sys.entity.SmsTemplate;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * <p>
 * 短信模板
 * </p>
 *
 * @author mldong
 * @since 2026-07-23
 */
@Data
@Schema(name = "SmsTemplateVO对象", description = "短信模板VO")
public class SmsTemplateVO extends SmsTemplate {
}
