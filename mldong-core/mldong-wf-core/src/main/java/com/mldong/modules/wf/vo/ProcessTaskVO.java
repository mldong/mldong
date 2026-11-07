package com.mldong.modules.wf.vo;

import cn.hutool.core.util.ObjectUtil;
import com.mldong.modules.wf.engine.model.TaskModel;
import com.mldong.modules.wf.entity.ProcessTask;
import com.mldong.modules.wf.enums.FlowConst;
import com.mldong.util.JsonTool;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.dromara.hutool.core.map.Dict;
import org.dromara.hutool.json.JSONUtil;

import java.util.List;
import java.util.stream.Collectors;

/**
 * <p>
 * 流程任务
 * </p>
 *
 * @author mldong
 * @since 2023-09-26
 */
@Data
@Schema(name = "ProcessTaskVO对象", description = "流程任务VO")
public class ProcessTaskVO extends ProcessTask {
    @Schema(description = "流程定义名称")
    private String processDefineName;
    @Schema(description = "流程定义显示名称")
    private String processDefineDisplayName;
    @Schema(description = "JSON对象")
    private Dict ext;
    @Schema(description = "流程实例参数")
    private String instanceVariable;
    @Schema(description = "流程实例参数JSON对象")
    private Dict instanceExt;
    @Schema(description = "流程发起时间")
    private String instanceCreateTime;
    @Schema(description = "流程实例状态（issues/250：供前端把实例已结束的已办行撤回按钮置灰）")
    private Integer instanceState;
    @Schema(description = "任务表单数据")
    private Dict taskFormData;
    @Schema(description = "任务参与者ID")
    private List<String> taskActorIdList;
    @Schema(description = "当前用户是否可执行")
    private boolean executable;
    @Schema(description = "节点定义信息")
    private TaskModel taskModel;
    public Dict getExt() {
        if(this.ext!=null) return this.ext;
        String variable = getVariable();
        if(ObjectUtil.isEmpty(ext) && JSONUtil.isTypeJSON(variable)){
            this.ext = JsonTool.fromJson(variable,  Dict.class);
        }
        return ext;
    }

    public Dict getInstanceExt() {
        if(this.instanceExt!=null) return this.instanceExt;
        String variable = getVariable();
        if(ObjectUtil.isEmpty(instanceExt) && JSONUtil.isTypeJSON(instanceVariable)){
            this.instanceExt = JsonTool.fromJson(instanceVariable,Dict.class);
        }
        return instanceExt;
    }

    public Dict getTaskFormData() {
        // f_前辍才是表单数据
        this.taskFormData = Dict.of();
        Dict ext = this.getExt();
        // 任务行无 ext（variable 非法/为空）时跳过提取，避免 NPE 打断整个分页的 JSON 序列化（同 boot2 master）
        if(ext == null) {
            return taskFormData;
        }
        List<String> formDataKeys = ext.keySet().stream().filter(key->key.startsWith(FlowConst.TASK_FORM_DATA_PREFIX)).collect(Collectors.toList());
        formDataKeys.forEach(key->{
            this.taskFormData.put(key,ext.get(key));
            this.taskFormData.put(key.replaceAll(FlowConst.TASK_FORM_DATA_PREFIX,""),ext.get(key));
        });
        return taskFormData;
    }
}
