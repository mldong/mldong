package com.mldong.modules.sys.sms.task;

import cn.hutool.core.lang.Dict;
import cn.hutool.core.util.StrUtil;
import com.mldong.exception.ServiceException;
import com.mldong.modules.sys.api.SmsSender;
import com.mldong.modules.sys.api.TaskExecutionApi;
import com.mldong.modules.sys.dto.SmsSendResult;
import com.mldong.modules.sys.dto.TaskExecutionQueueDTO;
import com.mldong.modules.sys.entity.SmsTemplate;
import com.mldong.modules.sys.enums.SmsErrorCodeEnum;
import com.mldong.modules.sys.enums.TaskExecutionHistoryStateEnum;
import com.mldong.modules.sys.sms.sender.SmsSenderHolder;
import com.mldong.modules.sys.service.SmsLogService;
import com.mldong.modules.sys.service.SmsTemplateService;
import com.mldong.tasks.AbstractTaskExecutionTaskRunner;
import com.mldong.timer.TaskExecutor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

/**
 * 短信异步发送任务执行器
 * <p>
 * 继承 {@link AbstractTaskExecutionTaskRunner} 自带 cron 轮询,
 * 实现 {@link TaskExecutor#execute(Long, Dict)} 处理单条任务。
 * 框架规范:每个业务方 TaskRunner 既要负责"调度自己类名的待执行任务",
 * 又要负责"执行任务逻辑",两者在同一类里。
 * </p>
 *
 * <h3>完整流程:</h3>
 * <pre>
 * 1. cron (0/3 * * * * ?) 每 3 秒 action() 被调
 * 2. action() → getPendingTasks(this.getClass()) → 拉本类任务
 * 3. 对每条任务 → 异步线程池执行 doExecuteTask()
 * 4. doExecuteTask() → SpringUtil.getBean("smsTaskExecutor") → executor.execute(bizId, ext)
 * 5. execute() 走 SmsService / SmsTemplateService / SmsSenderHolder 链路
 * 6. 结果 → archiveTaskToHistory(SUCCESS/FAILED) 或 incrementErrorCount 重试
 * </pre>
 *
 * @author mldong
 * @date 2026-07-22
 */
@Slf4j
@Component
public class SmsTaskExecutor extends AbstractTaskExecutionTaskRunner implements TaskExecutor {

    private final SmsTemplateService smsTemplateService;
    private final SmsLogService smsLogService;
    private final SmsSenderHolder smsSenderHolder;

    public SmsTaskExecutor(
            TaskExecutionApi taskExecutionApi,
            SmsTemplateService smsTemplateService,
            SmsLogService smsLogService,
            SmsSenderHolder smsSenderHolder) {
        super(taskExecutionApi);
        this.smsTemplateService = smsTemplateService;
        this.smsLogService = smsLogService;
        this.smsSenderHolder = smsSenderHolder;
    }

    /**
     * 拉本类(本 TaskExecutor)的待执行任务
     */
    @Override
    protected List<TaskExecutionQueueDTO> getPendingTasks() {
        return taskExecutionApi.getPendingTasks(this.getClass(), 100);
    }

    @Override
    public String getCron() {
        return "0/3 * * * * ?";  // 每 3 秒轮询
    }

    @Override
    public boolean isXxlJob() {
        return false;
    }

    @Override
    public String getName() {
        return "短信异步发送任务";
    }

    @Override
    public boolean execute(Long bizId, Dict ext) {
        long start = System.currentTimeMillis();
        Long logId = ext.getLong("logId");
        String phone = ext.getStr("phone");
        Integer bizType = ext.getInt("bizType");
        @SuppressWarnings("unchecked")
        Map<String, String> params = (Map<String, String>) ext.get("params");

        try {
            // 1. 查模板
            SmsSender activeSender = smsSenderHolder.getActive();
            String provider = activeSender.getProviderName();
            SmsTemplate template = smsTemplateService.getByBizTypeAndProvider(bizType, provider);
            if (template == null) {
                String err = "模板不存在 bizType=" + bizType + " provider=" + provider;
                log.error("[SmsTaskExecutor] {}", err);
                smsLogService.recordFailed(logId, err, provider, null, (int) (System.currentTimeMillis() - start));
                return false;  // 框架会归档或重试
            }

            // 2. 渲染 content
            String content = render(template.getContent(), params);

            // 3. 调 sender 发短信
            SmsSendResult sendResult;
            try {
                sendResult = activeSender.send(phone, content, params);
            } catch (ServiceException se) {
                smsLogService.recordFailed(logId, se.getErrorMessage(), provider, content, (int) (System.currentTimeMillis() - start));
                log.warn("[SmsTaskExecutor] 厂商异常 phone={} bizType={} err={}", phone, bizType, se.getErrorMessage());
                return false;
            } catch (Exception e) {
                smsLogService.recordFailed(logId, SmsErrorCodeEnum.SEND_FAILED.getMessage(), provider, content, (int) (System.currentTimeMillis() - start));
                log.warn("[SmsTaskExecutor] 发送异常 phone={} bizType={} err={}", phone, bizType, e.getMessage());
                return false;
            }

            // 4. 处理结果
            int costMs = (int) (System.currentTimeMillis() - start);
            if (Boolean.TRUE.equals(sendResult.getSuccess())) {
                smsLogService.recordSuccess(logId, provider, content, costMs);
                log.info("[SmsTaskExecutor] 发送成功 phone={} bizType={} costMs={}", phone, bizType, costMs);
                return true;
            } else {
                smsLogService.recordFailed(logId, sendResult.getErrorMessage(), provider, content, costMs);
                log.warn("[SmsTaskExecutor] 发送失败 phone={} bizType={} err={}", phone, bizType, sendResult.getErrorMessage());
                return false;
            }
        } catch (Exception e) {
            int costMs = (int) (System.currentTimeMillis() - start);
            String err = StrUtil.maxLength(e.getMessage(), 480);
            try {
                smsLogService.recordFailed(logId, err, "unknown", null, costMs);
            } catch (Exception ignore) {
                // 写日志失败不影响主流程
            }
            log.error("[SmsTaskExecutor] 异常 phone={} bizType={} err={}", phone, bizType, err, e);
            return false;  // 框架会按 allowMaxErrorCount 决定重试/归档
        }
    }

    /**
     * 简单占位符渲染:${key} -> params.get(key)
     */
    private String render(String template, Map<String, String> params) {
        if (template == null || params == null || params.isEmpty()) {
            return template;
        }
        String result = template;
        for (Map.Entry<String, String> e : params.entrySet()) {
            result = result.replace("${" + e.getKey() + "}", e.getValue() == null ? "" : e.getValue());
        }
        return result;
    }
}