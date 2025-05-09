package com.mldong.base;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;
import lombok.Data;

import java.util.List;

@Data
public class IdsParam {
    @Schema(description = "ids集合")
    @NotEmpty(message = "ids不能为空")
    private List<Long> ids;
}
