package com.mldong.modules.wf.engine.util;

import cn.hutool.extra.expression.ExpressionUtil;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 流程表达式的统一入口（issues/238 R100 A 档）。
 *
 * 流程定义里的条件写的是裸变量名（spec 02 的示例、设计器条件框的自由文本、跨栈对拍夹具都是
 * `amount > 1000` 这种形状），而本引擎在 Spring 栈上取到的求值器是 SpEL——SpEL 只在上下文里认
 * `#name` 变量，裸名会被当成根对象的属性，读不到就抛 `EL1007E ... on null`，整条办理中断。
 * 这里在求值前把裸变量名归一成 `#name`，让同一份定义在内置版与集成栈上读出同一个真假。
 *
 * 只做形状归一，不做异常折算：求值失败照原样抛出。把异常吞成 false 会把"表达式写错"伪装成
 * "条件不成立"（issues/165 已判过那种形状）。
 */
public class WfExpressionUtil {

    private WfExpressionUtil() {
    }

    public static Object eval(String expression, Map<String, Object> args) {
        return ExpressionUtil.eval(normalize(expression, args), args);
    }

    /** 归一：非字面量段里把 args 的键名换成 `#键名`；已是 `#` 写法的整串原样返回。 */
    static String normalize(String expression, Map<String, Object> args) {
        if (expression == null || expression.isEmpty() || args == null || args.isEmpty()) {
            return expression;
        }
        if (expression.indexOf('#') >= 0) {
            return expression;
        }
        List<String> keys = new ArrayList<String>(args.keySet());
        // 长键先换：短键先命中会把 amount 劈成 `#amt` + "ount"
        keys.sort(Comparator.comparingInt(String::length).reversed());
        StringBuilder out = new StringBuilder(expression.length() + 16);
        int i = 0;
        while (i < expression.length()) {
            char c = expression.charAt(i);
            if (c == '\'' || c == '"') {
                int end = endQuote(expression, i, c);
                if (end < 0) {
                    end = expression.length() - 1;
                }
                out.append(expression, i, end + 1);   // 引号内是字面量（如 name == 'amount'），原样保留
                i = end + 1;
            } else {
                int next = nextQuote(expression, i);
                out.append(replaceKeys(expression.substring(i, next), keys));
                i = next;
            }
        }
        return out.toString();
    }

    private static String replaceKeys(String part, List<String> keys) {
        String s = part;
        for (String key : keys) {
            if (key == null || key.isEmpty() || !Character.isJavaIdentifierStart(key.charAt(0))) {
                continue;
            }
            // 前后不接标识符字符，且左边不接 . 与 #（不碰 obj.prop 的属性段与已带 # 的写法）
            s = s.replaceAll("(?<![\\p{L}\\p{Nd}_$.#])" + Pattern.quote(key) + "(?![\\p{L}\\p{Nd}_$])",
                    Matcher.quoteReplacement("#" + key));
        }
        return s;
    }

    /** 从 start 起下一个引号位置（没有则到串尾）。 */
    private static int nextQuote(String s, int start) {
        for (int i = start; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '\'' || c == '"') {
                return i;
            }
        }
        return s.length();
    }

    /** 找与 start 处引号配对的同种引号（认反斜杠转义）；找不到返回串尾前一格。 */
    private static int endQuote(String s, int start, char q) {
        for (int i = start + 1; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '\\') {
                i++;
            } else if (c == q) {
                return i;
            }
        }
        return s.length() - 1;
    }
}
