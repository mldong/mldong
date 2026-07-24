package com.mldong.modules.sys.vo;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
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
@ApiModel(value = "BizTypeCountVO对象", description = "按 bizType 分组的未读消息计数")
public class BizTypeCountVO implements Serializable {
    private static final long serialVersionUID = 1L;

    @ApiModelProperty("消息业务类型(含 appCode 前缀, 如 PLATFORM_10)")
    private String bizType;

    @ApiModelProperty("未读条数")
    private Integer count;
}
