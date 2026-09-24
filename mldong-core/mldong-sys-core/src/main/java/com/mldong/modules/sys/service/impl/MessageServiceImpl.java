package com.mldong.modules.sys.service.impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.util.ObjectUtil;
import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.mldong.base.CommonPage;
import com.mldong.base.YesNoEnum;
import com.mldong.modules.sys.dto.MessagePageParam;
import com.mldong.modules.sys.dto.MessageParam;
import com.mldong.modules.sys.vo.MessageVO;
import com.mldong.web.LoginUserHolder;
import org.dromara.hutool.json.JSONUtil;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.List;
import java.util.stream.Collectors;
import com.mldong.util.LowCodeServiceUtil;
import com.mldong.modules.sys.entity.Message;
import com.mldong.modules.sys.mapper.MessageMapper;
import com.mldong.modules.sys.service.MessageService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.springframework.stereotype.Service;
/**
 * <p>
 * 站内信 服务实现类
 * </p>
 *
 * @author mldong
 * @since 2026-04-29
 */
@Service
public class MessageServiceImpl extends ServiceImpl<MessageMapper, Message> implements MessageService {
    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean save(MessageParam param) {
        param.setId(null);
        Message message = new Message();
        BeanUtil.copyProperties(param, message);
        // ext 非空才覆盖 variable：空 ext 时保持既有 variable 透传（发信链路不经 ext）
        if (ObjectUtil.isNotEmpty(param.getExt())) {
            message.setVariable(JSONUtil.toJsonStr(param.getExt()));
        }
        return super.save(message);
    }

    @Override
    public boolean update(MessageParam param) {
        Message message = new Message();
        BeanUtil.copyProperties(param, message);
        // ext 非空才覆盖 variable：空 ext 时保持既有 variable 透传（发信链路不经 ext）
        if (ObjectUtil.isNotEmpty(param.getExt())) {
            message.setVariable(JSONUtil.toJsonStr(param.getExt()));
        }
        return LowCodeServiceUtil.updateById(baseMapper,message,MessageParam.class);
    }

    @Override
    public CommonPage<MessageVO> page(MessagePageParam param) {
        IPage<MessageVO> page = param.buildMpPage();
        if(StrUtil.isEmpty(param.getOrderBy())){
            param.setOrderBy("t.id desc");
        }
        QueryWrapper queryWrapper = param.buildQueryWrapper();
        // 只查询当前用户的消息
        queryWrapper.eq("t.receiver_user_id", LoginUserHolder.getUserId());
        queryWrapper.eq("t.is_deleted",YesNoEnum.NO);

        // 按 token appCode 自动按 bizType 前缀过滤（多端隔离：BS 端只看 PLATFORM_xxx，APP 端只看 APP_xxx）
        String appCode = LoginUserHolder.getAppCode();
        if (StrUtil.isNotEmpty(appCode)) {
            queryWrapper.likeRight("t.biz_type", appCode + "_");
        }

        // 按子分类 code 列表过滤（多选用 in，单选用 eq，服务端自动拼 appCode 前缀）
        List<Integer> bizTypes = param.getBizTypes();
        if (CollectionUtil.isNotEmpty(bizTypes)) {
            List<String> fullBizTypes = bizTypes.stream()
                .map(subCode -> appCode + "_" + subCode)
                .collect(Collectors.toList());
            if (fullBizTypes.size() == 1) {
                queryWrapper.eq("t.biz_type", fullBizTypes.get(0));
            } else {
                queryWrapper.in("t.biz_type", fullBizTypes);
            }
        }

        List<MessageVO> list = baseMapper.selectCustom(page, queryWrapper);
        page.setRecords(list);
        return CommonPage.toPage(page);
    }
    @Override
    public MessageVO findById(Long id) {
        return baseMapper.findById(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean removeBatchByIds(Collection<?> list) {
        Long currentUserId = LoginUserHolder.getUserId();

        if (CollectionUtil.isEmpty(list)) {
            return false;
        }

        LambdaUpdateWrapper<Message> updateWrapper = new LambdaUpdateWrapper<>();
        updateWrapper.set(Message::getIsDeleted, YesNoEnum.YES.getCode())
                .set(Message::getUpdateTime, new java.util.Date())
                .set(Message::getUpdateUser, currentUserId)
                .in(Message::getId, list)
                .eq(Message::getReceiverUserId, currentUserId)
                .eq(Message::getIsDeleted, YesNoEnum.NO.getCode());

        return this.update(updateWrapper);
    }

    @Transactional(rollbackFor = Exception.class)
    public boolean setRead(List<Long> ids) {
        Long currentUserId = LoginUserHolder.getUserId();
        String appCode = LoginUserHolder.getAppCode();

        LambdaUpdateWrapper<Message> updateWrapper = new LambdaUpdateWrapper<>();
        updateWrapper.set(Message::getIsRead, YesNoEnum.YES.getCode())
                .set(Message::getUpdateTime, new java.util.Date())
                .set(Message::getUpdateUser, currentUserId)
                .eq(Message::getReceiverUserId, currentUserId)
                .eq(Message::getIsRead, YesNoEnum.NO.getCode());

        // 端隔离:仅标当前 appCode 前缀的消息已读
        // (例:BS 端调用 setRead(null) 不能把 APP 端的消息也标已读)
        if (StrUtil.isNotEmpty(appCode)) {
            updateWrapper.likeRight(Message::getBizType, appCode + "_");
        }

        if (CollectionUtil.isNotEmpty(ids)) {
            updateWrapper.in(Message::getId, ids);
        }

        return this.update(updateWrapper);
    }

    @Override
    public Integer getUnreadCount() {
        Long currentUserId = LoginUserHolder.getUserId();
        String appCode = LoginUserHolder.getAppCode();

        LambdaQueryWrapper<Message> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(Message::getReceiverUserId, currentUserId)
                .eq(Message::getIsRead, YesNoEnum.NO.getCode())
                .eq(Message::getIsDeleted, YesNoEnum.NO.getCode());

        // 端隔离:只统计当前 appCode 前缀的未读
        if (StrUtil.isNotEmpty(appCode)) {
            wrapper.likeRight(Message::getBizType, appCode + "_");
        }

        return Math.toIntExact(this.count(wrapper));
    }

    @Override
    public java.util.List<com.mldong.modules.sys.vo.BizTypeCountVO> getUnreadCountGroupByBizType() {
        Long currentUserId = LoginUserHolder.getUserId();
        String appCode = LoginUserHolder.getAppCode();
        return baseMapper.countUnreadGroupByBizType(appCode, currentUserId);
    }
}
