package com.mldong.modules.wf.dto;

import com.mldong.base.PageParam;
import com.mldong.modules.wf.entity.ProcessSurrogate;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Schema(description = "流程委托代理分页参数")
@Data
// ==
public class ProcessSurrogatePageParam extends PageParam<ProcessSurrogate> {
}