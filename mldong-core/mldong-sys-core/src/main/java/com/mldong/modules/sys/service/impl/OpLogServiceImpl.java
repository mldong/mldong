package com.mldong.modules.sys.service.impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.mldong.base.CommonPage;
import com.mldong.base.YesNoEnum;
import com.mldong.modules.sys.dto.OpLogPageParam;
import com.mldong.modules.sys.dto.OpLogParam;
import com.mldong.modules.sys.vo.OpLogVO;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;
import com.mldong.util.LowCodeServiceUtil;
import com.mldong.modules.sys.entity.OpLog;
import com.mldong.modules.sys.mapper.OpLogMapper;
import com.mldong.modules.sys.service.OpLogService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.springframework.stereotype.Service;
/**
 * <p>
 * 系统操作日志表 服务实现类
 * </p>
 *
 * @author mldong
 * @since 2025-12-16
 */
@Service
public class OpLogServiceImpl extends ServiceImpl<OpLogMapper, OpLog> implements OpLogService {
    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean save(OpLogParam param) {
        param.setId(null);
        OpLog opLog = new OpLog();
        BeanUtil.copyProperties(param, opLog);
        return super.save(opLog);
    }

    @Override
    public boolean update(OpLogParam param) {
        OpLog opLog = new OpLog();
        BeanUtil.copyProperties(param, opLog);
        return LowCodeServiceUtil.updateById(baseMapper,opLog,OpLogParam.class);
    }

    @Override
    public CommonPage<OpLogVO> page(OpLogPageParam param) {
        IPage<OpLogVO> page = param.buildMpPage();
        if(StrUtil.isEmpty(param.getOrderBy())) {
            param.setOrderBy("id desc");
        }
        QueryWrapper queryWrapper = param.buildQueryWrapper();
        List<OpLogVO> list = baseMapper.selectCustom(page, queryWrapper);
        page.setRecords(list);
        return CommonPage.toPage(page);
    }
    @Override
    public OpLogVO findById(Long id) {
        return baseMapper.findById(id);
    }
}
