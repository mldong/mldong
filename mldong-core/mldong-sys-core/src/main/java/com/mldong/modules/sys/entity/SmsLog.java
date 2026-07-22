package com.mldong.modules.sys.entity;
import com.baomidou.mybatisplus.annotation.FieldFill;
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
 * 短信发送日志
 * </p>
 *
 * @author mldong
 * @since 2026-07-22
 */
@Getter
@Setter
@TableName("sys_sms_log")
@ApiModel(value = "SmsLog对象", description = "短信发送日志")
public class SmsLog implements Serializable  {

    private static final long serialVersionUID = 1L;

    @ApiModelProperty("主键")
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @ApiModelProperty("TaskExecution 任务 ID")
    private Long taskId;

    @ApiModelProperty("手机号")
    private String phone;

    @ApiModelProperty("业务类型(与 sys_sms_template.biz_type 一致)")
    private Integer bizType;

    @ApiModelProperty("厂商:mock/aliyun/tencent")
    private String provider;

    @ApiModelProperty("实际发送内容(渲染后)")
    private String content;

    @ApiModelProperty("0:PENDING / 1:SUCCESS / 2:FAILED")
    private Integer status;

    @ApiModelProperty("失败原因")
    private String errorMsg;

    @ApiModelProperty("耗时(毫秒)")
    private Integer costMs;

    @ApiModelProperty("客户端 IP")
    private String clientIp;

    @ApiModelProperty("创建时间")
    @TableField(fill = FieldFill.INSERT)
    private Date createTime;

    @ApiModelProperty("更新时间")
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private Date updateTime;

}
