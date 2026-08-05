package com.mldong.modules.wf.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/**
 * 节点成员进度（高亮接口 nodeProgress 列表项）
 * 供钉钉模式流程设计器成员回显：✓已处理 / ▶当前轮到 / ·未处理
 * @author mldong
 * @date 2026/8/5
 */
@Schema(name = "NodeProgressVO", description = "节点成员进度")
@Data
public class NodeProgressVO {
    @Schema(description = "会签类型 PARALLEL/SEQUENTIAL（仅会签节点）")
    private String type;
    @Schema(description = "节点办理人列表")
    private List<NodeProgressMemberVO> members = new ArrayList<>();
}
