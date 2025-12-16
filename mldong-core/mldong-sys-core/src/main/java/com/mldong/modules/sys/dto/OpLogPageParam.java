package com.mldong.modules.sys.dto;

import com.mldong.base.PageParam;
import com.mldong.modules.sys.entity.OpLog;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Data
@Schema(name = "OpLogPageParam", description = "系统操作日志表")
public class OpLogPageParam extends PageParam<OpLog> {
}