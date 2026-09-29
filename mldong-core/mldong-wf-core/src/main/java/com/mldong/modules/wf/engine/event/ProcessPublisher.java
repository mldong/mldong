package com.mldong.modules.wf.engine.event;

import com.mldong.modules.wf.engine.core.ServiceContext;
import lombok.extern.slf4j.Slf4j;

import java.util.List;

/**
 * 流程事件发布者类
 * @author mldong
 * @date 2023/12/5
 */
@Slf4j
public class ProcessPublisher {
    // 事件通知方法
    public static void notify(ProcessEvent event) {
        // 这里直接从上下文中获取所有的监听器，并调用监听器的onEvent方法==>通知
        List<ProcessEventListener> processEventListenerList = ServiceContext.findList(ProcessEventListener.class);
        // issues/140-b：逐支监听器隔离。fire 点都在 @Transactional 内（StartModel/EndProcessHandler/
        // CreateTaskHandler/ProcessTaskServiceImpl 四处），此前 forEach 不包 try/catch ⇒
        // 任一个坏监听器抛异常，会把"审批 already 落库"这一步连带回滚，用户看到的是审批白办。
        // 现在单支异常只隔离该支并落 ERROR 日志（日志必须带原因：监听器类名＋事件类型＋源 id），
        // 其余监听器照旧收到事件。
        processEventListenerList.forEach(processEventListener -> {
            try {
                processEventListener.onEvent(event);
            } catch (Exception e) {
                log.error("流程事件监听器执行失败已隔离（不影响主流程与其它监听器）：listener={}, eventType={}, sourceId={}",
                        processEventListener.getClass().getName(),
                        event == null ? "null" : event.getEventType(),
                        event == null ? "null" : event.getSourceId(), e);
            }
        });
    }
}
