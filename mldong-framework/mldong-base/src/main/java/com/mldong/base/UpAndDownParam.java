package com.mldong.base;

import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import jakarta.validation.constraints.NotEmpty;
import java.util.List;

/**
 * @author mldong
 * @date 2023/9/27
 */
@Data
@Schema(name = "UpAndDownParam对象", description = "启用/禁用实体")
public class UpAndDownParam {
    @Schema(description = "id集合")
    @NotEmpty(message = "ids不能为空")
    private List<Object> ids;
    @Schema(description = "操作类型")
    private YesNoEnum opType;
}
