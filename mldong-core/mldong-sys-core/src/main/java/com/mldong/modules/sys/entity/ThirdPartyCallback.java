package com.mldong.modules.sys.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import java.io.Serializable;
import java.util.Date;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.Setter;

/**
 * <p>
 * 第三方回调处理
 * </p>
 *
 * @author mldong
 * @since 2025-10-12
 */
@Getter
@Setter
@TableName("sys_third_party_callback")
@Schema(name = "ThirdPartyCallback", description = "第三方回调处理")
public class ThirdPartyCallback implements Serializable  {

    private static final long serialVersionUID = 1L;

    @Schema(description = "主键")
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @Schema(description = "回调渠道(wx：微信；ali：支付宝；union银联)")
    private String channelType;

    @Schema(description = "回调业务ID")
    private String serviceId;

    @Schema(description = "回调服务类型(wx_pay：微信支付回调，wx_refund微信退款回调)")
    private String serviceType;

    @Schema(description = "回调请求正文")
    private String body;

    @Schema(description = "处理状态（0：未处理；1：处理成功：2：处理失败）")
    private Integer handleStatus;

    @Schema(description = "处理结果数据")
    private String handleResult;

    @Schema(description = "创建时间")
    @TableField(fill = FieldFill.INSERT)
    private Date createTime;

    @Schema(description = "创建时间")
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
}
