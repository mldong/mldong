package com.mldong.modules.dev.service;

import cn.hutool.core.lang.Dict;
import com.baomidou.mybatisplus.extension.service.IService;
import com.mldong.base.CommonPage;
import com.mldong.modules.dev.dto.SchemaPageParam;
import com.mldong.modules.dev.dto.SchemaParam;
import com.mldong.modules.dev.entity.Schema;
import com.mldong.modules.dev.vo.SchemaVO;

import java.util.List;

/**
 * <p>
 * 数据模型 服务类
 * </p>
 *
 * @author mldong
 * @since 2024-01-17
 */
public interface SchemaService extends IService<Schema>{
    /**
    * 添加数据模型
    * @param param
    * @return
    */
    boolean save(SchemaParam param);

    /**
    * 更新数据模型
    * @param param
    * @return
    */
    boolean update(SchemaParam param);

    /**
    * 自定义分页查询数据模型
    * @param param
    * @return
    */
    CommonPage<SchemaVO> page(SchemaPageParam param);
    /**
    * 通过id查询
    * @param id
    * @return
    */
    SchemaVO findById(Long id);

    /**
     * 数据模型树
     * @param keywords
     * @return
     */
    List<Dict> dbTable(String keywords);

    /**
     * 导入表
     * @param schemaGroupId
     * @param tableNames
     */
    void importTable(Long schemaGroupId,List<String> tableNames);
    /**
     * 获取表元数据
     * @param tableName
     */
    SchemaVO getByTableName(String tableName);
    /**
     * 获取表元数据
     * @param tableName 表名称
     * @param hasGroup 是否包含分组信息
     */
    SchemaVO getByTableName(String tableName, boolean hasGroup);
    /**
     * 获取表元数据
     * @param tableName 表名称
     * @param hasGroup 是否包含分组信息
     * @param allowAutoImport 是否允许自愈落库（仅 schema app 凭证入口为 true）
     */
    SchemaVO getByTableName(String tableName, boolean hasGroup, boolean allowAutoImport);

    /**
     * 更新表单设计
     * @param param
     */
    SchemaVO updateDesigner(SchemaParam param);
    /**
     * 验证表名
     * @param tableName
     * @return
     */
    boolean validateTableName(String tableName);
    /**
     * 验证表字段
     * @param tableName
     * @param fieldName
     * @return
     */
    boolean validateTableField(String tableName,String... fieldName);
    /**
     * 过滤表单数据，只保留表中存在的字段
     * 支持驼峰和下划线混合格式
     *
     * @param tableName 表名
     * @param formData 原始表单数据
     * @return 过滤后的数据（键为下划线格式）
     */
    Dict filterTableFields(String tableName, Dict formData);

}
