package com.mldong.modules.wf.vo;

import com.mldong.modules.wf.entity.ProcessDefine;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.dromara.hutool.core.map.Dict;

/**
 * <p>
 * 流程定义
 * </p>
 *
 * @author mldong
 * @since 2023-09-26
 */
@Data
@Schema(name = "ProcessDefineVO对象", description = "流程定义VO")
public class ProcessDefineVO extends ProcessDefine {
    @Schema(description = "流程定义json对象")
    private Dict jsonObject;
}
