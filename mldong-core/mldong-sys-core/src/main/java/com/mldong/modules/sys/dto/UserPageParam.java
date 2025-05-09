package com.mldong.modules.sys.dto;

import com.mldong.base.PageParam;
import com.mldong.base.YesNoEnum;
import com.mldong.modules.sys.entity.User;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Schema(description = "用户分页参数")
@Data
// ==
public class UserPageParam extends PageParam<User> {
    @Schema(description = "仅查询普通管理员")
    private YesNoEnum onlyCommonAdmin = YesNoEnum.YES;
}