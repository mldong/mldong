package com.mldong.modules.sys.provider;

import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.lang.Dict;
import cn.hutool.core.util.ObjectUtil;
import com.mldong.modules.sys.api.MessageApi;
import com.mldong.modules.sys.api.UserApi;
import com.mldong.modules.sys.dto.MessageParam;
import com.mldong.modules.sys.enums.MessageTypeEnum;
import com.mldong.modules.sys.service.MessageService;
import com.mldong.util.JsonTool;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.List;

@Slf4j
@Component
@RequiredArgsConstructor
public class MessageProvider implements MessageApi {

    private static final Long SYSTEM_SENDER_ID = 0L;
    private static final String SYSTEM_SENDER_NAME = "系统";
    private static final String UNKNOWN_USER_NAME = "未知用户";
    private static final String DEFAULT_BIZ_TYPE = "SYSTEM";
    private static final Integer DEFAULT_MSG_TYPE = MessageTypeEnum.NOTICE.getCode();

    private final MessageService messageService;
    private final UserApi userApi;


    @Override
    public void sendMessage(Long receiverUserId, String title, String content) {
        sendMessage(receiverUserId, title, content, null, null, null, null, null, null, null);
    }

    @Override
    public void sendMessage(Long receiverUserId, String title, String content, Integer msgType, String bizType) {
        sendMessage(receiverUserId, title, content, msgType, bizType, null, null, null, null, null);
    }

    @Override
    public void sendMessage(Long receiverUserId, String title, String content, Integer msgType, String bizType, Long bizId, String url) {
        sendMessage(receiverUserId, title, content, msgType, bizType, bizId, url, null, null, null);
    }

    @Override
    public void sendMessage(Long receiverUserId, String title, String content, Integer msgType, String bizType, Long bizId, String url, Long senderUserId, String senderName, Dict ext) {
        try {
            if (ObjectUtil.isEmpty(receiverUserId)) {
                log.warn("接收人ID不能为空");
                return;
            }

            if (ObjectUtil.isEmpty(title)) {
                log.warn("消息标题不能为空");
                return;
            }

            MessageParam param = new MessageParam();
            param.setReceiverUserId(receiverUserId);
            param.setTitle(title);
            param.setContent(content);
            param.setMsgType(msgType != null ? msgType : DEFAULT_MSG_TYPE);
            param.setBizType(ObjectUtil.isNotEmpty(bizType) ? bizType : DEFAULT_BIZ_TYPE);
            param.setBizId(bizId);
            param.setUrl(url);

            resolveSenderInfo(param, senderUserId, senderName);

            if (ObjectUtil.isNotEmpty(ext)) {
                param.setVariable(JsonTool.toJson(ext));
            } else {
                param.setVariable("{}");
            }

            param.setIsRead(0);

            boolean success = messageService.save(param);
            if (success) {
                log.info("发送站内信成功 - receiverUserId: {}, title: {}, senderUserId: {}",
                        receiverUserId, title, param.getSenderUserId());
            } else {
                log.error("发送站内信失败 - receiverUserId: {}, title: {}", receiverUserId, title);
            }
        } catch (Exception e) {
            log.error("发送站内信异常 - receiverUserId: {}, title: {}", receiverUserId, title, e);
        }
    }

    @Override
    public void batchSendMessage(List<Long> receiverUserIds, String title, String content) {
        batchSendMessage(receiverUserIds, title, content, null, null, null, null, null, null, null);
    }

    @Override
    public void batchSendMessage(List<Long> receiverUserIds, String title, String content, Integer msgType, String bizType) {
        batchSendMessage(receiverUserIds, title, content, msgType, bizType, null, null, null, null, null);
    }

    @Override
    public void batchSendMessage(List<Long> receiverUserIds, String title, String content, Integer msgType, String bizType, Long bizId, String url) {
        batchSendMessage(receiverUserIds, title, content, msgType, bizType, bizId, url, null, null, null);
    }

    @Override
    public void batchSendMessage(List<Long> receiverUserIds, String title, String content, Integer msgType, String bizType, Long bizId, String url, Long senderUserId, String senderName, Dict ext) {
        try {
            if (CollectionUtil.isEmpty(receiverUserIds)) {
                log.warn("接收人列表不能为空");
                return;
            }

            if (ObjectUtil.isEmpty(title)) {
                log.warn("消息标题不能为空");
                return;
            }

            SenderInfo senderInfo = resolveSenderInfo(senderUserId, senderName);

            int successCount = 0;
            int failCount = 0;

            for (Long receiverUserId : receiverUserIds) {
                try {
                    MessageParam param = new MessageParam();
                    param.setReceiverUserId(receiverUserId);
                    param.setTitle(title);
                    param.setContent(content);
                    param.setMsgType(msgType != null ? msgType : DEFAULT_MSG_TYPE);
                    param.setBizType(ObjectUtil.isNotEmpty(bizType) ? bizType : DEFAULT_BIZ_TYPE);
                    param.setBizId(bizId);
                    param.setUrl(url);
                    param.setSenderUserId(senderInfo.senderUserId);
                    param.setSenderName(senderInfo.senderName);

                    if (ObjectUtil.isNotEmpty(ext)) {
                        param.setVariable(JsonTool.toJson(ext));
                    } else {
                        param.setVariable("{}");
                    }

                    param.setIsRead(0);

                    boolean success = messageService.save(param);
                    if (success) {
                        successCount++;
                    } else {
                        failCount++;
                        log.error("批量发送站内信失败 - receiverUserId: {}, title: {}", receiverUserId, title);
                    }
                } catch (Exception e) {
                    failCount++;
                    log.error("批量发送站内信异常 - receiverUserId: {}, title: {}", receiverUserId, title, e);
                }
            }

            log.info("批量发送站内信完成 - 总数: {}, 成功: {}, 失败: {}, title: {}",
                    receiverUserIds.size(), successCount, failCount, title);
        } catch (Exception e) {
            log.error("批量发送站内信异常 - title: {}", title, e);
        }
    }

    private void resolveSenderInfo(MessageParam param, Long senderUserId, String senderName) {
        if (ObjectUtil.isEmpty(senderUserId) || senderUserId == 0) {
            param.setSenderUserId(SYSTEM_SENDER_ID);
            param.setSenderName(ObjectUtil.isNotEmpty(senderName) ? senderName : SYSTEM_SENDER_NAME);
        } else {
            param.setSenderUserId(senderUserId);
            if (ObjectUtil.isEmpty(senderName)) {
                Dict userInfo = userApi.findById(senderUserId);
                if (ObjectUtil.isNotEmpty(userInfo)) {
                    param.setSenderName(userInfo.get("realName", UNKNOWN_USER_NAME));
                } else {
                    param.setSenderName(UNKNOWN_USER_NAME);
                }
            } else {
                param.setSenderName(senderName);
            }
        }
    }

    private SenderInfo resolveSenderInfo(Long senderUserId, String senderName) {
        SenderInfo info = new SenderInfo();

        if (ObjectUtil.isEmpty(senderUserId) || senderUserId == 0) {
            info.senderUserId = SYSTEM_SENDER_ID;
            info.senderName = ObjectUtil.isNotEmpty(senderName) ? senderName : SYSTEM_SENDER_NAME;
        } else {
            info.senderUserId = senderUserId;
            if (ObjectUtil.isEmpty(senderName)) {
                Dict userInfo = userApi.findById(senderUserId);
                if (ObjectUtil.isNotEmpty(userInfo)) {
                    info.senderName = userInfo.get("realName", UNKNOWN_USER_NAME);
                } else {
                    info.senderName = UNKNOWN_USER_NAME;
                }
            } else {
                info.senderName = senderName;
            }
        }

        return info;
    }

    private static class SenderInfo {
        Long senderUserId;
        String senderName;
    }
}
