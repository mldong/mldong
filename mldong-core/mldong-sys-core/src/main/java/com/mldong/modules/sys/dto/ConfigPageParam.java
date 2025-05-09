package com.mldong.modules.sys.dto;

import com.mldong.base.PageParam;
import com.mldong.modules.sys.entity.Config;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Schema(description = "配置分页参数")
@Data
// ==
public class ConfigPageParam extends PageParam<Config> {
}