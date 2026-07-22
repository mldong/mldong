package com.mldong.modules.sys.dto;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.io.Serializable;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Getter;
import lombok.Setter;
import javax.validation.constraints.*;
import com.mldong.validation.Groups;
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
@ApiModel(value = "SmsLogParam对象", description = "短信发送日志")
public class SmsLogParam implements Serializable {

    private static final long serialVersionUID = 1L;

    @ApiModelProperty(value = "主键", required = true)
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @NotNull(message = "主键不能为空", groups = {Groups.Update.class})
    private Long id;

    @ApiModelProperty(value = "TaskExecution 任务 ID")
    private Long taskId;

    @ApiModelProperty(value = "手机号", required = true)
    @NotBlank(message = "手机号不能为空")
    private String phone;

    @ApiModelProperty(value = "业务类型(与 sys_sms_template.biz_type 一致)", required = true)
    @NotNull(message = "业务类型(与 sys_sms_template.biz_type 一致)不能为空")
    private Integer bizType;

    @ApiModelProperty(value = "厂商:mock/aliyun/tencent")
    private String provider;

    @ApiModelProperty(value = "实际发送内容(渲染后)")
    private String content;

    @ApiModelProperty(value = "0:PENDING / 1:SUCCESS / 2:FAILED", required = true)
    @NotNull(message = "0:PENDING / 1:SUCCESS / 2:FAILED不能为空")
    private Integer status;

    @ApiModelProperty(value = "失败原因")
    private String errorMsg;

    @ApiModelProperty(value = "耗时(毫秒)")
    private Integer costMs;

    @ApiModelProperty(value = "客户端 IP")
    private String clientIp;


}
