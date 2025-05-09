package com.mldong.modules.sys.vo;

import com.mldong.modules.sys.entity.Dept;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * <p>
 * 部门
 * </p>
 *
 * @author mldong
 * @since 2023-09-20
 */
@Data
@Schema(name = "DeptVO对象", description = "部门VO")
public class DeptVO extends Dept {
}
