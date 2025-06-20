package com.mldong.web;

import cn.hutool.core.util.ReflectUtil;
import com.mldong.auth.LoginUser;
import org.dromara.hutool.extra.spring.SpringUtil;

import java.util.Collections;
import java.util.List;

/**
 * 当前登录用户持有工具
 * @author mldong
 * @date 2022-09-08
 */
public class LoginUserHolder {
    private final static ThreadLocal<LoginUser> CURRENT_USER = new ThreadLocal<>();
    public static void set(LoginUser loginUser) {
        CURRENT_USER.set(loginUser);
    }
    public static LoginUser me() {
        return CURRENT_USER.get();
    }

    /**
     * 获取当前用户id,0L为系统自动
     * @return
     */
    public static Long getUserId() {
        LoginUser loginUser = me();
        if(loginUser==null) return 0L;
        return loginUser.getId();
    }
    /**
     * 获取当前用户名,空则为系统自动
     * @return
     */
    public static String getUserName() {
        LoginUser loginUser = me();
        if(loginUser==null) return "system_auto";
        return loginUser.getUserName();
    }
    /**
     * 获取当前用户姓名,空则为系统自动
     * @return
     */
    public static String getRealName() {
        LoginUser loginUser = me();
        if(loginUser==null) return "系统自动";
        return loginUser.getRealName();
    }
    public static void remove() {
        CURRENT_USER.remove();
    }

    /**
     * 获取应用编码
     * @return
     */
    public static String getAppCode() {
        LoginUser loginUser = me();
        if(loginUser == null) return null;
        return loginUser.getAppCode();
    }

    /**
     * 是否管理平台
     * @return
     */
    public static boolean isManagerPlatform() {
        LoginUser loginUser = me();
        if(loginUser == null) return true;
        return "PLATFORM".equalsIgnoreCase(loginUser.getAppCode());
    }

    /**
     * 获取当前用户所有子部门
     * @return
     */
    public static List<Long> getDeptAllSubIdList() {
        if(me()== null && me().getDeptId()!=null){
            return Collections.emptyList();
        }
        Object object = SpringUtil.getBean("deptServiceImpl");
        return ReflectUtil.invoke(object, "getAllSubDeptIds",me().getDeptId());
    }
}
