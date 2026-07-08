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
 * 关联的第三方账号
 * </p>
 *
 * @author mldong
 * @since 2024-08-19
 */
@Getter
@Setter
@TableName("sys_rel_third_account")
@Schema(name = "RelThirdAccountParam对象", description = "关联的第三方账号")
public class RelThirdAccountParam implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "主键", required = true)
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @NotNull(message = "主键不能为空", groups = {Groups.Update.class})
    private Long id;

    @Schema(description = "用户ID", required = true)
    @NotNull(message = "用户ID不能为空")
    private Long userId;

    @Schema(description = "第三方账号", required = true)
    @NotBlank(message = "第三方账号不能为空")
    private String thirdAccount;

    @Schema(description = "第三方账号类型", required = true)
    @NotBlank(message = "第三方账号类型不能为空")
    private String thirdType;


}
