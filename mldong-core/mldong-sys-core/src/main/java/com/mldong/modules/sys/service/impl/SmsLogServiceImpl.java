package com.mldong.modules.sys.service.impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.mldong.base.CommonPage;
import com.mldong.base.YesNoEnum;
import com.mldong.modules.sys.dto.SmsLogPageParam;
import com.mldong.modules.sys.dto.SmsLogParam;
import com.mldong.modules.sys.vo.SmsLogVO;
import org.springframework.transaction.annotation.Transactional;
import java.util.Date;
import java.util.List;
import com.mldong.util.LowCodeServiceUtil;
import com.mldong.modules.sys.entity.SmsLog;
import com.mldong.modules.sys.enums.SmsLogStatusEnum;
import com.mldong.modules.sys.mapper.SmsLogMapper;
import com.mldong.modules.sys.service.SmsLogService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.springframework.stereotype.Service;
/**
 * <p>
 * 短信发送日志 服务实现类
 * </p>
 *
 * @author mldong
 * @since 2026-07-23
 */
@Service
public class SmsLogServiceImpl extends ServiceImpl<SmsLogMapper, SmsLog> implements SmsLogService {
    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean save(SmsLogParam param) {
        param.setId(null);
        SmsLog smsLog = new SmsLog();
        BeanUtil.copyProperties(param, smsLog);
        return super.save(smsLog);
    }

    @Override
    public boolean update(SmsLogParam param) {
        SmsLog smsLog = new SmsLog();
        BeanUtil.copyProperties(param, smsLog);
        return LowCodeServiceUtil.updateById(baseMapper,smsLog,SmsLogParam.class);
    }

    @Override
    public CommonPage<SmsLogVO> page(SmsLogPageParam param) {
        IPage<SmsLogVO> page = param.buildMpPage();
        // 默认按 id 倒序,新日志排在前面(除非前端指定 orderBy)
        if (StrUtil.isEmpty(param.getOrderBy())) {
            param.setOrderBy("id desc");
        }
        QueryWrapper queryWrapper = param.buildQueryWrapper();
        List<SmsLogVO> list = baseMapper.selectCustom(page, queryWrapper);
        page.setRecords(list);
        return CommonPage.toPage(page);
    }
    @Override
    public SmsLogVO findById(Long id) {
        return baseMapper.findById(id);
    }

    @Override
    public Long recordPending(Long taskId, String phone, Integer bizType, String provider, String content, String clientIp) {
        SmsLog log = new SmsLog();
        log.setTaskId(taskId);
        log.setPhone(phone);
        log.setBizType(bizType);
        log.setProvider(provider);
        log.setContent(content);
        log.setClientIp(clientIp);
        log.setStatus(SmsLogStatusEnum.PENDING.getCode());
        log.setCreateTime(new Date());
        log.setUpdateTime(new Date());
        save(log);
        return log.getId();
    }

    @Override
    public boolean updateTaskId(Long logId, Long taskId) {
        SmsLog update = new SmsLog();
        update.setId(logId);
        update.setTaskId(taskId);
        update.setUpdateTime(new Date());
        return updateById(update);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean recordSuccess(Long id, String provider, String content, Integer costMs) {
        SmsLog update = new SmsLog();
        update.setId(id);
        update.setStatus(SmsLogStatusEnum.SUCCESS.getCode());
        update.setProvider(provider);
        update.setContent(content);
        update.setCostMs(costMs);
        update.setUpdateTime(new Date());
        return updateById(update);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean recordFailed(Long id, String errorMsg, String provider, String content, Integer costMs) {
        SmsLog update = new SmsLog();
        update.setId(id);
        update.setStatus(SmsLogStatusEnum.FAILED.getCode());
        update.setErrorMsg(errorMsg);
        update.setProvider(provider);
        update.setContent(content);
        update.setCostMs(costMs);
        update.setUpdateTime(new Date());
        return updateById(update);
    }
}
