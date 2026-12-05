package com.mldong.util;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.fail;

/**
 * 外部预览签名直链单测（框架 issue 2026-12-05 §3.2）。
 *
 * <p>正向＝签发/校验往返；负向＝篡改、他钥伪造、过期、非法形状、fileId 带点；
 * 关闭态（未配置即 null）与取流状态码由 hub 的 scripts/preview-verify/api_check.py 真起服务覆盖。
 */
public class PreviewLinkUtilTest {

    private static final String SECRET = "unit-test-secret";

    private static void expectInvalid(String token) {
        try {
            PreviewLinkUtil.verifyToken(token, SECRET);
            fail("非法 token 必须被拒: " + token);
        } catch (PreviewLinkUtil.LinkInvalid expected) {
            // 预期分支
        }
    }

    @Test
    public void tokenRoundTrip() {
        String token = PreviewLinkUtil.signToken("1234567890", 300L, SECRET);
        assertEquals("1234567890", PreviewLinkUtil.verifyToken(token, SECRET));
        assertEquals(3, token.split("[.]").length);
    }

    @Test
    public void tamperedSignatureAndMalformedShapesRejected() {
        String token = PreviewLinkUtil.signToken("123", 300L, SECRET);
        String tampered = token.substring(0, token.length() - 1)
                + ("A".equals(token.substring(token.length() - 1)) ? "B" : "A");
        expectInvalid(tampered);
        String[] bad = {"", "a.b", "a.b.c.d", "..", "x.9999999999.sig", "x.notanint.sig"};
        for (String item : bad) {
            expectInvalid(item);
        }
    }

    @Test
    public void otherSecretCannotForge() {
        String forged = PreviewLinkUtil.signToken("123", 300L, "another-secret");
        try {
            PreviewLinkUtil.verifyToken(forged, SECRET);
            fail("换密钥签出的 token 必须被拒");
        } catch (PreviewLinkUtil.LinkInvalid expected) {
            // 预期分支
        }
    }

    @Test
    public void expiredIsDistinctFromInvalid() {
        try {
            PreviewLinkUtil.verifyToken(PreviewLinkUtil.signToken("123", -10L, SECRET), SECRET);
            fail("过期 token 必须抛 LinkExpired（取流侧回 410）");
        } catch (PreviewLinkUtil.LinkExpired expected) {
            // 预期分支
        }
    }

    @Test
    public void fileInfoIdSegmentRules() {
        String[] bad = {"", "  ", "a.b", "a.b.c"};
        for (String id : bad) {
            try {
                PreviewLinkUtil.signToken(id, 300L, SECRET);
                fail("fileId 段必须非空且不含点: " + id);
            } catch (PreviewLinkUtil.LinkInvalid expected) {
                // 预期分支
            }
        }
    }

    @Test
    public void linkFilenameAlwaysCarriesSuffix() {
        // kkFileView 4.1 靠 URL 末段后缀判类型，无后缀直接 500
        assertEquals("报告.docx", PreviewLinkUtil.linkFilename("报告", "docx"));
        assertEquals("c.XLSX", PreviewLinkUtil.linkFilename("a/b/c.XLSX", "xlsx"));
        assertEquals("file.zip", PreviewLinkUtil.linkFilename("", "zip"));
        assertEquals("noext", PreviewLinkUtil.linkFilename("noext", ""));
    }
}
