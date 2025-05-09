package com.mldong.modules.wf.vo;

import com.mldong.modules.wf.entity.ProcessCcInstance;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * <p>
 * 流程实例抄送
 * </p>
 *
 * @author mldong
 * @since 2023-12-05
 */
@Data
@Schema(name = "ProcessCcInstanceVO对象", description = "流程实例抄送VO")
public class ProcessCcInstanceVO extends ProcessCcInstance {
}
