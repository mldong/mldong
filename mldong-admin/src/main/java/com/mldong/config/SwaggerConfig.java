package com.mldong.config;

import com.mldong.base.SwaggerDocket;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.models.GroupedOpenApi;
import org.springframework.beans.BeansException;
import org.springframework.context.ApplicationContext;
import org.springframework.context.ApplicationContextAware;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

import java.util.List;
import java.util.stream.Collectors;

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

    /**
     * 配置全局安全方案，添加 Bearer Token 认证
     * @return OpenAPI 配置
     */
    @Bean
    public OpenAPI customOpenAPI() {
        String schemeName = "Bearer";

        SecurityScheme securityScheme = new SecurityScheme()
                .type(SecurityScheme.Type.HTTP)
                .scheme("bearer")
                .bearerFormat("JWT")
                .in(SecurityScheme.In.HEADER)
                .name("Authorization")
                .description("Bearer Token 认证，格式: Bearer <token>");

        SecurityRequirement securityRequirement = new SecurityRequirement().addList(schemeName);

        return new OpenAPI()
                .info(new Info().title("MLDONG API").version("3.0"))
                .components(new Components().addSecuritySchemes(schemeName, securityScheme))
                .addSecurityItem(securityRequirement);
    }

    /**
     * 动态创建分组
     */
    @Bean
    public List<GroupedOpenApi> groupedOpenApis() {
        return swaggerDocketList.stream()
                .map(docket -> GroupedOpenApi.builder()
                        .group(docket.getGroupName())
                        .packagesToScan(docket.getBasePackage())
                        .build())
                .collect(Collectors.toList());
    }
}
