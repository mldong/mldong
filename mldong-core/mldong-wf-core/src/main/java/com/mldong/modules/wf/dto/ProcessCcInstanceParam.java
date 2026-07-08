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
 * 流程实例抄送
 * </p>
 *
 * @author mldong
 * @since 2023-12-05
 */
@Getter
@Setter
@TableName("wf_process_cc_instance")
@Schema(name = "ProcessCcInstanceParam对象", description = "流程实例抄送")
public class ProcessCcInstanceParam implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "主键", required = true)
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @NotNull(message = "主键不能为空", groups = {Groups.Update.class})
    private Long id;

    @Schema(description = "流程实例ID", required = true)
    @NotNull(message = "流程实例ID不能为空")
    private Long processInstanceId;

    @Schema(description = "被抄送人ID", required = true)
    @NotBlank(message = "被抄送人ID不能为空")
    private String actorId;

    @Schema(description = "抄送状态(1:已读；0：未读)")
    private Integer state;


}
