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
 * 部门
 * </p>
 *
 * @author mldong
 * @since 2023-09-21
 */
@Getter
@Setter
@TableName("sys_dept")
@Schema(name = "Dept对象", description = "部门")
public class Dept implements Serializable ,INode {

    private static final long serialVersionUID = 1L;

    @Schema(description = "部门ID")
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @Schema(description = "父ID")
    private Long parentId;

    @Schema(description = "父ID集合")
    private String pids;

    @Schema(description = "部门名称")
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

    @Schema(description = "扩展字段JSON")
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
