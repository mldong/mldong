package com.mldong.modules.sys.mapper;

import com.mldong.modules.sys.entity.Message;
import com.mldong.modules.sys.vo.MessageVO;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Constants;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Mapper;
import java.util.List;
/**
 * <p>
 * 站内信 Mapper 接口
 * </p>
 *
 * @author mldong
 * @since 2026-04-29
 */
@Mapper
public interface MessageMapper extends BaseMapper<Message> {
    List<MessageVO> selectCustom(IPage<MessageVO> page, @Param(Constants.WRAPPER) Wrapper<Message> wrapper);
    MessageVO findById(@Param("id") Long id);
}
