package com.mldong.context.constant;

import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.convert.Convert;
import cn.hutool.core.lang.Dict;
import cn.hutool.core.util.ObjectUtil;
import cn.hutool.core.util.StrUtil;
import com.mldong.consts.CommonConstant;
import com.mldong.exception.ServiceException;
import com.mldong.pojo.wx.*;
import lombok.extern.slf4j.Slf4j;
import org.dromara.hutool.extra.spring.SpringUtil;
import org.springframework.core.env.Environment;

import java.util.List;

/**
 * 系统参数配置获取句柄
 * @author mldong
 * @date 2023/9/21
 */
@Slf4j
public class ConstantContextHolder {
    /**
     * 获取缓存前辍
     * @return
     */
    public static String getCacheKeyPrefix() {
        String cacheKeyPrefix = getSysConfig("CACHE_KEY_PREFIX",String.class,false);
        if(StrUtil.isEmpty(cacheKeyPrefix)) {
            // 不存在时，使用应用名+环境类型为前轰
            Environment environment = SpringUtil.getBean(Environment.class);
            String applicationName = environment.getProperty("spring.application.name");
            String profilesActive = environment.getProperty("spring.profiles.active");
            cacheKeyPrefix = StrUtil.format("{}-{}:",applicationName,profilesActive);
        }
        return cacheKeyPrefix;
    }
    /**
     * 获取默认密码
     * @return
     */
    public static String getDefaultPassword() {
        return getSysConfigWithDefault("M_DEFAULT_PASSWORD", String.class, CommonConstant.DEFAULT_PASSWORD);
    }
    /**
     * 获取放开xss过滤的接口
     * @return
     */
    public static List<String> getIgnoreXssFilterUrl() {
        String moleIgnoreXssFilterUrl = getSysConfigWithDefault("MOLE_IGNORE_XSS_FILTER_URL", String.class, null);
        if (ObjectUtil.isEmpty(moleIgnoreXssFilterUrl)) {
            return CollectionUtil.newArrayList();
        } else {
            return CollectionUtil.toList(moleIgnoreXssFilterUrl.split(","));
        }
    }
    /**
     * 获取验证码 开关标识
     * @return
     */
    public static Boolean getCaptchaOpenFlag() {
        return getSysConfigWithDefault("MOLE_CAPTCHA_OPEN", Boolean.class, false);
    }
    /**
     * 获取sm2公钥
     * @return sm2公钥
     */
    public static String getSm2PublicKey() {
        return getSysConfigWithDefault("MOLE_SM2_PUBLIC_KEY", String.class, "3059301306072a8648ce3d020106082a811ccf5501822d034200047a5d564d54fa47c1ffe25d62c5509ce663caade059f95865e6337b354d6a4e8bd13c587d1ec638e1cf3b3fb2b1cb6ded7290c189ae489b731331a72719b11b42");
    }

    /**
     * 获取sm2私钥
     * @return sm2私钥
     */
    public static String getSm2PrivateKey() {
        return getSysConfigWithDefault("MOLE_SM2_PRIVATE_KEY", String.class, "308193020100301306072a8648ce3d020106082a811ccf5501822d0479307702010104209ba5ed3e95d8fab5aaf0f57e9ab63cee141654902e5c97aa6e372c3755bf0a5da00a06082a811ccf5501822da144034200047a5d564d54fa47c1ffe25d62c5509ce663caade059f95865e6337b354d6a4e8bd13c587d1ec638e1cf3b3fb2b1cb6ded7290c189ae489b731331a72719b11b42");
    }

    /**
     * 是否开启sm2加密
     * @return bool
     */
    public static boolean getSm2OpenFlag() {
        return getSysConfigWithDefault("MOLE_SM2_OPEN_FLAG", Boolean.class, false);
    }
    /**
     * 获取上传基本目录，一般配置为项目名
     * @return
     */
    public static String getUploadBasePath() {
        return getSysConfigWithDefault("UPLOAD_BASE_PATH",String.class,"");
    }
    /**
     * 获取图片服务器地址
     * @return
     */
    public static String getImgBaseUrl() {
        return getSysConfigWithDefault("IMG_BASE_URL", String.class,"");
    }
    /**
     * 获取图片服务器地址-内部的
     * @return
     */
    public static String getImgBaseUrlInner() {
        return getSysConfigWithDefault("IMG_BASE_URL_INNER", String.class,"");
    }

    /**
     * 获取平台接口地址
     * @return
     */
    public static String getPlatformApiBaseUrl() {
        return getSysConfig("PLATFORM_API_BASE_URL",String.class,false);
    }
    /**
     * 获取授权白名单账号，该白名单下不限制授权类型
     * @return
     */
    public static List<String> getGrantTypeWhiteListAccount() {
        String s = getSysConfigWithDefault("GRANT_TYPE_WHITE_LIST_ACCOUNT", String.class, "superAdmin,admin,mldong");
        return CollectionUtil.newArrayList(s.split(","));
    }
    /**
     * 获取config表中的配置，如果为空返回默认值
     *
     * @param code   变量名称，对应sys_config表中的code
     * @param clazz        返回变量值的类型
     * @param defaultValue 如果结果为空返回此默认值
     */
    public static <T> T getSysConfigWithDefault(String code, Class<T> clazz, T defaultValue) {
        Dict map = Dict.parse(System.getenv());
        // 一些特殊的参数，优先中环境变量中获取
        String configValue = map.get(code,ConstantContext.me().getStr(code));
        if (ObjectUtil.isEmpty(configValue)) {
            // 将默认值加入到缓存常量
            log.warn(">>> 系统配置sys_config表中存在空项，code为：{}，系统采用默认值：{}", code, defaultValue);
            ConstantContext.me().put(code, defaultValue);
            return defaultValue;
        } else {
            try {
                return Convert.convert(clazz, configValue);
            } catch (Exception e) {
                return defaultValue;
            }
        }
    }

    /**
     * 获取config表中的配置，如果为空，是否抛出异常
     *
     * @param code   变量名称，对应sys_config表中的code
     * @param clazz        返回变量值的类型
     * @param nullThrowExp 若为空是否抛出异常
     */
    public static <T> T getSysConfig(String code, Class<T> clazz, Boolean nullThrowExp) {
        Dict map = Dict.parse(System.getenv());
        // 一些特殊的参数，优先中环境变量中获取
        String content = map.get(code,ConstantContext.me().getStr(code));
        if (ObjectUtil.isEmpty(content)) {
            if (nullThrowExp) {
                String format = StrUtil.format(">>> 系统配置sys_config表中存在空项，code为：{}", code);
                log.error(format);
                throw new ServiceException(99999999, format);
            } else {
                return null;
            }
        } else {
            try {
                return Convert.convert(clazz, content);
            } catch (Exception e) {
                if (nullThrowExp) {
                    String format = StrUtil.format(">>> 系统配置sys_config表中存在格式错误的值，code={}，content={}", code, content);
                    log.error(format);
                    throw new ServiceException(99999999, format);
                } else {
                    return null;
                }
            }
        }
    }
    /**
     * 获取微信公众号配置
     * @return
     */
    public static WxMpProperties getWxMpConfig() {
        String appid = getSysConfig("WX_MP_APPID",String.class,false );
        String secret = getSysConfig("WX_MP_SECRET",String.class,false );
        String token = getSysConfig("WX_MP_TOKEN",String.class,false );
        String aesKey = getSysConfig("WX_MP_AES_KEY",String.class,false );
        WxMpProperties wxMpProperties = new WxMpProperties();
        wxMpProperties.setAppid(appid);
        wxMpProperties.setSecret(secret);
        wxMpProperties.setToken(token);
        wxMpProperties.setAesKey(aesKey);
        return wxMpProperties;
    }
    /**
     * 获取微信小程序配置
     * @return
     */
    public static WxMaProperties getWxMaConfig() {
        String appid = getSysConfig("WX_MA_APPID",String.class,false );
        String secret = getSysConfig("WX_MA_SECRET",String.class,false );
        String token = getSysConfig("WX_MA_TOKEN",String.class,false );
        String aesKey = getSysConfig("WX_MA_AES_KEY",String.class,false );
        String msgDataFormat = getSysConfig("WX_MA_MSG_DATA_FORMAT",String.class,false );
        WxMaProperties wxMaProperties = new WxMaProperties();
        wxMaProperties.setAppid(appid);
        wxMaProperties.setSecret(secret);
        wxMaProperties.setToken(token);
        wxMaProperties.setAesKey(aesKey);
        wxMaProperties.setMsgDataFormat(msgDataFormat);
        return wxMaProperties;
    }
    /**
     * 获取微信支付配置
     * @return
     */
    public static WxPayProperties getWxPayConfig() {
        String appid = getSysConfig("WX_PAY_APPID",String.class,false );
        String mchId = getSysConfig("WX_PAY_MCH_ID",String.class,false );
        String mchKey = getSysConfig("WX_PAY_MCH_KEY",String.class,false );
        String subAppId = getSysConfig("WX_PAY_SUB_APP_ID",String.class,false );
        String subMchId = getSysConfig("WX_PAY_SUB_MCH_ID",String.class,false );
        String keyPath = getSysConfig("WX_PAY_KEY_PATH",String.class,false );
        String privateKeyPath = getSysConfig("WX_PAY_PRIVATE_KEY_PATH",String.class,false );
        String privateCertPath = getSysConfig("WX_PAY_PRIVATE_CERT_PATH",String.class,false );
        String apiV3Key = getSysConfig("WX_API_V3_KEY",String.class,false );
        WxPayProperties wxPayProperties = new WxPayProperties();
        wxPayProperties.setAppId(appid);
        wxPayProperties.setMchId(mchId);
        wxPayProperties.setMchKey(mchKey);
        wxPayProperties.setSubAppId(subAppId);
        wxPayProperties.setSubMchId(subMchId);
        wxPayProperties.setKeyPath(keyPath);
        wxPayProperties.setPrivateKeyPath(privateKeyPath);
        wxPayProperties.setPrivateCertPath(privateCertPath);
        wxPayProperties.setApiV3Key(apiV3Key);
        return wxPayProperties;
    }

    /**
     * 获取企业号、企业微信配置
     * @return
     */
    public static WxCpProperties getWxCpConfig() {
        String agentId = getSysConfig("WX_CP_AGENTID",String.class,false );
        String secret = getSysConfig("WX_CP_SECRET",String.class,false );
        String token = getSysConfig("WX_CP_TOKEN",String.class,false );
        String aesKey = getSysConfig("WX_CP_AES_KEY",String.class,false );
        WxCpProperties wxCpProperties = new WxCpProperties();
        wxCpProperties.setAgentId(Convert.toInt(agentId));
        wxCpProperties.setSecret(secret);
        wxCpProperties.setToken(token);
        wxCpProperties.setAesKey(aesKey);
        return wxCpProperties;
    }
    /**
     * 获取微信开放平台配置
     * @return
     */
    public static WxOpenProperties getWxOpenConfig() {
        String componentAppId = getSysConfig("WX_OPEN_COMPONENT_APP_ID",String.class,false );
        String componentSecret = getSysConfig("WX_OPEN_COMPONENT_SECRET",String.class,false );
        String componentToken = getSysConfig("WX_OPEN_COMPONENT_TOKEN",String.class,false );
        String componentAesKey = getSysConfig("WX_OPEN_COMPONENT_AES_KEY",String.class,false );
        WxOpenProperties wxOpenProperties = new WxOpenProperties();
        wxOpenProperties.setComponentAppId(componentAppId);
        wxOpenProperties.setComponentSecret(componentSecret);
        wxOpenProperties.setComponentToken(componentToken);
        wxOpenProperties.setComponentAesKey(componentAesKey);
        return wxOpenProperties;
    }
    /**
     * 获取前端地址
     * @return
     */
    public static String getFrontendUrl() {
        return getSysConfigWithDefault("FRONTEND_URL", String.class, "http://localhost:5173");
    }

    /**
     * 获取 OAuth2 回调路径（前端中转页路径）
     * 不同前端框架可能使用不同的路由，通过配置实现灵活适配
     * @return OAuth2 回调路径，如 auth/callback
     */
    public static String getOauth2CallbackPath() {
        return getSysConfigWithDefault("OAUTH2_CALLBACK_PATH", String.class, "auth/callback");
    }

}
