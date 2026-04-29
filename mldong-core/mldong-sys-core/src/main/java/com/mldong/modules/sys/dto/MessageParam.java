package com.mldong.modules.sys.dto;

import cn.hutool.core.lang.Dict;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.mldong.validation.Groups;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

import java.io.Serializable;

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
@Schema(name = "MessageParam", description = "站内信")
public class MessageParam implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "主键")
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @NotNull(message = "主键不能为空", groups = {Groups.Update.class})
    private Long id;

    @Schema(description = "标题")
    @NotBlank(message = "标题不能为空")
    private String title;

    @Schema(description = "消息内容")
    private String content;

    @Schema(description = "消息类型")
    @NotNull(message = "消息类型不能为空")
    private Integer msgType;

    @Schema(description = "业务类型")
    @NotBlank(message = "业务类型不能为空")
    private String bizType;

    @Schema(description = "业务ID")
    private Long bizId;

    @Schema(description = "接收人ID")
    @NotNull(message = "接收人ID不能为空")
    private Long receiverUserId;

    @Schema(description = "发送用户ID")
    @NotNull(message = "发送用户ID不能为空")
    private Long senderUserId;

    @Schema(description = "发送人显示名")
    private String senderName;

    @Schema(description = "跳转链接")
    private String url;

    @Schema(description = "扩展字段JSON")
    private String variable;
    @Schema(description = "扩展字段")
    private Dict ext = Dict.create();
    @Schema(description = "是否已读")
    private Integer isRead;


}
