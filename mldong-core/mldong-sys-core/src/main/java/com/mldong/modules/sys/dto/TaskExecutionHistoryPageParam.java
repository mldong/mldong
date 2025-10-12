package com.mldong.modules.sys.dto;

import com.mldong.base.PageParam;
import com.mldong.modules.sys.entity.TaskExecutionHistory;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Data
@Schema(name = "TaskExecutionHistoryPageParam", description = "已完成任务的历史归档")
public class TaskExecutionHistoryPageParam extends PageParam<TaskExecutionHistory> {
}