package com.mldong.modules.sys.service.impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.mldong.base.CommonPage;
import com.mldong.base.YesNoEnum;
import com.mldong.modules.sys.api.TaskExecutionApi;
import com.mldong.modules.sys.dto.TaskExecutionQueuePageParam;
import com.mldong.modules.sys.dto.TaskExecutionQueueParam;
import com.mldong.modules.sys.vo.TaskExecutionQueueVO;
import org.dromara.hutool.extra.spring.SpringUtil;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;
import com.mldong.util.LowCodeServiceUtil;
import com.mldong.modules.sys.entity.TaskExecutionQueue;
import com.mldong.modules.sys.mapper.TaskExecutionQueueMapper;
import com.mldong.modules.sys.service.TaskExecutionQueueService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.springframework.stereotype.Service;
/**
 * <p>
 * 待执行任务队列 服务实现类
 * </p>
 *
 * @author mldong
 * @since 2025-10-12
 */
@Service
public class TaskExecutionQueueServiceImpl extends ServiceImpl<TaskExecutionQueueMapper, TaskExecutionQueue> implements TaskExecutionQueueService {
    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean save(TaskExecutionQueueParam param) {
        param.setId(null);
        TaskExecutionQueue taskExecutionQueue = new TaskExecutionQueue();
        BeanUtil.copyProperties(param, taskExecutionQueue);
        return super.save(taskExecutionQueue);
    }

    @Override
    public boolean update(TaskExecutionQueueParam param) {
        TaskExecutionQueue taskExecutionQueue = new TaskExecutionQueue();
        BeanUtil.copyProperties(param, taskExecutionQueue);
        return LowCodeServiceUtil.updateById(baseMapper,taskExecutionQueue,TaskExecutionQueueParam.class);
    }

    @Override
    public CommonPage<TaskExecutionQueueVO> page(TaskExecutionQueuePageParam param) {
        IPage<TaskExecutionQueueVO> page = param.buildMpPage();
        if(StrUtil.isEmpty(param.getOrderBy())){
            param.setOrderBy("id desc");
        }
        QueryWrapper queryWrapper = param.buildQueryWrapper();
        List<TaskExecutionQueueVO> list = baseMapper.selectCustom(page, queryWrapper);
        page.setRecords(list);
        return CommonPage.toPage(page);
    }
    @Override
    public TaskExecutionQueueVO findById(Long id) {
        return baseMapper.findById(id);
    }

    @Override
    public void cancelTask(Long taskId, String cancelReason) {
        SpringUtil.getBean(TaskExecutionApi.class).cancelTask(taskId, cancelReason);
    }
}
