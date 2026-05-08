package com.mldong.modules.wf.flow.interceptors;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.lang.Dict;
import cn.hutool.core.util.ObjectUtil;
import cn.hutool.core.util.StrUtil;
import com.mldong.base.YesNoEnum;
import com.mldong.modules.dev.api.SchemaApi;
import com.mldong.modules.wf.engine.FlowInterceptor;
import com.mldong.modules.wf.engine.core.Execution;
import com.mldong.modules.wf.engine.model.EndModel;
import com.mldong.modules.wf.enums.FlowConst;
import com.mldong.modules.wf.enums.ProcessSubmitTypeEnum;
import com.mldong.modules.wf.vo.ProcessInstanceVO;
import com.mldong.util.LowCodeServiceUtil;
import com.mldong.web.LoginUserHolder;
import lombok.extern.slf4j.Slf4j;
import org.dromara.hutool.extra.spring.SpringUtil;

import java.util.Date;

/**
 * 持久化后置拦截器
 *   注意：由于工作流引擎执行链的特殊性，在流程执行过程中，当一个节点（如任务节点）执行完成后，
 *     会立即执行其输出转移（transition），转移会直接调用下一个节点（如结束节点）的execute方法。
 *     在这个过程中，execution.nodeModel 会被更新为下一个节点的模型。因此，当前节点的后置拦截器
 *     在执行时，execution.nodeModel 实际上已经是下一个节点的模型了。这导致在分支汇聚或顺序执行
 *     的情况下，可能会出现同一个流程实例的后置拦截器被多次触发的情况。为防止重复执行导致的数据
 *     问题，请务必在执行业务逻辑前进行防重复检查，可参考本类中的实现方式。
 */
@Slf4j
public class PersistPostInterceptor implements FlowInterceptor {
    @Override
    public void intercept(Execution execution) {
        log.info("保存数据后置拦截器:"+execution.getArgs());
        if(execution.getNodeModel() instanceof EndModel){
            Integer submitType = execution.getArgs().get(FlowConst.SUBMIT_TYPE, ProcessSubmitTypeEnum.AGREE.getCode());
            if(ObjectUtil.equals(submitType,ProcessSubmitTypeEnum.AGREE.getCode())){
                // 如果是同意，则保存数据
                this.persist(execution);
            }
        }
    }
    @Override
    public String getMessage() {
        return "持久化后置拦截器";
    }
    private void persist(Execution execution) {
        /**
         * 重要：防止重复执行的标记
         * 注意：由于工作流执行链的特殊性，当一个节点执行完成后，会立即执行其输出转移，
         * 转移会调用下一个节点的execute方法，导致execution.nodeModel被更新为下一个节点的模型。
         * 因此，在一个执行链路中，可能会出现多个节点的后置拦截器都被触发的情况。
         * 为避免重复持久化数据，需要在此处进行防重复检查
         */

        String processInstanceKey = StrUtil.format("__persist_executed_{}", execution.getProcessInstanceId());
        if(execution.getArgs().get(processInstanceKey,false)){
            return;
        }
        execution.getArgs().put(processInstanceKey, true);
        log.info("保存数据:"+execution.getArgs());
        // 重新查询流程实例
        ProcessInstanceVO processInstance = BeanUtil.toBean(execution.getEngine().processInstanceService().getById(execution.getProcessInstanceId()), ProcessInstanceVO.class);
        String tableName = execution.getProcessModel().getName();
        if(StrUtil.isNotEmpty(execution.getProcessModel().getRelTableName())){
            tableName = execution.getProcessModel().getRelTableName();
        }
        if(StrUtil.startWith(tableName,"sys_")){
            log.warn("不能插入sys_前辍的表");
        } else {
            Dict formData = BeanUtil.toBean(processInstance.getFormData(),Dict.class);
            Date now = new Date();
            // 追加系统字段
            Long userId = LoginUserHolder.getUserId();
            formData.put("createTime",now);
            formData.put("createUser", userId);
            formData.put("updateTime",now);
            formData.put("updateUser",userId);
            formData.put("isDeleted", YesNoEnum.NO.getCode());
            formData.put("processInstanceId", execution.getProcessInstanceId());
            formData.put("applyUserId", processInstance.getOperator());
            formData.put("applyDeptId", processInstance.getExt().get(FlowConst.USER_DEPT_ID));
            Dict dict = SpringUtil.getBean(SchemaApi.class).filterTableFields(tableName, formData);
            LowCodeServiceUtil.tableInsert(tableName, dict);
        }
    }
}