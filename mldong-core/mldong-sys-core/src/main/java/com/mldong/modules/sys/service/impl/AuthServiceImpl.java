package com.mldong.modules.sys.service.impl;


import cn.dev33.satoken.stp.SaTokenInfo;
import cn.dev33.satoken.stp.StpInterface;
import cn.dev33.satoken.stp.StpUtil;
import cn.dev33.satoken.stp.parameter.SaLoginParameter;
import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.convert.Convert;
import cn.hutool.core.lang.Dict;
import cn.hutool.core.util.ObjectUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.crypto.SecureUtil;
import cn.hutool.crypto.SmUtil;
import cn.hutool.crypto.asymmetric.KeyType;
import cn.hutool.crypto.asymmetric.SM2;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.mldong.auth.ILoginGranter;
import com.mldong.auth.LoginHandler;
import com.mldong.auth.LoginToken;
import com.mldong.auth.LoginUser;
import com.mldong.auth.RefreshTokenManager;
import com.mldong.auth.handler.RelThirdAccountHandler;
import com.mldong.auth.handler.RelThirdAccountModel;
import com.mldong.base.CommonResult;
import com.mldong.base.YesNoEnum;
import com.mldong.captcha.CaptchaManager;
import com.mldong.consts.CommonConstant;
import com.mldong.context.constant.ConstantContextHolder;
import com.mldong.exception.ServiceException;
import com.mldong.modules.sys.dto.LoginParam;
import com.mldong.modules.sys.entity.*;
import com.mldong.modules.sys.enums.AdminTypeEnum;
import com.mldong.modules.sys.enums.MenuAppCodeEnum;
import com.mldong.modules.sys.enums.VisTypeEnum;
import com.mldong.modules.sys.enums.err.SysErrEnum;
import com.mldong.modules.sys.mapper.*;
import com.mldong.modules.sys.service.AuthService;
import com.mldong.modules.sys.service.RbacService;
import com.mldong.modules.sys.service.VisLogService;
import com.mldong.pwd.PasswordPolicyUtil;
import com.mldong.pwd.PwdConfig;
import com.mldong.pwd.PwdErrEnum;
import com.mldong.pwd.PwdPolicyProperties;
import com.mldong.pwd.PwdStatus;
import com.mldong.util.HttpServletUtil;
import com.mldong.web.LoginUserHolder;
import com.mldong.web.QueryParamHolder;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.dromara.hutool.extra.spring.SpringUtil;
import org.dromara.hutool.http.server.servlet.ServletUtil;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 权限服务实现
 * @author mldong
 * @date 2023/9/20
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AuthServiceImpl implements AuthService, StpInterface {
    private final CaptchaManager captchaManager;
    private final UserMapper userMapper;
    private final UserRoleMapper userRoleMapper;
    private final RoleMapper roleMapper;
    private final DeptMapper deptMapper;
    private final PostMapper postMapper;
    private final VisLogService visLogService;
    private final Map<String,LoginHandler> loginHandlerMap;
    private final Map<String, ILoginGranter> loginGranterMap;
    private final Map<String, RelThirdAccountHandler> relThirdAccountHandlerMap;
    private final RelThirdAccountMapper relThirdAccountMapper;
    private final RefreshTokenManager refreshTokenManager;
    private final PwdPolicyProperties pwdPolicyProperties;
    @Override
    public LoginToken login(LoginParam param) {
        String appCode = HttpServletUtil.getRequest().getHeader(CommonConstant.APP_CODE_KEY);
        String grantType = param.getGrantType();
        // 非白名单账号下，校验授权类型
        if(!ConstantContextHolder.getGrantTypeWhiteListAccount().contains(param.getUserName())) {
            MenuAppCodeEnum.checkGrantType(appCode, grantType);
        }
        if(ConstantContextHolder.getCaptchaOpenFlag()){
            // 阶段 3a 修复:仅当 grantType 为 null 或 "password" 才校验图片码
            // 避免手机号+短信码登录(grantType=smsPhone 等)被图片码拦截
            boolean isPasswordLogin = grantType == null || "password".equals(grantType);
            if(isPasswordLogin && !captchaManager.validate(HttpServletUtil.getRequest())) {
                visLogService.saveVisLog(VisTypeEnum.LOGIN, Convert.toStr(param.getUserName(),"unknown"), "N", "登录失败，验证码错误");
                ServiceException.throwBiz(SysErrEnum.CAPTCHA_ERROR);
            }
        }
        if(ConstantContextHolder.getSm2OpenFlag() && StrUtil.isNotEmpty(param.getPassword())){
            // 不做强校验，反正下面还有用户名密码校验
            String decryptStr = sm2Decrypt(param.getPassword());
            if(decryptStr != null) {
                param.setPassword(decryptStr);
            }
        }
        User user = null;
        boolean pwdLogin = false;
        PwdConfig pwdConfig = pwdPolicyProperties.getActiveConfig();
        // 默认的用户名/手机号+密码登录
        if(StrUtil.isNotEmpty(param.getUserName()) && StrUtil.isNotEmpty(param.getPassword())) {
            pwdLogin = true;
            // 先查用户名
            user = userMapper.selectByUserName(param.getUserName());
            if(user == null) {
                // 用户名不存在，查手机号
                user = userMapper.selectByMobilePhone(param.getUserName());
            }
            if(user == null) {
                // 用户不存在
                visLogService.saveVisLog(VisTypeEnum.LOGIN, param.getUserName(), "N", "登录失败，用户名不存在");
                throw new ServiceException(SysErrEnum.USER_NOT_EXIST);
            }
            // 口令安全：密码登录开关（关闭时仅超管/豁免账号/豁免角色可密码登录）
            if(pwdConfig != null) {
                checkLoginPwdEnabled(user, pwdConfig);
            }
            if(ObjectUtil.equals(user.getIsLocked(), YesNoEnum.YES.getCode())) {
                visLogService.saveVisLog(VisTypeEnum.LOGIN, param.getUserName(), "N", "登录失败，用户名已被锁定");
                throw new ServiceException(SysErrEnum.USER_IS_LOCKED);
            }
            // 口令安全：失败临时锁定（超管豁免；锁定过期自动解锁）
            if(pwdConfig != null && isTempLocked(user)) {
                long remainMs = user.getPwdLockTime().getTime() - System.currentTimeMillis();
                long remainMinutes = Math.max(1L, (long) Math.ceil(remainMs / 60000.0));
                visLogService.saveVisLog(VisTypeEnum.LOGIN, param.getUserName(), "N", StrUtil.format("登录失败，账号临时锁定中，剩余约{}分钟", remainMinutes));
                ServiceException.throwBiz(PwdErrEnum.ACCOUNT_TEMP_LOCKED.getCode(), StrUtil.format("登录失败次数过多，账号已临时锁定，请约{}分钟后重试", remainMinutes));
            }
            String md5Password  = SecureUtil.md5(param.getPassword() + user.getSalt());
            if(!md5Password.equals(user.getPassword())) {
                // 口令安全：失败计数+1，达到阈值触发临时锁定
                if(pwdConfig != null) {
                    handlePwdFail(user, pwdConfig, param.getUserName());
                }
                visLogService.saveVisLog(VisTypeEnum.LOGIN, param.getUserName(), "N", "登录失败，密码错误");
                // 密码不正确
                throw new ServiceException(SysErrEnum.USER_NOT_EXIST);
            }
            // 口令安全：登录成功清零失败计数与锁定时间
            if(pwdConfig != null) {
                clearPwdFail(user);
            }
        } else {
            ILoginGranter granter = loginGranterMap.get(param.getGrantType()+"Granter");
            if(granter==null) {
                visLogService.saveVisLog(VisTypeEnum.LOGIN, param.getUserName(), "N", SysErrEnum.GRANT_NOT_EXIST.getMessage());
                throw new ServiceException(SysErrEnum.GRANT_NOT_EXIST);
            }
            try {
                Dict paramDict = granter.grant(QueryParamHolder.me());
                user = BeanUtil.toBean(paramDict,User.class);
                if(user != null && StrUtil.isEmpty(param.getUserName())) {
                    param.setUserName(user.getUserName());
                }
            } catch (Exception e) {
                visLogService.saveVisLog(VisTypeEnum.LOGIN, param.getUserName(), "N", e.getMessage());
                throw e;
            }
        }
        // 登录前处理，可以做特殊的校验
        if(ObjectUtil.isNotEmpty(loginHandlerMap)) {
            final Dict userDict = BeanUtil.toBean(user, Dict.class);
            loginHandlerMap.forEach((key, loginHandler)->{
                loginHandler.preLogin(userDict);
            });
        }

        // sa-token登录
        SaLoginParameter loginModel = new SaLoginParameter();
        final LoginUser loginUser = toLoginUser(user);
        // 口令安全：计算口令状态（仅密码登录；超管豁免；非密码登录不置位）
        PwdStatus pwdStatus = PwdStatus.none();
        if (pwdConfig != null && pwdLogin) {
            pwdStatus = PasswordPolicyUtil.computePwdStatus(
                    user.getPassword(), user.getSalt(),
                    AdminTypeEnum.SUPER_ADMIN.getCode().equals(user.getAdminType()),
                    user.getPwdUpdateTime(), true,
                    ConstantContextHolder.getDefaultPassword(), pwdConfig);
        }
        loginUser.setMustChangePwd(pwdStatus.isMustChangePwd());
        loginUser.setPwdExpired(pwdStatus.isPwdExpired());
        loginUser.setWarnExpire(pwdStatus.getWarnExpire());
        // 登录后处理，主要用于追加扩展信息
        if(ObjectUtil.isNotEmpty(loginHandlerMap)) {
            loginHandlerMap.forEach((key, loginHandler)->{
                loginHandler.postLogin(loginUser);
            });
        }
        //loginModel.setExtra(CommonConstant.LOGIN_USER_KEY,loginUser);
        StpUtil.login(user.getId(), loginModel);
        StpUtil.getTokenSession().set(CommonConstant.LOGIN_USER_KEY,loginUser);
        SaTokenInfo tokenInfo = StpUtil.getTokenInfo();
        visLogService.saveVisLog(VisTypeEnum.LOGIN, param.getUserName(), "Y", "登录成功");
        // 登录的特殊性，需要在这里设置,方便日志模块获取
        LoginUserHolder.set(loginUser);
        // UC-0113：签发 refresh 凭证（独立 (access,refresh) 对，多设备各自独立）
        String refreshToken = refreshTokenManager.issue(tokenInfo.getTokenValue(), loginUser);
        return LoginToken.builder().userId(user.getId()).token(tokenInfo.getTokenValue()).refreshToken(refreshToken)
                .mustChangePwd(pwdStatus.isMustChangePwd())
                .pwdExpired(pwdStatus.isPwdExpired())
                .warnExpire(pwdStatus.getWarnExpire())
                .build();
    }

    /**
     * 口令安全：密码登录开关校验（关闭时仅超管/豁免账号/豁免角色可密码登录）
     */
    private void checkLoginPwdEnabled(User user, PwdConfig pwdConfig) {
        if (pwdConfig.isLoginPwdEnabled()) {
            return;
        }
        if (AdminTypeEnum.SUPER_ADMIN.getCode().equals(user.getAdminType())) {
            return;
        }
        if (pwdConfig.getLoginPwdExemptAccounts().contains(user.getUserName())) {
            return;
        }
        List<String> exemptRoles = pwdConfig.getLoginPwdExemptRoles();
        if (CollectionUtil.isNotEmpty(exemptRoles)) {
            List<String> roleCodes = getUserRoleCodes(user.getId());
            for (String roleCode : roleCodes) {
                if (exemptRoles.contains(roleCode)) {
                    return;
                }
            }
        }
        visLogService.saveVisLog(VisTypeEnum.LOGIN, user.getUserName(), "N", "登录失败，当前环境未启用密码登录");
        ServiceException.throwBiz(PwdErrEnum.LOGIN_PWD_DISABLED);
    }

    private List<String> getUserRoleCodes(Long userId) {
        List<Long> roleIds = userRoleMapper.selectRoleIdByUserId(userId);
        if (CollectionUtil.isEmpty(roleIds)) {
            return new ArrayList<>();
        }
        List<Role> roleList = roleMapper.selectList(Wrappers.lambdaQuery(Role.class).in(Role::getId, roleIds));
        if (CollectionUtil.isEmpty(roleList)) {
            return new ArrayList<>();
        }
        return roleList.stream().map(Role::getCode).filter(StrUtil::isNotEmpty).collect(Collectors.toList());
    }

    /**
     * 口令安全：临时锁定判断；锁定已过期自动解锁并清零
     */
    private boolean isTempLocked(User user) {
        Date lockTime = user.getPwdLockTime();
        if (lockTime == null) {
            return false;
        }
        if (System.currentTimeMillis() >= lockTime.getTime()) {
            clearPwdFail(user);
            return false;
        }
        return true;
    }

    /**
     * 口令安全：登录失败计数+1；非超管达到阈值触发临时锁定
     */
    private void handlePwdFail(User user, PwdConfig pwdConfig, String userName) {
        boolean isSuperAdmin = AdminTypeEnum.SUPER_ADMIN.getCode().equals(user.getAdminType());
        userMapper.update(null, Wrappers.lambdaUpdate(User.class)
                .eq(User::getId, user.getId())
                .setSql("pwd_error_count = IFNULL(pwd_error_count, 0) + 1"));
        User latest = userMapper.selectById(user.getId());
        int count = latest != null && latest.getPwdErrorCount() != null ? latest.getPwdErrorCount() : 0;
        user.setPwdErrorCount(count);
        int failLimit = pwdConfig.getFailLimit();
        if (!isSuperAdmin && failLimit > 0 && count >= failLimit) {
            Date lockTime = new Date(System.currentTimeMillis() + pwdConfig.getLockMinutes() * 60L * 1000L);
            userMapper.update(null, Wrappers.lambdaUpdate(User.class)
                    .eq(User::getId, user.getId())
                    .set(User::getPwdLockTime, lockTime)
                    .set(User::getPwdErrorCount, 0));
            user.setPwdLockTime(lockTime);
            user.setPwdErrorCount(0);
            visLogService.saveVisLog(VisTypeEnum.LOGIN, userName, "N",
                    StrUtil.format("连续登录失败{}次，账号已临时锁定{}分钟", count, pwdConfig.getLockMinutes()));
        }
    }

    /**
     * 口令安全：清零失败计数并显式置空锁定时间（updateById 忽略 null）
     */
    private void clearPwdFail(User user) {
        boolean hasCount = user.getPwdErrorCount() != null && user.getPwdErrorCount() != 0;
        boolean hasLock = user.getPwdLockTime() != null;
        if (!hasCount && !hasLock) {
            return;
        }
        userMapper.update(null, Wrappers.lambdaUpdate(User.class)
                .eq(User::getId, user.getId())
                .set(User::getPwdErrorCount, 0)
                .set(User::getPwdLockTime, null));
        user.setPwdErrorCount(0);
        user.setPwdLockTime(null);
    }

    @Override
    public void logout(String token) {
        visLogService.saveVisLog(VisTypeEnum.LOGOUT, LoginUserHolder.getUserName(), "Y", "登出成功");
        StpUtil.logoutByTokenValue(token);
        // UC-0113：登出联动失效绑定的 refresh 凭证
        refreshTokenManager.revokeByAccessToken(token);
    }

    @Override
    public LoginToken refreshToken(String refreshToken) {
        return refreshTokenManager.rotate(refreshToken);
    }

    @Override
    public LoginUser toLoginUser(User user) {
        LoginUser loginUser = new LoginUser();
        // 设置登录时间戳
        loginUser.setLoginTimestamp(System.currentTimeMillis());
        // 设置登录ip
        loginUser.setLoginIp(ServletUtil.getClientIP(HttpServletUtil.getRequest()));
        // 设置登录浏览器信息
        loginUser.setLoginBrowser(HttpServletUtil.getRequest().getHeader(CommonConstant.USER_AGENT));
        // 设置用户基本信息
        BeanUtil.copyProperties(user, loginUser);
        //设置扩展信息-当前应用编码
        String appCode = HttpServletUtil.getRequest().getHeader(CommonConstant.APP_CODE_KEY);
        if(StrUtil.isEmpty(appCode)) {
            appCode = MenuAppCodeEnum.PLATFORM.toString().toLowerCase();
        }
        loginUser.setAppCode(appCode);
        // 设置用户角色信息
        loginUser.setRoleIds(userRoleMapper.selectRoleIdByUserId(user.getId()));
        if(!loginUser.getRoleIds().isEmpty()) {
            List<Role> roleList = roleMapper.selectList(
                    Wrappers.lambdaQuery(Role.class)
                            .eq(Role::getAppCode,appCode)
                            .in(Role::getId,loginUser.getRoleIds())
                            .eq(Role::getEnabled,YesNoEnum.YES)
            );
            if(!roleList.isEmpty()){
                loginUser.setRoleNames(roleList.stream().map(Role::getName).collect(Collectors.toList()));
                loginUser.setRoleCodes(roleList.stream().map(Role::getCode).collect(Collectors.toList()));
                loginUser.setRoleIds(roleList.stream().map(Role::getId).collect(Collectors.toList()));
                loginUser.setRoleDataScopeMap(roleList.stream().filter(item->item.getDataScope()!=null).collect(Collectors.toMap(Role::getId,Role::getDataScope)));
            }

        }
        // 设置用户机构信息
        Long deptId = loginUser.getDeptId();
        if(ObjectUtil.isNotEmpty(deptId)) {
            loginUser.setDeptId(deptId);
            Dept dept = deptMapper.selectById(deptId);
            if(dept!=null) {
                loginUser.setDeptName(dept.getName());
                loginUser.setDeptCode(dept.getCode());
            }
        }
        // 设置用户岗位信息
        Long postId = loginUser.getPostId();
        if(ObjectUtil.isNotEmpty(postId)) {
            loginUser.setPostId(postId);
            Post post = postMapper.selectById(postId);
            if(post!=null) {
                loginUser.setPostName(post.getName());
                loginUser.setPostCode(post.getCode());
            }
        }
        loginUser.setSuperAdmin(AdminTypeEnum.SUPER_ADMIN.getCode().equals(user.getAdminType()));
        return loginUser;
    }

    @Override
    public LoginToken playUser(Long userId) {
        User user = userMapper.selectById(userId);
        if(user == null) {
            ServiceException.throwBiz(SysErrEnum.USER_NOT_EXIST);
        }
        // 当前登录用户
        LoginUser currentUser = LoginUserHolder.me();
        // sa-token登录
        SaLoginParameter loginModel = new SaLoginParameter();
        // 被扮演的用户
        LoginUser loginUser = toLoginUser(user);
        if(loginUser.isSuperAdmin()) {
            if(!LoginUserHolder.me().isSuperAdmin()) {
                throw new ServiceException(9999, "非超级管理员不能扮演超级管理员");
            }
        }
        // 追加扮演用户信息
        loginUser.getExt().put(CommonConstant.USER_EXT_PLAYER_TOKEN,StpUtil.getTokenValue());
        loginUser.getExt().put(CommonConstant.USER_EXT_PLAYER_USER_ID,currentUser.getId());
        loginUser.getExt().put(CommonConstant.USER_EXT_PLAYER_ACCOUNT,currentUser.getUserName());
        loginUser.getExt().put(CommonConstant.USER_EXT_IS_PLAYER,true);
        //loginModel.setExtra(CommonConstant.LOGIN_USER_KEY,loginUser);
        StpUtil.login(user.getId(), loginModel);
        StpUtil.getTokenSession().set(CommonConstant.LOGIN_USER_KEY,loginUser);
        StpUtil.switchTo(userId);
        LoginToken loginToken = LoginToken.builder().userId(userId).token(StpUtil.getTokenValue()).build();
        StpUtil.endSwitch();
        return loginToken;
    }

    @Override
    public LoginToken unPlayUser() {
        // 当前登录用户
        LoginUser currentUser = LoginUserHolder.me();
        // 获取扮演用户的userId/token
        Long userId = currentUser.getExt().getLong(CommonConstant.USER_EXT_PLAYER_USER_ID);
        String token = currentUser.getExt().getStr(CommonConstant.USER_EXT_PLAYER_TOKEN);
        // 退出当前账号
        StpUtil.logout();
        return LoginToken.builder().userId(userId).token(token).build();
    }

    @Override
    public void relThirdAccountByCode(Long userId, String code, String relType) {
        String handlerName = StrUtil.format("rel{}Handler",relType);
        RelThirdAccountHandler relThirdAccountHandler = relThirdAccountHandlerMap.get(handlerName);
        if(relThirdAccountHandler==null) {
            throw new ServiceException(10041003,"关联处理类不存在！");
        }
        Dict dict = Dict.create();
        dict.put("code",code);
        dict.put("relType",relType);
        List<RelThirdAccountModel> res = relThirdAccountHandler.relHandle(dict);
        if(res.isEmpty()) {
            throw new ServiceException(10041004, "关联第三方账号失败！");
        }
        res.forEach(item->{
            // 同一个用户thirdType唯一
            relThirdAccount(userId,item.getThirdType(),item.getThirdAccount());
        });
    }

    @Override
    public void unRelThirdAccount(Long userId, String relType) {
        String handlerName = StrUtil.format("rel{}Handler",relType);
        RelThirdAccountHandler relThirdAccountHandler = relThirdAccountHandlerMap.get(handlerName);
        if(relThirdAccountHandler==null) {
            throw new ServiceException(10041003,"关联处理类不存在！");
        }
        List<String> thirdTypeList = relThirdAccountHandler.unRelHandle(QueryParamHolder.me());
        if(CollectionUtil.isNotEmpty(thirdTypeList)) {
            relThirdAccountMapper.delete(
                    Wrappers.lambdaQuery(RelThirdAccount.class)
                            .eq(RelThirdAccount::getUserId,userId)
                            .in(RelThirdAccount::getThirdType,thirdTypeList)
            );
        }
    }

    @Override
    public void relThirdAccount(Long userId, String thirdType, String thirdAccount) {
        RelThirdAccount relThirdAccount = relThirdAccountMapper.selectOne(
                Wrappers.lambdaQuery(RelThirdAccount.class)
                        .eq(RelThirdAccount::getUserId,userId)
                        .eq(RelThirdAccount::getThirdType,thirdType)
        );
        if(relThirdAccount == null) {
            relThirdAccount = new RelThirdAccount();
            relThirdAccount.setThirdType(thirdType);
            relThirdAccount.setThirdAccount(thirdAccount);
            relThirdAccount.setUserId(userId);
            relThirdAccountMapper.insert(relThirdAccount);
        } else {
            // 已存在，且不相等，则更新
            if(!ObjectUtil.equals(thirdAccount,relThirdAccount.getThirdAccount())) {
                RelThirdAccount up = new RelThirdAccount();
                up.setId(relThirdAccount.getId());
                up.setThirdAccount(thirdAccount);
                relThirdAccountMapper.updateById(relThirdAccount);
            }
        }
    }

    @Override
    public List<String> getPermissionList(Object loginId, String loginType) {
        LoginUser loginUser = LoginUserHolder.me();
        List<String> perms = new ArrayList<>();
        // 设置用户权限信息
        if(AdminTypeEnum.SUPER_ADMIN.getCode().equals(loginUser.getAdminType())) {
            // 超级管理员只需要返回admin标识
            perms.add(CommonConstant.SUPER_ADMIN_PERM_FLAG);
        } else {
            RbacService rbacService = SpringUtil.getBean(RbacService.class);
            perms.addAll(rbacService.getPermInCache(loginUser.getRoleIds(),loginUser.getAppCode()));
        }
        return perms;
    }

    @Override
    public List<String> getRoleList(Object loginId, String loginType) {
        LoginUser loginUser = LoginUserHolder.me();
        if(CollectionUtil.isEmpty(loginUser.getRoleCodes())) return new ArrayList<>();
        return loginUser.getRoleCodes().stream().map(roleCode->Convert.toStr(roleCode)).collect(Collectors.toList());
    }

    /**
     * SM2 解密，失败返回 null（不做强校验，后续还有用户名密码校验兜底）
     */
    private static String sm2Decrypt(String cipherText) {
        try {
            SM2 sm2 = SmUtil.sm2(ConstantContextHolder.getSm2PrivateKey(), ConstantContextHolder.getSm2PublicKey());
            byte[] cipher = SecureUtil.decode(cipherText);
            try {
                // 前端 sm-crypto 的 C1 是 64 字节裸坐标，而 hutool 以首字节 02/03/04 判断是否补 04，
                // 裸坐标首字节恰好命中时会漏补导致整体错位，故这里无条件补 04
                return StrUtil.utf8Str(sm2.decrypt(prepend04(cipher), KeyType.PrivateKey));
            } catch (Exception e1) {
                // 兼容已带 SEC1 前缀的密文
                return StrUtil.utf8Str(sm2.decrypt(cipher, KeyType.PrivateKey));
            }
        } catch (Exception e) {
            log.warn("SM2 解密失败，保留原始密码进行后续校验", e);
            return null;
        }
    }

    private static byte[] prepend04(byte[] data) {
        byte[] result = new byte[data.length + 1];
        result[0] = 0x04;
        System.arraycopy(data, 0, result, 1, data.length);
        return result;
    }
}
