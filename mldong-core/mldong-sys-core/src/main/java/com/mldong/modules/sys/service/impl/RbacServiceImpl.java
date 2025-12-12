package com.mldong.modules.sys.service.impl;


import cn.dev33.satoken.stp.StpUtil;
import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.date.DateUnit;
import cn.hutool.core.thread.ThreadUtil;
import cn.hutool.core.util.ObjectUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.toolkit.SqlHelper;
import com.mldong.auth.RolePermCode;
import com.mldong.auth.RolePermCodeCache;
import com.mldong.base.CommonPage;
import com.mldong.modules.sys.dto.RoleMenuPageParam;
import com.mldong.modules.sys.dto.RoleMenuParam;
import com.mldong.modules.sys.dto.UserPageParam;
import com.mldong.modules.sys.dto.UserRoleParam;
import com.mldong.modules.sys.entity.Menu;
import com.mldong.modules.sys.entity.Role;
import com.mldong.modules.sys.entity.RoleMenu;
import com.mldong.modules.sys.entity.UserRole;
import com.mldong.modules.sys.enums.MenuAppCodeEnum;
import com.mldong.modules.sys.mapper.MenuMapper;
import com.mldong.modules.sys.mapper.RoleMapper;
import com.mldong.modules.sys.mapper.RoleMenuMapper;
import com.mldong.modules.sys.mapper.UserRoleMapper;
import com.mldong.modules.sys.service.RbacService;
import com.mldong.modules.sys.service.UserService;
import com.mldong.modules.sys.vo.MenuVO;
import com.mldong.modules.sys.vo.UserVO;
import com.mldong.web.LoginUserHolder;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.dromara.hutool.extra.spring.SpringUtil;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class RbacServiceImpl implements RbacService {

    private final RoleMenuMapper roleMenuMapper;
    private final MenuMapper menuMapper;
    private final UserRoleMapper userRoleMapper;
    private final RoleMapper roleMapper;
    private final RolePermCodeCache rolePermCodeCache;
    /**
     * 添加r_角色菜单关系
     * @param param
     * @return
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean saveRoleMenu(List<RoleMenuParam> param) {
        if(CollectionUtil.isEmpty(param)) return true;
        Long roleId = param.get(0).getRoleId();

        // 删除缓存
        Arrays.stream(MenuAppCodeEnum.values()).forEach(item->{
            rolePermCodeCache.remove(roleId,item.toString().toLowerCase());
        });

        List<String> currentUserMenuIds = this.getMenuIdsByUserId(LoginUserHolder.getUserId());
        boolean isSuperAdmin = LoginUserHolder.me().isSuperAdmin();

        // 获取角色当前已有的菜单权限
        List<Long> existingMenuIds = this.roleMenuIds(roleId);

        // 删除现有角色菜单关系
        roleMenuMapper.delete(Wrappers.lambdaQuery(RoleMenu.class).eq(RoleMenu::getRoleId, roleId));

        // 分离处理：用户有权操作的菜单 vs 用户无权操作的菜单
        List<RoleMenuParam> authorizedMenus = new ArrayList<>();
        List<Long> unauthorizedExistingMenuIds = new ArrayList<>();

        // 分类处理提交的菜单
        param.stream().filter(item->{
            return ObjectUtil.isNotNull(item.getMenuId()) && ObjectUtil.isNotNull(item.getRoleId());
        }).forEach(item->{
            // 超级管理员或用户有权限的菜单
            if(isSuperAdmin || currentUserMenuIds.contains(item.getMenuId().toString())) {
                authorizedMenus.add(item);
            }
        });

        // 保留用户无权操作但已存在的菜单
        if(!isSuperAdmin) {
            existingMenuIds.stream()
                    .filter(menuId -> !currentUserMenuIds.contains(menuId.toString()))
                    .forEach(unauthorizedExistingMenuIds::add);
        }

        // 插入用户有权操作的菜单
        authorizedMenus.forEach(item->{
            item.setId(null);
            RoleMenu roleMenu = new RoleMenu();
            BeanUtils.copyProperties(item,roleMenu);
            roleMenuMapper.insert(roleMenu);
        });

        // 重新插入用户无权操作但应该保留的菜单
        unauthorizedExistingMenuIds.forEach(menuId->{
            RoleMenu roleMenu = new RoleMenu();
            roleMenu.setRoleId(roleId);
            roleMenu.setMenuId(menuId);
            roleMenuMapper.insert(roleMenu);
        });

        // 异步再延时删除
        ThreadUtil.execAsync(()->{
            ThreadUtil.safeSleep(DateUnit.SECOND.getMillis()*5);
            Arrays.stream(MenuAppCodeEnum.values()).forEach(item->{
                rolePermCodeCache.remove(roleId,item.toString().toLowerCase());
            });
        });

        return true;
    }


    /**
     * 角色ID获取菜单ID集合
     * @param id
     * @return
     */
    @Override
    public List<Long> roleMenuIds(Long id) {
        List<RoleMenu> MenuIds =roleMenuMapper.selectList(Wrappers.lambdaQuery(RoleMenu.class).eq(RoleMenu::getRoleId,id));
        return MenuIds.stream().map(RoleMenu::getMenuId).collect(Collectors.toList());
    }

    @Override
    public List<String> getMenuIdsByUserId(Long userId) {
        // 获取某个用户的角色ID
        List<Long> roleIds = userRoleMapper.selectList(
                Wrappers.lambdaQuery(UserRole.class)
                        .eq(UserRole::getUserId,userId)
        ).stream().map(item->item.getRoleId()).collect(Collectors.toList());
        if(CollectionUtil.isEmpty(roleIds)) return new ArrayList<>();
        // 获取角色菜单关系
        LambdaQueryWrapper<RoleMenu> lambdaQueryWrapper = Wrappers.lambdaQuery();
        lambdaQueryWrapper.in(RoleMenu::getRoleId,roleIds);
        List<RoleMenu> roleMenuList = roleMenuMapper.selectList(lambdaQueryWrapper);
        // 获取菜单
        List<String> menuIds = roleMenuList.stream().map(item->{
            return item.getMenuId().toString();
        }).collect(Collectors.toList());
        return menuIds;
    }

    /**
     * 获取角色菜单列表
     * @param param
     * @return
     */
    @Override
    public List<MenuVO> roleMenuList(RoleMenuPageParam param) {
        List<Long> MenuIds =roleMenuIds(param.getRoleId());
        List<MenuVO> vos = new ArrayList<>();
        if(ObjectUtil.isNotEmpty(MenuIds)) {
            List<Menu> menuList = menuMapper.selectList(Wrappers.lambdaQuery(Menu.class).in(Menu::getId, MenuIds));
            menuList.forEach(item -> {
                MenuVO vo = new MenuVO();
                BeanUtils.copyProperties(item, vo);
                vos.add(vo);
            });
        }
        return vos;
    }

    /**
     * 添加r_用户角色关系
     * @param param
     * @return
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean saveUserRole(List<UserRoleParam> param) {
        List<Long> userIds = new ArrayList<>();
        param.forEach(item->{
            item.setId(null);
            UserRole userRole = new UserRole();
            BeanUtils.copyProperties(item,userRole);
            long count = userRoleMapper.selectCount(
                    Wrappers.lambdaQuery(UserRole.class)
                    .eq(UserRole::getRoleId,item.getRoleId())
                    .eq(UserRole::getUserId,item.getUserId())
            );
            // 不存在则插入
            if(!SqlHelper.retBool(count)) {
                userRoleMapper.insert(userRole);
                userIds.add(item.getUserId());
            }
        });
        // 刷新在线用户权限,刷新不了，只能强制退出，让用户重新登录
        userIds.forEach(userId->{
           StpUtil.logout(userId);
        });
        return true;
    }

    /**
     * 删除r_用户角色关系
     * @param param
     * @return
     */
    @Override
    public boolean removeUserRole(List<UserRoleParam> param) {
        if(CollectionUtil.isEmpty(param)) return true;
        List<Long> userIds = new ArrayList<>();
        Role role = null;
        for (int i = 0; i < param.size(); i++) {
            UserRoleParam item = param.get(i);
            userIds.add(item.getUserId());
            if(role == null || ObjectUtil.notEqual(item.getRoleId(),role.getId())) {
                role = roleMapper.selectById(item.getRoleId());
            }
            if(role!=null) {
                int count = userRoleMapper.delete(Wrappers.lambdaQuery(UserRole.class)
                        .eq(UserRole::getRoleId, item.getRoleId()).eq(UserRole::getUserId, item.getUserId()));
                if(count>0) {
                    // 用户删除了，相应的权限缓存也删除，刷新不了，直接强制退出
                    StpUtil.logout(item.getUserId());
                }
            }
        }
        return true;
    }

    /**
     * 通过角色ID获取用户列表
     * @param param
     * @return
     */
    @Override
    public CommonPage<UserVO> userListByRoleId(UserPageParam param) {
        List<Long> userRoleIds = userRoleMapper.selectList(Wrappers.lambdaQuery(UserRole.class).eq(UserRole::getRoleId, param.getRoleId())).stream().map(UserRole::getUserId).collect(Collectors.toList());
        if(userRoleIds.isEmpty()){
            userRoleIds.add(0L);
        }
        param.setInUserIdList(userRoleIds);
        UserService userService = SpringUtil.getBean(UserService.class);
        return userService.page(param);
    }

    /**
     * 获取用户列表-排除指定角色
     * @param param
     * @return
     */
    @Override
    public CommonPage<UserVO> userListExcludeRoleId(UserPageParam param) {
        List<Long> UserRoleIds = userRoleMapper.selectList(Wrappers.lambdaQuery(UserRole.class).eq(UserRole::getRoleId, param.getRoleId())).stream().map(item->{
            return item.getUserId();
        }).collect(Collectors.toList());
        param.setNotInUserIdList(UserRoleIds);
        UserService userService = SpringUtil.getBean(UserService.class);
        return userService.page(param);
    }

    @Override
    public RolePermCode getInCache(Long roleId, String appCode) {
        String key = appCode +"_"+ roleId;
        RolePermCode rolePermCode = rolePermCodeCache.get(key.toUpperCase());
        if(rolePermCode == null) {
            rolePermCode = new RolePermCode();
            rolePermCode.setRoleId(roleId);
            rolePermCode.setAppCode(appCode);
            rolePermCode.setPerms(new ArrayList<>());
            List<RoleMenu> roleMenuList = roleMenuMapper.selectList(Wrappers.lambdaQuery(RoleMenu.class).eq(RoleMenu::getRoleId,roleId));
            if (!roleMenuList.isEmpty()) {
                List<Menu> menuList = menuMapper.selectList(Wrappers.lambdaQuery(Menu.class)
                        .eq(Menu::getAppCode,  appCode)
                        .in(Menu::getId,roleMenuList.stream().map(RoleMenu::getMenuId).collect(Collectors.toList())));
                if(!menuList.isEmpty()) {
                    rolePermCode.getPerms().addAll(menuList.stream().map(item -> item.getCode()).collect(Collectors.toList()));
                }
            }
            rolePermCodeCache.put(key,rolePermCode);
        }
        return rolePermCode;
    }

    @Override
    public List<String> getPermInCache(List<Long> roleIds, String appCode) {
        List<String> perms = new ArrayList<>();
        if(CollectionUtil.isNotEmpty(roleIds)) {
            roleIds.forEach(roleId->{
                RolePermCode rolePermCode = getInCache(roleId,appCode);
                perms.addAll(rolePermCode.getPerms());
            });
        };
        return perms;
    }
}
