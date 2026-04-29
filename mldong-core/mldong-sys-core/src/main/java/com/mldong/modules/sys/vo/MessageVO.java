package com.mldong.modules.sys.vo;

import cn.hutool.core.util.ObjectUtil;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import com.mldong.modules.sys.entity.Message;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

/**
 * <p>
 * 站内信
 * </p>
 *
 * @author mldong
 * @since 2026-04-29
 */
@Data
@ApiModel(value = "MessageVO对象", description = "站内信VO")
public class MessageVO extends Message {
    @ApiModelProperty(value = "扩展字段")
    private JSONObject ext;
    public JSONObject getExt() {
        if(this.ext!=null) return this.ext;
        String variable = getVariable();
        if(ObjectUtil.isEmpty(ext) && JSONUtil.isTypeJSON(variable)){
            this.ext = JSONUtil.parseObj(variable);
        }
        return ext;
    }

}
