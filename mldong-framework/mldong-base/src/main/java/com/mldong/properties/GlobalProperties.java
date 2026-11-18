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
     * 集群范围任务的运行租约时长（秒）。执行入口按 1/3 周期续租；失租后扫描型任务停止领取后续工作。
     */
    private int timerLeaseSeconds = 120;
    /**
     * 触发去重标记的保留时长（秒）。必须覆盖允许的候选延迟，过旧候选按未准入丢弃。
     */
    private int timerFireKeyTtlSeconds = 120;
    /**
     * 多进程配置收敛间隔（秒）。管理请求只打到一个进程，其余进程按本间隔重读权威配置对齐本地调度；
     * 刷新窗口内不追补错过的触发点，也不继续放行旧计划。验收必须实测本值（不靠手工重启传播）。
     */
    private int timerConfigRefreshSeconds = 10;
    /**
     * 是否装配定时任务真执行夹具（timerFixtureProbe）。默认关闭：
     * 夹具仅在显式测试装配中注册，不给正式系统增加任意执行接口。
     */
    private boolean timerFixtureEnabled = false;
    /**
     * 跳过权限码校验(仅作用于 StpInterface.getPermissionList 钩子,不影响登录校验)
     * 启用后所有 @SaCheckPermission 默认通过,登录态仍需正常校验
     * 建议仅在开发环境通过启动参数启用:--g.skip-permission-check=true
     */
    private boolean skipPermissionCheck = false;
}
