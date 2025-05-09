package com.mldong.modules.biz.dto;

import com.mldong.base.PageParam;
import com.mldong.modules.biz.entity.Demo;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Schema(description = "演示分页参数")
@Data
// ==
public class DemoPageParam extends PageParam<Demo> {
}