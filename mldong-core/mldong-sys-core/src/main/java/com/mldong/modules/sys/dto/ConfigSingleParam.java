package com.mldong.modules.sys.dto;

import java.io.Serializable;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Getter;
import lombok.Setter;

/**
 * <p>
 * 单配置参数
 * </p>
 *
 * @author mldong
 */
@Getter
@Setter
@ApiModel(value = "ConfigSingleParam对象", description = "单配置参数")
public class ConfigSingleParam implements Serializable {

    private static final long serialVersionUID = 1L;

    @ApiModelProperty(value = "唯一编码", required = true)
    private String code;

    @ApiModelProperty(value = "配置内容")
    private String content;

}
