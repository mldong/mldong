package com.mldong.modules.sys.dto;

import com.mldong.base.PageParam;
import com.mldong.modules.sys.entity.VisLog;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Schema(description = "访问日志分页参数")
@Data
// ==
public class VisLogPageParam extends PageParam<VisLog> {
}