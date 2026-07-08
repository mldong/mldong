package com.mldong.modules.wf.dto;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.mldong.base.YesNoEnum;
import com.mldong.validation.Groups;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Getter;
import lombok.Setter;

import jakarta.validation.constraints.NotNull;
import java.io.Serializable;
/**
 * <p>
 * 流程设计
 * </p>
 *
 * @author mldong
 * @since 2023-09-25
 */
@Getter
@Setter
@TableName("wf_process_design")
@Schema(name = "ProcessDesignParam对象", description = "流程设计")
public class ProcessDesignParam implements Serializable {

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
    @Schema(description = "流程分类")
    private String type;
    @Schema(description = "图标")
    private String icon;
    @Schema(description = "是否已部署")
    private Integer isDeployed;
    @Schema(description = "备注")
    private String remark;
    private YesNoEnum updateProcessDefine = YesNoEnum.YES;

}
