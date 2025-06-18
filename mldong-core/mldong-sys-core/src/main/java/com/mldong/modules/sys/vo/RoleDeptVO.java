package com.mldong.modules.sys.vo;

import com.mldong.modules.sys.entity.RoleDept;
import io.swagger.annotations.ApiModel;
import lombok.Data;

/**
 * <p>
 * r_角色部门关系
 * </p>
 *
 * @author mldong
 * @since 2025-06-17
 */
@Data
@ApiModel(value = "RoleDeptVO对象", description = "r_角色部门关系VO")
public class RoleDeptVO extends RoleDept {
}
