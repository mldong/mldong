package com.mldong.modules.wf.vo;

import cn.hutool.core.util.ObjectUtil;
import com.mldong.modules.wf.entity.ProcessInstance;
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
 * 流程实例
 * </p>
 *
 * @author mldong
 * @since 2023-09-26
 */
@Data
@Schema(name = "ProcessInstanceVO对象", description = "流程实例VO")
public class ProcessInstanceVO extends ProcessInstance {
    @Schema(description = "定义名称")
    private String displayName;
    @Schema(description = "唯一编码")
    private String name;
    @Schema(description = "流程设计json对象")
    private Dict jsonObject;
    @Schema(description = "定义版本")
    private Integer version;
    @Schema(description = "JSON对象")
    private Dict ext;
    @Schema(description = "表单数据")
    private Dict formData;
    @Schema(description = "当前实例待办任务列表")
    private List<ProcessTaskVO> activeTaskList;
    public Dict getFormData() {
        // f_前辍才是表单数据
        this.formData = Dict.of();
        Dict ext = this.getExt();
        List<String> formDataKeys = ext.keySet().stream().filter(key->key.startsWith(FlowConst.FORM_DATA_PREFIX)).collect(Collectors.toList());
        formDataKeys.forEach(key->{
            this.formData.put(key,ext.get(key));
            this.formData.put(key.replaceAll(FlowConst.FORM_DATA_PREFIX,""),ext.get(key));
        });
        return formData;
    }
    public Dict getExt() {
        if(this.ext!=null) return this.ext;
        String variable = getVariable();
        if(ObjectUtil.isEmpty(ext) && JSONUtil.isTypeJSON(variable)){
            this.ext = JsonTool.fromJson(variable,  Dict.class);
        }
        return ext;
    }
}
