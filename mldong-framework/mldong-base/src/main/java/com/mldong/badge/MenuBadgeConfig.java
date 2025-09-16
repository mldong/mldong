package com.mldong.badge;

import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

/**
 * @author mldong
 * @date 2025/9/16
 */
@Data
public class MenuBadgeConfig {
    @ApiModelProperty("菜单唯一编码")
    private String menuCode;
    @ApiModelProperty("徽标文本")
    private String badge;
    @ApiModelProperty("徽标类型")
    private String badgeType;
    @ApiModelProperty("徽标颜色样式")
    private String badgeVariants;
}
