package com.mldong.modules.wf.dto;

import com.mldong.base.PageParam;
import com.mldong.base.YesNoEnum;
import com.mldong.modules.wf.entity.ProcessInstance;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Schema(description = "流程实例分页参数")
@Data
// ==
public class ProcessInstancePageParam extends PageParam<ProcessInstance> {
    private YesNoEnum isCC=YesNoEnum.NO;
}