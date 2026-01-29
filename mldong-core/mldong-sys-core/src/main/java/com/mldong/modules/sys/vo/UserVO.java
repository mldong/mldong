package com.mldong.modules.sys.vo;

import com.mldong.modules.sys.entity.User;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * <p>
 * 用户
 * </p>
 *
 * @author mldong
 * @since 2023-09-20
 */
@Data
@Schema(name = "UserVO对象", description = "用户VO")
public class UserVO extends User {
    @Schema(description = "部门名称")
    private String deptName;
    @Schema(description = "部门编码")
    private String deptCode;
    @Schema(description = "岗位名称")
    private String postName;
    @Schema(description = "岗位编码")
    private String postCode;
    @Schema(description = "角色ID集合")
    private String roleIds;
}
