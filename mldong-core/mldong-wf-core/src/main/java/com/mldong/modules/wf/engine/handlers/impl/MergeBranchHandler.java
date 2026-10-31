package com.mldong.modules.wf.engine.handlers.impl;


import com.mldong.modules.wf.engine.core.Execution;
import com.mldong.modules.wf.engine.core.ReapplySupport;
import com.mldong.modules.wf.engine.core.ServiceContext;
import com.mldong.modules.wf.engine.handlers.IHandler;
import com.mldong.modules.wf.engine.model.*;
import com.mldong.modules.wf.enums.ProcessTaskStateEnum;
import com.mldong.modules.wf.entity.ProcessTask;
import com.mldong.modules.wf.service.ProcessTaskService;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 合并分支操作的处理器
 *
 * <p>判据分两档：有分支归属（任务变量 {@code _branchCtx}）时按本轮 round 统计全部分支根，
 * 任一根下仍有进行中任务、或任一根有申请待办携带匹配的修改等待，都不放行；无分支归属的
 * 存量任务回落旧的按节点名扫描。</p>
 *
 * @author mldong
 * @date 2023/5/21
 */
public class MergeBranchHandler implements IHandler {
    private JoinModel joinModel;
    public MergeBranchHandler(JoinModel joinModel) {
        this.joinModel = joinModel;
    }
    @Override
    public void handle(Execution execution) {
        execution.setMerged(computeMerged(execution));
    }

    private boolean computeMerged(Execution execution) {
        ProcessTask arriving = execution.getProcessTask();
        Map<String, Object> arrivingScope = arriving == null ? null
                : ReapplySupport.findScope(ReapplySupport.scopesOf(arriving), joinModel.getName());
        if (arrivingScope == null) {
            return legacyMerged(execution);
        }
        ProcessTaskService processTaskService = execution.getEngine().processTaskService();
        List<ProcessTask> tasks = processTaskService.getTaskList(execution.getProcessInstanceId());
        String joinName = joinModel.getName();
        String fork = ReapplySupport.asStr(arrivingScope.get(ReapplySupport.KEY_FORK));
        long round = ReapplySupport.asLong(arrivingScope.get(ReapplySupport.KEY_ROUND));

        // root → 是否仍阻塞（true=未完成）
        Map<Long, Boolean> roots = new LinkedHashMap<>();
        for (ProcessTask task : tasks) {
            Map<String, Object> scope = ReapplySupport.findScope(ReapplySupport.scopesOf(task), joinName);
            boolean inRound = scope != null
                    && fork != null && fork.equals(ReapplySupport.asStr(scope.get(ReapplySupport.KEY_FORK)))
                    && ReapplySupport.asLong(scope.get(ReapplySupport.KEY_ROUND)) == round;
            if (inRound) {
                long root = ReapplySupport.asLong(scope.get(ReapplySupport.KEY_ROOT));
                roots.put(root, roots.get(root) != null && roots.get(root));
            }
            if (!ProcessTaskStateEnum.DOING.getCode().equals(task.getTaskState())) {
                continue;
            }
            if (inRound) {
                roots.put(ReapplySupport.asLong(scope.get(ReapplySupport.KEY_ROOT)), Boolean.TRUE);
            }
            // 该分支正在申请人手里修改：申请任务本身不在分支节点名集合里，必须按等待关系计入
            for (Map<String, Object> b : ReapplySupport.branchOf(ReapplySupport.reapplyOf(task))) {
                if (joinName.equals(ReapplySupport.asStr(b.get(ReapplySupport.KEY_JOIN)))
                        && fork != null
                        && fork.equals(ReapplySupport.asStr(b.get(ReapplySupport.KEY_FORK)))
                        && ReapplySupport.asLong(b.get(ReapplySupport.KEY_ROUND)) == round) {
                    roots.put(ReapplySupport.asLong(b.get(ReapplySupport.KEY_ROOT)), Boolean.TRUE);
                }
            }
        }
        if (roots.isEmpty()) {
            return legacyMerged(execution);
        }
        return !roots.containsValue(Boolean.TRUE);
    }

    /** 存量/无归属任务的旧判据 */
    private boolean legacyMerged(Execution execution) {
        // 判断是否存在正在执行的任务，存在则不允许合并
        return execution.getEngine()
                .processTaskService()
                .getDoingTaskList(execution.getProcessInstanceId(), findActiveNodes()).isEmpty();
    }
    /**
     * 对join节点的所有输入变迁进行递归，查找join至fork节点的所有中间task元素
     * @param node
     * @param buffer
     */
    public static void findForkTaskNames(NodeModel node, StringBuilder buffer) {
        if(node instanceof ForkModel) return;
        List<TransitionModel> inputs = node.getInputs();
        for(TransitionModel tm : inputs) {
            if(tm.getSource() instanceof TaskModel) {
                buffer.append(tm.getSource().getName()).append(",");
            }
            findForkTaskNames(tm.getSource(), buffer);
        }
    }

    /**
     * 对join节点的所有输入变迁进行递归，查找join至fork节点的所有中间task元素
     * @see MergeBranchHandler#findActiveNodes()
     */
    public String[] findActiveNodes() {
        StringBuilder buffer = new StringBuilder(20);
        findForkTaskNames(joinModel, buffer);
        String[] taskNames = buffer.toString().split(",");
        return taskNames;
    }

    /**
     * 判断流程是否可合并
     * @param processInstanceId
     * @param nodeModel
     * @return
     */
    public static boolean isMerged(Long processInstanceId, NodeModel nodeModel) {
        // 合并节点
        StringBuilder buffer = new StringBuilder(20);
        MergeBranchHandler.findForkTaskNames(nodeModel, buffer);
        String[] taskNames = buffer.toString().split(",");
        ProcessTaskService processTaskService = ServiceContext.find(ProcessTaskService.class);
        boolean isMerged = processTaskService.getDoingTaskList(processInstanceId,taskNames).isEmpty();
        return isMerged;
    }
}
