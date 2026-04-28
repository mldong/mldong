package com.mldong.modules.wf.api;

import com.mldong.modules.wf.model.WfMessageModel;

/**
 * 工作流消息回调接口
 * 由sys模块实现，wf模块内部主动调用
 */
public interface WfMessageHandler {
    void sendMessage(WfMessageModel model);
}
