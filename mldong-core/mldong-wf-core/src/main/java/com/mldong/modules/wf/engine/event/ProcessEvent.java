package com.mldong.modules.wf.engine.event;

import cn.hutool.core.lang.Dict;
import com.mldong.modules.wf.enums.ProcessEventTypeEnum;
import lombok.Builder;
import lombok.Data;

/**
 * 流程开始事件
 * @author mldong
 * @date 2023/12/5
 */
@Data
@Builder
public class ProcessEvent {
    // 流程事件类型
    private ProcessEventTypeEnum eventType;
    // 执行源id(流程实例id,流程任务id)
    private Long sourceId;
    // 事件直传载荷（issues/115 转办起用，选填）：此前各 fire 点只带 eventType+sourceId，
    // 监听器要详情得反查库。转办按 spec 11 §11.3 码 7 的直传键带
    // instanceId/taskId/fromActor/toActor/operator，监听器免反查 tf_transferHistory。
    // 纯追加字段：既有 fire 点不传即为 null，监听器按枚举常量分派不受影响。
    private Dict data;
}
