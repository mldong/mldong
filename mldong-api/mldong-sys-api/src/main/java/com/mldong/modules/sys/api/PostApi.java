package com.mldong.modules.sys.api;

import java.util.List;

/**
 * 系统岗位 api
 *
 * @author mldong
 */
public interface PostApi {
    /**
     * 根据岗位编码查询用户 ID 列表。
     *
     * @param postCode 岗位唯一编码
     * @return 用户 ID 列表；岗位不存在或无成员时返回空列表
     */
    List<String> findUserIdsByPostCode(String postCode);
}
