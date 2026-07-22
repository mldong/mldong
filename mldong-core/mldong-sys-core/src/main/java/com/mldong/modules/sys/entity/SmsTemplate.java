package com.mldong.modules.sys.entity;
import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import java.io.Serializable;
import java.util.Date;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Getter;
import lombok.Setter;

/**
 * <p>
 * 短信模板
 * </p>
 *
 * @author mldong
 * @since 2026-07-22
 */
@Getter
@Setter
@TableName("sys_sms_template")
@ApiModel(value = "SmsTemplate对象", description = "短信模板")
public class SmsTemplate implements Serializable  {

    private static final long serialVersionUID = 1L;

    @ApiModelProperty("主键")
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @ApiModelProperty("业务类型(对应业务方 XxxSmsBizTypeEnum.code)")
    private Integer bizType;

    @ApiModelProperty("模板编码(= SmsBizTypeEnum.name())")
    private String templateCode;

    @ApiModelProperty("厂商:mock/aliyun/tencent")
    private String provider;

    @ApiModelProperty("模板内容(含 ${code} 等占位符)")
    private String content;

    @ApiModelProperty("短信签名")
    private String signature;

    @ApiModelProperty("是否启用")
    private Integer enabled;

    @ApiModelProperty("备注")
    private String remark;

    @TableField(fill = FieldFill.INSERT)
    private Long createUser;

    @TableField(fill = FieldFill.INSERT)
    private Date createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private Long updateUser;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private Date updateTime;

    @TableField(fill = FieldFill.INSERT)
    @TableLogic
    private Integer isDeleted;

}
