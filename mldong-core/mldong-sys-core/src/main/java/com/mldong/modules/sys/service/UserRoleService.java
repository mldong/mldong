package com.mldong.modules.sys.service;

import com.mldong.modules.sys.entity.UserRole;
import com.baomidou.mybatisplus.extension.service.IService;

import java.util.List;

/**
 * <p>
 * r_用户角色关系 服务类
 * </p>
 *
 * @author mldong
 * @since 2023-09-20
 */
public interface UserRoleService extends IService<UserRole> {
    /**
     * 获取角色ID集合
     * @param userId
     * @return
     */
    List<String> getRoleIdsByUserId(Long userId);
}
