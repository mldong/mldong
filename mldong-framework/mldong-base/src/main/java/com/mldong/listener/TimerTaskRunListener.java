package com.mldong.listener;

import cn.hutool.core.util.ObjectUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.cron.CronUtil;
import cn.hutool.extra.spring.SpringUtil;
import com.mldong.properties.GlobalProperties;
import com.mldong.timer.TimerCache;
import com.mldong.timer.TimerModel;
import com.mldong.timer.TimerScheduler;
import com.mldong.timer.TimerStateEnum;
import com.mldong.timer.TimerTaskRunner;
import lombok.extern.slf4j.Slf4j;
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
@Slf4j
public class TimerTaskRunListener implements ApplicationListener<ApplicationStartedEvent>, Ordered {
    @Override
    public void onApplicationEvent(ApplicationStartedEvent event) {
        GlobalProperties globalProperties = SpringUtil.getBean(GlobalProperties.class);
        if(globalProperties.isTimerTaskRunnerDisabledAll()){
            return;
        }
        TimerCache timerCache = SpringUtil.getBean(TimerCache.class);
        TimerScheduler timerScheduler = SpringUtil.getBean(TimerScheduler.class);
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
                // 管理缓存键＝目标类简单名（代理类不参与键名），对外 id 由 TimerService 统一解析
                String cacheKey = AopUtils.getTargetClass(timerTaskRunner).getSimpleName();
                TimerModel timerModel = timerCache.get(cacheKey);
                if(timerModel == null){
                    timerModel = new TimerModel().build(timerTaskRunner);
                } else {
                    // 共享配置是权威：代码默认值只补 cron 参考位，不在每次重启覆盖用户改过的 redisCron/备注/状态
                    timerModel.setCron(timerTaskRunner.getCron());
                }
                timerCache.put(cacheKey, timerModel);
                if(ObjectUtil.equals(timerModel.getState(),TimerStateEnum.RUNNING.getCode())) {
                    try {
                        // 经统一执行入口绑定真实 action；单任务装配失败不拖垮整个应用
                        timerScheduler.schedule(cacheKey, timerModel.getRedisCron(), timerTaskRunner);
                    } catch (Exception e) {
                        log.error("定时任务 {} 启动装配失败，已跳过该任务（其余任务不受影响）：{}",
                                cacheKey, e.getMessage());
                    }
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
