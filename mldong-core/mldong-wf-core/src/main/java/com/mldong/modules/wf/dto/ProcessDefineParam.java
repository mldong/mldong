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
 * 流程定义
 * </p>
 *
 * @author mldong
 * @since 2023-09-26
 */
@Getter
@Setter
@TableName("wf_process_define")
@Schema(name = "ProcessDefineParam对象", description = "流程定义")
public class ProcessDefineParam implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "主键", required = true)
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @NotNull(message = "主键不能为空", groups = {Groups.Update.class})
    private Long id;

    @Schema(description = "唯一编码", required = true)
    @NotBlank(message = "唯一编码不能为空")
    private String name;

    @Schema(description = "显示名称", required = true)
    @NotBlank(message = "显示名称不能为空")
    private String displayName;

    @Schema(description = "流程类型")
    private String type;

    @Schema(description = "流程是否可用(1可用；0不可用)")
    private Integer state;

    @Schema(description = "流程模型定义")
    private byte[] content;

    @Schema(description = "版本")
    private Integer version;


}
