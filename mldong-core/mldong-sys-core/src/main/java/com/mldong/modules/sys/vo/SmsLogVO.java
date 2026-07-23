package com.mldong.modules.sys.vo;

import com.mldong.modules.sys.entity.SmsLog;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * <p>
 * 短信发送日志
 * </p>
 *
 * @author mldong
 * @since 2026-07-23
 */
@Data
@Schema(name = "SmsLogVO对象", description = "短信发送日志VO")
public class SmsLogVO extends SmsLog {
}
