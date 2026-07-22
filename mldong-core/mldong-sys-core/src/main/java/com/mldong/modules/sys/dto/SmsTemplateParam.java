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
 * 短信模板
 * </p>
 *
 * @author mldong
 * @since 2026-07-22
 */
@Getter
@Setter
@TableName("sys_sms_template")
@ApiModel(value = "SmsTemplateParam对象", description = "短信模板")
public class SmsTemplateParam implements Serializable {

    private static final long serialVersionUID = 1L;

    @ApiModelProperty(value = "主键", required = true)
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @NotNull(message = "主键不能为空", groups = {Groups.Update.class})
    private Long id;

    @ApiModelProperty(value = "业务类型(对应业务方 XxxSmsBizTypeEnum.code)", required = true)
    @NotNull(message = "业务类型(对应业务方 XxxSmsBizTypeEnum.code)不能为空")
    private Integer bizType;

    @ApiModelProperty(value = "模板编码(= SmsBizTypeEnum.name())", required = true)
    @NotBlank(message = "模板编码(= SmsBizTypeEnum.name())不能为空")
    private String templateCode;

    @ApiModelProperty(value = "厂商:mock/aliyun/tencent", required = true)
    @NotBlank(message = "厂商:mock/aliyun/tencent不能为空")
    private String provider;

    @ApiModelProperty(value = "模板内容(含 ${code} 等占位符)", required = true)
    @NotBlank(message = "模板内容(含 ${code} 等占位符)不能为空")
    private String content;

    @ApiModelProperty(value = "短信签名")
    private String signature;

    @ApiModelProperty(value = "是否启用")
    private Integer enabled;

    @ApiModelProperty(value = "备注")
    private String remark;


}
