package com.mldong.modules.sys.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.mldong.modules.sys.entity.RoleDept;
import com.mldong.modules.sys.mapper.RoleDeptMapper;
import com.mldong.modules.sys.service.RoleDeptService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.springframework.stereotype.Service;

import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/**
 * <p>
 * r_角色部门关系 服务实现类
 * </p>
 *
 * @author mldong
 * @since 2025-06-17
 */
@Service
public class RoleDeptServiceImpl extends ServiceImpl<RoleDeptMapper, RoleDept> implements RoleDeptService {

    @Override
    public List<Long> getDeptIdListByRoleId(Long roleId) {
        return baseMapper.selectList(
                Wrappers.lambdaQuery(RoleDept.class)
                        .eq(RoleDept::getRoleId,roleId)
        ).stream().map(RoleDept::getDeptId).collect(Collectors.toList());
    }
}
