package com.mldong.modules.sys.support;

import cn.hutool.core.util.StrUtil;
import com.mldong.exception.ServiceException;
import org.junit.jupiter.api.Test;

import java.math.BigInteger;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 客户端直传入参解析、attr 会话与响应头清洗（2026-12-20 直传立案 §3 单测）。 */
class DirectUploadSupportTest {

    private static Map<String, Object> body(Object... pairs) {
        Map<String, Object> map = new LinkedHashMap<String, Object>();
        for (int i = 0; i + 1 < pairs.length; i += 2) {
            map.put((String) pairs[i], pairs[i + 1]);
        }
        return map;
    }

    private static String failMsg(Map<String, Object> body) {
        ServiceException ex = assertThrows(ServiceException.class,
                () -> DirectUploadSupport.parseInit(body));
        return ex.getErrorMessage();
    }

    @Test
    void originalFilenameValidation() {
        assertEquals("请输入originalFilename", failMsg(body()));
        assertEquals("请输入originalFilename", failMsg(body("originalFilename", "   ", "size", 1)));
        assertEquals("请输入originalFilename", failMsg(body("originalFilename", 1, "size", 1)));
        DirectUploadSupport.InitParams params =
                DirectUploadSupport.parseInit(body("originalFilename", " app.apk ", "size", 1));
        assertEquals("app.apk", params.getOriginalFilename());
    }

    @Test
    void sizeValidation() {
        assertEquals("请输入size", failMsg(body("originalFilename", "a.txt")));
        assertEquals("请输入size", failMsg(body("originalFilename", "a.txt", "size", null)));
        assertEquals("请输入size", failMsg(body("originalFilename", "a.txt", "size", "  ")));
        Object[] bad = {-1, "-1", "1.5", Boolean.TRUE, 1.5, "999999999999999999999999", BigInteger.ONE.shiftLeft(80)};
        for (Object value : bad) {
            assertEquals("size 非法，必须为非负整数",
                    failMsg(body("originalFilename", "a.txt", "size", value)), String.valueOf(value));
        }
        assertEquals(0L, DirectUploadSupport.parseInit(body("originalFilename", "a.txt", "size", 0)).getSize());
        assertEquals(346L, DirectUploadSupport.parseInit(body("originalFilename", "a.txt", "size", " 346 ")).getSize());
        assertEquals(42L, DirectUploadSupport.parseInit(body("originalFilename", "a.txt", "size", 42L)).getSize());
    }

    @Test
    void contentTypeAndObjectType() {
        DirectUploadSupport.InitParams defaults =
                DirectUploadSupport.parseInit(body("originalFilename", "a.txt", "size", 0));
        assertEquals("application/octet-stream", defaults.getContentType());
        assertEquals("default", defaults.getObjectType());

        DirectUploadSupport.InitParams explicit = DirectUploadSupport.parseInit(
                body("originalFilename", "a.txt", "size", 0, "contentType", " text/plain ",
                        "objectType", " default "));
        assertEquals("text/plain", explicit.getContentType());
        assertEquals("default", explicit.getObjectType());

        String msg = failMsg(body("originalFilename", "a.txt", "size", 0, "objectType", "../../evil"));
        assertEquals(DirectUploadSupport.MSG_OBJECT_TYPE_INVALID, msg);
        assertEquals(DirectUploadSupport.MSG_OBJECT_TYPE_INVALID, failMsg(
                body("originalFilename", "a.txt", "size", 0, "objectType", 1)));
    }

    @Test
    void fileInfoIdParsing() {
        assertIdRequired(body());
        assertIdRequired(body("fileInfoId", null));
        assertIdRequired(body("fileInfoId", " "));
        assertEquals(Long.valueOf(1850000000000000001L),
                DirectUploadSupport.parseFileInfoId(body("fileInfoId", "1850000000000000001")));
        assertEquals(Long.valueOf(456L), DirectUploadSupport.parseFileInfoId(body("fileInfoId", 456)));
        for (Object value : new Object[]{"abc", Boolean.TRUE, 1.5}) {
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> DirectUploadSupport.parseFileInfoId(body("fileInfoId", value)));
            assertEquals(DirectUploadSupport.MSG_SESSION_MISSING, ex.getErrorMessage());
        }
    }

    private static void assertIdRequired(Map<String, Object> body) {
        ServiceException ex = assertThrows(ServiceException.class,
                () -> DirectUploadSupport.parseFileInfoId(body));
        assertEquals(DirectUploadSupport.MSG_FILE_INFO_ID_REQUIRED, ex.getErrorMessage());
    }

    @Test
    void attrRoundTripAndInvalidShapes() {
        DirectUploadSupport.DirectUploadSession pending = new DirectUploadSupport.DirectUploadSession(
                DirectUploadSupport.STATUS_PENDING, "202612/1.txt", 43L, 900);
        String json = DirectUploadSupport.buildDirectUploadAttr("default", pending);
        assertTrue(json.contains("\"objectType\":\"default\""));
        assertTrue(json.contains("\"status\":\"pending\""));
        assertTrue(json.contains("\"objectKey\":\"202612/1.txt\""));
        assertTrue(json.contains("\"size\":43"));
        assertTrue(json.contains("\"expiresIn\":900"));

        DirectUploadSupport.DirectUploadAttr parsed = DirectUploadSupport.parseDirectUploadAttr(json);
        assertNotNull(parsed);
        assertEquals("default", parsed.getObjectType());
        assertEquals(pending.getStatus(), parsed.getDirectUpload().getStatus());
        assertEquals(pending.getObjectKey(), parsed.getDirectUpload().getObjectKey());
        assertEquals(43L, parsed.getDirectUpload().getSize());
        assertEquals(900, parsed.getDirectUpload().getExpiresIn());

        assertNull(DirectUploadSupport.parseDirectUploadAttr(null));
        assertNull(DirectUploadSupport.parseDirectUploadAttr("  "));
        assertNull(DirectUploadSupport.parseDirectUploadAttr("not-json"));
        assertNull(DirectUploadSupport.parseDirectUploadAttr("{\"uploadId\":\"u1\"}"));
        assertNull(DirectUploadSupport.parseDirectUploadAttr(
                "{\"directUpload\":{\"status\":\"pending\"}}"));
    }

    @Test
    void uploadHeadersStripSensitiveAndKeepContentType() {
        Map<String, String> raw = new LinkedHashMap<String, String>();
        raw.put("Content-Type", "old/type");
        raw.put("Authorization", "Bearer x");
        raw.put("Host", "evil");
        raw.put("X-Amz-Security-Token", "secret");
        raw.put("X-Amz-Credential", "cred");
        raw.put("X-Amz-Signature", "sig");
        raw.put("X-Custom", "ok");
        Map<String, String> headers = DirectUploadSupport.sanitizeUploadHeaders(raw, "text/plain");
        assertEquals("text/plain", headers.get("Content-Type"));
        assertEquals("ok", headers.get("X-Custom"));
        assertEquals(2, headers.size());
        assertTrue(headers.keySet().stream().noneMatch(k -> StrUtil.equalsIgnoreCase(k, "Authorization")));
    }
}
