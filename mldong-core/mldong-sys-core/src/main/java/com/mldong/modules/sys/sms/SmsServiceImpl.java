package com.mldong.modules.sys.sms;

import cn.hutool.core.lang.Dict;
import cn.hutool.core.util.RandomUtil;
import cn.hutool.core.util.StrUtil;
import com.mldong.exception.ServiceException;
import com.mldong.modules.sys.api.TaskExecutionApi;
import com.mldong.modules.sys.dto.SendResult;
import com.mldong.modules.sys.enums.SmsErrorCodeEnum;
import com.mldong.modules.sys.sms.config.SmsProperties;
import com.mldong.modules.sys.sms.ratelimit.SmsRateLimiter;
import com.mldong.modules.sys.sms.task.SmsTaskExecutor;
import com.mldong.modules.sys.service.SmsLogService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * 短信核心服务实现
 *
 * <h3>sendVerificationCode 流程:</h3>
 * <pre>
 * 1. 校验手机号格式
 * 2. 限流检查(手机号 + IP 四维度)
 * 3. 生成 N 位数字验证码(默认 6 位)
 * 4. 存 Redis: sms:code:{phone}:{bizType} = code (TTL = SMS_CODE_TTL_SECONDS)
 * 5. 写 sys_sms_log(status=PENDING)
 * 6. 异步调度 SmsTaskExecutor
 * 7. 返回 SendResult(taskId)
 * </pre>
 *
 * @author mldong
 * @date 2026-07-22
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SmsServiceImpl implements SmsService {

    private final SmsRateLimiter smsRateLimiter;
    private final SmsProperties smsProperties;
    private final StringRedisTemplate redisTemplate;
    private final SmsLogService smsLogService;
    private final TaskExecutionApi taskExecutionApi;

    private static final String PHONE_REGEX = "^1[3-9]\\d{9}$";

    @Override
    @Transactional(rollbackFor = Exception.class)
    public SendResult sendVerificationCode(String phone, Integer bizType, String ip) {
        // 1. 校验手机号
        if (StrUtil.isBlank(phone) || !phone.matches(PHONE_REGEX)) {
            throw new ServiceException(SmsErrorCodeEnum.PHONE_INVALID);
        }
        // 2. 限流
        smsRateLimiter.check(phone, ip);

        // 3. 生成验证码
        Integer codeLength = smsProperties.getCodeLength();
        String code = RandomUtil.randomNumbers(codeLength);
        // 4. 存 Redis
        String key = buildCodeKey(phone, bizType);
        redisTemplate.opsForValue().set(key, code, smsProperties.getCodeTtlSeconds(), TimeUnit.SECONDS);

        // 5. 写日志
        Long logId = smsLogService.recordPending(null, phone, bizType, null, null, ip);

        // 6. 异步调度
        Dict ext = Dict.create()
                .set("logId", logId)
                .set("phone", phone)
                .set("bizType", bizType);
        Long taskId = taskExecutionApi.addTaskToQueue(
                "sms-send", SmsTaskExecutor.class, logId, 3, ext);

        // 7. 回填 task_id 到 log(同事务,失败回滚)
        smsLogService.updateTaskId(logId, taskId);

        log.info("[SmsService] 已调度验证码发送 phone={} bizType={} taskId={}", phone, bizType, taskId);
        return new SendResult(taskId);
    }

    @Override
    public boolean verifyCode(String phone, Integer bizType, String code) {
        if (StrUtil.isBlank(phone) || StrUtil.isBlank(code)) {
            return false;
        }
        String key = buildCodeKey(phone, bizType);
        String stored = redisTemplate.opsForValue().get(key);
        if (stored == null) {
            // 已过期或未发送
            throw new ServiceException(SmsErrorCodeEnum.CODE_INVALID);
        }
        if (!stored.equals(code)) {
            // 错误码不要立即删除,让用户重试到上限
            return false;
        }
        // 校验通过,一次性消费:删除
        redisTemplate.delete(key);
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public SendResult sendNotification(String phone, Integer bizType, Map<String, String> params, String ip) {
        if (StrUtil.isBlank(phone) || !phone.matches(PHONE_REGEX)) {
            throw new ServiceException(SmsErrorCodeEnum.PHONE_INVALID);
        }
        smsRateLimiter.check(phone, ip);

        Long logId = smsLogService.recordPending(null, phone, bizType, null, null, ip);

        Dict ext = Dict.create()
                .set("logId", logId)
                .set("phone", phone)
                .set("bizType", bizType)
                .set("params", params);
        Long taskId = taskExecutionApi.addTaskToQueue(
                "sms-notify", SmsTaskExecutor.class, logId, 3, ext);

        // 回填 task_id 到 log(同事务,失败回滚)
        smsLogService.updateTaskId(logId, taskId);
        return new SendResult(taskId);
    }

    @Override
    public List<SendResult> batchSendNotification(List<String> phones, Integer bizType, Map<String, String> params, String ip) {
        List<SendResult> results = new ArrayList<>(phones.size());
        for (String phone : phones) {
            // 批量场景下不整体失败:单条失败抛异常中断整批不好,这里捕获后用 null 表示
            try {
                results.add(sendNotification(phone, bizType, params, ip));
            } catch (Exception e) {
                log.warn("[SmsService] 批量发送单条失败 phone={} err={}", phone, e.getMessage());
                SendResult failed = new SendResult();
                results.add(failed);
            }
        }
        return results;
    }

    private String buildCodeKey(String phone, Integer bizType) {
        return "sms:code:" + phone + ":" + bizType;
    }
}