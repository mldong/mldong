package com.mldong.modules.sys.service;

import com.mldong.base.CommonPage;
import com.mldong.modules.sys.dto.SmsTemplatePageParam;
import com.mldong.modules.sys.dto.SmsTemplateParam;
import com.mldong.modules.sys.vo.SmsTemplateVO;
import com.mldong.modules.sys.entity.SmsTemplate;
import com.baomidou.mybatisplus.extension.service.IService;
/**
 * <p>
 * 短信模板 服务类
 * </p>
 *
 * @author mldong
 * @since 2026-07-22
 */
public interface SmsTemplateService extends IService<SmsTemplate> {
    /**
    * 添加短信模板
    * @param param
    * @return
    */
    boolean save(SmsTemplateParam param);

    /**
    * 更新短信模板
    * @param param
    * @return
    */
    boolean update(SmsTemplateParam param);

    /**
    * 自定义分页查询短信模板
    * @param param
    * @return
    */
    CommonPage<SmsTemplateVO> page(SmsTemplatePageParam param);
    /**
    * 通过id查询
    * @param id
    * @return
    */
    SmsTemplateVO findById(Long id);

    /**
     * 按业务类型 + 厂商查询模板(带缓存)
     *
     * @param bizType  业务类型 code
     * @param provider 厂商(mock/aliyun/tencent)
     * @return 模板实体(未启用或不存在返回 null)
     */
    SmsTemplate getByBizTypeAndProvider(Integer bizType, String provider);
}
