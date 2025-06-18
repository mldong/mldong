package com.mldong.modules.sys.vo;

import com.mldong.modules.sys.entity.RoleDept;
import io.swagger.v3.oas.annotations.media.Schema;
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
@Schema(name = "RoleDeptVO对象", description = "r_角色部门关系VO")
public class RoleDeptVO extends RoleDept {
}
