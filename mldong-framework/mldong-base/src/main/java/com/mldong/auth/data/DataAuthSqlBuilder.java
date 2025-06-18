package com.mldong.auth.data;

import com.mldong.annotation.DataScope;
import com.mldong.auth.LoginUser;

/**
 * 数据权限处理接口
 */
public interface DataAuthSqlBuilder {
    String build(LoginUser loginUser, DataScope dataScope);
}
