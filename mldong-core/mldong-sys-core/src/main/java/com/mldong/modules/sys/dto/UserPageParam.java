package com.mldong.modules.sys.dto;

import com.mldong.base.PageParam;
import com.mldong.base.YesNoEnum;
import com.mldong.modules.sys.entity.User;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

@Schema(description = "用户分页参数")
@Data
// ==
public class UserPageParam extends PageParam<User> {
    @Schema(description = "仅查询普通管理员")
    private YesNoEnum onlyCommonAdmin = YesNoEnum.YES;
    @Schema(description = "角色ID")
    private Long roleId;
    @Schema(hidden = true)
    private List<Long> inUserIdList;
    @Schema(hidden = true)
    private List<Long> notInUserIdList;
}