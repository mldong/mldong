package com.mldong.modules.wf.engine.parser.impl;

import cn.hutool.core.lang.Dict;
import cn.hutool.core.util.StrUtil;
import com.mldong.modules.wf.engine.model.NodeModel;
import com.mldong.modules.wf.engine.model.SubProcessModel;
import com.mldong.modules.wf.engine.model.logicflow.LfNode;
import com.mldong.modules.wf.engine.parser.AbstractNodeParser;

/**
 * 子流程解析类
 * @author mldong
 * @date 2023/12/7
 */
public class WfSubProcessParser extends AbstractNodeParser {
    @Override
    public void parseNode(LfNode lfNode) {
        SubProcessModel subProcessModel = (SubProcessModel) nodeModel;
        Dict properties = lfNode.getProperties();
        // 目标定义名与图内节点标识分离：processName 优先，兼容旧设计器 properties.name，最后回落节点 id。
        // form 只随模型保留，不参与定义查找。
        String processName = properties.getStr("processName");
        if(StrUtil.isBlank(processName)) {
            processName = properties.getStr("name");
        }
        if(StrUtil.isBlank(processName)) {
            processName = lfNode.getId();
        }
        subProcessModel.setProcessName(processName);
        subProcessModel.setForm(properties.getStr(FORM_KEY));
        subProcessModel.setVersion(properties.getInt(VERSION_KEY));
    }

    @Override
    public NodeModel newModel() {
        return new SubProcessModel();
    }
}
