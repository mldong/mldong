package com.mldong.modules.sys.service.impl;

import cn.hutool.core.bean.BeanUtil;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.mldong.base.CommonPage;
import com.mldong.base.YesNoEnum;
import com.mldong.context.constant.ConstantContextHolder;
import com.mldong.modules.sys.cache.SmsTemplateCache;
import com.mldong.modules.sys.dto.SmsTemplatePageParam;
import com.mldong.modules.sys.dto.SmsTemplateParam;
import com.mldong.modules.sys.entity.SmsTemplate;
import com.mldong.modules.sys.mapper.SmsTemplateMapper;
import com.mldong.modules.sys.service.SmsTemplateService;
import com.mldong.modules.sys.vo.SmsTemplateVO;
import com.mldong.util.LowCodeServiceUtil;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
/**
 * <p>
 * 短信模板 服务实现类
 * </p>
 *
 * @author mldong
 * @since 2026-07-22
 */
@Service
@RequiredArgsConstructor
public class SmsTemplateServiceImpl extends ServiceImpl<SmsTemplateMapper, SmsTemplate> implements SmsTemplateService {

    private final SmsTemplateCache smsTemplateCache;

    /** sys_config 缓存 key(SMS_TEMPLATE_CACHE_SECONDS,默认 600 秒) */
    private static final String CFG_CACHE_TTL = "SMS_TEMPLATE_CACHE_SECONDS";
    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean save(SmsTemplateParam param) {
        param.setId(null);
        SmsTemplate smsTemplate = new SmsTemplate();
        BeanUtil.copyProperties(param, smsTemplate);
        return super.save(smsTemplate);
    }

    @Override
    public boolean update(SmsTemplateParam param) {
        SmsTemplate smsTemplate = new SmsTemplate();
        BeanUtil.copyProperties(param, smsTemplate);
        return LowCodeServiceUtil.updateById(baseMapper,smsTemplate,SmsTemplateParam.class);
    }

    @Override
    public CommonPage<SmsTemplateVO> page(SmsTemplatePageParam param) {
        IPage<SmsTemplateVO> page = param.buildMpPage();
        QueryWrapper queryWrapper = param.buildQueryWrapper();
        queryWrapper.eq("t.is_deleted",YesNoEnum.NO);
        List<SmsTemplateVO> list = baseMapper.selectCustom(page, queryWrapper);
        page.setRecords(list);
        return CommonPage.toPage(page);
    }
    @Override
    public SmsTemplateVO findById(Long id) {
        return baseMapper.findById(id);
    }

    @Override
    public SmsTemplate getByBizTypeAndProvider(Integer bizType, String provider) {
        // 1. 查缓存(失败/异常继续走 DB,保证可用性)
        String cacheKey = smsTemplateCache.keyOf(bizType, provider);
        try {
            SmsTemplate cached = smsTemplateCache.get(cacheKey);
            if (cached != null) {
                return cached;
            }
        } catch (Exception ignore) {
            // 缓存不可用时降级走 DB
        }

        // 2. 查 DB
        SmsTemplate db = this.lambdaQuery()
                .eq(SmsTemplate::getBizType, bizType)
                .eq(SmsTemplate::getProvider, provider)
                .eq(SmsTemplate::getEnabled, YesNoEnum.YES.getCode())
                .eq(SmsTemplate::getIsDeleted, YesNoEnum.NO.getCode())
                .one();
        if (db == null) {
            return null;
        }

        // 3. 回填缓存(TTL 来自 sys_config)
        Long ttl = ConstantContextHolder.getSysConfigWithDefault(CFG_CACHE_TTL, Long.class, 600L);
        try {
            smsTemplateCache.put(cacheKey, db, ttl);
        } catch (Exception ignore) {
            // 缓存回填失败不影响主流程
        }
        return db;
    }
}
