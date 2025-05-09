package com.mldong.base;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;
import lombok.Data;

import java.util.List;

/**
 * @author mldong
 * @date 2024/2/5
 */
@Data
public class IdsStrParam {
    @Schema(description = "ids集合")
    @NotEmpty(message = "ids不能为空")
    private List<String> ids;
}
