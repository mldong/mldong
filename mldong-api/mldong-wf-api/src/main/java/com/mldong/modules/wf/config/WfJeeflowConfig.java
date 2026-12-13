package com.mldong.modules.wf.config;

import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.mldong.jeeflow.core.JeeflowEngine;
import com.mldong.jeeflow.facade.JeeflowFacade;
import com.mldong.jeeflow.repository.JdbcProcessExtRepository;
import com.mldong.jeeflow.spring.TransactionAwareDataSources;
import com.mldong.jeeflow.spi.IIdGenerator;
import com.mldong.jeeflow.spi.IProcessExtRepository;
import com.mldong.jeeflow.spi.IProcessRepository;
import com.mldong.jeeflow.spi.IUserSearchProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import javax.sql.DataSource;

/**
 * jeeflow 扩展装配——starter 不自动装配的扩展仓储与统一门面
 *
 * <p>放在 mldong-wf-api：业务模块依赖本模块即可注入 {@link JeeflowFacade}/{@link JeeflowEngine} 等。</p>
 *
 * @author mldong
 */
@Configuration
public class WfJeeflowConfig {

    /**
     * ID 生成器——覆盖 starter 内置雪花：复用框架 MyBatis-Plus 的 IdWorker（统一主键体系）
     */
    @Bean
    @ConditionalOnMissingBean
    public IIdGenerator jeeflowIdGenerator() {
        return IdWorker::getId;
    }

    /**
     * 设计/历史/委托三表扩展仓储（JDBC 参考实现）
     */
    @Bean
    @ConditionalOnMissingBean
    public IProcessExtRepository jeeflowExtRepository(DataSource dataSource) {
        // 事务感知代理（audit8 145-1）：设计/历史/委托表写腿并入引擎事务，取到同一条连接
        return new JdbcProcessExtRepository(TransactionAwareDataSources.transactionAware(dataSource));
    }

    /**
     * 统一门面：35 个 action 对齐 boot2/boot3 端点
     */
    @Bean
    @ConditionalOnMissingBean
    public JeeflowFacade jeeflowFacade(JeeflowEngine engine, IProcessRepository repository, IProcessExtRepository extRepository,
                                       org.springframework.beans.factory.ObjectProvider<IUserSearchProvider> userSearchProvider) {
        JeeflowFacade facade = new JeeflowFacade(engine, repository, extRepository);
        // 用户搜索钩子（candidatePage 无模型候选时使用）
        userSearchProvider.ifAvailable(facade::setUserSearchProvider);
        return facade;
    }

    /**
     * 处理器注册中心（v1.4.0 元数据能力）——业务模块注册 AssignmentHandler/CandidateHandler/
     * FlowInterceptor 实现的显示名/排序/分组，作为流程设计器「SPI 实现清单」字典源
     */
    @Bean
    @ConditionalOnMissingBean
    public com.mldong.jeeflow.metadata.HandlerRegistry jeeflowHandlerRegistry() {
        return new com.mldong.jeeflow.metadata.HandlerRegistry();
    }
}
