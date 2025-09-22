package com.mldong.modules.sys.vo;

import cn.hutool.core.lang.Dict;
import com.mldong.modules.sys.entity.Menu;
import com.mldong.util.JsonTool;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.dromara.hutool.json.JSONUtil;

/**
 * <p>
 * 菜单
 * </p>
 *
 * @author mldong
 * @since 2023-09-20
 */
@Data
@Schema(name = "MenuVO对象", description = "菜单VO")
public class MenuVO extends Menu {
    private Boolean disabled = false;
    @Schema(description = "扩展参数")
    private Dict ext = Dict.create();

    public Dict getExt() {
        if(JSONUtil.isTypeJSON(getVariable())) {
            ext = JsonTool.fromJson(getVariable(), Dict.class);
        }
        return ext;
    }
}
