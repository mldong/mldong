package com.mldong.modules.wf.dto;

import com.mldong.base.PageParam;
import com.mldong.modules.wf.entity.ProcessCcInstance;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Schema(description = "流程实例抄送分页参数")
@Data
// ==
public class ProcessCcInstancePageParam extends PageParam<ProcessCcInstance> {
}