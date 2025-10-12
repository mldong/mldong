package com.mldong.modules.sys.dto;

import com.mldong.base.PageParam;
import com.mldong.modules.sys.entity.TaskExecutionQueue;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Data
@Schema(name = "TaskExecutionQueuePageParam", description = "待执行任务队列")
public class TaskExecutionQueuePageParam extends PageParam<TaskExecutionQueue> {
}