package com.mldong.util;

import com.mldong.context.constant.ConstantContextHolder;

import java.io.UnsupportedEncodingException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Base64;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * 外部预览签名直链（框架 issue 2026-12-05）。
 *
 * <p>配置（sys_config code，env 同名优先，空值=功能关闭）：
 * PREVIEW_SERVICE_URL（预览服务基址）、PUBLIC_BASE_URL（本后端可被预览服务访问的地址）、
 * PREVIEW_LINK_SECRET（HMAC-SHA256 密钥）。
 *
 * <p>本类刻意不依赖 servlet：回源基址由调用方（控制器）从当前请求算好后传入，
 * 这样工具件在 mldong-base 里可被各模块共用，单测也不用起容器。
 */
public final class PreviewLinkUtil {

    /** 签名有效期（秒），契约 §3.2 定为 300，各栈对齐 */
    public static final long LINK_TTL = 300L;

    private PreviewLinkUtil() {
    }

    /** 链接已过期（取流侧回 410） */
    public static class LinkExpired extends RuntimeException {
        public LinkExpired() {
            super("预览链接已过期");
        }
    }

    /** 签名非法（取流侧回 403） */
    public static class LinkInvalid extends RuntimeException {
        public LinkInvalid() {
            super("预览链接无效");
        }
    }

    private static String cfg(String code) {
        String fromEnv = System.getenv(code);
        if (fromEnv != null && !fromEnv.trim().isEmpty()) {
            return fromEnv.trim();
        }
        String value = ConstantContextHolder.getSysConfigWithDefault(code, String.class, "");
        return value == null ? "" : value.trim();
    }

    public static String serviceUrl() {
        return cfg("PREVIEW_SERVICE_URL");
    }

    public static String secret() {
        return cfg("PREVIEW_LINK_SECRET");
    }

    public static boolean enabled() {
        return !serviceUrl().isEmpty() && !secret().isEmpty();
    }

    /** 未配 PUBLIC_BASE_URL 时回落到当前请求的 origin；两者都拿不到就返回空串（拼装会失败，功能等同关闭） */
    public static String publicBaseUrl(String requestBaseUrl) {
        String base = cfg("PUBLIC_BASE_URL");
        if (!base.isEmpty()) {
            return trimTrailingSlash(base);
        }
        return requestBaseUrl == null ? "" : trimTrailingSlash(requestBaseUrl);
    }

    private static String trimTrailingSlash(String value) {
        String v = value;
        while (v.endsWith("/")) {
            v = v.substring(0, v.length() - 1);
        }
        return v;
    }

    private static String hmac(String payload, String secret) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return Base64.getUrlEncoder().withoutPadding()
                    .encodeToString(mac.doFinal(payload.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new LinkInvalid();
        }
    }

    /**
     * fileId 段必须非空且不含点：token 按点分三段解析，带点会让取流侧认成另一条文件。
     */
    private static String checkId(String fileInfoId) {
        String id = fileInfoId == null ? "" : fileInfoId.trim();
        if (id.isEmpty() || id.indexOf('.') >= 0) {
            throw new LinkInvalid();
        }
        return id;
    }

    public static String signToken(String fileInfoId, long ttl, String secret) {
        String id = checkId(fileInfoId);
        long exp = System.currentTimeMillis() / 1000L + ttl;
        return id + "." + exp + "." + hmac(id + "|" + exp, secret);
    }

    public static String signToken(String fileInfoId) {
        return signToken(fileInfoId, LINK_TTL, secret());
    }

    /** 校验签名并返回 fileInfoId；过期与非法抛不同异常，便于取流侧区分 410/403 */
    public static String verifyToken(String token, String secret) {
        String[] parts = (token == null ? "" : token).split("\\.");
        if (parts.length != 3) {
            throw new LinkInvalid();
        }
        long exp;
        try {
            exp = Long.parseLong(parts[1]);
        } catch (NumberFormatException e) {
            throw new LinkInvalid();
        }
        if (exp < System.currentTimeMillis() / 1000L) {
            throw new LinkExpired();
        }
        if (!hmac(parts[0] + "|" + exp, secret).equals(parts[2])) {
            throw new LinkInvalid();
        }
        return checkId(parts[0]);
    }

    public static String verifyToken(String token) {
        return verifyToken(token, secret());
    }

    /** 预览服务靠 URL 末段后缀判类型，无后缀它直接 500，所以展示名缺后缀时要补回 */
    public static String linkFilename(String originalName, String ext) {
        String name = originalName == null ? "" : originalName.trim();
        int slash = Math.max(name.lastIndexOf('/'), name.lastIndexOf('\\'));
        if (slash >= 0) {
            name = name.substring(slash + 1);
        }
        if (name.isEmpty()) {
            name = "file";
        }
        String suffix = ext == null || ext.trim().isEmpty()
                ? "" : "." + ext.trim().replaceFirst("^\\.", "").toLowerCase();
        if (!suffix.isEmpty() && !name.toLowerCase().endsWith(suffix)) {
            name = name + suffix;
        }
        return name;
    }

    /**
     * 预览服务在线预览地址；未配置服务/密钥时返回 null（前端保持内置预览行为）。
     *
     * @param requestBaseUrl 当前请求的 scheme://host[:port]，仅在没配 PUBLIC_BASE_URL 时兜底
     */
    public static String buildExternalPreviewUrl(String fileInfoId, String originalName, String ext,
                                                 String requestBaseUrl) {
        if (!enabled()) {
            return null;
        }
        String base = publicBaseUrl(requestBaseUrl);
        if (base.isEmpty()) {
            return null;
        }
        String name = linkFilename(originalName, ext);
        String token = signToken(fileInfoId, LINK_TTL, secret());
        String publicUrl = base + "/sys/fileInfo/preview/" + token + "/" + encode(name);
        String encoded = Base64.getEncoder()
                    .encodeToString(publicUrl.getBytes(StandardCharsets.UTF_8));
        return trimTrailingSlash(serviceUrl()) + "/onlinePreview?url=" + encode(encoded);
    }

    private static String encode(String value) {
        try {
            return URLEncoder.encode(value, StandardCharsets.UTF_8.name()).replace("+", "%20");
        } catch (UnsupportedEncodingException e) {
            throw new LinkInvalid();
        }
    }
}
