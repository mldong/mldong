package com.mldong.modules.sys.dto;

import cn.hutool.core.lang.Dict;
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
 * 部门
 * </p>
 *
 * @author mldong
 * @since 2023-09-20
 */
@Getter
@Setter
@TableName("sys_dept")
@Schema(name = "DeptParam对象", description = "部门")
public class DeptParam implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "部门ID", required = true)
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @NotNull(message = "部门ID不能为空", groups = {Groups.Update.class})
    private Long id;

    @Schema(description = "父ID")
    private Long parentId;

    @Schema(description = "父ID集合")
    private String pids;

    @Schema(description = "部门名称", required = true)
    @NotBlank(message = "部门名称不能为空")
    private String name;

    @Schema(description = "唯一编码")
    private String code;

    @Schema(description = "排序")
    private Long sort;

    @Schema(description = "是否启用")
    private Integer enabled;

    @Schema(description = "部门负责人ID集合")
    private String leaderIds;

    @Schema(description = "分管领导ID")
    private Long mainLeaderId;

    @Schema(description = "备注")
    private String remark;

    @Schema(description = "扩展参数")
    private Dict ext = Dict.create();

}
