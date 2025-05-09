package com.mldong.modules.sys.vo;

import cn.hutool.core.collection.CollectionUtil;
import com.mldong.modules.sys.enums.UserAdminTypeEnum;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

@Data
@Schema(description = "登录返回对象")
public class LoginVO {
    @Schema(description = "用户ID")
    private Long userId;
    @Schema(description = "用户名")
    private String userName;
    @Schema(description = "访问凭证")
    private String token;
    @Schema(description = "权限标识集合")
    private List<String> perms;
    @Schema(description = "是否超级管理员")
    private boolean superAdmin;
    private UserAdminTypeEnum adminType;
    /**
     * 是否有权限
     * @param perm
     * @return
     */
    public boolean hasPerm(String perm) {
        return CollectionUtil.isNotEmpty(perms) && perms.contains(perm);
    }
}
