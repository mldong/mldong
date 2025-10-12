package com.mldong.modules.sys.dto;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.io.Serializable;
import java.util.Date;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.Setter;
import jakarta.validation.constraints.*;
import com.mldong.validation.Groups;
/**
 * <p>
 * 已完成任务的历史归档
 * </p>
 *
 * @author mldong
 * @since 2025-10-12
 */
@Getter
@Setter
@TableName("sys_task_execution_history")
@Schema(name = "TaskExecutionHistoryParam", description = "已完成任务的历史归档")
public class TaskExecutionHistoryParam implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "主键")
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @NotNull(message = "主键不能为空", groups = {Groups.Update.class})
    private Long id;

    @Schema(description = "任务名称")
    @NotBlank(message = "任务名称不能为空")
    private String taskName;

    @Schema(description = "springbean名称")
    @NotBlank(message = "springbean名称不能为空")
    private String springBeanName;

    @Schema(description = "业务ID")
    @NotNull(message = "业务ID不能为空")
    private Long bizId;

    @Schema(description = "任务状态(2=成功, 9=失败-终态)")
    private Integer taskState;

    @Schema(description = "最新执行时间")
    private Date finishedTime;

    @Schema(description = "允许最大失败次数")
    private Integer allowMaxErrorCount;

    @Schema(description = "运行失败次数")
    private Integer errorCount;

    @Schema(description = "最近运行错误原因")
    private String errorReason;

    @Schema(description = "扩展属性JSON")
    private String variable;


}
