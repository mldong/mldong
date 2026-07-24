package com.mldong.modules.sys.service;

import com.mldong.base.CommonPage;
import com.mldong.modules.sys.dto.MessagePageParam;
import com.mldong.modules.sys.dto.MessageParam;
import com.mldong.modules.sys.vo.MessageVO;
import com.mldong.modules.sys.entity.Message;
import com.baomidou.mybatisplus.extension.service.IService;

import java.util.List;

/**
 * <p>
 * 站内信 服务类
 * </p>
 *
 * @author mldong
 * @since 2026-04-29
 */
public interface MessageService extends IService<Message> {
    /**
    * 添加站内信
    * @param param
    * @return
    */
    boolean save(MessageParam param);

    /**
    * 更新站内信
    * @param param
    * @return
    */
    boolean update(MessageParam param);

    /**
    * 自定义分页查询站内信
    * @param param
    * @return
    */
    CommonPage<MessageVO> page(MessagePageParam param);
    /**
    * 通过id查询
    * @param id
    * @return
    */
    MessageVO findById(Long id);
    /**
    * 批量设置已读
    * @param ids
    * @return
    */
    boolean setRead(List<Long> ids);

    /**
    * 查询当前用户的未读消息数（按 token appCode 端隔离）
    * @return 未读条数
    */
    Integer getUnreadCount();

    /**
    * 按 bizType 分组统计当前用户的未读消息数（按 token appCode 端隔离）
    * @return List<bizType, count>
    */
    java.util.List<com.mldong.modules.sys.vo.BizTypeCountVO> getUnreadCountGroupByBizType();
}
