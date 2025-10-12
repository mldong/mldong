package com.mldong.modules.sys.vo;

import com.mldong.modules.sys.entity.TaskExecutionQueue;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * <p>
 * 待执行任务队列
 * </p>
 *
 * @author mldong
 * @since 2025-10-12
 */
@Data
@Schema(name = "TaskExecutionQueueVO对象", description = "待执行任务队列VO")
public class TaskExecutionQueueVO extends TaskExecutionQueue {
}
