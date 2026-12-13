package com.mldong.modules.wf.provider;

import cn.hutool.core.lang.Dict;
import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.mldong.base.CommonPage;
import com.mldong.jeeflow.spi.IUserSearchProvider;
import com.mldong.jeeflow.spi.PageQuery;
import com.mldong.jeeflow.spi.PageResult;
import com.mldong.modules.sys.api.UserApi;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * jeeflow 用户搜索 SPI——映射到 mldong 系统用户（facade candidatePage 无模型候选时使用）
 * @author mldong
 */
@Component
@RequiredArgsConstructor
public class JeeflowUserSearchProvider implements IUserSearchProvider {
    private final UserApi userApi;

    @Override
    public PageResult<Map<String, Object>> page(PageQuery query) {
        Dict dict = Dict.create();
        List<String> searchKeys = new ArrayList<>();
        if (query.getConditions() != null) {
            query.getConditions().forEach(cond -> {
                String column = cond.getColumn();
                String field = toCamel(column.contains(".") ? column.substring(column.indexOf('.') + 1) : column);
                String op = cond.getOperator() == null ? "" : cond.getOperator().toUpperCase();
                if ("LIKE".equals(op) || "LLIKE".equals(op) || "RLIKE".equals(op)) {
                    // 关键字列（userName/realName 等）合并为 keywords + searchKeys
                    if ("userName".equals(field) || "realName".equals(field) || "name".equals(field)) {
                        if (!searchKeys.contains(field)) {
                            searchKeys.add(field);
                        }
                        dict.set("keywords", cond.getValue());
                    }
                } else {
                    dict.set(field, cond.getValue());
                }
            });
        }
        if (!searchKeys.isEmpty()) {
            dict.set("searchKeys", String.join(",", searchKeys));
        }
        // L2-44 轴②：分页两键须随 dict 传入——UserProvider.page 从 Dict 构造 UserPageParam
        //（入参 Page 对象不被其消费；不传则分页回落框架默认 1/10，信封吃不到调用方 pageSize）
        dict.set("pageNum", query.getPageNum());
        dict.set("pageSize", query.getPageSize());
        Page<Map<String, Object>> page = new Page<>(query.getPageNum(), query.getPageSize());
        CommonPage<Map<String, Object>> paged = userApi.page(page, dict);
        return PageResult.of(paged.getPageNum(), paged.getPageSize(), paged.getRecordCount(), paged.getRows());
    }

    @Override
    public Map<String, Object> findById(String userId) {
        if (StrUtil.isBlank(userId)) {
            return null;
        }
        return userApi.findById(Long.valueOf(userId));
    }

    /**
     * 下划线转驼峰
     */
    private static String toCamel(String column) {
        StringBuilder sb = new StringBuilder();
        boolean upper = false;
        for (char c : column.toCharArray()) {
            if (c == '_') {
                upper = true;
            } else if (upper) {
                sb.append(Character.toUpperCase(c));
                upper = false;
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }
}
