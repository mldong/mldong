package com.mldong.modules.sys.support;

import cn.hutool.core.util.StrUtil;
import com.mldong.exception.ServiceException;
import com.mldong.util.JsonTool;
import com.mldong.util.ObjectTypeUtil;
import org.dromara.hutool.json.JSONUtil;

import java.math.BigInteger;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * 客户端直传契约（2026-12-20 立案 §3）：入参解析、attr 会话读写与响应头清洗。
 * 纯静态工具，不依赖 Spring，便于单测覆盖边界值。
 */
public final class DirectUploadSupport {

    public static final int DEFAULT_EXPIRES_SECONDS = 900;

    public static final String STATUS_PENDING = "pending";
    public static final String STATUS_COMPLETED = "completed";

    public static final String MSG_ORIGINAL_FILENAME_REQUIRED = "请输入originalFilename";
    public static final String MSG_SIZE_REQUIRED = "请输入size";
    public static final String MSG_SIZE_INVALID = "size 非法，必须为非负整数";
    public static final String MSG_FILE_INFO_ID_REQUIRED = "请输入fileInfoId";
    public static final String MSG_UNSUPPORTED = "当前存储平台不支持直传";
    public static final String MSG_SESSION_MISSING = "直传会话不存在";
    public static final String MSG_OBJECT_MISSING = "直传文件不存在";
    public static final String MSG_SIZE_MISMATCH = "直传文件大小不一致";
    public static final String MSG_COMPLETED_ABORT = "直传会话已完成，无法取消";
    public static final String MSG_SIGN_FAILED = "生成直传凭证失败";
    public static final String MSG_OBJECT_TYPE_INVALID =
            "objectType 非法，只允许小写字母、数字、下划线和短横线，长度 1-32，请检查 objectType 参数";

    private DirectUploadSupport() {
    }

    public static final class InitParams {
        private final String originalFilename;
        private final long size;
        private final String contentType;
        private final String objectType;

        public InitParams(String originalFilename, long size, String contentType, String objectType) {
            this.originalFilename = originalFilename;
            this.size = size;
            this.contentType = contentType;
            this.objectType = objectType;
        }

        public String getOriginalFilename() {
            return originalFilename;
        }

        public long getSize() {
            return size;
        }

        public String getContentType() {
            return contentType;
        }

        public String getObjectType() {
            return objectType;
        }
    }

    public static final class DirectUploadSession {
        private String status;
        private String objectKey;
        private long size;
        private int expiresIn;

        public DirectUploadSession() {
        }

        public DirectUploadSession(String status, String objectKey, long size, int expiresIn) {
            this.status = status;
            this.objectKey = objectKey;
            this.size = size;
            this.expiresIn = expiresIn;
        }

        public String getStatus() {
            return status;
        }

        public void setStatus(String status) {
            this.status = status;
        }

        public String getObjectKey() {
            return objectKey;
        }

        public void setObjectKey(String objectKey) {
            this.objectKey = objectKey;
        }

        public long getSize() {
            return size;
        }

        public void setSize(long size) {
            this.size = size;
        }

        public int getExpiresIn() {
            return expiresIn;
        }

        public void setExpiresIn(int expiresIn) {
            this.expiresIn = expiresIn;
        }
    }

    public static final class DirectUploadAttr {
        private final String objectType;
        private final DirectUploadSession directUpload;

        public DirectUploadAttr(String objectType, DirectUploadSession directUpload) {
            this.objectType = objectType;
            this.directUpload = directUpload;
        }

        public String getObjectType() {
            return objectType;
        }

        public DirectUploadSession getDirectUpload() {
            return directUpload;
        }
    }

    public static InitParams parseInit(Map<String, Object> body) {
        Map<String, Object> source = body == null ? new LinkedHashMap<String, Object>() : body;
        String originalFilename = parseOriginalFilename(source);
        long size = parseSize(source);
        String contentType = parseContentType(source);
        String objectType = parseObjectType(source);
        return new InitParams(originalFilename, size, contentType, objectType);
    }

    public static String parseOriginalFilename(Map<String, Object> body) {
        Object raw = body == null ? null : body.get("originalFilename");
        if (!(raw instanceof String)) {
            ServiceException.throwBiz(99999999, MSG_ORIGINAL_FILENAME_REQUIRED);
        }
        String value = ((String) raw).trim();
        if (value.isEmpty()) {
            ServiceException.throwBiz(99999999, MSG_ORIGINAL_FILENAME_REQUIRED);
        }
        return value;
    }

    public static long parseSize(Map<String, Object> body) {
        Object raw = body == null ? null : body.get("size");
        if (raw == null) {
            ServiceException.throwBiz(99999999, MSG_SIZE_REQUIRED);
        }
        if (raw instanceof String) {
            String text = ((String) raw).trim();
            if (text.isEmpty()) {
                ServiceException.throwBiz(99999999, MSG_SIZE_REQUIRED);
            }
            for (int i = 0; i < text.length(); i++) {
                char c = text.charAt(i);
                if (c < '0' || c > '9') {
                    ServiceException.throwBiz(99999999, MSG_SIZE_INVALID);
                }
            }
            try {
                return Long.parseLong(text);
            } catch (NumberFormatException e) {
                ServiceException.throwBiz(99999999, MSG_SIZE_INVALID);
            }
        }
        if (raw instanceof Byte || raw instanceof Short || raw instanceof Integer || raw instanceof Long) {
            long value = ((Number) raw).longValue();
            if (value < 0) {
                ServiceException.throwBiz(99999999, MSG_SIZE_INVALID);
            }
            return value;
        }
        if (raw instanceof BigInteger) {
            BigInteger value = (BigInteger) raw;
            if (value.signum() < 0 || value.compareTo(BigInteger.valueOf(Long.MAX_VALUE)) > 0) {
                ServiceException.throwBiz(99999999, MSG_SIZE_INVALID);
            }
            return value.longValue();
        }
        ServiceException.throwBiz(99999999, MSG_SIZE_INVALID);
        return 0L;
    }

    public static String parseContentType(Map<String, Object> body) {
        Object raw = body == null ? null : body.get("contentType");
        String value = raw instanceof String ? ((String) raw).trim() : "";
        return value.isEmpty() ? "application/octet-stream" : value;
    }

    public static String parseObjectType(Map<String, Object> body) {
        if (body == null || !body.containsKey("objectType") || body.get("objectType") == null) {
            return ObjectTypeUtil.normalize(null);
        }
        Object raw = body.get("objectType");
        if (!(raw instanceof String)) {
            ServiceException.throwBiz(99999999, MSG_OBJECT_TYPE_INVALID);
        }
        return ObjectTypeUtil.normalize((String) raw);
    }

    public static Long parseFileInfoId(Map<String, Object> body) {
        Object raw = body == null ? null : body.get("fileInfoId");
        if (raw == null) {
            ServiceException.throwBiz(99999999, MSG_FILE_INFO_ID_REQUIRED);
        }
        if (raw instanceof String) {
            String text = ((String) raw).trim();
            if (text.isEmpty()) {
                ServiceException.throwBiz(99999999, MSG_FILE_INFO_ID_REQUIRED);
            }
            try {
                return Long.parseLong(text);
            } catch (NumberFormatException e) {
                ServiceException.throwBiz(99999999, MSG_SESSION_MISSING);
            }
        }
        if (raw instanceof Byte || raw instanceof Short || raw instanceof Integer || raw instanceof Long) {
            return ((Number) raw).longValue();
        }
        if (raw instanceof BigInteger) {
            BigInteger value = (BigInteger) raw;
            if (value.bitLength() <= 63) {
                return value.longValue();
            }
        }
        ServiceException.throwBiz(99999999, MSG_SESSION_MISSING);
        return null;
    }

    public static DirectUploadAttr parseDirectUploadAttr(String attr) {
        if (StrUtil.isBlank(attr)) {
            return null;
        }
        try {
            Object rootRaw = JsonTool.fromJson(attr, Map.class);
            if (!(rootRaw instanceof Map)) {
                return null;
            }
            Map<?, ?> root = (Map<?, ?>) rootRaw;
            Object directRaw = root.get("directUpload");
            if (!(directRaw instanceof Map)) {
                return null;
            }
            Map<?, ?> direct = (Map<?, ?>) directRaw;
            String status = directString(direct.get("status"));
            String objectKey = directString(direct.get("objectKey"));
            if (status.isEmpty() || objectKey.isEmpty()) {
                return null;
            }
            DirectUploadSession session = new DirectUploadSession();
            session.setStatus(status.trim());
            session.setObjectKey(objectKey);
            session.setSize(directLong(direct.get("size"), 0L));
            session.setExpiresIn((int) directLong(direct.get("expiresIn"), 0L));
            return new DirectUploadAttr(directString(root.get("objectType")), session);
        } catch (Exception e) {
            return null;
        }
    }

    public static String buildDirectUploadAttr(String objectType, DirectUploadSession session) {
        Map<String, Object> direct = new LinkedHashMap<String, Object>();
        direct.put("status", session.getStatus());
        direct.put("objectKey", session.getObjectKey());
        direct.put("size", session.getSize());
        direct.put("expiresIn", session.getExpiresIn());
        Map<String, Object> root = new LinkedHashMap<String, Object>();
        root.put("objectType", objectType == null ? "" : objectType);
        root.put("directUpload", direct);
        return JSONUtil.toJsonStr(root);
    }

    /**
     * 只下发签名必须的请求头，剔除可能携带凭证的字段；Content-Type 始终保留契约值。
     */
    public static Map<String, String> sanitizeUploadHeaders(Map<String, String> rawHeaders, String contentType) {
        Map<String, String> headers = new LinkedHashMap<String, String>();
        if (rawHeaders != null) {
            for (Map.Entry<String, String> entry : rawHeaders.entrySet()) {
                String key = entry.getKey();
                if (StrUtil.isBlank(key)) {
                    continue;
                }
                String lower = key.trim().toLowerCase(Locale.ROOT);
                if (isSensitiveHeader(lower)) {
                    continue;
                }
                headers.put(key, entry.getValue());
            }
        }
        String contentTypeKey = null;
        for (String key : headers.keySet()) {
            if ("content-type".equalsIgnoreCase(key)) {
                contentTypeKey = key;
                break;
            }
        }
        if (contentTypeKey != null) {
            headers.remove(contentTypeKey);
        }
        headers.put("Content-Type", contentType);
        return headers;
    }

    private static boolean isSensitiveHeader(String lowerKey) {
        return "authorization".equals(lowerKey)
                || "host".equals(lowerKey)
                || "cookie".equals(lowerKey)
                || "x-amz-security-token".equals(lowerKey)
                || "x-amz-credential".equals(lowerKey)
                || "x-amz-signature".equals(lowerKey)
                || "x-amz-date".equals(lowerKey)
                || "x-bce-security-token".equals(lowerKey);
    }

    private static String directString(Object value) {
        return value instanceof String ? (String) value : "";
    }

    private static long directLong(Object value, long defaultValue) {
        if (value instanceof Number) {
            return ((Number) value).longValue();
        }
        if (value instanceof String) {
            try {
                return Long.parseLong(((String) value).trim());
            } catch (NumberFormatException ignored) {
                return defaultValue;
            }
        }
        return defaultValue;
    }
}
