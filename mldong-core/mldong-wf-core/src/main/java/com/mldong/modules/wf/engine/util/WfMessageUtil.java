package com.mldong.modules.wf.engine.util;

import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.util.StrUtil;
import com.mldong.modules.wf.api.WfMessageHandler;
import com.mldong.modules.wf.engine.core.ServiceContext;
import com.mldong.modules.wf.model.WfMessageModel;

import java.util.List;
import java.util.stream.Collectors;

public class WfMessageUtil {

    /**
     * 发送工作流消息（最终统一过滤 + 不影响主流程）
     */
    public static void send(WfMessageModel model) {
        try {
            // 1. 消息体为空 → 跳过
            if (model == null) {
                return;
            }

            // 2. 获取接收人列表
            List<String> receiverList = model.getReceiverUserIdList();

            // 3. 最终过滤：去空、去空白字符串
            if (CollectionUtil.isNotEmpty(receiverList)) {
                receiverList = receiverList.stream()
                        .filter(StrUtil::isNotBlank) // 过滤 null、空串、空白
                        .filter(StrUtil::isNumeric)            // 只保留纯数字ID ✅ 关键
                        .distinct()
                        .collect(Collectors.toList());
            }

            // 4. 过滤后没人 → 不发送
            if (CollectionUtil.isEmpty(receiverList)) {
                return;
            }

            // 5. 刷新过滤后的有效接收人
            model.setReceiverUserIdList(receiverList);

            // 6. 调用消息实现类
            WfMessageHandler handler = ServiceContext.find(WfMessageHandler.class);
            if (handler != null) {
                handler.sendMessage(model);
            }
        } catch (Exception e) {
            // 消息异常 → 完全忽略，不影响流程
        }
    }
}