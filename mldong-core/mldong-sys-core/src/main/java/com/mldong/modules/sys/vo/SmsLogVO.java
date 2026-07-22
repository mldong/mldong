package com.mldong.modules.sys.vo;

import com.mldong.modules.sys.entity.SmsLog;
import io.swagger.annotations.ApiModel;
import lombok.Data;

/**
 * <p>
 * 短信发送日志
 * </p>
 *
 * @author mldong
 * @since 2026-07-22
 */
@Data
@ApiModel(value = "SmsLogVO对象", description = "短信发送日志VO")
public class SmsLogVO extends SmsLog {
}
