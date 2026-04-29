package com.mldong.modules.sys.api;

import cn.hutool.core.lang.Dict;

import java.util.List;

/**
 * 通用站内信发送API
 * 所有业务模块（工作流、订单、系统、用户模块）统一调用
 *
 * @author mldong
 */
public interface MessageApi {

    /**
     * 1. 极简发送站内信（系统发送，仅需接收人+标题+内容）
     *
     * @param receiverUserId 接收人ID
     * @param title          消息标题
     * @param content        消息内容
     */
    void sendMessage(Long receiverUserId, String title, String content);

    /**
     * 2. 标准基础发送（带消息类型+业务类型）
     *
     * @param receiverUserId 接收人ID
     * @param title          消息标题
     * @param content        消息内容
     * @param msgType        消息类型 {@link com.mldong.modules.sys.enums.MessageTypeEnum}
     * @param bizType        业务类型（WORKFLOW/SYSTEM/ORDER等）
     */
    void sendMessage(Long receiverUserId,
                     String title,
                     String content,
                     Integer msgType,
                     String bizType);

    /**
     * 3. 常用完整版（带业务ID+跳转链接，工作流常用）
     *
     * @param receiverUserId 接收人ID
     * @param title          消息标题
     * @param content        消息内容
     * @param msgType        消息类型 1-待办 2-通知 3-预警
     * @param bizType        业务类型 {@link com.mldong.modules.sys.enums.MessageTypeEnum}
     * @param bizId          业务ID（流程实例ID/订单ID）
     * @param url            跳转链接
     */
    void sendMessage(Long receiverUserId,
                     String title,
                     String content,
                     Integer msgType,
                     String bizType,
                     Long bizId,
                     String url);

    /**
     * 4. 完整企业版（最全参数，包含发送人+扩展JSON）
     *
     * @param receiverUserId  接收人ID
     * @param title           消息标题
     * @param content         消息内容
     * @param msgType         消息类型 {@link com.mldong.modules.sys.enums.MessageTypeEnum}
     * @param bizType         业务类型
     * @param bizId           业务ID
     * @param url             跳转链接
     * @param senderUserId    发送人ID（系统传0）
     * @param senderName      发送人显示名称
     * @param ext        扩展信息
     */
    void sendMessage(Long receiverUserId,
                     String title,
                     String content,
                     Integer msgType,
                     String bizType,
                     Long bizId,
                     String url,
                     Long senderUserId,
                     String senderName,
                     Dict ext);

    // -------------------------------------------------------------------------

    /**
     * 5. 批量极简发送（多人接收，系统发送）
     *
     * @param receiverUserIds 接收人ID列表
     * @param title           消息标题
     * @param content         消息内容
     */
    void batchSendMessage(List<Long> receiverUserIds, String title, String content);

    /**
     * 6. 批量标准发送（带消息类型+业务类型）
     *
     * @param receiverUserIds 接收人ID列表
     * @param title           消息标题
     * @param content         消息内容
     * @param msgType         消息类型{@link com.mldong.modules.sys.enums.MessageTypeEnum}
     * @param bizType         业务类型
     */
    void batchSendMessage(List<Long> receiverUserIds,
                          String title,
                          String content,
                          Integer msgType,
                          String bizType);

    /**
     * 7. 批量完整版（推荐工作流批量通知使用）
     *
     * @param receiverUserIds 接收人ID列表
     * @param title           消息标题
     * @param content         消息内容
     * @param msgType         消息类型{@link com.mldong.modules.sys.enums.MessageTypeEnum}
     * @param bizType         业务类型
     * @param bizId           业务ID
     * @param url             跳转链接
     */
    void batchSendMessage(List<Long> receiverUserIds,
                          String title,
                          String content,
                          Integer msgType,
                          String bizType,
                          Long bizId,
                          String url);

    /**
     * 8. 批量终极企业版（全参数，支持扩展+发送人）
     *
     * @param receiverUserIds  接收人ID列表
     * @param title            消息标题
     * @param content          消息内容
     * @param msgType          消息类型{@link com.mldong.modules.sys.enums.MessageTypeEnum}
     * @param bizType          业务类型
     * @param bizId            业务ID
     * @param url              跳转链接
     * @param senderUserId     发送人ID
     * @param senderName       发送人显示名称
     * @param ext         扩展信息
     */
    void batchSendMessage(List<Long> receiverUserIds,
                          String title,
                          String content,
                          Integer msgType,
                          String bizType,
                          Long bizId,
                          String url,
                          Long senderUserId,
                          String senderName,
                          Dict ext);
}