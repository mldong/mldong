package com.mldong.modules.wf.vo;

import com.mldong.modules.wf.entity.ProcessDesignHis;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * <p>
 * 流程设计历史
 * </p>
 *
 * @author mldong
 * @since 2023-09-25
 */
@Data
@Schema(name = "ProcessDesignHisVO对象", description = "流程设计历史VO")
public class ProcessDesignHisVO extends ProcessDesignHis {
}
