package com.mldong.listener;

import cn.hutool.core.util.ObjectUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.cron.CronUtil;
import cn.hutool.cron.task.Task;
import cn.hutool.extra.spring.SpringUtil;
import com.mldong.properties.GlobalProperties;
import com.mldong.timer.TimerCache;
import com.mldong.timer.TimerModel;
import com.mldong.timer.TimerStateEnum;
import com.mldong.timer.TimerTaskRunner;
import org.springframework.aop.support.AopUtils;
import org.springframework.boot.context.event.ApplicationStartedEvent;
import org.springframework.context.ApplicationListener;
import org.springframework.core.Ordered;

import java.util.List;
import java.util.Map;

/**
 *
 * 项目定时任务启动的listener
 * @author mldong
 * @date 2023-09-21
 */
public class TimerTaskRunListener implements ApplicationListener<ApplicationStartedEvent>, Ordered {
    @Override
    public void onApplicationEvent(ApplicationStartedEvent event) {
        GlobalProperties globalProperties = SpringUtil.getBean(GlobalProperties.class);
        if(globalProperties.isTimerTaskRunnerDisabledAll()){
            return;
        }
        TimerCache timerCache = SpringUtil.getBean(TimerCache.class);
        Map<String, TimerTaskRunner> timerTaskRunnerMap = SpringUtil.getBeansOfType(TimerTaskRunner.class);

        List<String> timerTaskRunnerDisabledList = SpringUtil.getBean(GlobalProperties.class).getTimerTaskRunnerDisabledList();
        String timerTaskRunnerDisabledStr = globalProperties.getTimerTaskRunnerDisabledStr();
        if(StrUtil.isNotEmpty(timerTaskRunnerDisabledStr)){
            timerTaskRunnerDisabledList.addAll(StrUtil.split(timerTaskRunnerDisabledStr, ","));
        }
        timerTaskRunnerDisabledList.forEach(timerCache::remove);
        timerTaskRunnerMap.forEach((name,timerTaskRunner)->{
            if(!timerTaskRunner.isXxlJob() && StrUtil.isNotEmpty(timerTaskRunner.getCron())
                    && !timerTaskRunnerDisabledList.contains(timerTaskRunner.getClass().getSimpleName())){
                TimerModel timerModel = timerCache.get(AopUtils.getTargetClass(timerTaskRunner).getSimpleName());
                if(timerModel == null){
                    timerModel = new TimerModel().build(timerTaskRunner);
                } else {
                    timerModel.setCron(timerTaskRunner.getCron());
                }
                timerCache.put(AopUtils.getTargetClass(timerTaskRunner).getSimpleName(),timerModel);
                if(ObjectUtil.equals(timerModel.getState(),TimerStateEnum.RUNNING.getCode())) {
                    // 定义hutool的任务
                    Task task = timerTaskRunner::action;
                    // 开始执行任务
                    CronUtil.schedule(timerModel.getId(), timerModel.getRedisCron(), task);
                }
            }
        });
        // 设置秒级别的启用
        CronUtil.setMatchSecond(true);
        // 启动定时器执行器
        CronUtil.start();
    }

    @Override
    public int getOrder() {
        return LOWEST_PRECEDENCE;
    }
}
