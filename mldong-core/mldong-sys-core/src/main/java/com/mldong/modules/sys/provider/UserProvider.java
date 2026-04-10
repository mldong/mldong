package com.mldong.modules.sys.provider;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.lang.Dict;
import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.mldong.base.CommonPage;
import com.mldong.base.LabelValueVO;
import com.mldong.base.MapToCamelCaseRowHandlerImpl;
import com.mldong.modules.sys.api.UserApi;
import com.mldong.modules.sys.dto.UserPageParam;
import com.mldong.modules.sys.dto.UserParam;
import com.mldong.modules.sys.entity.RelThirdAccount;
import com.mldong.modules.sys.entity.User;
import com.mldong.modules.sys.enums.AdminTypeEnum;
import com.mldong.modules.sys.mapper.RelThirdAccountMapper;
import com.mldong.modules.sys.mapper.UserMapper;
import com.mldong.modules.sys.service.UserService;
import com.mldong.modules.sys.vo.UserVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * @author mldong
 * @date 2023/10/7
 */
@Component
@RequiredArgsConstructor
public class UserProvider implements UserApi {
    private final UserService userService;
    private final UserMapper userMapper;
    private final RelThirdAccountMapper relThirdAccountMapper;
    @Override
    public Dict findById(Long id) {
        UserVO vo = userService.findById(id);
        if(vo == null) {
            return Dict.create();
        }
        return BeanUtil.toBean(vo,Dict.class);
    }
    @Override
    public CommonPage<Map<String,Object>> page(Page<Map<String,Object>> page, Dict query) {
        UserPageParam param = BeanUtil.toBean(query,UserPageParam.class);
        CommonPage<UserVO> paged = userService.page(param);
        CommonPage<Map<String,Object>> resultPage = new CommonPage<>();
        resultPage.setRecordCount(paged.getRecordCount());
        resultPage.setTotalPage(paged.getTotalPage());
        resultPage.setPageSize(paged.getPageSize());
        resultPage.setPageNum(paged.getPageNum());
        resultPage.setRainbow(paged.getRainbow());
        resultPage.setExt(paged.getExt());
        List<Map<String,Object>> mapList = new ArrayList<>();
        for (UserVO userVO : paged.getRows()) {
            mapList.add(BeanUtil.beanToMap(userVO));
        }
        resultPage.setRows(mapList);
        return resultPage;
    }

    @Override
    public List<LabelValueVO> select(Dict dict) {
        return userService.select(BeanUtil.toBean(dict,UserPageParam.class));
    }

    @Override
    public CommonPage<Map<String, Object>> listByUserIdsAndKeywords(Integer pageNum,Integer pageSize, List<Long> userIds, String keywords) {
        return listByUserIdsAndKeywords(pageNum, pageSize,userIds,keywords, false);
    }

    @Override
    public CommonPage<Map<String, Object>> listByUserIdsAndKeywords(Integer pageNum, Integer pageSize, List<Long> userIds, String keywords, boolean orderByFieldId) {
        IPage<Map<String,Object>> page = new Page<>();
        page.setCurrent(Long.valueOf(pageNum));
        page.setSize(Long.valueOf(pageSize));
        LambdaQueryWrapper<User> lambdaQueryWrapper = Wrappers.lambdaQuery(User.class);
        if(CollectionUtil.isNotEmpty(userIds)) {
            lambdaQueryWrapper.in(User::getId,userIds);
            if(orderByFieldId) {
                String userIdsStr = CollectionUtil.join(userIds, ",");
                // order by field指定id排序
                lambdaQueryWrapper.last(StrUtil.format("order by field(id,{})", userIdsStr));
            }
        }
        lambdaQueryWrapper.ne(User::getAdminType, AdminTypeEnum.SUPER_ADMIN);
        handleKeywords(lambdaQueryWrapper,keywords);
        page = userMapper.selectMapsPage(page, lambdaQueryWrapper);
        return CommonPage.toPage(page, new MapToCamelCaseRowHandlerImpl());
    }

    @Override
    public CommonPage<Map<String, Object>> listExcludeUserIdsByKeywords(Integer pageNum, Integer pageSize, List<Long> userIds, String keywords) {
        IPage<Map<String,Object>> page = new Page<>();
        page.setCurrent(Long.valueOf(pageNum));
        page.setSize(Long.valueOf(pageSize));
        LambdaQueryWrapper<User> lambdaQueryWrapper = Wrappers.lambdaQuery(User.class);
        if(CollectionUtil.isNotEmpty(userIds)) {
            lambdaQueryWrapper.notIn(User::getId,userIds);
        }
        lambdaQueryWrapper.ne(User::getAdminType, AdminTypeEnum.SUPER_ADMIN);
        handleKeywords(lambdaQueryWrapper,keywords);
        page = userMapper.selectMapsPage(page, lambdaQueryWrapper);
        return CommonPage.toPage(page, new MapToCamelCaseRowHandlerImpl());
    }

    @Override
    public List<Dict> selectUserListByRoleCode(String roleCode) {
        List<User> userList = userMapper.selectUserListByRoleCode(roleCode);
        return BeanUtil.copyToList(userList,Dict.class);
    }

    @Override
    public Dict createBaseUser(Dict param, boolean isThrowExp) {
        if(BeanUtil.isNotEmpty(param)) {
            UserParam userParam = BeanUtil.toBean(param, UserParam.class);
            User user = userService.createBaseUser(userParam,isThrowExp);
            if(user != null) {
                return BeanUtil.toBean(user,Dict.class);
            }
        }
        return null;
    }

    @Override
    public boolean update(Dict param) {
        if(BeanUtil.isNotEmpty(param)) {
            UserParam userParam = BeanUtil.toBean(param, UserParam.class);
            return userService.update(userParam);
        }
        return false;
    }

    @Override
    public boolean updatePwd(Dict param) {
        return userService.updatePwd(BeanUtil.toBean(param, UserParam.class));
    }

    @Override
    public boolean locked(List<Long> ids) {
        return userService.locked(ids);
    }

    @Override
    public boolean unLocked(List<Long> ids) {
        return userService.unLocked(ids);
    }

    @Override
    public Dict getByPhone(String phone) {
        User user = userMapper.selectByMobilePhone(phone);
        if(user == null) return null;
        return BeanUtil.toBean(user,Dict.class);
    }

    @Override
    public Dict getByUserName(String userName) {
        User user = userMapper.selectByUserName(userName);
        if(user == null) return null;
        return BeanUtil.toBean(user,Dict.class);
    }

    @Override
    public String getThirdAccount(Long userId, String thirdType) {
        List<RelThirdAccount> res = relThirdAccountMapper.selectList(
                Wrappers.lambdaQuery(RelThirdAccount.class)
                        .eq(RelThirdAccount::getUserId,userId)
                        .eq(RelThirdAccount::getThirdType,thirdType)
                        .orderByDesc(RelThirdAccount::getUpdateTime)
        );
        if(CollectionUtil.isNotEmpty(res)){
            return res.get(0).getThirdAccount();
        }
        return null;
    }

    /**
     * 处理搜索关键字
     * @param lambdaQueryWrapper
     * @param keywords
     */
    private void handleKeywords(LambdaQueryWrapper<User> lambdaQueryWrapper, String keywords) {
        if (StrUtil.isNotEmpty(keywords)) {
            lambdaQueryWrapper.and(new Consumer<LambdaQueryWrapper<User>>() {
                @Override
                public void accept(LambdaQueryWrapper<User> userLambdaQueryWrapper) {
                    userLambdaQueryWrapper.or().like(User::getUserName,keywords);
                    userLambdaQueryWrapper.or().like(User::getRealName, keywords);
                    userLambdaQueryWrapper.or().like(User::getMobilePhone, keywords);
                }
            });
        }
    }
}
