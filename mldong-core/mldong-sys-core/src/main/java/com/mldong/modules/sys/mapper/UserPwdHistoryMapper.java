package com.mldong.modules.sys.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.mldong.modules.sys.entity.UserPwdHistory;
import org.apache.ibatis.annotations.Mapper;

/**
 * <p>
 * 用户密码历史 Mapper 接口
 * </p>
 *
 * @author mldong
 */
@Mapper
public interface UserPwdHistoryMapper extends BaseMapper<UserPwdHistory> {
}
