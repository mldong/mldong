package com.mldong.modules.sys.dto;

import com.mldong.base.PageParam;
import com.mldong.modules.sys.entity.SmsLog;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Data
@Schema(name = "SmsLogPageParam", description = "短信发送日志")
public class SmsLogPageParam extends PageParam<SmsLog> {
}