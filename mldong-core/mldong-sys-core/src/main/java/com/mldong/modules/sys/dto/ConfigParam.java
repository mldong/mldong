package com.mldong.modules.sys.dto;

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
 * 配置
 * </p>
 *
 * @author mldong
 * @since 2023-09-21
 */
@Getter
@Setter
@TableName("sys_config")
@Schema(name = "ConfigParam对象", description = "配置")
public class ConfigParam implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "配置ID", required = true)
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @NotNull(message = "配置ID不能为空", groups = {Groups.Update.class})
    private Long id;

    @Schema(description = "配置名称", required = true)
    @NotBlank(message = "配置名称不能为空")
    private String name;

    @Schema(description = "唯一编码", required = true)
    @NotBlank(message = "唯一编码不能为空")
    private String code;

    @Schema(description = "分组编码", required = true)
    @NotBlank(message = "分组编码不能为空")
    private String groupCode;

    @Schema(description = "配置内容")
    private String content;

    @Schema(description = "是否系统")
    private Integer isSys;

    @Schema(description = "是否启用")
    private Integer enabled;

    @Schema(description = "备注")
    private String remark;


}
