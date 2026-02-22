package com.mldong.modules.sys.service;

import com.mldong.base.CommonPage;
import com.mldong.base.LabelValueVO;
import com.mldong.modules.sys.dto.RolePageParam;
import com.mldong.modules.sys.dto.RoleParam;
import com.mldong.modules.sys.dto.UserPageParam;
import com.mldong.modules.sys.vo.RoleVO;
import com.mldong.modules.sys.entity.Role;
import com.baomidou.mybatisplus.extension.service.IService;

import java.util.List;

/**
 * <p>
 * 角色 服务类
 * </p>
 *
 * @author mldong
 * @since 2025-06-17
 */
public interface RoleService extends IService<Role> {
    /**
    * 添加角色
    * @param param
    * @return
    */
    boolean save(RoleParam param);

    /**
    * 更新角色
    * @param param
    * @return
    */
    boolean update(RoleParam param);

    /**
    * 自定义分页查询角色
    * @param param
    * @return
    */
    CommonPage<RoleVO> page(RolePageParam param);
    /**
    * 通过id查询
    * @param id
    * @return
    */
    RoleVO findById(Long id);
    /**
     * 给角色授权数据范围
     * @param roleId
     * @param dataScope
     * @param deptIdList
     */
    void grantDataScope(Long roleId, Integer dataScope, List<Long> deptIdList);

    /**
     * 角色下拉列表
     * @param param
     * @return
     */
    List<LabelValueVO> select(RolePageParam param);
}
