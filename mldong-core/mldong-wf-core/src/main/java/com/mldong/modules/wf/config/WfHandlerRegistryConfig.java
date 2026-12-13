package com.mldong.modules.wf.config;

import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.mldong.jeeflow.core.JeeflowEngine;
import com.mldong.jeeflow.core.ServiceContext;
import com.mldong.jeeflow.metadata.HandlerRegistry;
import com.mldong.jeeflow.persist.interceptor.PersistPostInterceptor;
import com.mldong.jeeflow.persist.jdbc.JdbcDynamicTableWriter;
import com.mldong.jeeflow.persist.jdbc.JdbcTableReader;
import com.mldong.jeeflow.persist.meta.MetaTableReader;
import com.mldong.jeeflow.persist.meta.MetaTableWriter;
import com.mldong.jeeflow.spring.TransactionAwareDataSources;
import com.mldong.modules.dev.api.SchemaApi;
import com.mldong.modules.wf.provider.JeeflowPostUserProvider;
import com.mldong.modules.wf.provider.MldongMetaProvider;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Configuration;

import javax.sql.DataSource;

/**
 * 工作流 handler/拦截器注册中心
 *
 * <p>① 向 {@link HandlerRegistry} 注册 SPI 实现元数据（流程设计器「实现清单」字典源）；</p>
 * <p>② 向引擎上下文 {@link ServiceContext} 注册拦截器与全局候选处理器
 * （引擎经 ServiceContext.findList 调用，见 CreateTaskHandler）。</p>
 *
 * @author mldong
 */
@Configuration
@RequiredArgsConstructor
public class WfHandlerRegistryConfig {
    private final HandlerRegistry handlerRegistry;
    /** 依赖 JeeflowEngine 保证引擎上下文已初始化（ServiceContext 可写） */
    private final JeeflowEngine jeeflowEngine;
    private final DataSource dataSource;
    private final SchemaApi schemaApi;
    private final JeeflowPostUserProvider jeeflowPostUserProvider;

    @PostConstruct
    public void init() {
        // ── ① SPI 实现清单元数据（字典：wf_assignment_handler / wf_candidate_handler / 拦截器）──
        PersistPostInterceptor.registerMeta(handlerRegistry);

        // ── ② 注册进引擎上下文（拦截器经 ServiceContext.findList 调用）──
        // 事务感知代理（audit8 145-1）：persist 业务表写腿并入引擎事务（C99 ⑥ 连接同源）
        JdbcDynamicTableWriter baseWriter = new JdbcDynamicTableWriter(TransactionAwareDataSources.transactionAware(dataSource));
        baseWriter.setPrimaryKeyGenerator(tableName -> IdWorker.getId());
        ServiceContext.put("dynamicTableWriter", new MetaTableWriter(baseWriter, new MldongMetaProvider(schemaApi)));
        ServiceContext.put("metaTableReader",
                new MetaTableReader(new JdbcTableReader(dataSource), new MldongMetaProvider(schemaApi)));
        ServiceContext.put("jeeflowPersistPostInterceptor", new PersistPostInterceptor());
        // 岗位候选人取数（issues/259/260）：引擎的 PostCandidateHandler／TaskPostAssigneeHandler／
        // FormPostAssignmentHandler 经 find(IPostUserProvider.class) 自取，未注册则岗位档静默为空。
        ServiceContext.put("post", jeeflowPostUserProvider);
    }
}
