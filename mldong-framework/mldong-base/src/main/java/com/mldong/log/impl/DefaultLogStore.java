package com.mldong.log.impl;

import com.mldong.log.ILogStore;
import com.mldong.log.LogParam;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;

@Component
@Slf4j
public class DefaultLogStore implements ILogStore {
    // 创建一个阻塞队列来存储日志参数
    private static final BlockingQueue<LogParam> LOG_QUEUE = new LinkedBlockingQueue<>(10000);

    @Override
    public void save(LogParam param) {
        try {
            // 将日志参数放入队列中
            LOG_QUEUE.offer(param);
            log.debug("[{}][{}][{}][{}][{}][{}][{}][{}][{}]",
                    param.getRequestNo(),
                    param.getUserId(),
                    param.getUserName(),
                    param.getUrl(),
                    param.getIp(),
                    param.getBrowser(),
                    param.getTime(),
                    param.getParams(),
                    param.getResData()
            );
        } catch (Exception e) {
            log.error("Failed to add log to queue", e);
        }
    }

    /**
     * 获取日志队列，供定时任务消费
     * @return 日志参数队列
     */
    public BlockingQueue<LogParam> getLogQueue() {
        return LOG_QUEUE;
    }
}
