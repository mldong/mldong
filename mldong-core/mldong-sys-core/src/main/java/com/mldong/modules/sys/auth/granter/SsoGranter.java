package com.mldong.modules.sys.auth.granter;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.convert.Convert;
import cn.hutool.core.lang.Dict;
import cn.hutool.core.util.RandomUtil;
import cn.hutool.core.util.StrUtil;
import com.mldong.auth.ILoginGranter;
import com.mldong.base.YesNoEnum;
import com.mldong.exception.ServiceException;
import com.mldong.modules.sys.dto.UserParam;
import com.mldong.modules.sys.entity.Dept;
import com.mldong.modules.sys.entity.Post;
import com.mldong.modules.sys.entity.Role;
import com.mldong.modules.sys.entity.User;
import com.mldong.modules.sys.enums.AdminTypeEnum;
import com.mldong.modules.sys.enums.SexEnum;
import com.mldong.modules.sys.mapper.DeptMapper;
import com.mldong.modules.sys.mapper.PostMapper;
import com.mldong.modules.sys.mapper.RoleMapper;
import com.mldong.modules.sys.mapper.UserMapper;
import com.mldong.modules.sys.service.UserService;
import com.mldong.sso.SsoClaims;
import com.mldong.sso.SsoErrEnum;
import com.mldong.sso.SsoProperties;
import com.mldong.sso.SsoTicketService;
import com.mldong.sso.SsoTrustedSystem;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/**
 * 单点登录授权：校验并消费一次性票据，按身份字段查用户或按对端配置自动建号。
 */
@Slf4j
@Component("ssoGranter")
@RequiredArgsConstructor
public class SsoGranter implements ILoginGranter {
    private static final String CREATE_USER_LOCK_PREFIX = "mldong:sso:create:";
    private static final int CREATE_LOCK_RETRY_TIMES = 5;
    private static final long CREATE_LOCK_RETRY_INTERVAL_MS = 100L;
    private static final long CREATE_LOCK_TTL_SECONDS = 30L;

    private final SsoTicketService ssoTicketService;
    private final SsoProperties ssoProperties;
    private final UserService userService;
    private final UserMapper userMapper;
    private final RoleMapper roleMapper;
    private final DeptMapper deptMapper;
    private final PostMapper postMapper;
    private final StringRedisTemplate stringRedisTemplate;

    @Override
    public Dict grant(Dict param) {
        String ticket = param == null ? null : param.getStr("ticket");
        SsoClaims claims = ssoTicketService.verifyAndConsume(ticket);
        SsoTrustedSystem trustedSystem = ssoProperties.getConfig().findTrustedSystem(claims.getIss());
        if (trustedSystem == null) {
            ServiceException.throwBiz(SsoErrEnum.SSO_TICKET_INVALID);
        }
        String identityField = trustedSystem.getNormalizedIdentityField();
        User user = findUser(identityField, claims.getSub());
        if (user != null) {
            return toUserDict(user);
        }
        if (!trustedSystem.isAutoCreate()) {
            ServiceException.throwBiz(SsoErrEnum.SSO_USER_NOT_FOUND);
        }
        user = createUserWithLock(identityField, claims, trustedSystem);
        return toUserDict(user);
    }

    private User findUser(String identityField, String identityValue) {
        User user = "mobilePhone".equals(identityField)
                ? userMapper.selectByMobilePhone(identityValue)
                : userMapper.selectByUserName(identityValue);
        return user;
    }

    private Dict toUserDict(User user) {
        if (YesNoEnum.YES.getCode().equals(user.getIsLocked())) {
            ServiceException.throwBiz(SsoErrEnum.SSO_USER_LOCKED);
        }
        return BeanUtil.toBean(user, Dict.class);
    }

    private User createUserWithLock(String identityField, SsoClaims claims, SsoTrustedSystem trustedSystem) {
        String lockKey = CREATE_USER_LOCK_PREFIX + identityField + ":" + claims.getSub();
        for (int i = 0; i < CREATE_LOCK_RETRY_TIMES; i++) {
            User existing = findUser(identityField, claims.getSub());
            if (existing != null) {
                return existing;
            }
            Boolean locked = stringRedisTemplate.opsForValue()
                    .setIfAbsent(lockKey, "1", Duration.ofSeconds(CREATE_LOCK_TTL_SECONDS));
            if (Boolean.TRUE.equals(locked)) {
                try {
                    existing = findUser(identityField, claims.getSub());
                    if (existing != null) {
                        return existing;
                    }
                    return doCreateUser(identityField, claims, trustedSystem);
                } finally {
                    stringRedisTemplate.delete(lockKey);
                }
            }
            try {
                Thread.sleep(CREATE_LOCK_RETRY_INTERVAL_MS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            }
        }
        log.warn("SSO 自动建号获取锁失败：iss={}, identityField={}, sub={}",
                claims.getIss(), identityField, claims.getSub());
        ServiceException.throwBiz(SsoErrEnum.SSO_USER_CREATE_FAIL);
        return null;
    }

    private User doCreateUser(String identityField, SsoClaims claims, SsoTrustedSystem trustedSystem) {
        if (StrUtil.isBlank(claims.getMobilePhone())) {
            log.warn("SSO 自动建号缺少 mobilePhone claim：iss={}, sub={}", claims.getIss(), claims.getSub());
            ServiceException.throwBiz(SsoErrEnum.SSO_USER_CREATE_FAIL);
        }
        if (StrUtil.isBlank(trustedSystem.getDefaultDeptId())
                || CollectionUtil.isEmpty(trustedSystem.getDefaultRoleIds())) {
            log.warn("SSO 自动建号缺少默认部门或默认角色：iss={}, sub={}", claims.getIss(), claims.getSub());
            ServiceException.throwBiz(SsoErrEnum.SSO_USER_CREATE_FAIL);
        }
        Long deptId = parseRequiredId(trustedSystem.getDefaultDeptId());
        if (deptId == null) {
            ServiceException.throwBiz(SsoErrEnum.SSO_USER_CREATE_FAIL);
        }
        Dept dept = deptMapper.selectById(deptId);
        if (dept == null) {
            log.warn("SSO 自动建号默认部门不存在：deptId={}", deptId);
            ServiceException.throwBiz(SsoErrEnum.SSO_USER_CREATE_FAIL);
        }
        List<Long> roleIdList = new ArrayList<>();
        for (String roleIdStr : trustedSystem.getDefaultRoleIds()) {
            Long roleId = parseRequiredId(roleIdStr);
            if (roleId == null) {
                ServiceException.throwBiz(SsoErrEnum.SSO_USER_CREATE_FAIL);
            }
            Role role = roleMapper.selectById(roleId);
            if (role == null) {
                log.warn("SSO 自动建号默认角色不存在：roleId={}", roleId);
                ServiceException.throwBiz(SsoErrEnum.SSO_USER_CREATE_FAIL);
            }
            if (!roleIdList.contains(roleId)) {
                roleIdList.add(roleId);
            }
        }
        Long postId = null;
        if (StrUtil.isNotBlank(trustedSystem.getDefaultPostId())) {
            postId = parseRequiredId(trustedSystem.getDefaultPostId());
            Post post = postId == null ? null : postMapper.selectById(postId);
            if (post == null) {
                log.warn("SSO 自动建号默认岗位不存在：postId={}", trustedSystem.getDefaultPostId());
                ServiceException.throwBiz(SsoErrEnum.SSO_USER_CREATE_FAIL);
            }
        }
        UserParam userParam = new UserParam();
        userParam.setUserName(claims.getSub());
        userParam.setRealName(StrUtil.blankToDefault(claims.getName(), claims.getSub()));
        userParam.setMobilePhone(claims.getMobilePhone());
        userParam.setPassword(RandomUtil.randomString(32));
        userParam.setAdminType(AdminTypeEnum.COMMON_ADMIN.getCode());
        userParam.setSex(SexEnum.UN_KNOW.getCode());
        userParam.setDeptId(deptId);
        userParam.setPostId(postId);
        userParam.setRoleIdList(roleIdList);
        userParam.setRemark(StrUtil.format("SSO 自动创建（来源 {}）", claims.getIss()));
        try {
            User created = userService.createBaseUser(userParam, true);
            if (created == null) {
                ServiceException.throwBiz(SsoErrEnum.SSO_USER_CREATE_FAIL);
            }
            log.info("SSO 自动建号成功：userId={}, iss={}, identityField={}",
                    created.getId(), claims.getIss(), identityField);
            return created;
        } catch (Exception e) {
            User existing = findUser(identityField, claims.getSub());
            if (existing != null) {
                return existing;
            }
            log.error("SSO 自动建号失败：iss={}, identityField={}, sub={}",
                    claims.getIss(), identityField, claims.getSub(), e);
            ServiceException.throwBiz(SsoErrEnum.SSO_USER_CREATE_FAIL);
            return null;
        }
    }

    private static Long parseRequiredId(String raw) {
        if (StrUtil.isBlank(raw)) {
            return null;
        }
        try {
            return Convert.toLong(raw.trim());
        } catch (Exception e) {
            return null;
        }
    }
}
