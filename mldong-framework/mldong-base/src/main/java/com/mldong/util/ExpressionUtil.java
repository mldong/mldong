package com.mldong.util;

import cn.hutool.core.lang.Dict;
import org.springframework.expression.Expression;
import org.springframework.expression.ExpressionParser;
import org.springframework.expression.spel.standard.SpelExpressionParser;
import org.springframework.expression.spel.support.StandardEvaluationContext;

import java.util.Map;

public class ExpressionUtil {
    private static final ExpressionParser parser = new SpelExpressionParser();

    /**
     * 使用 SpEL 解析表达式，传入 Dict 作为上下文
     *
     * @param expression 表达式
     * @param dict       上下文数据
     * @return 表达式求值结果
     */
    public static Object eval(String expression, Dict dict) {
        StandardEvaluationContext context = new StandardEvaluationContext();
        context.setVariables(dict);
        Expression exp = parser.parseExpression(expression);
        return exp.getValue(context);
    }

    /**
     * 使用 SpEL 解析表达式，传入 Map 作为上下文
     *
     * @param expression 表达式
     * @param dict       上下文数据
     * @return 表达式求值结果
     */
    public static Object eval(String expression, Map<String, Object> dict) {
        StandardEvaluationContext context = new StandardEvaluationContext();
        context.setVariables(dict);
        Expression exp = parser.parseExpression(expression);
        return exp.getValue(context);
    }
}
