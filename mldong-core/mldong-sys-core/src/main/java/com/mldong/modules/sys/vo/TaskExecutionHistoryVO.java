package com.mldong.modules.sys.vo;

import com.mldong.modules.sys.entity.TaskExecutionHistory;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * <p>
 * 已完成任务的历史归档
 * </p>
 *
 * @author mldong
 * @since 2025-10-12
 */
@Data
@Schema(name = "TaskExecutionHistoryVO对象", description = "已完成任务的历史归档VO")
public class TaskExecutionHistoryVO extends TaskExecutionHistory {
}
