package com.mldong.properties;

import com.mldong.log.LogProperties;
import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

import java.util.ArrayList;
import java.util.List;

/**
 * 全局属性
 * @author mldong
 * @date 2024/2/8
 */
@Configuration
@ConfigurationProperties(prefix = "g")
@Data
public class GlobalProperties {
    /**
     * 演示环境黑名单，该名单下的url不允许访问
     */
    private List<String> blacklist =  new ArrayList<>();
    /**
     * 忽略权限的url
     */
    private List<String> ignoreUrlList = new ArrayList<>();
    /**
     * 获取放开xss过滤的接口
     */
    private List<String> ignoreXssFilterUrlList = new ArrayList<>();
    /**
     * 日志配置
     */
    private LogProperties log = new LogProperties();
    /**
     * 定时任务执行器禁用的接口
     */
    private List<String> timerTaskRunnerDisabledList = new ArrayList<>();
    /**
     * 定时任务执行器禁用的接口字符串
     */
    private String timerTaskRunnerDisabledStr;
    /**
     * 禁用所有定时任务执行器
     */
    private boolean timerTaskRunnerDisabledAll = false;
    /**
     * 跳过权限码校验(仅作用于 StpInterface.getPermissionList 钩子,不影响登录校验)
     * 启用后所有 @SaCheckPermission 默认通过,登录态仍需正常校验
     * 建议仅在开发环境通过启动参数启用:--g.skip-permission-check=true
     */
    private boolean skipPermissionCheck = false;
}
