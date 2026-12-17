package com.mldong.sso;

import cn.hutool.core.convert.Convert;
import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.StrUtil;
import org.dromara.hutool.json.JSONObject;
import org.dromara.hutool.json.JSONUtil;
import com.mldong.auth.LoginUser;
import com.mldong.exception.ServiceException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.io.UnsupportedEncodingException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.Base64;

/**
 * 单点登录一次性票据：HS256 JWT 签发/验签 + Redis SET NX 消费防重放。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SsoTicketService {
    private static final String HMAC_ALG = "HmacSHA256";
    private static final String JWT_ALG = "HS256";
    private static final long CLOCK_SKEW_SECONDS = 5L;
    private static final long REPLAY_KEY_BUFFER_SECONDS = 120L;
    private static final String REPLAY_KEY_PREFIX = "sso:ticket:";

    private final SsoProperties ssoProperties;
    private final StringRedisTemplate stringRedisTemplate;

    public SsoTicketResult issueTicket(LoginUser loginUser, String targetCode, String redirect) {
        if (!ssoProperties.isEnabled()) {
            ServiceException.throwBiz(SsoErrEnum.SSO_DISABLED);
        }
        SsoConfig config = ssoProperties.getConfig();
        if (StrUtil.isBlank(config.getSystemCode())) {
            ServiceException.throwBiz(SsoErrEnum.SSO_CONFIG_INVALID);
        }
        if (loginUser == null) {
            ServiceException.throwBiz(SsoErrEnum.SSO_TICKET_INVALID);
        }
        String target = StrUtil.trim(targetCode);
        if (StrUtil.isBlank(target) || target.equals(config.getSystemCode())) {
            ServiceException.throwBiz(SsoErrEnum.SSO_TARGET_INVALID);
        }
        SsoTrustedSystem trustedSystem = config.findTrustedSystem(target);
        if (trustedSystem == null || StrUtil.isBlank(trustedSystem.getEntryUrl())) {
            ServiceException.throwBiz(SsoErrEnum.SSO_TARGET_INVALID);
        }
        String identityField = trustedSystem.getNormalizedIdentityField();
        if (!"userName".equals(identityField) && !"mobilePhone".equals(identityField)) {
            ServiceException.throwBiz(SsoErrEnum.SSO_TARGET_INVALID);
        }
        String sub = "mobilePhone".equals(identityField) ? loginUser.getMobilePhone() : loginUser.getUserName();
        if (StrUtil.isBlank(sub)) {
            ServiceException.throwBiz(SsoErrEnum.SSO_TICKET_INVALID);
        }
        String safeRedirect = validateRedirect(redirect);
        String verifyKey = ssoProperties.resolveVerifyKey(target);
        if (StrUtil.isBlank(verifyKey)) {
            ServiceException.throwBiz(SsoErrEnum.SSO_KEY_NOT_CONFIGURED);
        }
        long now = nowSeconds();
        long ttl = config.getTicketTtlSeconds() > 0 ? config.getTicketTtlSeconds() : SsoConfig.DEFAULT_TICKET_TTL_SECONDS;
        SsoClaims claims = SsoClaims.builder()
                .iss(config.getSystemCode())
                .aud(target)
                .sub(sub)
                .subType(identityField)
                .jti(IdUtil.fastSimpleUUID())
                .iat(now)
                .exp(now + ttl)
                .name(trimToNull(loginUser.getRealName()))
                .mobilePhone(trimToNull(loginUser.getMobilePhone()))
                .build();
        String ticket = sign(claims, config.getSystemCode(), verifyKey);
        String url = buildRedirectUrl(trustedSystem.getEntryUrl(), ticket, safeRedirect);
        log.info("SSO 取票成功：userId={}, target={}, jti={}", loginUser.getId(), target, claims.getJti());
        return new SsoTicketResult(ticket, url);
    }

    /**
     * 验签并一次性消费票据，返回 claims。
     */
    public SsoClaims verifyAndConsume(String ticket) {
        if (!ssoProperties.isEnabled()) {
            ServiceException.throwBiz(SsoErrEnum.SSO_DISABLED);
        }
        SsoConfig config = ssoProperties.getConfig();
        if (StrUtil.isBlank(config.getSystemCode())) {
            ServiceException.throwBiz(SsoErrEnum.SSO_CONFIG_INVALID);
        }
        if (StrUtil.isBlank(ticket)) {
            ServiceException.throwBiz(SsoErrEnum.SSO_TICKET_INVALID);
        }
        String[] parts = StrUtil.trim(ticket).split("\\.", -1);
        if (parts.length != 3 || StrUtil.isBlank(parts[0]) || StrUtil.isBlank(parts[1]) || StrUtil.isBlank(parts[2])) {
            ServiceException.throwBiz(SsoErrEnum.SSO_TICKET_INVALID);
        }
        JSONObject header;
        JSONObject payload;
        try {
            header = JSONUtil.parseObj(new String(Base64.getUrlDecoder().decode(parts[0]), StandardCharsets.UTF_8));
            payload = JSONUtil.parseObj(new String(Base64.getUrlDecoder().decode(parts[1]), StandardCharsets.UTF_8));
        } catch (Exception e) {
            ServiceException.throwBiz(SsoErrEnum.SSO_TICKET_INVALID);
            return null;
        }
        if (!JWT_ALG.equals(Convert.toStr(header.getObj("alg")))) {
            ServiceException.throwBiz(SsoErrEnum.SSO_TICKET_INVALID);
        }
        String iss = StrUtil.trim(Convert.toStr(payload.getObj("iss")));
        if (StrUtil.isBlank(iss)) {
            ServiceException.throwBiz(SsoErrEnum.SSO_TICKET_INVALID);
        }
        SsoTrustedSystem trustedSystem = config.findTrustedSystem(iss);
        if (trustedSystem == null) {
            ServiceException.throwBiz(SsoErrEnum.SSO_TICKET_INVALID);
        }
        String verifyKey = ssoProperties.resolveVerifyKey(iss);
        if (StrUtil.isBlank(verifyKey)) {
            ServiceException.throwBiz(SsoErrEnum.SSO_KEY_NOT_CONFIGURED);
        }
        if (!verifySignature(parts[0] + "." + parts[1], parts[2], verifyKey)) {
            ServiceException.throwBiz(SsoErrEnum.SSO_TICKET_INVALID);
        }
        String aud = StrUtil.trim(Convert.toStr(payload.getObj("aud")));
        if (!config.getSystemCode().equals(aud)) {
            ServiceException.throwBiz(SsoErrEnum.SSO_TICKET_INVALID);
        }
        String sub = StrUtil.trim(Convert.toStr(payload.getObj("sub")));
        String subType = StrUtil.trim(Convert.toStr(payload.getObj("subType")));
        String jti = StrUtil.trim(Convert.toStr(payload.getObj("jti")));
        if (StrUtil.isBlank(sub) || StrUtil.isBlank(subType) || StrUtil.isBlank(jti)) {
            ServiceException.throwBiz(SsoErrEnum.SSO_TICKET_INVALID);
        }
        if (!trustedSystem.getNormalizedIdentityField().equals(subType)) {
            ServiceException.throwBiz(SsoErrEnum.SSO_TICKET_INVALID);
        }
        Object iatValue = payload.getObj("iat");
        Object expValue = payload.getObj("exp");
        if (!(iatValue instanceof Number) || !(expValue instanceof Number)) {
            ServiceException.throwBiz(SsoErrEnum.SSO_TICKET_INVALID);
        }
        long iat = ((Number) iatValue).longValue();
        long exp = ((Number) expValue).longValue();
        if (exp <= iat) {
            ServiceException.throwBiz(SsoErrEnum.SSO_TICKET_INVALID);
        }
        long now = nowSeconds();
        if (now > exp + CLOCK_SKEW_SECONDS) {
            ServiceException.throwBiz(SsoErrEnum.SSO_TICKET_EXPIRED);
        }
        if (iat > now + CLOCK_SKEW_SECONDS) {
            ServiceException.throwBiz(SsoErrEnum.SSO_TICKET_INVALID);
        }
        String replayKey = REPLAY_KEY_PREFIX + iss + ":" + jti;
        long replayTtl = Math.max(1L, exp - now) + REPLAY_KEY_BUFFER_SECONDS;
        Boolean consumed = stringRedisTemplate.opsForValue()
                .setIfAbsent(replayKey, "1", Duration.ofSeconds(replayTtl));
        if (!Boolean.TRUE.equals(consumed)) {
            log.warn("SSO 票据重放：iss={}, jti={}", iss, jti);
            ServiceException.throwBiz(SsoErrEnum.SSO_TICKET_REPLAYED);
        }
        return SsoClaims.builder()
                .iss(iss)
                .aud(aud)
                .sub(sub)
                .subType(subType)
                .jti(jti)
                .iat(iat)
                .exp(exp)
                .name(trimToNull(Convert.toStr(payload.getObj("name"))))
                .mobilePhone(trimToNull(Convert.toStr(payload.getObj("mobilePhone"))))
                .build();
    }

    public static String validateRedirect(String redirect) {
        if (StrUtil.isBlank(redirect)) {
            return "/";
        }
        String path = redirect.trim();
        boolean invalid = !path.startsWith("/")
                || path.startsWith("//")
                || path.indexOf('\\') >= 0
                || path.indexOf('\r') >= 0
                || path.indexOf('\n') >= 0
                || path.startsWith("/auth/sso")
                || path.startsWith("/auth/callback");
        if (invalid) {
            ServiceException.throwBiz(SsoErrEnum.SSO_REDIRECT_INVALID);
        }
        return path;
    }

    private String sign(SsoClaims claims, String systemCode, String verifyKey) {
        JSONObject header = new JSONObject();
        header.putValue("alg", JWT_ALG);
        header.putValue("typ", "JWT");
        header.putValue("kid", systemCode);
        JSONObject payload = new JSONObject();
        payload.putValue("iss", claims.getIss());
        payload.putValue("aud", claims.getAud());
        payload.putValue("sub", claims.getSub());
        payload.putValue("subType", claims.getSubType());
        payload.putValue("jti", claims.getJti());
        payload.putValue("iat", claims.getIat());
        payload.putValue("exp", claims.getExp());
        if (StrUtil.isNotBlank(claims.getName())) {
            payload.putValue("name", claims.getName());
        }
        if (StrUtil.isNotBlank(claims.getMobilePhone())) {
            payload.putValue("mobilePhone", claims.getMobilePhone());
        }
        String headerPart = base64Url(JSONUtil.toJsonStr(header).getBytes(StandardCharsets.UTF_8));
        String payloadPart = base64Url(JSONUtil.toJsonStr(payload).getBytes(StandardCharsets.UTF_8));
        String signingInput = headerPart + "." + payloadPart;
        return signingInput + "." + base64Url(hmacSha256(signingInput, verifyKey));
    }

    private boolean verifySignature(String signingInput, String signaturePart, String verifyKey) {
        try {
            byte[] expected = hmacSha256(signingInput, verifyKey);
            byte[] actual = Base64.getUrlDecoder().decode(signaturePart);
            return MessageDigest.isEqual(expected, actual);
        } catch (Exception e) {
            return false;
        }
    }

    private byte[] hmacSha256(String content, String key) {
        try {
            Mac mac = Mac.getInstance(HMAC_ALG);
            mac.init(new SecretKeySpec(key.getBytes(StandardCharsets.UTF_8), HMAC_ALG));
            return mac.doFinal(content.getBytes(StandardCharsets.UTF_8));
        } catch (Exception e) {
            throw new IllegalStateException("SSO 票据签名失败", e);
        }
    }

    private static String base64Url(byte[] bytes) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private static String buildRedirectUrl(String entryUrl, String ticket, String redirect) {
        String base = entryUrl.trim();
        String separator;
        if (base.endsWith("?") || base.endsWith("&")) {
            separator = "";
        } else if (base.indexOf('?') >= 0) {
            separator = "&";
        } else {
            separator = "?";
        }
        return base + separator + "ticket=" + urlEncode(ticket) + "&redirect=" + urlEncode(redirect);
    }

    private static String urlEncode(String value) {
        try {
            return URLEncoder.encode(value, "UTF-8").replace("+", "%20");
        } catch (UnsupportedEncodingException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private static long nowSeconds() {
        return System.currentTimeMillis() / 1000L;
    }
}
