package com.mldong.modules.sys.mapper;

import com.mldong.modules.sys.entity.RoleDept;
import com.mldong.modules.sys.vo.RoleDeptVO;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Constants;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Mapper;
import java.util.List;
/**
 * <p>
 * r_角色部门关系 Mapper 接口
 * </p>
 *
 * @author mldong
 * @since 2025-06-17
 */
@Mapper
public interface RoleDeptMapper extends BaseMapper<RoleDept> {
    List<RoleDeptVO> selectCustom(IPage<RoleDeptVO> page, @Param(Constants.WRAPPER) Wrapper<RoleDept> wrapper);
    RoleDeptVO findById(@Param("id") Long id);
}
