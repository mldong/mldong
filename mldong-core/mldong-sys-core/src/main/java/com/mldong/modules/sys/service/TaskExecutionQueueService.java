package com.mldong.modules.sys.service;

import com.mldong.base.CommonPage;
import com.mldong.modules.sys.dto.TaskExecutionQueuePageParam;
import com.mldong.modules.sys.dto.TaskExecutionQueueParam;
import com.mldong.modules.sys.vo.TaskExecutionQueueVO;
import com.mldong.modules.sys.entity.TaskExecutionQueue;
import com.baomidou.mybatisplus.extension.service.IService;
/**
 * <p>
 * 待执行任务队列 服务类
 * </p>
 *
 * @author mldong
 * @since 2025-10-12
 */
public interface TaskExecutionQueueService extends IService<TaskExecutionQueue> {
    /**
    * 添加待执行任务队列
    * @param param
    * @return
    */
    boolean save(TaskExecutionQueueParam param);

    /**
    * 更新待执行任务队列
    * @param param
    * @return
    */
    boolean update(TaskExecutionQueueParam param);

    /**
    * 自定义分页查询待执行任务队列
    * @param param
    * @return
    */
    CommonPage<TaskExecutionQueueVO> page(TaskExecutionQueuePageParam param);
    /**
    * 通过id查询
    * @param id
    * @return
    */
    TaskExecutionQueueVO findById(Long id);
    /**
     * 取消任务
     * @param taskId
     * @param cancelReason
     * @return
     */
    void cancelTask(Long taskId, String cancelReason);
}
