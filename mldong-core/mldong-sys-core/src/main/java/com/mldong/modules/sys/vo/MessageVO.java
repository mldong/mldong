package com.mldong.modules.sys.vo;

import cn.hutool.core.util.ObjectUtil;
import com.mldong.modules.sys.entity.Message;
import com.mldong.util.JsonTool;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.dromara.hutool.core.map.Dict;
import org.dromara.hutool.json.JSONUtil;

/**
 * <p>
 * 站内信
 * </p>
 *
 * @author mldong
 * @since 2026-04-29
 */
@Data
@Schema(name = "MessageVO对象", description = "站内信VO")
public class MessageVO extends Message {
    @Schema(description = "扩展字段")
    private Dict ext;
    public Dict getExt() {
        if(JSONUtil.isTypeJSON(getVariable())) {
            ext = JsonTool.fromJson(getVariable(), Dict.class);
        }
        if(ObjectUtil.isNull(ext)) {
            ext = Dict.of();
        }
        return ext;
    }
}
