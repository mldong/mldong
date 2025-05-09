package com.mldong.modules.wf.dto;

import com.mldong.base.PageParam;
import com.mldong.modules.wf.entity.ProcessDesign;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Schema(name = "ProcessDesignPageParam对象", description = "流程设计分页参数")
@Data
// ==
public class ProcessDesignPageParam extends PageParam<ProcessDesign> {
}