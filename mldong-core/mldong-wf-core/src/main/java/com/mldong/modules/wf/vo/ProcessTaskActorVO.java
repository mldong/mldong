package com.mldong.modules.wf.vo;

import com.mldong.modules.wf.entity.ProcessTaskActor;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * <p>
 * 流程任务和参与人关系
 * </p>
 *
 * @author mldong
 * @since 2023-09-26
 */
@Data
@Schema(name = "ProcessTaskActorVO对象", description = "流程任务和参与人关系VO")
public class ProcessTaskActorVO extends ProcessTaskActor {
}
