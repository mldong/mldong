package com.mldong.modules.sys.vo;

import com.mldong.modules.sys.entity.Config;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * <p>
 * 配置
 * </p>
 *
 * @author mldong
 * @since 2023-09-21
 */
@Data
@Schema(name = "ConfigVO对象", description = "配置VO")
public class ConfigVO extends Config {
}
