package com.mldong.modules.app.service;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.mldong.modules.app.vo.AppVersionCheckVO;
import com.mldong.util.JsonTool;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.dromara.hutool.core.text.StrUtil;
import org.dromara.hutool.http.HttpUtil;
import org.dromara.hutool.http.client.ClientConfig;
import org.dromara.hutool.http.client.engine.ClientEngine;
import org.dromara.hutool.http.client.engine.jdk.JdkClientEngine;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.util.Locale;
import java.util.Map;

/**
 * <p>
 * APP 检查升级业务（UC-0610）
 * </p>
 * 轻量 @Service：不查库、无 entity/mapper，数据源为蒲公英开放接口
 * `https://www.pgyer.com/apiv2/app/check`（表单 _api_key + appKey），
 * 取回最新版信息后**自行比较 buildVersionNo**（蒲公英 buildHaveNewVersion 在无比较参数时恒
 * false 不可信；buildBuildVersion 是上传计数，与客户端 versionCode 口径不同，勿混）。
 * <p>
 * <b>降级是本端点的命根子</b>：缺配 / 超时 / 非 JSON / 蒲公英 code≠0 / 版本号解析失败等
 * 任何失败一律按"无更新"返回 null，只落日志，绝不抛异常，绝不影响启动
 * （启动期不读外部资源、不建连接，env 只经 @Value/Environment 取值）。
 * <p>
 * 逐语义移植自已验证的 Go 参考实现（mldong-goframe / mldong-gin internal/modules/app/logic/
 * app_version_logic.go），差异仅在本栈外呼换成 Hutool 6、JSON 换成 com.mldong.util.JsonTool
 * （本栈规则：禁用 hutool JSONUtil）。
 *
 * @author mldong
 * @since 2026-09-21
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AppVersionService {

    /**
     * 平台 → 蒲公英 appKey 的环境变量名（1=Android 2=HarmonyOS 3=iOS）。
     * 一个 appKey = 蒲公英上一个平台应用条目；新增平台只需加一条环境变量 + 本字典一行映射，
     * 不改业务逻辑。⚠️ 真值只进部署环境，严禁进仓库。
     */
    private static final Map<Integer, String> APP_KEY_ENV_BY_PLATFORM = Map.of(
            1, "PGYER_APP_KEY_ANDROID",
            2, "PGYER_APP_KEY_HARMONYOS",
            3, "PGYER_APP_KEY_IOS");

    private static final String PGYER_CHECK_URL = "https://www.pgyer.com/apiv2/app/check";

    /**
     * 蒲公英外呼超时（契约硬要求 5 秒，连接/读取同值）
     */
    private static final int PGYER_TIMEOUT_MS = 5000;

    /**
     * 账号级 _api_key（全平台共用），缺省空串保证未配置时不炸启动
     */
    @Value("${PGYER_API_KEY:}")
    private String pgyerApiKey;

    private final Environment environment;

    /**
     * 检查升级：返回 null 即"无更新"（含全部降级分支）。
     *
     * @param platform    平台(1:Android,2:HarmonyOS,3:iOS)
     * @param versionCode 客户端当前版本号
     * @return 有更新时返回 VO，否则 null
     */
    public AppVersionCheckVO check(Integer platform, Integer versionCode) {
        String appKeyEnv = APP_KEY_ENV_BY_PLATFORM.get(platform);
        if (appKeyEnv == null) {
            // 平台不在字典内：视为无更新（controller 枚举校验已拦，此处兜底，契约降级矩阵第 1 行）
            return null;
        }
        String appKey = environment.getProperty(appKeyEnv, "");
        if (StrUtil.isEmpty(pgyerApiKey) || StrUtil.isEmpty(appKey)) {
            log.warn("[appVersion] 蒲公英配置缺失(PGYER_API_KEY 或 {} 未设置)，跳过更新检查", appKeyEnv);
            return null;
        }
        // 整体兜底：升级检查路径上的任何异常都不得外泄为错误码
        try {
            String body = postForm(pgyerApiKey, appKey);
            PgyerCheckResponse resp = JsonTool.fromJson(body, PgyerCheckResponse.class);
            if (resp == null || resp.getCode() == null || resp.getCode() != 0 || resp.getData() == null) {
                log.error("[appVersion] 蒲公英返回异常(code={}, message={})，降级为无更新",
                        resp == null ? null : resp.getCode(), resp == null ? null : resp.getMessage());
                return null;
            }
            return compareAndBuild(resp.getData(), versionCode);
        } catch (Exception e) {
            // 网络失败/超时/响应非 JSON/字段缺失等统一降级
            log.error("[appVersion] 蒲公英检查失败，降级为无更新: {}", e.getMessage());
            return null;
        }
    }

    /**
     * 表单 POST 蒲公英（_api_key + appKey），5 秒超时。
     * <p>
     * ⚠️ 显式选 Hutool 6 的 <b>JDK 引擎</b>而非 SPI 默认引擎：本栈 classpath 上 Apache
     * HttpClient4 会被默认选中，而 hutool-all 6.0.0-M21 的 {@code HttpClient4Engine} 在
     * {@code HttpUriRequestBuilder.buildRequestConfig} 里只设 maxRedirects 并整体
     * {@code setConfig}，把 {@code ClientConfig} 的连接/读取超时全部覆盖掉
     * （实测连不可达地址耗时 21s 才失败，5s 超时形同虚设）。JDK 引擎实测 5003ms 准时超时，
     * 契约的 5 秒上限只有这条路径稳。
     * <p>
     * 每次调用新建引擎实例（不碰 {@code HttpGlobalConfig} 全局超时，不影响栈内其它 HTTP 调用）；
     * {@code HttpUtil.createPost} 仍是 Hutool 6 入口（对齐 ThirdPartyCallbackController 先例）。
     */
    private String postForm(String apiKey, String appKey) throws IOException {
        Map<String, Object> form = Map.<String, Object>of("_api_key", apiKey, "appKey", appKey);
        try (ClientEngine engine = new JdkClientEngine().init(
                ClientConfig.of().setConnectionTimeout(PGYER_TIMEOUT_MS).setReadTimeout(PGYER_TIMEOUT_MS))) {
            return HttpUtil.createPost(PGYER_CHECK_URL).form(form).send(engine).bodyStr();
        }
    }

    /**
     * 版本比较 + 出参组装（比较口径：buildVersionNo 数值 vs 客户端 versionCode）。
     */
    private AppVersionCheckVO compareAndBuild(PgyerCheckResponse.BuildData data, Integer versionCode) {
        Integer latestCode = toIntVersion(data.getBuildVersionNo());
        if (latestCode == null) {
            log.error("[appVersion] 蒲公英 buildVersionNo 解析失败({})，降级为无更新", data.getBuildVersionNo());
            return null;
        }
        if (latestCode <= versionCode) {
            return null;
        }
        AppVersionCheckVO vo = new AppVersionCheckVO();
        vo.setHasUpdate(true);
        vo.setVersionCode(latestCode);
        vo.setVersionName(data.getBuildVersion());
        vo.setDownloadUrl(data.getDownloadURL());
        vo.setReleaseNotes(data.getBuildUpdateDescription());
        // buildFileSize 可解析且 >0 才带 fileSize + fileSizeInfo（可选字段）
        Long size = toLong(data.getBuildFileSize());
        if (size != null && size > 0) {
            if (size <= Integer.MAX_VALUE) {
                vo.setFileSize(size.intValue());
            } else {
                // 超过 int32 的用包体积按契约仍给可读大小，避免本栈 Long 被序列化成字符串
                log.error("[appVersion] buildFileSize({})超出 int32，fileSize 字段省略", size);
            }
            vo.setFileSizeInfo(formatSize(size));
        }
        // forceUpdateVersionNo 非空且当前版本号 ≤ 它 → 强制更新
        String forceNo = data.getForceUpdateVersionNo();
        if (StrUtil.isNotEmpty(forceNo)) {
            Integer forceCode = toIntVersion(forceNo);
            if (forceCode != null && versionCode <= forceCode) {
                vo.setForceUpdate(true);
            }
        }
        return vo;
    }

    /**
     * 版本号解析（蒲公英口径为字符串数字），失败返回 null。
     */
    private Integer toIntVersion(String value) {
        Long parsed = toLong(value);
        if (parsed == null || parsed > Integer.MAX_VALUE || parsed < Integer.MIN_VALUE) {
            return null;
        }
        return parsed.intValue();
    }

    private Long toLong(String value) {
        if (StrUtil.isBlank(value)) {
            return null;
        }
        try {
            return Long.valueOf(value.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /**
     * 可读体积：与 goframe/mldong-wat 同口径（1 位小数 KB/MB，小于 1KB 给字节）。
     */
    private String formatSize(long size) {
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

    /**
     * 蒲公英 /apiv2/app/check 响应（只取本端点用到的字段，其余由 JsonTool 忽略）。
     */
    @Data
    public static class PgyerCheckResponse {
        @JsonProperty("code")
        private Integer code;
        @JsonProperty("message")
        private String message;
        @JsonProperty("data")
        private BuildData data;

        /**
         * 最新版构建信息。
         */
        @Data
        public static class BuildData {
            @JsonProperty("buildVersionNo")
            private String buildVersionNo;
            @JsonProperty("buildVersion")
            private String buildVersion;
            @JsonProperty("buildUpdateDescription")
            private String buildUpdateDescription;
            @JsonProperty("buildFileSize")
            private String buildFileSize;
            @JsonProperty("downloadURL")
            private String downloadURL;
            @JsonProperty("forceUpdateVersionNo")
            private String forceUpdateVersionNo;
        }
    }
}
