package com.mldong.modules.sys.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * SmsSender.send() 返回值
 *
 * @author mldong
 * @date 2026-07-22
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class SmsSendResult implements Serializable {
    private static final long serialVersionUID = 1L;

    /**
     * 是否发送成功
     */
    private Boolean success;

    /**
     * 厂商返回的消息 ID(用于排查)
     */
    private String messageId;

    /**
     * 错误信息(失败时填写)
     */
    private String errorMessage;

    public static SmsSendResult success(String messageId) {
        return new SmsSendResult(true, messageId, null);
    }

    public static SmsSendResult failure(String errorMessage) {
        return new SmsSendResult(false, null, errorMessage);
    }
}