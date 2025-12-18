package com.mldong.modules.wf.flow.interceptors;

import com.mldong.modules.wf.engine.FlowInterceptor;
import com.mldong.modules.wf.engine.core.Execution;
import lombok.extern.slf4j.Slf4j;

@Slf4j
public class PersistPostInterceptor implements FlowInterceptor {
    @Override
    public void intercept(Execution execution) {
        log.info("保存数据后置拦截器:"+execution.getArgs());
    }
    @Override
    public String getMessage() {
        return "持久化后置拦截器";
    }
}
