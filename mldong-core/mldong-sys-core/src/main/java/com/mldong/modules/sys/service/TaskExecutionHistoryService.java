package com.mldong.modules.sys.service;

import com.mldong.base.CommonPage;
import com.mldong.modules.sys.dto.TaskExecutionHistoryPageParam;
import com.mldong.modules.sys.dto.TaskExecutionHistoryParam;
import com.mldong.modules.sys.vo.TaskExecutionHistoryVO;
import com.mldong.modules.sys.entity.TaskExecutionHistory;
import com.baomidou.mybatisplus.extension.service.IService;
/**
 * <p>
 * 已完成任务的历史归档 服务类
 * </p>
 *
 * @author mldong
 * @since 2025-10-12
 */
public interface TaskExecutionHistoryService extends IService<TaskExecutionHistory> {
    /**
    * 添加已完成任务的历史归档
    * @param param
    * @return
    */
    boolean save(TaskExecutionHistoryParam param);

    /**
    * 更新已完成任务的历史归档
    * @param param
    * @return
    */
    boolean update(TaskExecutionHistoryParam param);

    /**
    * 自定义分页查询已完成任务的历史归档
    * @param param
    * @return
    */
    CommonPage<TaskExecutionHistoryVO> page(TaskExecutionHistoryPageParam param);
    /**
    * 通过id查询
    * @param id
    * @return
    */
    TaskExecutionHistoryVO findById(Long id);
}
