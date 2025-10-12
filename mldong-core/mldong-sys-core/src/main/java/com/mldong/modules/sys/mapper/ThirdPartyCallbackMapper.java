package com.mldong.modules.sys.mapper;

import com.mldong.modules.sys.entity.ThirdPartyCallback;
import com.mldong.modules.sys.vo.ThirdPartyCallbackVO;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Constants;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Mapper;
import java.util.List;
/**
 * <p>
 * 第三方回调处理 Mapper 接口
 * </p>
 *
 * @author mldong
 * @since 2025-10-12
 */
@Mapper
public interface ThirdPartyCallbackMapper extends BaseMapper<ThirdPartyCallback> {
    List<ThirdPartyCallbackVO> selectCustom(IPage<ThirdPartyCallbackVO> page, @Param(Constants.WRAPPER) Wrapper<ThirdPartyCallback> wrapper);
    ThirdPartyCallbackVO findById(@Param("id") Long id);
}
