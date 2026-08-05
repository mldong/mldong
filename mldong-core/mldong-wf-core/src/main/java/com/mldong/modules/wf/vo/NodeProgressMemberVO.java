package com.mldong.modules.wf.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 节点成员进度成员项
 * @author mldong
 * @date 2026/8/5
 */
@Schema(name = "NodeProgressMemberVO", description = "节点成员进度成员项")
@Data
public class NodeProgressMemberVO {
    @Schema(description = "用户ID")
    private String id;
    @Schema(description = "用户姓名")
    private String name;
    @Schema(description = "是否已完成（历史任务办理人）")
    private Boolean done;
    @Schema(description = "当前轮到的办理人（进行中任务首位 / 顺序会签当前位）")
    private Boolean active;
}
