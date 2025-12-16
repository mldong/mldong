package com.mldong.modules.sys.mapper;

import com.mldong.modules.sys.entity.OpLog;
import com.mldong.modules.sys.vo.OpLogVO;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Constants;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Mapper;
import java.util.List;
/**
 * <p>
 * 系统操作日志表 Mapper 接口
 * </p>
 *
 * @author mldong
 * @since 2025-12-16
 */
@Mapper
public interface OpLogMapper extends BaseMapper<OpLog> {
    List<OpLogVO> selectCustom(IPage<OpLogVO> page, @Param(Constants.WRAPPER) Wrapper<OpLog> wrapper);
    OpLogVO findById(@Param("id") Long id);
}
