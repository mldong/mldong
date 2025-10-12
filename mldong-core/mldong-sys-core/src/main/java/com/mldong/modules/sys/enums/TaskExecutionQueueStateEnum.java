package com.mldong.modules.sys.enums;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import com.mldong.annotation.DictEnum;
import com.mldong.base.CodedEnum;

@DictEnum(key = "sys_task_execution_queue_state", name = "任务队列状态")
public enum TaskExecutionQueueStateEnum implements CodedEnum {
    NOT_STARTED(0, "未开始"),
    EXECUTING(1, "执行中"),
    FAILED_RETRY(9, "执行失败-待重试");
    ;
    private Integer code;
    private String message;

    @JsonCreator
    public static TaskExecutionQueueStateEnum forValue(Object value) {
        return CodedEnum.codeOf(TaskExecutionQueueStateEnum.class, value).get();
    }

    TaskExecutionQueueStateEnum(Integer code, String message) {
        this.code = code;
        this.message = message;
    }
    @JsonValue
    @Override
    public Integer getCode() {
        return this.code;
    }

    @Override
    public String getMessage() {
        return this.message;
    }
}
