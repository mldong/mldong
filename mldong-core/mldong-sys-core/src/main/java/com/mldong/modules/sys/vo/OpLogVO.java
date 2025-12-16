package com.mldong.modules.sys.vo;

import com.mldong.modules.sys.entity.OpLog;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * <p>
 * 系统操作日志表
 * </p>
 *
 * @author mldong
 * @since 2025-12-16
 */
@Data
@Schema(name = "OpLogVO对象", description = "系统操作日志表VO")
public class OpLogVO extends OpLog {
}
