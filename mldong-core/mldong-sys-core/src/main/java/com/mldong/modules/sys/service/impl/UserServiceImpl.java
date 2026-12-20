package com.mldong.modules.sys.service.impl;

import cn.dev33.satoken.session.SaSession;
import cn.dev33.satoken.session.SaTerminalInfo;
import cn.dev33.satoken.stp.StpUtil;
import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.convert.Convert;
import cn.hutool.core.date.DateField;
import cn.hutool.core.date.DateUtil;
import cn.hutool.core.lang.Dict;
import cn.hutool.core.util.ObjectUtil;
import cn.hutool.core.util.RandomUtil;
import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.mldong.auth.LoginHandler;
import com.mldong.auth.LoginUser;
import com.mldong.auth.RefreshTokenManager;
import com.mldong.auth.err.AuthErrEnum;
import com.mldong.base.CommonPage;
import com.mldong.base.IRowHandler;
import com.mldong.base.LabelValueVO;
import com.mldong.base.YesNoEnum;
import com.mldong.consts.CommonConstant;
import com.mldong.context.constant.ConstantContextHolder;
import com.mldong.exception.ServiceException;
import com.mldong.home.HomePathUtil;
import com.mldong.modules.sys.dto.UserPageParam;
import com.mldong.modules.sys.dto.UserParam;
import com.mldong.modules.sys.entity.Dept;
import com.mldong.modules.sys.entity.User;
import com.mldong.modules.sys.entity.UserPwdHistory;
import com.mldong.modules.sys.entity.UserRole;
import com.mldong.modules.sys.enums.AdminTypeEnum;
import com.mldong.modules.sys.enums.SexEnum;
import com.mldong.modules.sys.enums.err.SysErrEnum;
import com.mldong.modules.sys.mapper.UserMapper;
import com.mldong.modules.sys.mapper.UserPwdHistoryMapper;
import com.mldong.modules.sys.service.DeptService;
import com.mldong.modules.sys.service.PostService;
import com.mldong.modules.sys.service.UserRoleService;
import com.mldong.modules.sys.service.UserService;
import com.mldong.modules.sys.vo.*;
import com.mldong.pwd.PasswordPolicyUtil;
import com.mldong.pwd.PwdConfig;
import com.mldong.pwd.PwdErrEnum;
import com.mldong.pwd.PwdPolicyProperties;
import com.mldong.tree.IRecursionTree;
import com.mldong.tree.TreeTool;
import com.mldong.util.JsonTool;
import com.mldong.util.LowCodeServiceUtil;
import com.mldong.util.UrlWrapUtil;
import com.mldong.web.LoginUserHolder;
import lombok.RequiredArgsConstructor;
import org.dromara.hutool.crypto.SecureUtil;
import org.dromara.hutool.json.JSONUtil;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * <p>
 * 用户 服务实现类
 * </p>
 *
 * @author mldong
 * @since 2023-09-20
 */
@Service
@RequiredArgsConstructor
public class UserServiceImpl extends ServiceImpl<UserMapper, User> implements UserService {
    private final DeptService deptService;
    private final PostService postService;
    private final UserRoleService userRoleService;
    private final Map<String, LoginHandler> loginHandlerMap;
    private final RefreshTokenManager refreshTokenManager;
    private final UserPwdHistoryMapper userPwdHistoryMapper;
    private final PwdPolicyProperties pwdPolicyProperties;
    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean save(UserParam param) {
        param.setAdminType(AdminTypeEnum.COMMON_ADMIN.getCode());
        User user = createBaseUser(param, true);
        return ObjectUtil.isNotNull(user);
    }

    @Override
    public boolean update(UserParam param) {
        LowCodeServiceUtil.checkUnique(baseMapper,"userName",param.getUserName(),param.getId(),"用户名已存在，请检查userName参数");
        LowCodeServiceUtil.checkUnique(baseMapper,"mobilePhone",param.getMobilePhone(),param.getId(),"手机号已存在，请检查mobilePhone参数");
        User user = new User();
        BeanUtils.copyProperties(param,user,"password","salt","adminType");
        boolean success = LowCodeServiceUtil.updateById(baseMapper,user,
                CollectionUtil.newArrayList("deptId","deptId"),
                true);
        if(success){
            grantRole(param.getId(),param.getRoleIdList());
        }
        if(success && YesNoEnum.YES.getCode().equals(param.getIsLocked())) {
            // 如果用户锁定，则将用户T下线
            StpUtil.kickout(param.getId());
        }
        return success;
    }

    @Override
    public CommonPage<UserVO> page(UserPageParam param) {
        IPage<UserVO> page = param.buildMpPage();
        QueryWrapper queryWrapper = param.buildQueryWrapper();
        if(ObjectUtil.equals(YesNoEnum.YES,param.getOnlyCommonAdmin())) {
            // 仅查询普通管理员
            queryWrapper.eq("t.admin_type",AdminTypeEnum.COMMON_ADMIN);
        } else {
            // 超级管理员不可见
            queryWrapper.ne("t.admin_type",AdminTypeEnum.SUPER_ADMIN);
        }
        // 指定用户
        if(CollectionUtil.isNotEmpty(param.getInUserIdList())){
            queryWrapper.in("t.id", param.getInUserIdList());
        }
        // 排除指定用户
        if(CollectionUtil.isNotEmpty(param.getNotInUserIdList())){
            queryWrapper.notIn("t.id", param.getNotInUserIdList());
        }
        queryWrapper.eq("t.is_deleted",YesNoEnum.NO);
        // 关键字搜索
        if(StrUtil.isNotEmpty(param.getKeywords())) {
            String keyWord = "%"+param.getKeywords()+"%";
            String applySql = "(t.real_name like {0} or t.user_name like {0})";
            queryWrapper.apply(applySql, keyWord);
        }
        if(StrUtil.isEmpty(param.getOrderBy())){
            // 排序规则：部门->岗位->用户名->指定用户排序(目前用户表没有sort)字段，暂时不实现
            queryWrapper.orderByAsc("d.sort");
            queryWrapper.orderByAsc("p.sort");
            queryWrapper.orderByAsc("t.user_name");
            // queryWrapper.orderByAsc("t.sort");
        }
        List<UserVO> list = baseMapper.selectCustom(page, queryWrapper);
        page.setRecords(list);
        return CommonPage.toPage(page, new IRowHandler<UserVO>() {
            @Override
            public void handle(UserVO vo) {
                vo.setRoleIds(CollectionUtil.join(userRoleService.getRoleIdsByUserId(vo.getId()),","));
                if(ObjectUtil.isEmpty(vo.getRoleIds())){
                    vo.setRoleIds(null);
                }
            }
        });
    }
    @Override
    public UserVO findById(Long id) {
        UserVO vo = baseMapper.findById(id);
        if(vo!=null) {
            if(vo.getDeptId()!=null) {
                DeptVO deptVO = deptService.getInCache(vo.getDeptId());
                if (deptVO!=null){
                    vo.setDeptName(deptVO.getName());
                    vo.setDeptCode(deptVO.getCode());
                }
            }
            if(vo.getPostId()!=null) {
                PostVO postVO = postService.getInCache(vo.getPostId());
                if (postVO!=null){
                    vo.setPostName(postVO.getName());
                    vo.setPostCode(postVO.getCode());
                }
            }
            // 获取角色id
            vo.setRoleIds(CollectionUtil.join(userRoleService.getRoleIdsByUserId(vo.getId()),","));
            if(ObjectUtil.isEmpty(vo.getRoleIds())){
                vo.setRoleIds(null);
            }
        }
        return vo;
    }

    /**
     * 批量删除（超管保护，覆盖 MP IService 默认实现）
     * 对齐 laravel UserService.remove / 契约 UC-0205：超级管理员不可删除。
     *
     * @param idList 用户 id 集合
     * @return 是否删除成功
     */
    @Override
    public boolean removeBatchByIds(Collection<?> idList) {
        if (CollectionUtil.isNotEmpty(idList)) {
            List<Long> ids = idList.stream().map(id -> Long.valueOf(id.toString())).collect(Collectors.toList());
            List<String> superAdminNames = baseMapper.selectList(
                            Wrappers.lambdaQuery(User.class)
                                    .in(User::getId, ids)
                                    .eq(User::getAdminType, AdminTypeEnum.SUPER_ADMIN.getCode())
                                    .eq(User::getIsDeleted, YesNoEnum.NO.getCode()))
                    .stream().map(User::getUserName).collect(Collectors.toList());
            if (CollectionUtil.isNotEmpty(superAdminNames)) {
                throw new ServiceException(99999999, "超级管理员不能被删除：" + String.join(", ", superAdminNames));
            }
        }
        return super.removeBatchByIds(idList);
    }

    /**
     * 重置用户密码
     * @param ids
     * @return
     */
    @Override
    public boolean resetPwd(List<Long> ids) {
        List<User> userList = baseMapper.selectList(Wrappers.lambdaQuery(User.class).in(User::getId,ids));
        userList.stream().filter(item->{
            // 超级管理员不允许重置密码
            return !AdminTypeEnum.SUPER_ADMIN.getCode().equals(item.getAdminType());
        }).forEach(item->{
            User user = new User();
            user.setSalt(RandomUtil.randomString(8));
            String md5Password = SecureUtil.md5(ConstantContextHolder.getDefaultPassword() +user.getSalt());
            user.setPassword(md5Password);
            user.setId(item.getId());
            super.updateById(user);
            // 口令安全：重置为默认密码，置空改密时间（下次登录走强制改密），清零失败计数与锁定时间（显式置空）
            this.lambdaUpdate().eq(User::getId, item.getId())
                    .set(User::getPwdUpdateTime, null)
                    .set(User::getPwdErrorCount, 0)
                    .set(User::getPwdLockTime, null)
                    .update();
        });
        return true;
    }

    /**
     * 用户下拉列表
     * @param param
     * @return
     */
    @Override
    public List<LabelValueVO> select(UserPageParam param) {
        return LowCodeServiceUtil.select(baseMapper, param, "realName", "id", new LowCodeServiceUtil.MConsumer<QueryWrapper<User>>() {
            @Override
            public boolean has() {
                return ObjectUtil.equal(param.getIncludeType(),1) || StrUtil.isNotEmpty(param.getKeywords());
            }

            @Override
            public void accept(QueryWrapper<User> userQueryWrapper) {
                // 超级管理员不可见
                if(ObjectUtil.equal(param.getIncludeType(),1)) {
                    if(ObjectUtil.equals(YesNoEnum.YES,param.getOnlyCommonAdmin())) {
                        // 仅查询普通管理员
                        userQueryWrapper.eq("admin_type",AdminTypeEnum.COMMON_ADMIN);
                    } else {
                        // 超级管理员不可见
                        userQueryWrapper.ne("admin_type",AdminTypeEnum.SUPER_ADMIN);
                    }
                }
                if(StrUtil.isNotEmpty(param.getKeywords())){
                    userQueryWrapper.like("real_name",param.getKeywords());
                }
            }
        });
    }

    /**
     * 修改个人信息
     * @param param
     * @return
     */
    @Override
    public boolean updateInfo(UserParam param) {
        param.setPassword(null);
        param.setSalt(null);
        param.setAdminType(null);
        param.setAdminType(null);
        if(StrUtil.isNotEmpty(param.getUserName())){
            LowCodeServiceUtil.checkUnique(baseMapper,"userName",param.getUserName(),param.getId(),"用户名已存在，请检查userName参数");
        }
        if(StrUtil.isNotEmpty(param.getMobilePhone())){
            LowCodeServiceUtil.checkUnique(baseMapper,"mobilePhone",param.getMobilePhone(),param.getId(),"手机号已存在，请检查mobilePhone参数");
        }
        User user = new User();
        BeanUtil.copyProperties(param, user);
        user.setId(Convert.toLong(StpUtil.getLoginId()));
        return this.updateById(user);
    }

    /**
     * 获取用户个人信息
     * @return
     */
    @Override
    public LoginUser info() {
        LoginUser loginUser = LoginUserHolder.me();
        if(loginUser==null){
            ServiceException.throwBiz(AuthErrEnum.TOKEN_NOT_EXIST);
        }
        // 登录后追加的扩展信息，在这里实时查询（因jwt不方便更新，所以放在这里查询出来后再追加）
        if(ObjectUtil.isNotEmpty(loginHandlerMap)) {
            loginHandlerMap.forEach((key, loginHandler)->{
                loginHandler.postLogin(loginUser);
            });
        }
        loginUser.setLastLoginTime(new Date(loginUser.getLoginTimestamp()));
        UserVO user = findById(loginUser.getId());
        if (user == null) {
            // 硬删用户后会话仍可能存活：按未登录返回，避免后续 NPE 出 99999999
            ServiceException.throwBiz(AuthErrEnum.TOKEN_NOT_EXIST);
        }
        BeanUtil.copyProperties(user, loginUser,"roleIds");
        loginUser.setAvatar(UrlWrapUtil.wrap(user.getAvatar()));
        // 登录默认首页：按 HOME_PATH_CONFIG 规则（用户 > 岗位 > 部门 > 角色）派生
        String homePathConfig = ConstantContextHolder.getSysConfig(HomePathUtil.CONFIG_CODE, String.class, false);
        String homePath = HomePathUtil.resolve(
                loginUser.getUserName(), loginUser.getRoleCodes(), loginUser.getDeptCode(), loginUser.getPostCode(), homePathConfig);
        loginUser.setHomePath(homePath.isEmpty() ? null : homePath);
        return loginUser;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updatePwd(UserParam param) {
        // 新密码与原密码相同
        if(ObjectUtil.equals(param.getPassword(),param.getNewPassword())) {
            ServiceException.throwBiz(SysErrEnum.USER_PWD_REPEAT);
        }
        User user = baseMapper.selectById(param.getId());
        if(ObjectUtil.isNull(user)) {
            ServiceException.throwBiz(SysErrEnum.USER_NOT_EXIST);
        }
        // 旧密码正常，才能修改
        if(!user.getPassword().equals(SecureUtil.md5(param.getPassword()+user.getSalt()))) {
            ServiceException.throwBiz(SysErrEnum.PWS_ERROR);
        }
        PwdConfig pwdConfig = pwdPolicyProperties.getActiveConfig();
        if (pwdConfig != null) {
            // 口令安全：新密码强度校验（全员含超管）
            if (pwdConfig.isStrengthEnabled()) {
                PasswordPolicyUtil.checkStrength(param.getNewPassword(), user.getUserName(), pwdConfig);
            }
            // 口令安全：禁止设置密码为系统默认密码（不受强度开关控制）
            if (StrUtil.equals(param.getNewPassword(), ConstantContextHolder.getDefaultPassword())) {
                ServiceException.throwBiz(PwdErrEnum.PWD_WEAK.getCode(), "密码不能设置为系统默认密码");
            }
            // 口令安全：新密码不得与当前密码及前N次历史密码相同
            if (pwdConfig.getHistoryCount() > 0) {
                checkPwdHistory(user, param.getNewPassword(), pwdConfig);
            }
        }
        // 修复 salt 轮换缺陷：改用新 salt 加密并一并落库
        String newSalt = RandomUtil.randomString(8);
        String md5Password = SecureUtil.md5(param.getNewPassword()+newSalt);
        User up = new User();
        up.setId(user.getId());
        up.setPassword(md5Password);
        up.setSalt(newSalt);
        up.setPwdUpdateTime(new Date());
        up.setPwdErrorCount(0);
        boolean success = super.updateById(up);
        // 显式置空锁定时间（updateById 忽略 null）
        this.lambdaUpdate().eq(User::getId, user.getId())
                .set(User::getPwdLockTime, null)
                .update();
        // 口令安全：旧密码入历史，滚动清理超出保留条数
        if (pwdConfig != null && pwdConfig.getHistoryCount() > 0) {
            savePwdHistory(user, pwdConfig.getHistoryCount());
        }
        // 口令安全：清除登录态中的强制改密/过期标记
        clearLoginUserPwdFlag();
        return success;
    }

    /**
     * 口令安全：新密码与当前密码及历史密码比对，命中则拒绝
     */
    private void checkPwdHistory(User user, String newPassword, PwdConfig pwdConfig) {
        if (user.getPassword().equals(SecureUtil.md5(newPassword + user.getSalt()))) {
            ServiceException.throwBiz(PwdErrEnum.PWD_IN_HISTORY);
        }
        int historyCount = pwdConfig.getHistoryCount();
        List<UserPwdHistory> historyList = userPwdHistoryMapper.selectList(
                Wrappers.lambdaQuery(UserPwdHistory.class)
                        .eq(UserPwdHistory::getUserId, user.getId())
                        .orderByDesc(UserPwdHistory::getId)
                        .last(StrUtil.format("limit {}", historyCount))
        );
        for (UserPwdHistory history : historyList) {
            // 每条历史有独立的salt，分别比对
            if (history.getPassword().equals(SecureUtil.md5(newPassword + history.getSalt()))) {
                ServiceException.throwBiz(PwdErrEnum.PWD_IN_HISTORY);
            }
        }
    }

    /**
     * 口令安全：旧密码入历史，每用户仅保留最近N条（滚动清理）
     */
    private void savePwdHistory(User user, int historyCount) {
        UserPwdHistory history = new UserPwdHistory();
        history.setUserId(user.getId());
        history.setPassword(user.getPassword());
        history.setSalt(user.getSalt());
        userPwdHistoryMapper.insert(history);
        List<UserPwdHistory> historyList = userPwdHistoryMapper.selectList(
                Wrappers.lambdaQuery(UserPwdHistory.class)
                        .eq(UserPwdHistory::getUserId, user.getId())
                        .orderByDesc(UserPwdHistory::getId)
        );
        if (historyList.size() > historyCount) {
            List<Long> removeIdList = historyList.stream().skip(historyCount).map(UserPwdHistory::getId).collect(Collectors.toList());
            if (CollectionUtil.isNotEmpty(removeIdList)) {
                userPwdHistoryMapper.delete(
                        Wrappers.lambdaQuery(UserPwdHistory.class)
                                .eq(UserPwdHistory::getUserId, user.getId())
                                .in(UserPwdHistory::getId, removeIdList)
                );
            }
        }
    }

    /**
     * 口令安全：清除当前登录态中的强制改密/过期标记（改密成功后解除业务接口拦截）
     */
    private void clearLoginUserPwdFlag() {
        try {
            LoginUser current = LoginUserHolder.me();
            if (current != null) {
                current.setMustChangePwd(false);
                current.setPwdExpired(false);
                current.setWarnExpire(null);
            }
            if (StpUtil.isLogin()) {
                Object object = StpUtil.getTokenSession().get(CommonConstant.LOGIN_USER_KEY);
                if (object instanceof LoginUser) {
                    LoginUser loginUser = (LoginUser) object;
                    loginUser.setMustChangePwd(false);
                    loginUser.setPwdExpired(false);
                    loginUser.setWarnExpire(null);
                    StpUtil.getTokenSession().set(CommonConstant.LOGIN_USER_KEY, loginUser);
                }
            }
        } catch (Exception ignored) {
        }
    }

    @Override
    public void updateAvatar(UserParam param) {
        User upUser = new User();
        upUser.setId(LoginUserHolder.getUserId());
        upUser.setAvatar(param.getAvatar());
        baseMapper.updateById(upUser);
    }

    @Override
    public boolean locked(List<Long> ids) {
        List<User> userList = baseMapper.selectList(Wrappers.lambdaQuery(User.class).in(User::getId,ids));
        userList.stream().filter(item->{
            // 超级管理员不允许锁定
            return !AdminTypeEnum.SUPER_ADMIN.equals(item.getAdminType());
        }).forEach(item->{
            User user = new User();
            user.setIsLocked(YesNoEnum.YES.getCode());
            user.setId(item.getId());
            super.updateById(user);
            // 要T下线
            kickoutByLoginId(item.getId());
        });
        return true;
    }

    @Override
    public boolean unLocked(List<Long> ids) {
        List<User> userList = baseMapper.selectList(Wrappers.lambdaQuery(User.class).in(User::getId,ids));
        userList.stream().filter(item->{
            // 超级管理员不允许锁定
            return !AdminTypeEnum.SUPER_ADMIN.equals(item.getAdminType());
        }).forEach(item->{
            User user = new User();
            user.setIsLocked(YesNoEnum.NO.getCode());
            user.setPwdErrorCount(0);
            user.setId(item.getId());
            super.updateById(user);
            // 口令安全：显式清空失败锁定时间（updateById 忽略 null）
            this.lambdaUpdate().eq(User::getId, item.getId())
                    .set(User::getPwdLockTime, null)
                    .update();
        });
        return true;
    }

    @Override
    public User getByPhone(String phone) {
        List<User> userList = baseMapper.selectList(
                Wrappers.lambdaQuery(User.class)
                        .eq(User::getMobilePhone,phone)
                        .eq(User::getIsLocked, YesNoEnum.NO)
        );
        if(CollectionUtil.isNotEmpty(userList)) {
            return userList.get(0);
        }
        return null;
    }

    @Override
    public User createUserByPhone(String phone) {
        return createUserByPhone(phone, AdminTypeEnum.COMMON_ADMIN.getCode(), null);
    }

    @Override
    public User createUserByPhone(String phone, Integer adminType, String remark) {
        UserParam param = new UserParam();
        param.setMobilePhone(phone);
        param.setUserName(phone);
        param.setPassword(ConstantContextHolder.getDefaultPassword());
        param.setRealName(phone);
        param.setSex(SexEnum.UN_KNOW.getCode());
        param.setAdminType(adminType);
        User user = createBaseUser(param, true);
        return user;
    }

    @Override
    public List<DeptUserTreeVO> getDeptUserTree() {
        List<Dept> deptList = deptService.list();
        List<Dept> deptTree = TreeTool.listToTree(deptList,0L,Dept.class);
        List<DeptUserTreeVO> res = new ArrayList<>();
        TreeTool.recursion(deptTree, new IRecursionTree<Dept, List<DeptUserTreeVO>>() {
            @Override
            public void rowHandleBefore(Dept dept, List<DeptUserTreeVO> res) {
                    DeptUserTreeVO vo = new DeptUserTreeVO();
                    vo.setLabel(dept.getName());
                    vo.setValue(dept.getId());
                    vo.setNodeType("1");
                    // 部门不可选择
                    vo.setDisabled(true);
                    vo.setExt(Dict.create());
                    // 追加部门用户
                    vo.setChildren(listByDeptId(dept.getId()).stream().map(user->{
                        DeptUserTreeVO uVo = new DeptUserTreeVO();
                        uVo.setLabel(user.getRealName());
                        uVo.setValue(user.getId());
                        uVo.setNodeType("2");
                        // 超级管理员不可选择
                        // uVo.setDisabled(AdminTypeEnum.SUPER_ADMIN.getCode().equals(user.getAdminType()));
                        uVo.setExt(Dict.create());
                        return uVo;
                    }).collect(Collectors.toList()));
                    res.add(vo);

            }

            @Override
            public void rowHandleAfter(Dept dept, List<DeptUserTreeVO> res) {

            }
        },res);
        return res;
    }

    @Override
    public List<User> listByDeptId(Long deptId) {
        return baseMapper.selectList(Wrappers.lambdaQuery(User.class).eq(User::getDeptId,deptId));
    }

    @Override
    public void grantRole(Long userId, List<Long> roleIds) {
        if(roleIds == null) return;
        // 删除用户所有角色关系
        userRoleService.remove(Wrappers.lambdaQuery(UserRole.class).eq(UserRole::getUserId,userId));
        if(CollectionUtil.isEmpty(roleIds)) return;
        List<UserRole> userRoleList = roleIds.stream().map(roleId->{
            UserRole userRole = new UserRole();
            userRole.setRoleId(roleId);
            userRole.setUserId(userId);
            return userRole;
        }).collect(Collectors.toList());
        // 重新插入关系
        userRoleService.saveBatch(userRoleList);
    }

    @Override
    public List<OnlineUserVO> onlineUserList(UserPageParam param) {
        Long userId = LoginUserHolder.getUserId();
        List<OnlineUserVO> res = new ArrayList<>();
        // [T012] UC-0210 keywords 修复：searchSessionId 第 4 参是 sortType（非 isLoginId），
        // 其语义是对「会话键(=数字 loginId 串)」做子串扫描，用户名/姓名永远 0 条。
        // 改为：取全部会话 + sys_user 多字段（用户名/姓名 LIKE、纯数字时账户ID 精确）解析过滤。
        String keywords = Convert.toStr(param.getKeywords(), "");
        Set<Long> kwUserIds = null;
        if (StrUtil.isNotBlank(keywords)) {
            List<User> matchedUsers;
            if (StrUtil.isNumeric(keywords)) {
                matchedUsers = baseMapper.selectList(Wrappers.lambdaQuery(User.class)
                        .like(User::getUserName, keywords)
                        .or().like(User::getRealName, keywords)
                        .or().eq(User::getId, Convert.toLong(keywords)));
            } else {
                matchedUsers = baseMapper.selectList(Wrappers.lambdaQuery(User.class)
                        .like(User::getUserName, keywords)
                        .or().like(User::getRealName, keywords));
            }
            kwUserIds = matchedUsers.stream().map(User::getId).collect(Collectors.toSet());
        }
        List<String> sessionIdList = new ArrayList<>();
        for (String sessionId : StpUtil.searchSessionId("", 0, -1, false)) {
            if (kwUserIds == null) {
                sessionIdList.add(sessionId);
            } else {
                SaSession kwSession = StpUtil.getSessionBySessionId(sessionId);
                if (kwSession != null && kwUserIds.contains(Convert.toLong(kwSession.getLoginId()))) {
                    sessionIdList.add(sessionId);
                }
            }
        }
        for (String sessionId: sessionIdList) {
            SaSession session = StpUtil.getSessionBySessionId(sessionId);
            OnlineUserVO item = new OnlineUserVO();
            item.setId(Convert.toLong(session.getLoginId()));
            item.setTimeout(StpUtil.getSessionTimeout());
            item.setIsCurrentUser(ObjectUtil.equals(Convert.toStr(session.getLoginId()), Convert.toStr(StpUtil.getLoginId())));
            item.setLoginTime(DateUtil.date(session.getCreateTime()));
            item.setExpireTime(DateUtil.date().offset(DateField.SECOND,Convert.toInt(item.getTimeout())));
            List<SaTerminalInfo> tokenSignList = session.getTerminalList();
            CollectionUtil.reverse(tokenSignList);
            // 创建集合
            List<OnlineUserVO> loginUserList = new ArrayList<>();
            tokenSignList.forEach(tokenSign -> {
                try{
                    Object jsonObj = StpUtil.getTokenSessionByToken(tokenSign.getTokenValue()).get(CommonConstant.LOGIN_USER_KEY);
                    if(jsonObj == null){
                        jsonObj = StpUtil.getExtra(tokenSign.getTokenValue(),CommonConstant.LOGIN_USER_KEY);
                    }
                    OnlineUserVO onlineUser = JsonTool.fromJson(JSONUtil.toJsonStr(jsonObj),OnlineUserVO.class);
                    item.setUserName(onlineUser.getUserName());
                    item.setRealName(onlineUser.getRealName());
                    item.setSuperAdmin(onlineUser.isSuperAdmin());
                    if(onlineUser.getLoginTimestamp()!=null) {
                        onlineUser.setLoginTime(new Date(onlineUser.getLoginTimestamp()));
                    }
                    if(!onlineUser.isSuperAdmin() || ObjectUtil.equals(userId.toString(),onlineUser.getId().toString())) {
                        // 超级管理员不能暴露token值
                        onlineUser.setTokenValue(tokenSign.getTokenValue());
                    } else {
                        onlineUser.setTokenValue("-");
                    }
                    onlineUser.setExpireTime(DateUtil.date().offset(DateField.SECOND,Convert.toInt(item.getTimeout())));
                    onlineUser.setDevice(tokenSign.getDeviceId());
                    onlineUser.setIsCurrentUser(tokenSign.getTokenValue().equals(StpUtil.getTokenValue()));
                    loginUserList.add(onlineUser);
                } catch (Exception ignored){}
            });
            item.setTokenList(loginUserList);
            if(!loginUserList.isEmpty()){
                res.add(item);
            }
        }
        return res;
    }

    @Override
    public List<OnlineUserVO> onlineDevice(Long userId) {
        UserPageParam param = new UserPageParam();
        param.setKeywords(StrUtil.toString(userId));
        List<OnlineUserVO> list = onlineUserList(param);
        List<OnlineUserVO> res = new ArrayList<>();
        if(!list.isEmpty()){
            res.addAll(list.get(0).getTokenList());
        }
        return res;
    }

    @Override
    public void logoutByTokenValue(String tokenValue) {
        StpUtil.logoutByTokenValue(tokenValue);
        // UC-0113：联动失效绑定的 refresh 凭证
        refreshTokenManager.revokeByAccessToken(tokenValue);
    }

    @Override
    public void kickoutByTokenValue(String tokenValue) {
        StpUtil.kickoutByTokenValue(tokenValue);
        // UC-0113：联动失效绑定的 refresh 凭证
        refreshTokenManager.revokeByAccessToken(tokenValue);
    }

    @Override
    public void logoutByLoginId(Long loginId) {
        // UC-0113：先按 token 列表联动失效 refresh 凭证（须在会话销毁前取列表）
        refreshTokenManager.revokeByLoginId(loginId);
        StpUtil.logout(loginId);
    }

    @Override
    public void kickoutByLoginId(Long loginId) {
        // UC-0113：先按 token 列表联动失效 refresh 凭证（须在会话销毁前取列表）
        refreshTokenManager.revokeByLoginId(loginId);
        StpUtil.kickout(loginId);
    }

    @Override
    public User createBaseUser(UserParam param, boolean isThrowExp) {
        param.setId(null);
        if(isThrowExp) {
            LowCodeServiceUtil.checkUnique(baseMapper,"userName",param.getUserName(),null,"用户名已存在，请检查userName参数");
            LowCodeServiceUtil.checkUnique(baseMapper,"mobilePhone",param.getMobilePhone(),null,"手机号已存在，请检查mobilePhone参数");
        } else {
            try {
                LowCodeServiceUtil.checkUnique(baseMapper,"userName",param.getUserName(),null,"用户名已存在，请检查userName参数");
                LowCodeServiceUtil.checkUnique(baseMapper,"mobilePhone",param.getMobilePhone(),null,"手机号已存在，请检查mobilePhone参数");
            } catch (Exception e) {
                return null;
            }
        }
        User user = new User();
        BeanUtils.copyProperties(param,user);
        // 契约 UC-0202：mobilePhone 可选；sys_user.mobile_phone NOT NULL 无默认值，
        // 省略时落库兜底空串（对齐 salvo/laravel 的通过写法，避免改 DB 结构）
        if(StrUtil.isEmpty(user.getMobilePhone())) {
            user.setMobilePhone("");
        }
        if(ObjectUtil.isEmpty(param.getPassword())) {
            param.setPassword(ConstantContextHolder.getDefaultPassword());
        }
        user.setSalt(RandomUtil.randomString(8));
        String md5Password = SecureUtil.md5(param.getPassword()+user.getSalt());
        user.setPassword(md5Password);
        // 口令安全：初始化改密时间（登录后按有效期计算）
        user.setPwdUpdateTime(new Date());
        if(user.getAdminType() == null) {
            user.setAdminType(AdminTypeEnum.COMMON_ADMIN.getCode());
        }
        boolean success = super.save(user);
        if(success) {
            param.setId(user.getId());
            if(CollectionUtil.isNotEmpty(param.getRoleIdList())){
                grantRole(user.getId(),param.getRoleIdList());
            }
        }
        return user;
    }
}
