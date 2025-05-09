package com.mldong.modules.wf.vo;

import com.mldong.modules.wf.entity.ProcessSurrogate;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * <p>
 * 流程委托代理
 * </p>
 *
 * @author mldong
 * @since 2023-12-06
 */
@Data
@Schema(name = "ProcessSurrogateVO对象", description = "流程委托代理VO")
public class ProcessSurrogateVO extends ProcessSurrogate {
}
