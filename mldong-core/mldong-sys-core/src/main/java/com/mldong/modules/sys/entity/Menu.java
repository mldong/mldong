package com.mldong.modules.sys.entity;
import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import java.io.Serializable;
import java.util.Date;
import com.mldong.tree.INode;
import java.util.List;
import java.util.ArrayList;
import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.Setter;

/**
 * <p>
 * 菜单
 * </p>
 *
 * @author mldong
 * @since 2023-09-21
 */
@Getter
@Setter
@TableName("sys_menu")
@Schema(name = "Menu对象", description = "菜单")
public class Menu implements Serializable ,INode {

    private static final long serialVersionUID = 1L;

    @Schema(description = "菜单ID")
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @Schema(description = "应用编码")
    private String appCode;

    @Schema(description = "父ID")
    private Long parentId;

    @Schema(description = "菜单名称")
    private String name;

    @Schema(description = "唯一编码")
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

    @Schema(description = "创建时间")
    @TableField(fill = FieldFill.INSERT)
    private Date createTime;

    @Schema(description = "创建用户")
    @TableField(fill = FieldFill.INSERT)
    private Long createUser;

    @Schema(description = "更新时间")
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private Date updateTime;

    @Schema(description = "更新用户")
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private Long updateUser;

    @Schema(description = "是否删除")
    @TableField(fill = FieldFill.INSERT)
    @TableLogic
    private Integer isDeleted;
    @TableField(exist = false)
    @JsonInclude(JsonInclude.Include.NON_EMPTY)
    private List<INode> children;
    @Override
    public List<INode> getChildren() {
        if(children == null) {
            children = new ArrayList<>();
        }
        return children;
    }

}
