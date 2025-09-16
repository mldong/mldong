package com.mldong.badge;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * @author mldong
 * @date 2025/9/16
 */
@Data
public class MenuBadgeConfig {
    @Schema(description = "菜单唯一编码")
    private String menuCode;
    @Schema(description = "徽标文本")
    private String badge;
    @Schema(description = "徽标类型")
    private String badgeType;
    @Schema(description = "徽标颜色样式")
    private String badgeVariants;
}
