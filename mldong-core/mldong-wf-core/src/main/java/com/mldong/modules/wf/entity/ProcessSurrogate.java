package com.mldong.modules.wf.entity;
import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.io.Serializable;
import java.util.Date;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Getter;
import lombok.Setter;

/**
 * <p>
 * 流程委托代理
 * </p>
 *
 * @author mldong
 * @since 2023-12-06
 */
@Getter
@Setter
@TableName("wf_process_surrogate")
@ApiModel(value = "ProcessSurrogate对象", description = "流程委托代理")
public class ProcessSurrogate implements Serializable  {

    private static final long serialVersionUID = 1L;

    @ApiModelProperty("主键")
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    // issues/236 R68①／R94③：委托 update 是「全行更新」语义——载荷缺键（null）即清空该列，
    // 与 jeeflow 七引擎 applySurrogateFields 同形；MP 默认的「null 不进 SET」保留档会让
    // 「只改启停」顺带留着旧流程名/旧窗口，跨栈读同一份载荷得到不同行状态。
    // operator 是 spec06 §4.5 的唯一专例（不由载荷决定），故不加注解、保持服务层强制赋值。
    @ApiModelProperty("流程名称")
    @TableField(updateStrategy = FieldStrategy.IGNORED)
    private String processName;

    @ApiModelProperty("授权人")
    private String operator;

    @ApiModelProperty("代理人")
    @TableField(updateStrategy = FieldStrategy.IGNORED)
    private String surrogate;

    @ApiModelProperty("授权开始时间")
    @TableField(updateStrategy = FieldStrategy.IGNORED)
    private Date startTime;

    @ApiModelProperty("授权结束时间")
    @TableField(updateStrategy = FieldStrategy.IGNORED)
    private Date endTime;

    @ApiModelProperty("是否启用")
    @TableField(updateStrategy = FieldStrategy.IGNORED)
    private Integer enabled;

    @ApiModelProperty("创建时间")
    @TableField(fill = FieldFill.INSERT)
    private Date createTime;

    @ApiModelProperty("创建用户")
    @TableField(fill = FieldFill.INSERT)
    private String createUser;

    @ApiModelProperty("更新时间")
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private Date updateTime;

    @ApiModelProperty("更新用户")
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private String updateUser;

}
