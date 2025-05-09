package com.mldong.modules.wf.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

/**
 * 流程设计分类
 * @author mldong
 * @date 2023/10/12
 */
@Data
@Schema(name = "ProcessDesignTypeVO", description = "流程设计分类")
public class ProcessDesignTypeVO {

    @Schema(description = "流程分类编码")
    private String type;
    @Schema(description = "流程分类显示文本")
    private String title;
    @Schema(description = "流程设计")
    private List<ProcessDesignVO> items;
}
