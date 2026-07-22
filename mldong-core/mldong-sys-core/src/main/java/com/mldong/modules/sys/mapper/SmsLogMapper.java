package com.mldong.modules.sys.mapper;

import com.mldong.modules.sys.entity.SmsLog;
import com.mldong.modules.sys.vo.SmsLogVO;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Constants;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Mapper;
import java.util.List;
/**
 * <p>
 * 短信发送日志 Mapper 接口
 * </p>
 *
 * @author mldong
 * @since 2026-07-22
 */
@Mapper
public interface SmsLogMapper extends BaseMapper<SmsLog> {
    List<SmsLogVO> selectCustom(IPage<SmsLogVO> page, @Param(Constants.WRAPPER) Wrapper<SmsLog> wrapper);
    SmsLogVO findById(@Param("id") Long id);
}
