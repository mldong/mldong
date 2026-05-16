package com.mldong.modules.sys.auth.granter;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.lang.Dict;
import cn.hutool.core.util.ObjectUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.extra.spring.SpringUtil;
import cn.hutool.log.Log;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.mldong.auth.ILoginGranter;
import com.mldong.auth.err.AuthErrEnum;
import com.mldong.base.YesNoEnum;
import com.mldong.consts.CommonConstant;
import com.mldong.exception.ServiceException;
import com.mldong.modules.sys.entity.RelThirdAccount;
import com.mldong.modules.sys.entity.User;
import com.mldong.modules.sys.mapper.RelThirdAccountMapper;
import com.mldong.modules.sys.mapper.UserMapper;
import lombok.RequiredArgsConstructor;
import me.chanjar.weixin.common.bean.WxOAuth2UserInfo;
import me.chanjar.weixin.common.bean.oauth2.WxOAuth2AccessToken;
import me.chanjar.weixin.common.error.WxErrorException;
import me.chanjar.weixin.mp.api.WxMpService;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 微信公众号网页授权登录
 * 参考 WxMaGranter 实现模式，使用 wx-java 微信公众号 SDK
 * 
 * @author mldong
 * @date 2024/01/15
 */
@Component
@RequiredArgsConstructor
public class WxMpGranter implements ILoginGranter {
    
    private static final Log log = Log.get();
    private final RelThirdAccountMapper relThirdAccountMapper;
    private final UserMapper userMapper;
    
    /**
     * 构建微信授权 URL
     * @param state 状态参数
     * @param redirectUri 回调地址
     * @return 微信授权 URL
     */
    @Override
    public String buildAuthorizeUrl(String state, String redirectUri) {
        WxMpService wxMpService = SpringUtil.getBean(WxMpService.class);
        return wxMpService.getOAuth2Service().buildAuthorizationUrl(redirectUri, "snsapi_userinfo", state);
    }
    
    @Override
    public Dict grant(Dict param) {
        String code = param.getStr("code");
        WxMpService wxMpService = SpringUtil.getBean(WxMpService.class);
        WxOAuth2UserInfo wxOAuth2UserInfo = null;
        
        try {
            // 先通过 code 获取 access_token
            WxOAuth2AccessToken accessToken = wxMpService.getOAuth2Service().getAccessToken(code);
            // 再通过 access_token 获取用户信息
            wxOAuth2UserInfo = wxMpService.getOAuth2Service().getUserInfo(accessToken, null);
        } catch (WxErrorException e) {
            log.error("微信公众号授权获取用户信息失败", e);
            ServiceException.throwBiz(AuthErrEnum.WX_AUTH_LOGIN_EX);
        }
        
        String openid = wxOAuth2UserInfo.getOpenid();
        String unionid = wxOAuth2UserInfo.getUnionId();
        
        User user = null;
        // 优先通过 unionid 查找
        if(StrUtil.isNotEmpty(unionid)) {
            user = getUser(unionid, CommonConstant.WX_UNIONID);
        }
        // 通过 openid 查找
        if(user == null) {
            user = getUser(openid, CommonConstant.WX_OPENID);
        }
        
        if(user == null) {
            Dict data = Dict.create();
            data.put(CommonConstant.WX_OPENID, openid);
            data.put(CommonConstant.WX_UNIONID, unionid);
            ServiceException.throwBiz(AuthErrEnum.NO_REL_WX, data);
        }
        
        if(ObjectUtil.equals(user.getIsLocked(), YesNoEnum.YES)) {
            ServiceException.throwBiz(AuthErrEnum.USER_IS_LOCKED);
        }
        
        return BeanUtil.toBean(user, Dict.class);
    }
    
    /**
     * 通过第三方账号查询用户
     */
    private User getUser(String thirdAccount, String thirdType) {
        List<RelThirdAccount> userList = relThirdAccountMapper.selectList(
                Wrappers.lambdaQuery(RelThirdAccount.class)
                        .select(RelThirdAccount::getUserId)
                        .eq(RelThirdAccount::getThirdAccount, thirdAccount)
                        .eq(RelThirdAccount::getThirdType, thirdType)
                        .orderByDesc(RelThirdAccount::getUpdateTime)
        );
        
        if(CollectionUtil.isNotEmpty(userList)) {
            return userMapper.selectById(userList.get(0).getUserId());
        }
        return null;
    }
}
