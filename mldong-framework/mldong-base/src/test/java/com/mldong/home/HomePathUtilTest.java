package com.mldong.home;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class HomePathUtilTest {

    private static final String CFG = "{"
            + "\"defaultHomePath\":\"/portal\","
            + "\"rules\":["
            + "{\"name\":\"ops-role\",\"homePath\":\"/role/ops\",\"roles\":[\"dsh_ops\"]},"
            + "{\"name\":\"ops-dept\",\"homePath\":\"/dept/hq\",\"depts\":[\"hq\"]},"
            + "{\"name\":\"ops-post\",\"homePath\":\"/post/manager\",\"posts\":[\"manager\"],\"roles\":[\"dsh_ops\"]},"
            + "{\"name\":\"alice\",\"homePath\":\"/user/alice\",\"users\":[\"alice\"]},"
            + "{\"name\":\"portal-role\",\"homePath\":\"/portal/account\",\"roles\":[\"dsh_portal\"]},"
            + "{\"name\":\"role-or\",\"homePath\":\"/role/or\",\"roles\":[\"dsh_admin\",\"dsh_ops\"]},"
            + "{\"name\":\"bad-path\",\"homePath\":\"https://evil.com\",\"users\":[\"bob\"]},"
            + "{\"name\":\"empty-rule\",\"homePath\":\"/empty\"}"
            + "]}";

    @Test
    public void validHomePath() {
        assertTrue(HomePathUtil.isValidHomePath("/dsh/console"));
        assertTrue(HomePathUtil.isValidHomePath("/"));
        assertTrue(HomePathUtil.isValidHomePath("  /portal  "));
        assertFalse(HomePathUtil.isValidHomePath(""));
        assertFalse(HomePathUtil.isValidHomePath(null));
        assertFalse(HomePathUtil.isValidHomePath("dsh/console"));
        assertFalse(HomePathUtil.isValidHomePath("//evil.com"));
        assertFalse(HomePathUtil.isValidHomePath("https://evil.com"));
        assertFalse(HomePathUtil.isValidHomePath("/a b"));
        assertFalse(HomePathUtil.isValidHomePath("/a\\b"));
        assertFalse(HomePathUtil.isValidHomePath("/a\r\nb"));
        StringBuilder longPath = new StringBuilder("/");
        for (int i = 0; i < 256; i++) {
            longPath.append('a');
        }
        assertFalse(HomePathUtil.isValidHomePath(longPath.toString()));
    }

    @Test
    public void resolveTiersAndOrder() {
        assertEquals("/user/alice", HomePathUtil.resolve("alice", Arrays.asList("dsh_ops"), "hq", "manager", CFG));
        assertEquals("/post/manager", HomePathUtil.resolve("u1", Arrays.asList("dsh_ops"), "hq", "manager", CFG));
        assertEquals("/dept/hq", HomePathUtil.resolve("u2", Arrays.asList("other"), "hq", "manager", CFG));
        assertEquals("/dept/hq", HomePathUtil.resolve("u3", Arrays.asList("dsh_ops"), "hq", "", CFG));
        assertEquals("/role/ops", HomePathUtil.resolve("u4", Arrays.asList("dsh_ops", "dsh_portal"), "", "", CFG));
        assertEquals("/portal/account", HomePathUtil.resolve("u5", Arrays.asList("dsh_portal"), "", "", CFG));
        assertEquals("/role/or", HomePathUtil.resolve("u6", Arrays.asList("dsh_admin"), "", "", CFG));
        assertEquals("/portal", HomePathUtil.resolve("bob", Collections.emptyList(), "", "", CFG));
        assertEquals("/portal", HomePathUtil.resolve("nobody", Arrays.asList("guest"), "other", "", CFG));
        assertEquals("/user/alice", HomePathUtil.resolve(" alice ", Arrays.asList(" dsh_ops "), "", "", CFG));
    }

    @Test
    public void resolveEdgeCases() {
        assertEquals("", HomePathUtil.resolve("alice", Arrays.asList("dsh_ops"), "hq", "manager", ""));
        assertEquals("", HomePathUtil.resolve("alice", Arrays.asList("dsh_ops"), "hq", "manager", "   "));
        assertEquals("", HomePathUtil.resolve("alice", Arrays.asList("dsh_ops"), "hq", "manager", "{not-json"));
        assertEquals("", HomePathUtil.resolve("alice", Arrays.asList("dsh_ops"), "hq", "manager", "[1,2]"));
        assertEquals("", HomePathUtil.resolve("nobody", Collections.emptyList(), "", "", "{\"defaultHomePath\":\"//evil\",\"rules\":[]}"));
        assertEquals("/ops", HomePathUtil.resolve("x", Arrays.asList("dsh_ops"), "", "", "{\"rules\":[{\"homePath\":\"/ops\",\"roles\":[\"dsh_ops\"]}]}"));
        assertEquals("", HomePathUtil.resolve("x", Collections.emptyList(), "", "", "{\"rules\":[{\"homePath\":\"/ops\",\"roles\":[\"dsh_ops\"]}]}"));
        // 直属部门 only：子部门编码不命中
        assertEquals("/portal", HomePathUtil.resolve("x", Collections.emptyList(), "hq-sub", "", CFG));
    }
}
