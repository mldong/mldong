package com.mldong.modules.sys.dto;

import cn.hutool.core.lang.Dict;
import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.TableField;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

@Data
@Schema(name = "SyncRouteParam对象", description = "同步路由实体")
public class SyncRouteParam {
    @Schema(description = "应用编码")
    private String appCode;

    @Schema(description = "是否同步")
    private Integer isSync;

    @Schema(description = "父ID集合")
    private String pids;

    @Schema(description = "菜单名称")
    private String name;

    @Schema(description = "唯一编码")
    private String code;

    @Schema(description = "菜单类型<sys_menu_type>")
    private Integer type;

    @Schema(description = "排序")
    @TableField(fill = FieldFill.INSERT)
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

    @Schema(description = "启用是否")
    private Integer enabled;

    @Schema(description = "打开方式<sys_menu_open_type>")
    private Integer openType;

    @Schema(description = "是否缓存")
    private Integer isCache;

    @Schema(description = "额外参数JSON")
    private String variable;
    @Schema(description = "额外参数JSON-对象")
    private Dict ext = Dict.create();
    @Schema(description = "子菜单集合")
    private List<SyncRouteParam> children;
}
