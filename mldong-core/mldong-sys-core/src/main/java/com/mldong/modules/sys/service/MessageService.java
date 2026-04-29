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
}
