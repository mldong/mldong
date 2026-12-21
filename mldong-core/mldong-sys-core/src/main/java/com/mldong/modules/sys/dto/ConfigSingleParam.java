package com.mldong.modules.sys.dto;

import java.io.Serializable;

import io.swagger.v3.oas.annotations.media.Schema;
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
@Schema(name = "ConfigSingleParam对象", description = "单配置参数")
public class ConfigSingleParam implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "唯一编码", required = true)
    private String code;

    @Schema(description = "配置内容")
    private String content;

}
