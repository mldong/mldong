package com.mldong.modules.sys.vo;

import com.mldong.modules.sys.entity.Menu;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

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
}
