package com.mldong.home;

import cn.hutool.core.util.StrUtil;
import org.dromara.hutool.json.JSONArray;
import org.dromara.hutool.json.JSONObject;
import org.dromara.hutool.json.JSONUtil;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 登录默认首页（HOME_PATH_CONFIG）规则解析：对齐 GoFrame utility/home_path.go 与其它栈同形实现。
 * 配置项 HOME_PATH_CONFIG（sys_config，非 PUBLIC 前缀，不经 /sys/config/public 暴露）；
 * 规则层级按所含最高优先级维度判定：users（用户名）> posts（岗位编码）> depts（直属部门编码）> roles（角色编码）；
 * 同层按数组顺序首个命中；同维度 OR、跨维度 AND；路径仅允许站内绝对路径。
 * 配置缺失 / 非法 / 无命中返回空串（前端回退 preferences.app.defaultHomePath）。
 */
public final class HomePathUtil {
    public static final String CONFIG_CODE = "HOME_PATH_CONFIG";

    private HomePathUtil() {
    }

    /** 站内绝对路径校验（防开放重定向）：trim 后单 / 开头、非 //、无空白/反斜杠、≤255 */
    public static boolean isValidHomePath(String path) {
        if (path == null) {
            return false;
        }
        String p = path.trim();
        if (p.isEmpty() || p.length() > 255) {
            return false;
        }
        if (!p.startsWith("/") || p.startsWith("//")) {
            return false;
        }
        for (int i = 0; i < p.length(); i++) {
            char c = p.charAt(i);
            if (c == '\\' || Character.isWhitespace(c)) {
                return false;
            }
        }
        return true;
    }

    private static List<String> cleanList(Object value) {
        List<String> out = new ArrayList<>();
        if (value instanceof JSONArray) {
            JSONArray arr = (JSONArray) value;
            for (int i = 0; i < arr.size(); i++) {
                Object item = arr.getObj(i);
                if (item instanceof CharSequence) {
                    String text = item.toString().trim();
                    if (!text.isEmpty()) {
                        out.add(text);
                    }
                }
            }
        }
        return out;
    }

    private static int ruleTier(List<String> users, List<String> posts, List<String> depts, List<String> roles) {
        if (!users.isEmpty()) {
            return 1;
        }
        if (!posts.isEmpty()) {
            return 2;
        }
        if (!depts.isEmpty()) {
            return 3;
        }
        if (!roles.isEmpty()) {
            return 4;
        }
        return 0;
    }

    /**
     * 按 HOME_PATH_CONFIG 计算登录默认首页（层级 用户 > 岗位 > 部门 > 角色；
     * 同层按数组顺序首个命中；同维度 OR、跨维度 AND；仅直属部门）。
     */
    public static String resolve(String userName, List<String> roleCodes, String deptCode, String postCode, String rawConfig) {
        if (StrUtil.isBlank(rawConfig) || !JSONUtil.isTypeJSONObject(rawConfig)) {
            return "";
        }
        JSONObject cfg;
        try {
            cfg = JSONUtil.parseObj(rawConfig);
        } catch (Exception e) {
            return "";
        }
        JSONArray rules = cfg.getJSONArray("rules");
        String name = StrUtil.trimToEmpty(userName);
        String dept = StrUtil.trimToEmpty(deptCode);
        String post = StrUtil.trimToEmpty(postCode);
        Set<String> roleSet = new HashSet<>();
        if (roleCodes != null) {
            for (String rc : roleCodes) {
                String t = StrUtil.trimToEmpty(rc);
                if (!t.isEmpty()) {
                    roleSet.add(t);
                }
            }
        }
        if (rules != null) {
            for (int tier = 1; tier <= 4; tier++) {
                for (int i = 0; i < rules.size(); i++) {
                    Object ruleObj = rules.getObj(i);
                    if (!(ruleObj instanceof JSONObject)) {
                        continue;
                    }
                    JSONObject rule = (JSONObject) ruleObj;
                    List<String> users = cleanList(rule.getObj("users"));
                    List<String> posts = cleanList(rule.getObj("posts"));
                    List<String> depts = cleanList(rule.getObj("depts"));
                    List<String> roles = cleanList(rule.getObj("roles"));
                    if (ruleTier(users, posts, depts, roles) != tier) {
                        continue;
                    }
                    Object hpObj = rule.getObj("homePath");
                    if (!(hpObj instanceof CharSequence) || !isValidHomePath(hpObj.toString())) {
                        continue;
                    }
                    String homePath = hpObj.toString().trim();
                    if (!users.isEmpty() && !users.contains(name)) {
                        continue;
                    }
                    if (!posts.isEmpty() && !posts.contains(post)) {
                        continue;
                    }
                    if (!depts.isEmpty() && !depts.contains(dept)) {
                        continue;
                    }
                    if (!roles.isEmpty()) {
                        boolean hit = false;
                        for (String r : roles) {
                            if (roleSet.contains(r)) {
                                hit = true;
                                break;
                            }
                        }
                        if (!hit) {
                            continue;
                        }
                    }
                    return homePath;
                }
            }
        }
        Object defObj = cfg.getObj("defaultHomePath");
        if (defObj instanceof CharSequence && isValidHomePath(defObj.toString())) {
            return defObj.toString().trim();
        }
        return "";
    }
}
