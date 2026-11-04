package com.mldong.modules.wf.engine.parser;

import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.io.IoUtil;
import org.dromara.hutool.json.JSONUtil;
import com.mldong.exception.ServiceException;
import com.mldong.modules.wf.engine.core.ServiceContext;
import com.mldong.modules.wf.engine.model.NodeModel;
import com.mldong.modules.wf.engine.model.ProcessModel;
import com.mldong.modules.wf.engine.model.TaskModel;
import com.mldong.modules.wf.engine.model.TransitionModel;
import com.mldong.modules.wf.engine.model.logicflow.LfEdge;
import com.mldong.modules.wf.engine.model.logicflow.LfModel;
import com.mldong.modules.wf.engine.model.logicflow.LfNode;
import com.mldong.modules.wf.engine.util.FlowUtil;
import com.mldong.modules.wf.enums.ProcessTaskPerformTypeEnum;

import java.io.ByteArrayInputStream;
import java.util.List;

public class ModelParser {
    private ModelParser(){}

    /**
     * 将json定义文件解析成流程模型对象
     * @param bytes
     * @return
     */
    public static ProcessModel parse(byte [] bytes) {
        String json = IoUtil.readUtf8(new ByteArrayInputStream(bytes));
        LfModel lfModel = JSONUtil.parse(json).toBean(LfModel.class);
        ProcessModel processModel = new ProcessModel();
        List<LfNode> nodes = lfModel.getNodes();
        List<LfEdge> edges = lfModel.getEdges();
        if(CollectionUtil.isEmpty(nodes) || CollectionUtil.isEmpty(edges) )  {
            return processModel;
        }
        // 流程定义基本信息
        processModel.setName(lfModel.getName());
        processModel.setDisplayName(lfModel.getDisplayName());
        processModel.setType(lfModel.getType());
        processModel.setInstanceUrl(lfModel.getInstanceUrl());
        processModel.setInstanceNoClass(lfModel.getInstanceNoClass());
        processModel.setPostInterceptors(lfModel.getPostInterceptors());
        processModel.setPreInterceptors(lfModel.getPreInterceptors());
        processModel.setRelTableName(lfModel.getRelTableName());
        // 流程节点信息
        nodes.forEach(node->{
            String type = node.getType().replace(NodeParser.NODE_NAME_PREFIX,"");
            NodeParser nodeParser = ServiceContext.findByName(type,NodeParser.class);
            if(nodeParser!=null) {
                nodeParser.parse(node, edges);
                NodeModel nodeModel = nodeParser.getModel();
                processModel.getNodes().add(nodeParser.getModel());
                if (nodeModel instanceof TaskModel) {
                    processModel.getTasks().add((TaskModel) nodeModel);
                }
            }
        });
        // 循环节点模型，构造输入边、输出边的source、target
        for(NodeModel node : processModel.getNodes()) {
            for(TransitionModel transition : node.getOutputs()) {
                String to = transition.getTo();
                for(NodeModel node2 : processModel.getNodes()) {
                    if(to.equalsIgnoreCase(node2.getName())) {
                        node2.getInputs().add(transition);
                        transition.setTarget(node2);
                    }
                }
            }
        }
        // 后加签两条解析期硬校验（规范 02 §4.3）——配了就直接报错，不做运行时降级：
        // 静默跑下去会让配置者以为开关生效，实际两档推进闸各裁各的。
        // 排在引用构造之后，因为"是不是首任务节点"要沿 start 的出边看（FlowUtil 需要 target 已接好）。
        for(TaskModel task : processModel.getTasks()) {
            if(!task.isAllowAddSign()) {
                continue;
            }
            if(ProcessTaskPerformTypeEnum.COUNTERSIGN.equals(task.getPerformType())) {
                ServiceException.throwBiz(99999999, "会签节点[" + task.getName()
                        + "]不允许配置 allowAddSign：会签池内加人与会签之后加人是两种语义，推进闸会打架");
            }
            if(processModel.getStart() != null && FlowUtil.isFistTaskName(processModel, task.getName())) {
                ServiceException.throwBiz(99999999, "首任务节点[" + task.getName()
                        + "]不允许配置 allowAddSign：申请节点的办理是发起/重提语义，与加签路由打架");
            }
        }
        // 已办撤回两条解析期硬校验（规范 02 §4.4，issues/246）：会签节点撤"谁的一票"语义不清；
        // 申请节点走实例撤回＋重新发起（既有通道），不需要同实例复活。
        for(TaskModel task : processModel.getTasks()) {
            if(!task.isAllowRecall()) {
                continue;
            }
            if(ProcessTaskPerformTypeEnum.COUNTERSIGN.equals(task.getPerformType())) {
                ServiceException.throwBiz(99999999, "会签节点[" + task.getName()
                        + "]不允许配置 allowRecall：撤\"谁的一票\"语义不清");
            }
            if(processModel.getStart() != null && FlowUtil.isFistTaskName(processModel, task.getName())) {
                ServiceException.throwBiz(99999999, "首任务节点[" + task.getName()
                        + "]不允许配置 allowRecall：申请节点走实例撤回＋重新发起，不需要同实例复活");
            }
        }
        // 动态会签三条解析期硬校验（规范 02 §4.4，issues/247）：与 allowAddSign 双开＝共用参数
        // tf_addSignOperators 的行为歧义；会签节点推进语义与征询挂起语义打架；申请节点不需要征询。
        for(TaskModel task : processModel.getTasks()) {
            if(!task.isDynamicCountersign()) {
                continue;
            }
            if(task.isAllowAddSign()) {
                ServiceException.throwBiz(99999999, "节点[" + task.getName()
                        + "]不允许同时配置 allowAddSign 与 dynamicCountersign：两档共用 tf_addSignOperators，"
                        + "行为靠节点属性分流，双开＝行为歧义");
            }
            if(ProcessTaskPerformTypeEnum.COUNTERSIGN.equals(task.getPerformType())) {
                ServiceException.throwBiz(99999999, "会签节点[" + task.getName()
                        + "]不允许配置 dynamicCountersign：会签池推进语义与征询挂起语义打架");
            }
            if(processModel.getStart() != null && FlowUtil.isFistTaskName(processModel, task.getName())) {
                ServiceException.throwBiz(99999999, "申请节点[" + task.getName()
                        + "]不允许配置 dynamicCountersign：申请节点那手走实例撤回＋重新发起，不需要征询挂起");
            }
        }
        return processModel;
    }
}
