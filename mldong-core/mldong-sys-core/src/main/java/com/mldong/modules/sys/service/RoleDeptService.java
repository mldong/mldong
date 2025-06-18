package com.mldong.modules.sys.service;

import com.mldong.modules.sys.entity.RoleDept;
import com.baomidou.mybatisplus.extension.service.IService;

import java.util.List;

/**
 * <p>
 * r_角色部门关系 服务类
 * </p>
 *
 * @author mldong
 * @since 2025-06-17
 */
public interface RoleDeptService extends IService<RoleDept> {
    /**
     * 根据角色id获取部门id列表
     * @param roleId
     * @return
     */
    List<Long> getDeptIdListByRoleId(Long roleId);
}
