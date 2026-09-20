package com.mldong.modules.app.service;

import cn.hutool.core.util.NumberUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.http.HttpUtil;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import com.mldong.modules.app.vo.AppVersionCheckVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Service;

import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Locale;

/**
 * APP 检查升级业务（UC-0610）。
 * <p>
 * <b>不查库</b>：转调蒲公英 {@code /apiv2/app/check} 取最新版信息后自行比较版本号，
 * 故本类无 Mapper/Entity 依赖（轻量 {@code @Service}）。
 * </p>
 * <p>
 * <b>降级是命根子</b>：升级检查的任何失败（平台未配 / 缺配置 / 请求失败 / 超时 / 非 JSON /
 * 蒲公英 code!=0 / 版本号解析失败）一律返回 {@code null}（= 无更新），只落日志，
 * <b>绝不抛异常、绝不阻塞 App 登录/启动路径</b>；进程启动期不读第三方、不建连接。
 * </p>
 *
 * @author mldong
 * @since 2026-09-20
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AppVersionService {

    /** 蒲公英检查更新端点（表单 _api_key + appKey） */
    private static final String PGYER_CHECK_URL = "https://www.pgyer.com/apiv2/app/check";
    /** 外呼超时（毫秒）——契约硬要求 5 秒上限，宁可降级不可长阻塞 */
    private static final int PGYER_TIMEOUT_MILLS = 5000;
    /** 账号级 _api_key 的配置项名（账号唯一，全平台共用） */
    private static final String PGYER_API_KEY_ENV = "PGYER_API_KEY";

    /**
     * 平台 → 该平台 appKey 的配置项名（契约：1=Android 2=HarmonyOS 3=iOS）。
     * <p>
     * 蒲公英一个 appKey 对应一个平台的应用条目，真值只进部署环境（<b>严禁进仓库</b>）；
     * 字典里没有的平台直接视为无更新。<b>新增平台只需在此加一行</b> + 配一条环境变量。
     * </p>
     */
    private static final Map<Integer, String> APP_KEY_ENV_BY_PLATFORM;

    static {
        Map<Integer, String> envByPlatform = new LinkedHashMap<>(4);
        envByPlatform.put(1, "PGYER_APP_KEY_ANDROID");
        envByPlatform.put(2, "PGYER_APP_KEY_HARMONYOS");
        envByPlatform.put(3, "PGYER_APP_KEY_IOS");
        APP_KEY_ENV_BY_PLATFORM = Collections.unmodifiableMap(envByPlatform);
    }

    private final Environment environment;

    @Value("${PGYER_API_KEY:}")
    private String pgyerApiKey;

    /**
     * 检查 APP 更新（数据源蒲公英，不查库）。
     *
     * @param platform    平台：1=Android 2=HarmonyOS 3=iOS
     * @param versionCode 客户端当前版本号
     * @return 有更新时返回 VO；无更新或任何降级返回 {@code null}
     */
    public AppVersionCheckVO check(Integer platform, Integer versionCode) {
        String appKeyEnv = platform == null ? null : APP_KEY_ENV_BY_PLATFORM.get(platform);
        if (appKeyEnv == null) {
            // 平台不在字典内：视为无更新（降级矩阵第 1 行），属正常分支不打日志
            return null;
        }
        String appKey = environment.getProperty(appKeyEnv, "");
        if (StrUtil.isBlank(pgyerApiKey) || StrUtil.isBlank(appKey)) {
            log.warn("[appVersion] pgyer 配置缺失（{} 或 {} 未设置），跳过更新检查，降级为无更新",
                    PGYER_API_KEY_ENV, appKeyEnv);
            return null;
        }
        String body = requestPgyer(appKey);
        if (StrUtil.isBlank(body)) {
            // 请求失败/超时已在 requestPgyer 落 ERROR 日志，这里同样按无更新降级
            return null;
        }
        return compareWithLatest(body, versionCode);
    }

    /**
     * 表单 POST 蒲公英 {@code /apiv2/app/check}（{@code _api_key} + {@code appKey}），5 秒超时。
     * 只传这两个参数即可拿回最新版全量字段，<b>不需要</b>传比较参数。
     *
     * @return 响应体；任何异常统一吞掉并落 ERROR 日志后返回 {@code null}，由调用方降级
     */
    private String requestPgyer(String appKey) {
        try {
            Map<String, Object> form = new HashMap<>(4);
            form.put("_api_key", pgyerApiKey);
            form.put("appKey", appKey);
            return HttpUtil.post(PGYER_CHECK_URL, form, PGYER_TIMEOUT_MILLS);
        } catch (Exception e) {
            log.error("[appVersion] 蒲公英请求失败/超时，降级为无更新: {}", e.getMessage(), e);
            return null;
        }
    }

    /**
     * 解析蒲公英响应并自行比较版本号。
     * <p>
     * 实测口径（2026-09-19/20）：{@code buildHaveNewVersion} 在无比较参数时恒 false <b>不可信</b>；
     * {@code buildVersionNo} 才是客户端 versionCode 口径（{@code buildBuildVersion} 是蒲公英上传计数，勿混）；
     * {@code downloadURL} 是带 sig 的时效签名直链，原样透出不缓存、不入库。
     * </p>
     *
     * @return 有更新返回 VO，否则（含任何解析失败）返回 {@code null}
     */
    private AppVersionCheckVO compareWithLatest(String body, Integer versionCode) {
        JSONObject root;
        try {
            root = JSONUtil.parseObj(body);
        } catch (Exception e) {
            log.error("[appVersion] 蒲公英响应非 JSON，降级为无更新: {}", e.getMessage());
            return null;
        }
        Integer code = root.getInt("code");
        if (code == null || code != 0) {
            log.error("[appVersion] 蒲公英返回非零 code={}, message={}，降级为无更新", code, root.getStr("message"));
            return null;
        }
        JSONObject data = root.getJSONObject("data");
        if (data == null) {
            log.error("[appVersion] 蒲公英响应缺少 data，降级为无更新");
            return null;
        }
        String buildVersionNo = StrUtil.trimToEmpty(data.getStr("buildVersionNo"));
        if (!NumberUtil.isInteger(buildVersionNo)) {
            log.error("[appVersion] 蒲公英 buildVersionNo 解析失败（{}），降级为无更新", buildVersionNo);
            return null;
        }
        int latestVersionCode = Integer.parseInt(buildVersionNo);
        if (latestVersionCode <= versionCode) {
            // 已是最新（或本地版本号更高）：无更新
            return null;
        }
        AppVersionCheckVO vo = new AppVersionCheckVO();
        vo.setHasUpdate(true);
        vo.setVersionCode(latestVersionCode);
        vo.setVersionName(data.getStr("buildVersion"));
        vo.setDownloadUrl(data.getStr("downloadURL"));
        String releaseNotes = data.getStr("buildUpdateDescription");
        if (StrUtil.isNotEmpty(releaseNotes)) {
            vo.setReleaseNotes(releaseNotes);
        }
        // buildFileSize 可解析且 >0 才带 fileSize + fileSizeInfo（契约：两者均为可选字段）
        // fileSize 用 Integer 与其余栈同 JSON number 口径——本栈全局 Long→String 序列化器会把 Long 下发成字符串
        String buildFileSize = StrUtil.trimToEmpty(data.getStr("buildFileSize"));
        if (NumberUtil.isLong(buildFileSize)) {
            long size = Long.parseLong(buildFileSize);
            if (size > 0) {
                if (size <= Integer.MAX_VALUE) {
                    vo.setFileSize((int) size);
                } else {
                    log.error("[appVersion] buildFileSize({})超出 int32，fileSize 字段省略", size);
                }
                vo.setFileSizeInfo(formatSize(size));
            }
        }
        // forceUpdateVersionNo 非空且当前版本号 <= 它 → 强制更新
        String forceUpdateVersionNo = StrUtil.trimToEmpty(data.getStr("forceUpdateVersionNo"));
        if (NumberUtil.isInteger(forceUpdateVersionNo) && versionCode <= Integer.parseInt(forceUpdateVersionNo)) {
            vo.setForceUpdate(true);
        }
        return vo;
    }

    /**
     * 可读大小（1 位小数 KB/MB），与 goframe/gin 的 formatSize 同口径。
     *
     * @param size 字节数
     * @return 形如 {@code 12.3MB}
     */
    private static String formatSize(long size) {
        final long kb = 1024L;
        final long mb = kb * 1024L;
        if (size >= mb) {
            return String.format(Locale.ROOT, "%.1fMB", (double) size / mb);
        }
        if (size >= kb) {
            return String.format(Locale.ROOT, "%.1fKB", (double) size / kb);
        }
        return size + "B";
    }
}
