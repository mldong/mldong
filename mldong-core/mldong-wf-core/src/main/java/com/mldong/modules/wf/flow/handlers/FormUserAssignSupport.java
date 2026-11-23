package com.mldong.modules.wf.flow.handlers;

import cn.hutool.core.convert.Convert;
import cn.hutool.core.lang.Dict;
import cn.hutool.core.util.ObjectUtil;
import cn.hutool.core.util.StrUtil;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 「表单指定用户所属部门」两支处理类专用的表单字段解析（八语言契约 §3.2 四档并集 ／ §3.4 取第一个非空 id）。
 *
 * <p>与 {@link FormFieldAssigneeHandler} 的查找差别只在第 3、4 档各补了 {@code f_} 变体：参照实现
 * （mldong-fastapi-wf 提交 fe9233d）没有 f_ 前缀分支，而 jeeflow 家族流程变量存 f_ 必须有
 * （issues/48、71 已定形）。本类只服务本轮新增的两支处理类，<b>不改现存 7 支的查找行为</b>。</p>
 *
 * @author mldong
 * @date 2026-11-23
 */
public final class FormUserAssignSupport {
    /** base 取"最早可切点"、前缀至少一字符，与 {@link FormFieldAssigneeHandler} 用的同一枚惰性正则 */
    private static final Pattern NUMBER_SUFFIX_PATTERN = Pattern.compile("^(.+?)_(\\d+)$");

    private FormUserAssignSupport() {
    }

    /**
     * 四档并集查找（顺序即优先级），节点唯一编码记为 taskName：
     * <ol>
     *   <li>{@code f_<taskName>}（jeeflow 引擎变量带 f_ 前缀，优先）</li>
     *   <li>{@code <taskName>}（裸名回落）</li>
     *   <li>taskName 含 {@code #} 时取最后一个 # 之后的 field：先 {@code <field>}、再 {@code f_<field>}</li>
     *   <li>taskName 匹配 {@code ^(.+?)_(\d+)$} 时取 base：先 {@code f_<base>}、再 {@code <base>}</li>
     * </ol>
     * 键存在即命中（值为 null 也算命中，由 {@link #firstUserId(Object)} 折成"没有"）。
     *
     * @param args     表单数据（实例变量 ← 本次参数 的合并结果）
     * @param taskName 任务节点唯一编码
     * @return 命中的字段值，全档未命中返回 null
     */
    public static Object findFieldValue(Dict args, String taskName) {
        if (ObjectUtil.isEmpty(args) || StrUtil.isEmpty(taskName)) {
            return null;
        }
        if (args.containsKey("f_" + taskName)) {
            return args.get("f_" + taskName);
        }
        if (args.containsKey(taskName)) {
            return args.get(taskName);
        }
        int hash = taskName.lastIndexOf('#');
        if (hash >= 0 && hash + 1 < taskName.length()) {
            String field = taskName.substring(hash + 1);
            if (args.containsKey(field)) {
                return args.get(field);
            }
            if (args.containsKey("f_" + field)) {
                return args.get("f_" + field);
            }
        }
        Matcher matcher = NUMBER_SUFFIX_PATTERN.matcher(taskName);
        if (matcher.matches()) {
            String baseName = matcher.group(1);
            if (args.containsKey("f_" + baseName)) {
                return args.get("f_" + baseName);
            }
            if (args.containsKey(baseName)) {
                return args.get(baseName);
            }
        }
        return null;
    }

    /**
     * 取<b>第一个</b>非空用户 id：逗号串与列表都只取第一个（多值语义不在本轮承诺，另开 issue）。
     *
     * <p>判空只比空串 ⇒ {@code "0"} 是合法 id，不会被真值判据吃掉；列表元素不再二次拆逗号
     * （与 Go/Node 同形）。两侧空白一律 trim。</p>
     *
     * @param value 字段值
     * @return 第一个非空 id，没有则返回空串
     */
    public static String firstUserId(Object value) {
        if (value == null) {
            return "";
        }
        List<String> tokens = new ArrayList<>();
        if (value instanceof List) {
            for (Object item : (List<?>) value) {
                tokens.add(Convert.toStr(item, ""));
            }
        } else {
            for (String token : Convert.toStr(value, "").split(",")) {
                tokens.add(token);
            }
        }
        for (String token : tokens) {
            String id = StrUtil.trim(token);
            if (StrUtil.isNotEmpty(id)) {
                return id;
            }
        }
        return "";
    }

    /**
     * 逗号串拆参与人：去空白、去重、保持配置顺序（契约 §3.3 第 4 条）。
     *
     * @param joined 部门经理 id 串（leaderIds）
     * @return 参与者列表
     */
    public static List<String> splitLeaders(String joined) {
        Set<String> ids = new LinkedHashSet<>();
        if (StrUtil.isNotEmpty(joined)) {
            for (String token : joined.split(",")) {
                String id = StrUtil.trim(token);
                if (StrUtil.isNotEmpty(id)) {
                    ids.add(id);
                }
            }
        }
        return new ArrayList<>(ids);
    }
}
