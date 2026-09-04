package com.mldong.modules.wf.dto;

import cn.hutool.core.lang.Dict;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.mldong.base.PageParam;
import com.mldong.base.YesNoEnum;
import com.mldong.modules.wf.entity.ProcessInstance;
import com.mldong.web.QueryParamHolder;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Schema(description = "流程实例分页参数")
@Data
@EqualsAndHashCode(callSuper = true)
// ==
public class ProcessInstancePageParam extends PageParam<ProcessInstance> {
    private YesNoEnum isCC=YesNoEnum.NO;

    /**
     * 主表过滤条件统一绑定别名 t——分页查询 JOIN 了 wf_process_define（同样有
     * state 等同名列），三段式参数（m_EQ_state 等）生成裸列名会被 MySQL 判
     * 1052 "Column 'state' in where clause is ambiguous"。改写为四段式
     * m_t_EQ_state（基类已支持：m_{alias}_{type}_{column} → t.state）。
     * 同 boot2 master 同款修复（fastapi-wf 46a86df 先例）。
     */
    @Override
    public QueryWrapper buildQueryWrapper() {
        Dict dict = QueryParamHolder.me();
        for (String key : dict.keySet().toArray(new String[]{})) {
            String arr[] = key.split("_");
            if (arr.length == 3 && "m".equals(arr[0])) {
                dict.put("m_t_" + key.substring(2), dict.get(key));
                dict.remove(key);
            }
        }
        return super.buildQueryWrapper();
    }
}
