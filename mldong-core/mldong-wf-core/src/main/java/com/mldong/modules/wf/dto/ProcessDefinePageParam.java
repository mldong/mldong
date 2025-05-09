package com.mldong.modules.wf.dto;

import com.mldong.base.PageParam;
import com.mldong.modules.wf.entity.ProcessDefine;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Schema(description = "流程定义分页参数")
@Data
// ==
public class ProcessDefinePageParam extends PageParam<ProcessDefine> {
}