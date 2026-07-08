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
 * 菜单
 * </p>
 *
 * @author mldong
 * @since 2023-09-20
 */
@Getter
@Setter
@TableName("sys_menu")
@Schema(name = "MenuParam对象", description = "菜单")
public class MenuParam implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "菜单ID", required = true)
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @NotNull(message = "菜单ID不能为空", groups = {Groups.Update.class})
    private Long id;

    @Schema(description = "应用编码")
    private String appCode;

    @Schema(description = "父ID")
    private Long parentId;

    @Schema(description = "菜单名称", required = true)
    @NotBlank(message = "菜单名称不能为空")
    private String name;

    @Schema(description = "唯一编码", required = true)
    @NotBlank(message = "唯一编码不能为空")
    private String code;

    @Schema(description = "父ID集合")
    private String pids;

    @Schema(description = "菜单类型<sys_menu_type>")
    private Integer type;

    @Schema(description = "排序")
    private Long sort;

    @Schema(description = "路由地址")
    private String path;

    @Schema(description = "组件地址")
    private String component;

    @Schema(description = "菜单图标")
    private String icon;

    @Schema(description = "是否显示")
    private Integer isShow;

    @Schema(description = "是否链接")
    private Integer isLink;

    @Schema(description = "外部链接地址")
    private String url;

    @Schema(description = "是否启用")
    private Integer enabled;

    @Schema(description = "打开方式<sys_menu_open_type>")
    private Integer openType;

    @Schema(description = "是否缓存")
    private Integer isCache;

    @Schema(description = "是否同步")
    private Integer isSync;

    @Schema(description = "额外参数JSON")
    private String variable;
    @Schema(description = "扩展参数")
    private Dict ext = Dict.create();


}
