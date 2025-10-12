package com.mldong.modules.sys.mapper;

import com.mldong.modules.sys.entity.TaskExecutionHistory;
import com.mldong.modules.sys.vo.TaskExecutionHistoryVO;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Constants;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Mapper;
import java.util.List;
/**
 * <p>
 * 已完成任务的历史归档 Mapper 接口
 * </p>
 *
 * @author mldong
 * @since 2025-10-12
 */
@Mapper
public interface TaskExecutionHistoryMapper extends BaseMapper<TaskExecutionHistory> {
    List<TaskExecutionHistoryVO> selectCustom(IPage<TaskExecutionHistoryVO> page, @Param(Constants.WRAPPER) Wrapper<TaskExecutionHistory> wrapper);
    TaskExecutionHistoryVO findById(@Param("id") Long id);
}
