package com.mldong.satoken;

import cn.dev33.satoken.stp.StpLogic;
import cn.dev33.satoken.util.SaFoxUtil;
import cn.hutool.core.util.StrUtil;
import com.mldong.exception.ServiceException;
import org.dromara.hutool.json.JSONObject;
import org.dromara.hutool.json.jwt.JWT;
import org.dromara.hutool.json.jwt.signers.JWTSigner;
import org.dromara.hutool.json.jwt.signers.JWTSignerUtil;

import java.util.Map;
import java.util.Objects;

/**
 * sa-token-jwt因为用到hutool-jwt，有兼容性问题，所以重写一下
 */
public class MyStpLogicJwtForSimple extends StpLogic {
    public MyStpLogicJwtForSimple() {
        super("login");
    }

    public MyStpLogicJwtForSimple(String loginType) {
        super(loginType);
    }

    public String jwtSecretKey() {
        String keyt = this.getConfigOrGlobal().getJwtSecretKey();
        if(StrUtil.isEmpty(keyt)){
            ServiceException.throwBiz(30205,"请配置jwt秘钥");
        }
        return keyt;
    }

    public String createTokenValue(Object loginId, String deviceType, long timeout, Map<String, Object> extraData) {
        JWT jwt = JWT.of().setPayload("loginType", loginType).setPayload("loginId", loginId).setPayload("rnStr", SaFoxUtil.getRandomString(32)).addPayloads(extraData);
        return jwt.setSigner(JWTSignerUtil.hs256(this.jwtSecretKey().getBytes())).sign();
    }

    public Object getExtra(String key) {
        return this.getExtra(this.getTokenValue(), key);
    }

    public Object getExtra(String tokenValue, String key) {
        return getPayloadsNotCheck(tokenValue, this.loginType, this.jwtSecretKey()).get(key);
    }

    public boolean isSupportShareToken() {
        return false;
    }

    public boolean isSupportExtra() {
        return true;
    }

    public JWT parseToken(String token, String loginType, String keyt, boolean isCheckTimeout) {
        if (SaFoxUtil.isEmpty(keyt)) {
            ServiceException.throwBiz(30205,"请配置jwt秘钥");
        } else if (token == null) {
            ServiceException.throwBiz(30201,"jwt 解析失败");
        } else {
            JWT jwt;
            try {
                jwt = JWT.of(token);
            } catch (Exception e) {
                ServiceException.throwBiz(30201,"jwt 解析失败");
                return null;
            }

            JSONObject payloads = jwt.getPayloads();
            boolean verify = jwt.setSigner(this.createSigner(keyt)).verify();
            if (!verify) {
                ServiceException.throwBiz(30202,"jwt 签名无效");
                return null;
            } else if (!Objects.equals(loginType, payloads.getStr("loginType"))) {
                ServiceException.throwBiz(30203,"jwt loginType 无效");
                return null;
            } else {
                if (isCheckTimeout) {
                    Long effTime = payloads.getLong("eff", 0L);
                    if (effTime != -1L && (effTime == null || effTime < System.currentTimeMillis())) {
                        ServiceException.throwBiz(30204,"jwt 已过期");
                        return null;
                    }
                }

                return jwt;
            }
        }
        return null;
    }
    public JWTSigner createSigner(String keyt) {
        return JWTSignerUtil.hs256(keyt.getBytes());
    }
    public JSONObject getPayloadsNotCheck(String token, String loginType, String keyt) {
        return this.parseToken(token, loginType, keyt, false).getPayloads();
    }
}
