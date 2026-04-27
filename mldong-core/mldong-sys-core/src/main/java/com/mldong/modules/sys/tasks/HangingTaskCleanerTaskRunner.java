package com.mldong.modules.sys.tasks;

import com.mldong.modules.sys.api.TaskExecutionApi;
import com.mldong.timer.TimerTaskRunner;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 挂起任务清理定时任务
 * @author mldong
 * @date 2026-04-27
 */
@Component
@RequiredArgsConstructor
public class HangingTaskCleanerTaskRunner implements TimerTaskRunner {
    private final TaskExecutionApi taskExecutionApi;
    @Override
    public void action() {
        taskExecutionApi.resetHangingTasks(10);
    }

    @Override
    public String getCron() {
        return "0 0/5 * * * ?";
    }

    @Override
    public boolean isXxlJob() {
        return false;
    }

    @Override
    public String getName() {
        return "悬挂任务清理器";
    }
}
