package com.mldong.modules.sys.sms.sender;

import cn.hutool.core.collection.CollUtil;
import com.mldong.context.constant.ConstantContextHolder;
import com.mldong.exception.ServiceException;
import com.mldong.modules.sys.api.SmsSender;
import javax.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 短信发送器选择器(基础框架能力)
 * <p>
 * 多个 sender 同时注册为 {@code @Component},构造时按 {@code getProviderName()}
 * 收集到 map。运行时按 sys_config {@code SMS_SENDER} 值取 sender。
 * </p>
 *
 * <h3>业务方无需:</h3>
 * <ul>
 *   <li>写条件注解 {@code @ConditionalOnProperty}</li>
 *   <li>手动选 sender</li>
 *   <li>关心框架已注册哪些 sender</li>
 * </ul>
 *
 * @author mldong
 * @date 2026-07-22
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class SmsSenderHolder {

    private final List<SmsSender> senderList;

    /** provider -> SmsSender */
    private Map<String, SmsSender> senderMap;

    @PostConstruct
    public void init() {
        if (CollUtil.isEmpty(senderList)) {
            log.warn("[SMS] 未发现任何 SmsSender Bean,SMS 发送将不可用");
            this.senderMap = new java.util.HashMap<>();
            return;
        }
        this.senderMap = senderList.stream()
                .collect(Collectors.toMap(SmsSender::getProviderName, Function.identity(), (a, b) -> a));
        log.info("[SMS] 已注册 {} 个 sender: {}", senderMap.size(), senderMap.keySet());
    }

    /**
     * 读 sys_config.SMS_SENDER,返回当前激活的 sender
     */
    public SmsSender getActive() {
        String active = ConstantContextHolder.getSysConfigWithDefault("SMS_SENDER", String.class, "mock");
        SmsSender sender = senderMap.get(active);
        if (sender == null) {
            throw new ServiceException(99990805,
                    "SMS_SENDER=" + active + " 无可用 sender,已注册: " + senderMap.keySet());
        }
        return sender;
    }

    /**
     * 列出所有已注册 sender(后台管理调试用)
     */
    public Set<String> listProviders() {
        return senderMap.keySet();
    }

    /**
     * 根据 provider 名称获取展示 label(前端字典用)
     */
    public String getProviderLabel(String providerName) {
        SmsSender sender = senderMap.get(providerName);
        return sender != null ? sender.getProviderLabel() : providerName;
    }
}