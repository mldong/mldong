package com.mldong.modules.sys.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.io.Serializable;
import java.util.Date;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.Setter;

/**
 * <p>
 * 短信发送日志
 * </p>
 *
 * @author mldong
 * @since 2026-07-23
 */
@Getter
@Setter
@TableName("sys_sms_log")
@Schema(name = "SmsLog", description = "短信发送日志")
public class SmsLog implements Serializable  {

    private static final long serialVersionUID = 1L;

    @Schema(description = "主键")
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @Schema(description = "TaskExecution 任务 ID")
    private Long taskId;

    @Schema(description = "手机号")
    private String phone;

    @Schema(description = "业务类型(与 sys_sms_template.biz_type 一致)")
    private Integer bizType;

    @Schema(description = "厂商:mock/aliyun/tencent")
    private String provider;

    @Schema(description = "实际发送内容(渲染后)")
    private String content;

    @Schema(description = "0:PENDING / 1:SUCCESS / 2:FAILED")
    private Integer status;

    @Schema(description = "失败原因")
    private String errorMsg;

    @Schema(description = "耗时(毫秒)")
    private Integer costMs;

    @Schema(description = "客户端 IP")
    private String clientIp;

    @Schema(description = "创建时间")
    @TableField(fill = FieldFill.INSERT)
    private Date createTime;

    @Schema(description = "更新时间")
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private Date updateTime;
}
