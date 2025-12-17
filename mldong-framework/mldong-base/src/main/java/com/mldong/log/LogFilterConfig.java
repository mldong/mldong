package com.mldong.log;

import jakarta.servlet.Filter;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;


/**
 * @author mldong
 * @date 2025/12/17
 */
@Configuration
@ConditionalOnProperty(prefix = "g",name = "log.enabled",havingValue = "true")
public class LogFilterConfig implements WebMvcConfigurer {
    /**
     * 自定义LOG过滤器
     * @return
     */
    @Bean
    public FilterRegistrationBean<Filter> logFilterRegistrationBean () {
        FilterRegistrationBean<Filter> filterRegistrationBean = new FilterRegistrationBean<Filter>(new LogFilter());
        filterRegistrationBean.addUrlPatterns("/*");
        return filterRegistrationBean;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new LogInterceptor());
    }
}
