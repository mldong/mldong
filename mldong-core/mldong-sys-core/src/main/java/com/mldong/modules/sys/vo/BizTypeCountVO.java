package com.mldong.modules.sys.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;

/**
 * <p>
 * bizType 分组未读消息计数
 * </p>
 *
 * @author mldong
 * @since 2026-07-24
 */
@Data
@Schema(name = "BizTypeCountVO对象", description = "按 bizType 分组的未读消息计数")
public class BizTypeCountVO implements Serializable {
    private static final long serialVersionUID = 1L;

    @Schema(description = "消息业务类型(含 appCode 前缀, 如 PLATFORM_10)")
    private String bizType;

    @Schema(description = "未读条数")
    private Integer count;
}
