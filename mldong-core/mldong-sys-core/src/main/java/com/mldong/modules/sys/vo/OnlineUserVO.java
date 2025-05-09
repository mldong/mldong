package com.mldong.modules.sys.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.Date;
import java.util.List;

/**
 * 在线用户
 * @author mldong
 * @date 2024/2/5
 */
@Data
@Schema(description = "在线用户")
public class OnlineUserVO {
    @Schema(description = "用户ID")
    private Long id;
    @Schema(description = "用户名")
    private String userName;
    @Schema(description = "用户姓名")
    private String realName;
    @Schema(description = "是否当前用户")
    private Boolean isCurrentUser;
    @Schema(description = "token值")
    private String tokenValue;
    @Schema(description = "登录时间")
    private Date loginTime;
    @Schema(description = "登录时间戳")
    private Long loginTimestamp;
    @Schema(description = "登录ip")
    private String loginIp;
    @Schema(description = "登录浏览器")
    private String loginBrowser;
    @Schema(description = "是否超级管理员")
    private boolean superAdmin;
    @Schema(description = "会话失效时长")
    private Long timeout;
    @Schema(description = "会话失效时间")
    private Date expireTime;
    @Schema(description = "登录设备")
    private String device;
    @Schema(description = "token值列表")
    private List<OnlineUserVO> tokenList;
}
