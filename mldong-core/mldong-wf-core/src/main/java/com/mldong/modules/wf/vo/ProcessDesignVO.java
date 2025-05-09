package com.mldong.modules.wf.vo;

import com.mldong.modules.wf.entity.ProcessDesign;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.dromara.hutool.core.map.Dict;

/**
 * <p>
 * 流程设计
 * </p>
 *
 * @author mldong
 * @since 2023-09-25
 */
@Data
@Schema(name = "ProcessDesignVO对象", description = "流程设计VO")
public class ProcessDesignVO extends ProcessDesign {
    @Schema(description = "流程定义ID")
    private Long processDefineId;
    @Schema(description = "流程设计json对象")
    private Dict jsonObject;
}
