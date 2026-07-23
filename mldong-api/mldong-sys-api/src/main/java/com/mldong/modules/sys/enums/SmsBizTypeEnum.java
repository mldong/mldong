package com.mldong.modules.sys.enums;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import com.mldong.annotation.DictEnum;
import com.mldong.base.CodedEnum;

/**
 * 短信业务类型枚举（框架预定义默认值）
 *
 * <p>覆盖常见短信场景，业务方可直接使用。</p>
 *
 * <p><b>如需扩展新的业务类型</b>：</p>
 * <ul>
 *   <li>方式一：在业务模块自建 {@code XxxSmsBizTypeEnum implements CodedEnum}，
 *       使用 {@code @DictEnum(key = "xxx_sms_biz_type")} 注册独立字典 key，
 *       不与框架枚举冲突。</li>
 *   <li>方式二：在 {@code sys_dict} 表插入同 code 的字典项，覆盖唯一编码即可，
 *       无需改框架代码。</li>
 * </ul>
 *
 * @author mldong
 * @date 2026-07-22
 */
@DictEnum(key = "sys_sms_biz_type", name = "短信业务类型")
public enum SmsBizTypeEnum implements CodedEnum {

    /** 注册验证码(10) */
    REGISTER(10, "注册验证码"),
    /** 登录验证码(20) */
    LOGIN(20, "登录验证码"),
    /** 重置密码(30) */
    RESET_PWD(30, "重置密码"),
    /** 变更信息验证码(40): 如修改手机号/邮箱 */
    CHANGE_INFO(40, "变更验证码"),
    /** 绑定验证码(50): 如绑定第三方账号 */
    BIND(50, "绑定验证码"),
    /** 通知消息(60): 如订单通知、状态提醒 */
    NOTIFY(60, "通知消息"),
    /** 身份验证(70): 通用身份核验 */
    VERIFY(70, "身份验证"),
    /** 营销推送(80): 如优惠券、活动通知 */
    MARKETING(80, "营销推送"),
    ;

    private final Integer code;
    private final String message;

    SmsBizTypeEnum(Integer code, String message) {
        this.code = code;
        this.message = message;
    }

    @JsonCreator
    public static SmsBizTypeEnum forValue(Object value) {
        return CodedEnum.codeOf(SmsBizTypeEnum.class, value).get();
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
