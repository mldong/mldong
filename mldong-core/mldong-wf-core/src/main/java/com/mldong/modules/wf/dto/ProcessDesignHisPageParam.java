package com.mldong.modules.wf.dto;

import com.mldong.base.PageParam;
import com.mldong.modules.wf.entity.ProcessDesignHis;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Schema(description = "流程设计历史分页参数")
@Data
// ==
public class ProcessDesignHisPageParam extends PageParam<ProcessDesignHis> {
}