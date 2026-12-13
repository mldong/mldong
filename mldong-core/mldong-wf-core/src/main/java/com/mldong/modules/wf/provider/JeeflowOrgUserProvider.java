package com.mldong.modules.wf.provider;

import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.convert.Convert;
import cn.hutool.core.lang.Dict;
import cn.hutool.core.util.ObjectUtil;
import cn.hutool.core.util.StrUtil;
import com.mldong.jeeflow.spi.IOrgUserProvider;
import com.mldong.modules.sys.api.DeptApi;
import com.mldong.modules.sys.api.UserApi;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * jeeflow 组织数据 SPI——按部门/角色解析人员
 *
 * <p>jeeflow 内置的部门领导/角色分配 handler 均通过本 SPI 取组织数据，
 * 集成方只需实现数据接口，不写 handler（见 issue 16）。</p>
 *
 * @author mldong
 */
@Component
@RequiredArgsConstructor
public class JeeflowOrgUserProvider implements IOrgUserProvider {
    private final DeptApi deptApi;
    private final UserApi userApi;

    /**
     * 部门领导（leaderIds 逗号分隔）
     */
    @Override
    public List<String> findDeptLeaders(String deptId) {
        if (StrUtil.isBlank(deptId)) {
            return Collections.emptyList();
        }
        List<String> ids = new ArrayList<>();
        Dict dict = deptApi.findById(Convert.toLong(deptId));
        if (ObjectUtil.isNotEmpty(dict)) {
            String leaderIds = dict.getStr("leaderIds");
            if (ObjectUtil.isNotEmpty(leaderIds)) {
                ids.addAll(CollectionUtil.newArrayList(leaderIds.split(",")));
            }
        }
        return ids;
    }

    /**
     * 部门分管领导（mainLeaderId 单值）
     */
    @Override
    public List<String> findDeptMainLeaders(String deptId) {
        if (StrUtil.isBlank(deptId)) {
            return Collections.emptyList();
        }
        List<String> ids = new ArrayList<>();
        Dict dict = deptApi.findById(Convert.toLong(deptId));
        if (ObjectUtil.isNotEmpty(dict)) {
            Long mainLeaderId = dict.getLong("mainLeaderId");
            if (mainLeaderId != null) {
                ids.add(mainLeaderId.toString());
            }
        }
        return ids;
    }

    /**
     * 按角色编码取人（TaskRole handler：任务节点唯一编码即角色编码）
     */
    @Override
    public List<String> findByRole(String roleCode) {
        if (StrUtil.isBlank(roleCode)) {
            return Collections.emptyList();
        }
        List<String> userIds = new ArrayList<>();
        List<Dict> dictList = userApi.selectUserListByRoleCode(roleCode);
        if (ObjectUtil.isNotEmpty(dictList)) {
            for (Dict dict : dictList) {
                userIds.add(Convert.toStr(dict.get("id")));
            }
        }
        return userIds;
    }
}
