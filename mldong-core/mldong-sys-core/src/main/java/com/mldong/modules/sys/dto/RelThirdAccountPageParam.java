package com.mldong.modules.sys.dto;

import com.mldong.base.PageParam;
import com.mldong.modules.sys.entity.RelThirdAccount;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Schema(description = "关联的第三方账号分页参数")
@Data
// ==
public class RelThirdAccountPageParam extends PageParam<RelThirdAccount> {
}