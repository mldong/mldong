package com.mldong.modules.dev.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import jakarta.validation.constraints.NotNull;

/**
 * @author mldong
 * @Description 更新排序参数
 * @date 2024-01-22
 */
@Data
@Schema(description = "更新排序参数")
public class UpdateSortParam {
    @Schema(description = "模型字段ID")
    @NotNull(message = "模型ID不能为空")
    private Long schemaId;
    @Schema(description = "拖拽行ID")
    @NotNull(message = "拖拽行ID不能为空")
    private Long dragRowId;
    @Schema(description = "拖动到指定行ID")
    @NotNull(message = "拖动到指定行ID不能为空")
    private Long hoverRowId;
}
