package com.mldong.modules.wf.enums;

import com.mldong.annotation.DictEnum;
import com.mldong.base.CodedEnum;

/**
 * @author mldong
 * @date 2023/12/5
 */
@DictEnum(key = "wf_process_event_type_enum", name = "流程事件类型")
public enum ProcessEventTypeEnum implements CodedEnum {
    PROCESS_INSTANCE_START(1,"流程实例开始事件"),
    PROCESS_INSTANCE_END(2, "流程实例结束事件"),
    PROCESS_TASK_START(3, "流程任务开始事件"),
    // issues/140：码位从 4 挪到 10（与 boot2 同步，两仓是同一份代码的机械移植）。
    // 撞号事实：内置版的 4 是活码 PROCESS_TASK_END（ProcessTaskServiceImpl 两处 fire），
    // 而 jeeflow/spec 11 的 A 套里 4 = CC_CREATE（抄送创建，八语言已随 1.8.35 档发布）。
    // 同一进程同时挂两套监听器时码 4 会被两边互接 ⇒ 内置版让位到 spec 11 的"10+ 扩展预留段"。
    PROCESS_TASK_END(10, "流程任务结束事件"),
    ;
    private final Integer code;

    private final String message;


    ProcessEventTypeEnum(Integer code, String message) {
        this.code = code;
        this.message = message;
    }

    public Integer getCode() {
        return code;
    }

    public String getMessage() {
        return message;
    }
}
