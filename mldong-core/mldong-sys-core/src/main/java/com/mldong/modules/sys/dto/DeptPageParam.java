package com.mldong.modules.sys.dto;

import com.mldong.base.PageParam;
import com.mldong.modules.sys.entity.Dept;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Schema(description = "部门分页参数")
@Data
// ==
public class DeptPageParam extends PageParam<Dept> {
}