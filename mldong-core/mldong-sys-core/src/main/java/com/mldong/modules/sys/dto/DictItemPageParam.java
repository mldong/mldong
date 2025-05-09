package com.mldong.modules.sys.dto;

import com.mldong.base.PageParam;
import com.mldong.modules.sys.entity.DictItem;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Schema(description = "字典项分页参数")
@Data
// ==
public class DictItemPageParam extends PageParam<DictItem> {
}