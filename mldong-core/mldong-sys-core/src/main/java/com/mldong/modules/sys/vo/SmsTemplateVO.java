package com.mldong.modules.sys.vo;

import com.mldong.modules.sys.entity.SmsTemplate;
import io.swagger.annotations.ApiModel;
import lombok.Data;

/**
 * <p>
 * 短信模板
 * </p>
 *
 * @author mldong
 * @since 2026-07-22
 */
@Data
@ApiModel(value = "SmsTemplateVO对象", description = "短信模板VO")
public class SmsTemplateVO extends SmsTemplate {
}
