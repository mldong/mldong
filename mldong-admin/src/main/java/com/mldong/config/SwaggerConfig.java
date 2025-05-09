package com.mldong.config;

import com.mldong.base.SwaggerDocket;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeansException;
import org.springframework.context.ApplicationContext;
import org.springframework.context.ApplicationContextAware;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

import java.util.List;

/**
 *
 * swagger配置
 * @author mldong
 * @date 2022-01-06
 */
@Configuration
@RequiredArgsConstructor
@Profile(value = {"dev","local","test","demo"})
public class SwaggerConfig implements ApplicationContextAware {
    private ApplicationContext applicationContext;
    private final List<SwaggerDocket> swaggerDocketList;


    @Override
    public void setApplicationContext(ApplicationContext applicationContext) throws BeansException {
        this.applicationContext = applicationContext;
    }







}
