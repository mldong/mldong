package com.mldong.mapper;

import cn.hutool.core.lang.Dict;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Constants;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;
import java.util.Map;

/**
 * 低代码通用Mapper
 * 用于动态表操作，无需生成实体类和Mapper
 *
 * @author mldong
 * @date 2026/5/7
 */
@Mapper
public interface LowCodeMapper {

    /**
     * 动态插入数据
     * @param tableName 表名
     * @param params 参数Map
     * @return 影响行数
     */
    int dynamicInsert(@Param("tableName") String tableName, @Param("params") Dict params);

    /**
     * 动态查询单条记录
     * @param tableName 表名
     * @param id ID
     * @return 记录数据
     */
    Dict dynamicSelectOne(@Param("tableName") String tableName, @Param("id") Object id);

    /**
     * 动态分页查询
     * @param page 分页对象
     * @param tableName 表名
     * @param wrapper 查询条件
     * @return 记录列表
     */
    List<Dict> dynamicSelectPage(IPage<Dict> page,
                                  @Param("tableName") String tableName,
                                  @Param(Constants.WRAPPER) Wrapper<?> wrapper);

    /**
     * 动态计数查询
     * @param tableName 表名
     * @param wrapper 查询条件
     * @return 总数
     */
    Long dynamicSelectCount(@Param("tableName") String tableName,
                            @Param(Constants.WRAPPER) Wrapper<?> wrapper);

    /**
     * 动态查询列表（不分页）
     */
    List<Dict> dynamicSelectList(@Param("tableName") String tableName,
                                 @Param(Constants.WRAPPER) Wrapper<?> wrapper);
}
