package com.mldong.modules.wf.vo;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

/**
 * 节点成员进度成员项
 * @author mldong
 * @date 2026/8/5
 */
@ApiModel(value = "NodeProgressMemberVO", description = "节点成员进度成员项")
@Data
public class NodeProgressMemberVO {
    @ApiModelProperty(value = "用户ID")
    private String id;
    @ApiModelProperty(value = "用户姓名")
    private String name;
    @ApiModelProperty(value = "是否已完成（历史任务办理人）")
    private Boolean done;
    @ApiModelProperty(value = "当前轮到的办理人（进行中任务首位 / 顺序会签当前位）")
    private Boolean active;
}
