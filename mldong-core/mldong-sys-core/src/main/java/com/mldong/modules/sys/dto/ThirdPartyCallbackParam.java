package com.mldong.modules.sys.dto;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.io.Serializable;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.Setter;
import jakarta.validation.constraints.*;
import com.mldong.validation.Groups;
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
@Schema(name = "ThirdPartyCallbackParam", description = "第三方回调处理")
public class ThirdPartyCallbackParam implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "主键")
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @NotNull(message = "主键不能为空", groups = {Groups.Update.class})
    private Long id;

    @Schema(description = "回调渠道(wx：微信；ali：支付宝；union银联)")
    @NotBlank(message = "回调渠道(wx：微信；ali：支付宝；union银联)不能为空")
    private String channelType;

    @Schema(description = "回调业务ID")
    private String serviceId;

    @Schema(description = "回调服务类型(wx_pay：微信支付回调，wx_refund微信退款回调)")
    @NotBlank(message = "回调服务类型(wx_pay：微信支付回调，wx_refund微信退款回调)不能为空")
    private String serviceType;

    @Schema(description = "回调请求正文")
    private String body;

    @Schema(description = "处理状态（0：未处理；1：处理成功：2：处理失败）")
    private Integer handleStatus;

    @Schema(description = "处理结果数据")
    private String handleResult;


}
