package com.mldong.modules.sys.dto;
import cn.hutool.core.lang.Dict;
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
 * 站内信
 * </p>
 *
 * @author mldong
 * @since 2026-04-29
 */
@Getter
@Setter
@TableName("sys_message")
@ApiModel(value = "MessageParam对象", description = "站内信")
public class MessageParam implements Serializable {

    private static final long serialVersionUID = 1L;

    @ApiModelProperty(value = "主键", required = true)
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @NotNull(message = "主键不能为空", groups = {Groups.Update.class})
    private Long id;

    @ApiModelProperty(value = "标题", required = true)
    @NotBlank(message = "标题不能为空")
    private String title;

    @ApiModelProperty(value = "消息内容")
    private String content;

    @ApiModelProperty(value = "消息类型", required = true)
    @NotNull(message = "消息类型不能为空")
    private Integer msgType;

    @ApiModelProperty(value = "业务类型", required = true)
    @NotBlank(message = "业务类型不能为空")
    private String bizType;

    @ApiModelProperty(value = "业务ID")
    private Long bizId;

    @ApiModelProperty(value = "接收人ID", required = true)
    @NotNull(message = "接收人ID不能为空")
    private Long receiverUserId;

    @ApiModelProperty("发送用户人ID")
    private Long senderUserId;

    @ApiModelProperty(value = "发送人显示名")
    private String senderName;

    @ApiModelProperty(value = "跳转链接")
    private String url;

    @ApiModelProperty(value = "扩展字段JSON")
    private String variable;
    @ApiModelProperty(value = "扩展字段")
    private Dict ext = Dict.create();

    @ApiModelProperty(value = "是否已读")
    private Integer isRead;


}
