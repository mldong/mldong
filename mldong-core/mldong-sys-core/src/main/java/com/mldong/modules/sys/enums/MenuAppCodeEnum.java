package com.mldong.modules.sys.enums;


import cn.hutool.core.util.ArrayUtil;
import cn.hutool.core.util.StrUtil;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import com.mldong.annotation.DictEnum;
import com.mldong.base.CodedEnum;
import com.mldong.exception.ServiceException;

@DictEnum(key="sys_menu_app_code",name="应用编码类型")
public enum MenuAppCodeEnum implements CodedEnum {
    PLATFORM(10,"平台", null),
    // ↑ PLATFORM=10 即 BS 端（"平台"指 BS / admin 后台 / vben5 前端）
    //   LoginUserHolder.getAppCode() 返 "PLATFORM"
    //   sys_message.bizType 前缀格式 "PLATFORM_xxx"
    //   sys_menu.app_code 字段存 "PLATFORM"

    // =====================================================
    // 业务端编码扩展示例（业务方按需扩展，不要改 PLATFORM=10）
    //   ⚠️ 业务方扩展时注意：enum.name() 会作为 sys_message.bizType 字符串前缀
    //     即 APP(20, ...) 的 name="APP"，bizType 格式为 "APP_xxx"
    //     sys_menu.app_code 字段也存 enum.name() 字符串（如 "APP" / "MP"）
    //
    // 编码段预留（避免业务方乱占）：
    //   20~29  App 端及变体
    //   30~39  小程序及变体
    //   40~59  其他端
    //   60+    未来新增
    //
    // 示例（业务方在自己的 fork / feature 分支上加，不要提交到这里）：
    //   APP(20, "App 端", null),
    //   MP(30, "小程序", null),
    //   OTHER(50, "其他端", null),
    // =====================================================
    ;
    private Integer code;
    private String message;
    private String grantTypes;
    @JsonCreator
    public static MenuAppCodeEnum forValue(Integer value) {
        return CodedEnum.codeOf(MenuAppCodeEnum.class, value).get();
    }
    MenuAppCodeEnum(Integer code, String message, String grantTypes) {
        this.code = code;
        this.message = message;
        this.grantTypes = grantTypes;
    }
    /**
     * 校验授权方式
     * @param appCode
     * @param grantType
     */
    public static void checkGrantType(String appCode,String grantType) {
        if(StrUtil.isEmpty(grantType)) {
            grantType = "password";
        }
        MenuAppCodeEnum menuAppCodeEnum = CodedEnum.codeOf(MenuAppCodeEnum.class, appCode).orElse(MenuAppCodeEnum.PLATFORM);
        if(StrUtil.isNotEmpty(menuAppCodeEnum.grantTypes)) {
            if(!ArrayUtil.contains(menuAppCodeEnum.grantTypes.split(","),grantType)) {
                ServiceException.throwBiz(99999999,StrUtil.format("不支持{}登录方式",grantType));
            }
        }
    }
    @JsonValue
    @Override
    public Integer getCode() {
        return this.code;
    }

    @Override
    public String getMessage() {
        return this.message;
    }
}

