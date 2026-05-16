package com.mldong.config;

import com.mldong.context.constant.ConstantContextHolder;
import com.mldong.pojo.wx.WxMpProperties;
import me.chanjar.weixin.mp.api.WxMpService;
import me.chanjar.weixin.mp.api.impl.WxMpServiceImpl;
import me.chanjar.weixin.mp.config.impl.WxMpDefaultConfigImpl;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 微信公众号配置
 * @author mldong
 * @date 2024/8/19
 */
@Configuration
@ConditionalOnProperty(prefix = "wx", name = "mp.enabled", havingValue = "true")
public class WxMpConfiguration {
    
    @Bean
    public WxMpService wxMpService() {
        WxMpProperties properties = ConstantContextHolder.getWxMpConfig();
        WxMpService mpService = new WxMpServiceImpl();
        WxMpDefaultConfigImpl config = new WxMpDefaultConfigImpl();
        config.setAppId(properties.getAppid());
        config.setSecret(properties.getSecret());
        config.setToken(properties.getToken());
        config.setAesKey(properties.getAesKey());
        mpService.setWxMpConfigStorage(config);
        return mpService;
    }
}
