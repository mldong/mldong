package com.mldong.modules.wf.vo;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/**
 * 节点成员进度（高亮接口 nodeProgress 列表项）
 * 供钉钉模式流程设计器成员回显：✓已处理 / ▶当前轮到 / ·未处理
 * @author mldong
 * @date 2026/8/5
 */
@ApiModel(value = "NodeProgressVO", description = "节点成员进度")
@Data
public class NodeProgressVO {
    @ApiModelProperty(value = "会签类型 PARALLEL/SEQUENTIAL（仅会签节点）")
    private String type;
    @ApiModelProperty(value = "节点办理人列表")
    private List<NodeProgressMemberVO> members = new ArrayList<>();
}
