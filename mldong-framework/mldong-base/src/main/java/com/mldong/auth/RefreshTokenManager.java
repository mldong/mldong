package com.mldong.auth;

import cn.dev33.satoken.stp.StpUtil;
import cn.hutool.core.convert.Convert;
import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.StrUtil;
import com.mldong.auth.err.AuthErrEnum;
import com.mldong.consts.CommonConstant;
import com.mldong.exception.ServiceException;
import com.mldong.util.JsonTool;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * refreshToken 全量轮转（UC-0113，docs/contract-tests/base/01-认证与个人中心.md）
 * <p>
 * 刷新凭证独立于 Sa-Token access token 管理（access 的签发/校验/踢下线仍全部走 Sa-Token，鉴权机制零改动）：
 * <ul>
 *   <li>{@code mldong:refresh:{rt}}        string(JSON) accessToken/loginId/loginUser，TTL=MLDONG_REFRESH_TIMEOUT（默认 30 天）</li>
 *   <li>{@code mldong:refresh:of:{access}} list          access→refresh 反查，供登出/踢下线时联动失效</li>
 * </ul>
 * 轮转语义：刷新成功后旧 access + 旧 refresh 同时失效（getAndDelete 保证旧 refresh 一次性，重放 → 99990410）；
 * 每次登录独立签发 (access,refresh) 对，单设备轮转不影响该用户其他会话（多设备独立）。
 *
 * @author mldong
 */
@Component
public class RefreshTokenManager {
    private static final String KEY_PREFIX = "mldong:refresh:";
    private static final String OF_PREFIX = "mldong:refresh:of:";
    private static final long DEFAULT_TTL_SECONDS = 60L * 60 * 24 * 30;

    /**
     * 原子 get-and-delete（Redis 6.2 以下无 GETDEL 命令，生产 Redis 版本不统一，用 EVAL 脚本兼容）
     */
    private static final DefaultRedisScript<String> GET_AND_DELETE_SCRIPT;

    static {
        GET_AND_DELETE_SCRIPT = new DefaultRedisScript<>();
        GET_AND_DELETE_SCRIPT.setScriptText("local v = redis.call('GET', KEYS[1]) if v then redis.call('DEL', KEYS[1]) end return v");
        GET_AND_DELETE_SCRIPT.setResultType(String.class);
    }

    private final StringRedisTemplate redisTemplate;

    /**
     * refresh 凭证 TTL（秒）。env MLDONG_REFRESH_TIMEOUT 经 Spring 松散绑定映射到 mldong.refresh.timeout，
     * 默认 30 天（对齐契约 C6 的 30 天口径；access TTL 不受本配置影响）。
     */
    @Value("${mldong.refresh.timeout:" + DEFAULT_TTL_SECONDS + "}")
    private long ttlSeconds;

    public RefreshTokenManager(StringRedisTemplate redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    /**
     * 登录/扮演时签发 refresh 凭证（绑定指定 access 会话），返回 refreshToken
     */
    public String issue(String accessToken, LoginUser loginUser) {
        String refreshToken = IdUtil.fastUUID();
        HashMap<String, Object> payload = new HashMap<>(4);
        payload.put("accessToken", accessToken);
        payload.put("loginId", loginUser.getId());
        // loginUser 存 JSON 字符串（避免嵌套对象序列化后回读类型失真）
        payload.put("loginUser", JsonTool.toJson(loginUser));
        Duration ttl = Duration.ofSeconds(ttlSeconds);
        redisTemplate.opsForValue().set(KEY_PREFIX + refreshToken, JsonTool.toJson(payload), ttl);
        redisTemplate.opsForList().rightPush(OF_PREFIX + accessToken, refreshToken);
        redisTemplate.expire(OF_PREFIX + accessToken, ttl);
        return refreshToken;
    }

    /**
     * 全量轮转：校验 refresh 凭证，成功后旧 access + 旧 refresh 同时失效，
     * 返回新 (accessToken, refreshToken) 对（继承原会话身份，TTL 按各口径重置）
     * <p>
     * 注意：不校验绑定的 access 会话是否存活——access TTL（Sa-Token 滑动窗口）不大于 refresh TTL，
     * 闲置到 access 自然过期恰是 refresh 唯一该工作的场景；登出/踢下线/退出扮演已在
     * UserServiceImpl 注销漏斗处联动 {@link #revokeByAccessToken}，此处原子取删自然取不到，防护不丢。
     */
    public LoginToken rotate(String refreshToken) {
        if (StrUtil.isBlank(refreshToken)) {
            ServiceException.throwBiz(AuthErrEnum.REFRESH_TOKEN_NOT_EXIST);
        }
        String key = KEY_PREFIX + refreshToken;
        // 原子 get-and-delete：旧 refresh 一次性，重放/并发双轮转 → 99990410
        String payloadJson = redisTemplate.execute(GET_AND_DELETE_SCRIPT, java.util.Collections.singletonList(key));
        if (StrUtil.isBlank(payloadJson)) {
            ServiceException.throwBiz(AuthErrEnum.REFRESH_TOKEN_NOT_EXIST);
        }
        Map<String, Object> payload = JsonTool.fromJson(payloadJson, Map.class);
        String oldAccess = Convert.toStr(payload.get("accessToken"));
        Object loginId = payload.get("loginId");
        LoginUser loginUser = JsonTool.fromJson(Convert.toStr(payload.get("loginUser")), LoginUser.class);
        if (StrUtil.isBlank(oldAccess) || loginId == null || loginUser == null) {
            ServiceException.throwBiz(AuthErrEnum.REFRESH_TOKEN_NOT_EXIST);
        }
        // 旧 access 立即失效（全量轮转；已自然过期时为 no-op）
        StpUtil.logoutByTokenValue(oldAccess);
        // 清掉旧 access 的 refresh 反查键（旧 refresh 主键已被原子取删，此处仅清孤儿 of 键；对齐 goframe 收口）
        revokeByAccessToken(oldAccess);
        // 签发新 access（同一用户），回写登录用户上下文（与登录同源）
        StpUtil.login(loginId);
        String newAccess = StpUtil.getTokenValue();
        StpUtil.getTokenSession().set(CommonConstant.LOGIN_USER_KEY, loginUser);
        // 签发新 refresh 凭证（重绑新 access）
        String newRefresh = issue(newAccess, loginUser);
        return LoginToken.builder()
                .userId(Convert.toLong(loginId))
                .token(newAccess)
                .refreshToken(newRefresh)
                .mustChangePwd(loginUser.isMustChangePwd())
                .pwdExpired(loginUser.isPwdExpired())
                .warnExpire(loginUser.getWarnExpire())
                .build();
    }

    /**
     * 失效绑定指定 access 的全部 refresh 凭证（登出/踢下线按 token 调用）
     */
    public void revokeByAccessToken(String accessToken) {
        if (StrUtil.isBlank(accessToken)) {
            return;
        }
        String ofKey = OF_PREFIX + accessToken;
        List<String> tokens = redisTemplate.opsForList().range(ofKey, 0, -1);
        if (tokens != null) {
            for (String rt : tokens) {
                if (StrUtil.isNotBlank(rt)) {
                    redisTemplate.delete(KEY_PREFIX + rt);
                }
            }
        }
        redisTemplate.delete(ofKey);
    }

    /**
     * 失效指定用户的全部 refresh 凭证（logoutByLoginId/kickoutByLoginId 调用）
     */
    public void revokeByLoginId(Object loginId) {
        List<String> accessTokens = StpUtil.getTokenValueListByLoginId(loginId);
        if (accessTokens != null) {
            for (String accessToken : accessTokens) {
                revokeByAccessToken(accessToken);
            }
        }
    }
}
