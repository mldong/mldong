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
 * 短信模板
 * </p>
 *
 * @author mldong
 * @since 2026-07-23
 */
@Getter
@Setter
@TableName("sys_sms_template")
@Schema(name = "SmsTemplateParam", description = "短信模板")
public class SmsTemplateParam implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "主键")
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @NotNull(message = "主键不能为空", groups = {Groups.Update.class})
    private Long id;

    @Schema(description = "业务类型(对应业务方 XxxSmsBizTypeEnum.code)")
    @NotNull(message = "业务类型(对应业务方 XxxSmsBizTypeEnum.code)不能为空")
    private Integer bizType;

    @Schema(description = "模板编码(= SmsBizTypeEnum.name())")
    @NotBlank(message = "模板编码(= SmsBizTypeEnum.name())不能为空")
    private String templateCode;

    @Schema(description = "厂商:mock/aliyun/tencent")
    @NotBlank(message = "厂商:mock/aliyun/tencent不能为空")
    private String provider;

    @Schema(description = "模板内容(含 ${code} 等占位符)")
    @NotBlank(message = "模板内容(含 ${code} 等占位符)不能为空")
    private String content;

    @Schema(description = "短信签名")
    private String signature;

    @Schema(description = "是否启用")
    private Integer enabled;

    @Schema(description = "备注")
    private String remark;


}
