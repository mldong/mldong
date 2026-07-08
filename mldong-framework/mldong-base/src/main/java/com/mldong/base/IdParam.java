package com.mldong.base;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import jakarta.validation.constraints.NotNull;

@Data
public class IdParam {
    @Schema(description = "id")
    @NotNull(message = "id不能为空")
    private Long id;
}
