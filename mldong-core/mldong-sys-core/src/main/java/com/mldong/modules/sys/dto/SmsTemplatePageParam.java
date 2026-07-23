package com.mldong.modules.sys.dto;

import com.mldong.base.PageParam;
import com.mldong.modules.sys.entity.SmsTemplate;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Data
@Schema(name = "SmsTemplatePageParam", description = "短信模板")
public class SmsTemplatePageParam extends PageParam<SmsTemplate> {
}