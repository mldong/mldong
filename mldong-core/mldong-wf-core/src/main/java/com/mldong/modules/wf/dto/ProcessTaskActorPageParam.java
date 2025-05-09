package com.mldong.modules.wf.dto;

import com.mldong.base.PageParam;
import com.mldong.modules.wf.entity.ProcessTaskActor;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Schema(description = "流程任务和参与人关系分页参数")
@Data
// ==
public class ProcessTaskActorPageParam extends PageParam<ProcessTaskActor> {
}