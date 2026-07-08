package com.mldong.modules.wf.dto;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.mldong.validation.Groups;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Getter;
import lombok.Setter;

import jakarta.validation.constraints.NotNull;
import java.io.Serializable;
/**
 * <p>
 * 流程任务和参与人关系
 * </p>
 *
 * @author mldong
 * @since 2023-09-26
 */
@Getter
@Setter
@TableName("wf_process_task_actor")
@Schema(name = "ProcessTaskActorParam对象", description = "流程任务和参与人关系")
public class ProcessTaskActorParam implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "主键", required = true)
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @NotNull(message = "主键不能为空", groups = {Groups.Update.class})
    private Long id;

    @Schema(description = "流程任务ID", required = true)
    @NotNull(message = "流程任务ID不能为空")
    private Long processTaskId;

    @Schema(description = "参与者ID", required = true)
    @NotBlank(message = "参与者ID不能为空")
    private String actorId;


}
