package com.mldong.modules.sys.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * 发送结果 DTO
 *
 * @author mldong
 * @date 2026-07-22
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class SendResult implements Serializable {
    private static final long serialVersionUID = 1L;

    /**
     * 异步任务 ID(可在 sys_sms_log 通过 task_id 查询状态)
     */
    private Long taskId;
}