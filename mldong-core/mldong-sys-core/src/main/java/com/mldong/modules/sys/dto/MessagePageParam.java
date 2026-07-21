package com.mldong.modules.sys.dto;

import java.util.List;

import com.mldong.base.PageParam;
import com.mldong.modules.sys.entity.Message;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

@ApiModel
@Data
// ==
public class MessagePageParam extends PageParam<Message> {

    /**
     * 业务子分类 code 列表（多选用 in，单选用 eq）
     *
     * <p>字典获取方式：前端按当前登录端 appCode 选字典 key，调
     * <code>POST /sys/dict/getByDictType</code> 拿 code/label 列表。</p>
     *
     * <p>字典 key 命名规则：<code>sys_message_{appCode 小写}_biz_type</code></p>
     * <ul>
     *   <li>PLATFORM → sys_message_bs_biz_type</li>
     *   <li>APP      → sys_message_app_biz_type</li>
     *   <li>MP       → sys_message_mp_biz_type</li>
     * </ul>
     *
     * <p>示例（App 端）：</p>
     * <pre>
     * POST /sys/dict/getByDictType
     * Body: { "dictType": "sys_message_app_biz_type" }
     * Resp: { "code": 0, "data": [
     *   { "label": "工作流",        "value": 10 },
     *   { "label": "工作流-审批",   "value": 11 },
     *   { "label": "工作流-通知",   "value": 12 }
     * ]}
     * </pre>
     */
    @ApiModelProperty(
        value = "业务子分类 code 列表。字典 key 按当前登录端 appCode 选 sys_message_{appCode小写}_biz_type，调 POST /sys/dict/getByDictType 获取 code/label 列表"
    )
    private List<Integer> bizTypes;
}