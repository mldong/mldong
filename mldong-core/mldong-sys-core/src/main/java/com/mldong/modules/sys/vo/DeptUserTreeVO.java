package com.mldong.modules.sys.vo;

import cn.hutool.core.lang.Dict;
import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

/**
 * 部门用户树VO
 * @author mldong
 * @date 2023/10/10
 */
@Data
@Schema(name = "DeptUserTreeVO", description = "部门用户树VO")
public class DeptUserTreeVO {
    @Schema(description = "部门/用户姓名")
    private String label;
    @Schema(description = "部门/用户id")
    private Long value;
    @Schema(description = "节点类型")
    private String nodeType;
    @Schema(description = "是否禁止选中")
    private boolean disabled;
    @Schema(description = "扩展信息")
    private Dict ext;
    @Schema(description = "子机构/用户")
    @JsonInclude(JsonInclude.Include.NON_EMPTY)
    private List<DeptUserTreeVO> children;
}
