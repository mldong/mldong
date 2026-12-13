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
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Configuration;

import javax.annotation.PostConstruct;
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
        // 通用 AssignmentHandler 已由 jeeflow 内置注册（1.6.1 HandlerRegistry.registerBuiltins）；
        // 候选解析已由引擎内置兜底（ProcessModel.getCandidates：candidateUsers 逗号拆分 +
        // candidateGroups→IOrgUserProvider.findByRole，见 jeeflow-hub/issues/18），无自定义候选处理器。
        // 持久化拦截器 1.7.0 起由 jeeflow-persist 内置（PersistPostInterceptor，元数据驱动入库），
        // 此处仅注册其 SPI 元数据（流程设计器「实现清单」字典源，issues/60 注册助手：
        // 全名/显示名/分组由引擎给出，集成方不再写死字符串）与引擎上下文实例。
        PersistPostInterceptor.registerMeta(handlerRegistry);

        // ── ② 注册进引擎上下文（拦截器经 ServiceContext.findList 调用）──
        // jeeflow-persist 通用入库（issue 18-23）：writer 经 ServiceContext.find(DynamicTableWriter) 自取。
        // 1.7.0 起改用元数据驱动（MetaTableWriter + MldongMetaProvider 映射 dev_schema storageType 1-5）：
        //   NORMAL 直写 / EXPAND 展开 / JSON 序列化 / ONE2ONE·ONE2MANY 子表递归，无元数据回落基础 writer。
        // 基础 writer 用默认实现 + 雪花主键生成（非自增表），schema 限定已内置（1.6.6，issue 22）。
        // 事务感知代理（audit8 145-1）：persist 业务表写腿并入引擎事务（C99 ⑥ 连接同源）
        JdbcDynamicTableWriter baseWriter = new JdbcDynamicTableWriter(TransactionAwareDataSources.transactionAware(dataSource));
        baseWriter.setPrimaryKeyGenerator(tableName -> IdWorker.getId());
        ServiceContext.put("dynamicTableWriter", new MetaTableWriter(baseWriter, new MldongMetaProvider(schemaApi)));
        // 读侧最小闭环（issue 23/28）：按流程实例回显业务数据，facade processInstance/bizData
        // 按约定名 metaTableReader 查找（v1.8.3 下沉），供集成方查询端点使用
        ServiceContext.put("metaTableReader",
                new MetaTableReader(new JdbcTableReader(dataSource), new MldongMetaProvider(schemaApi)));
        ServiceContext.put("jeeflowPersistPostInterceptor", new PersistPostInterceptor());
        // 岗位候选人取数（issues/259/260）：引擎的 PostCandidateHandler／TaskPostAssigneeHandler／
        // FormPostAssignmentHandler 经 find(IPostUserProvider.class) 自取，未注册则岗位档静默为空。
        ServiceContext.put("post", jeeflowPostUserProvider);
    }
}
