package com.mldong.modules.sys.mapper;

import com.mldong.modules.sys.entity.SmsTemplate;
import com.mldong.modules.sys.vo.SmsTemplateVO;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Constants;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Mapper;
import java.util.List;
/**
 * <p>
 * 短信模板 Mapper 接口
 * </p>
 *
 * @author mldong
 * @since 2026-07-23
 */
@Mapper
public interface SmsTemplateMapper extends BaseMapper<SmsTemplate> {
    List<SmsTemplateVO> selectCustom(IPage<SmsTemplateVO> page, @Param(Constants.WRAPPER) Wrapper<SmsTemplate> wrapper);
    SmsTemplateVO findById(@Param("id") Long id);
}
