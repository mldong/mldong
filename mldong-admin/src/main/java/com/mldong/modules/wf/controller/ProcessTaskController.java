package com.mldong.modules.wf.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.annotation.SaMode;
import cn.hutool.core.convert.Convert;
import cn.hutool.core.lang.Dict;
import cn.hutool.core.util.ArrayUtil;
import cn.hutool.core.util.ObjectUtil;
import com.mldong.base.CommonPage;
import com.mldong.base.CommonResult;
import com.mldong.base.IdParam;
import com.mldong.base.LabelValueVO;
import com.mldong.modules.wf.dto.ProcessTaskPageParam;
import com.mldong.modules.wf.engine.FlowEngine;
import com.mldong.modules.wf.engine.core.AddSignSupport;
import com.mldong.modules.wf.engine.core.AidantSupport;
import com.mldong.modules.wf.enums.FlowConst;
import com.mldong.modules.wf.enums.ProcessSubmitTypeEnum;
import com.mldong.modules.wf.service.ProcessTaskService;
import com.mldong.modules.wf.vo.ProcessTaskVO;
import com.mldong.web.LoginUserHolder;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
* <p>
    * 流程任务 前端控制器
    * </p>
*
* @author mldong
* @since 2023-09-26
*/
@RestController
@Tag(name = "流程任务管理")
@RequiredArgsConstructor
public class ProcessTaskController {
    private final ProcessTaskService processTaskService;
    private final FlowEngine flowEngine;
    /**
     * 查询单个流程任务
     * @param param
     * @return
     */
    @PostMapping("/wf/processTask/detail")
    @Operation(summary = "查询单个流程任务")
    public CommonResult<ProcessTaskVO> detail(@RequestBody IdParam param) {
        ProcessTaskVO processTask = processTaskService.findById(param.getId());
        return CommonResult.data(processTask);
    }
    /**
     *分页查询我的待办列表
     * @param param
     * @return
     */
    @PostMapping("/wf/processTask/todoList")
    @Operation(summary = "分页查询我的待办列表")
    @SaCheckPermission("wf:processTask:todoList")
    public CommonResult<CommonPage<ProcessTaskVO>> todoList(@RequestBody ProcessTaskPageParam param) {
        return CommonResult.data(processTaskService.todoList(param));
    }
    /**
     *分页查询我的已办列表
     * @param param
     * @return
     */
    @PostMapping("/wf/processTask/doneList")
    @Operation(summary = "分页查询我的已办列表")
    @SaCheckPermission("wf:processTask:doneList")
    public CommonResult<CommonPage<ProcessTaskVO>> doneList(@RequestBody ProcessTaskPageParam param) {
        return CommonResult.data(processTaskService.doneList(param));
    }
    /**
     * 处理待办
     * @param args
     * @return
     */
    @PostMapping("/wf/processTask/execute")
    @Operation(summary = "处理待办")
    @SaCheckPermission("wf:processTask:execute")
    public CommonResult<?> execute(@RequestBody Dict args) {
        Long processTaskId = args.getLong(FlowConst.PROCESS_TASK_ID_KEY);
        String operator = LoginUserHolder.getUserId().toString();
        args.remove(FlowConst.PROCESS_TASK_ID_KEY);
        Integer submitType = args.get(FlowConst.SUBMIT_TYPE, ProcessSubmitTypeEnum.AGREE.getCode());
        args.put(FlowConst.SUBMIT_TYPE,submitType);
        // 动态会签发起分流（issues/247）：征询模式带 tf_addSignOperators ⇒ 只建成员行、
        // 不办结主办行，带 marker 返回（前端据此提示"已发起会签"而非"提交成功"）。
        // 闸门在引擎私有 execute() 内挂一处，覆盖下面全部 submitType 分叉。
        Dict collect = flowEngine.tryDynamicCountersign(processTaskId, operator, args);
        if (ObjectUtil.isNotNull(collect)) {
            return CommonResult.data(collect);
        }
        if(ObjectUtil.equals(submitType,ProcessSubmitTypeEnum.ROLLBACK.getCode())) {
            // 退回上一个节点
            flowEngine.executeAndJumpTask(processTaskId,operator,args, null);
        } else if(ObjectUtil.equals(submitType,ProcessSubmitTypeEnum.REJECT.getCode())){
            // 拒绝，跳转到结束节点
            flowEngine.executeAndJumpToEnd(processTaskId,operator,args);
        } else if(ObjectUtil.equals(submitType,ProcessSubmitTypeEnum.JUMP.getCode())){
            // 跳转到指定节点
            String taskName = args.getStr(FlowConst.TASK_NAME);
            flowEngine.executeAndJumpTask(processTaskId,operator,args,taskName);
        }  else if(ObjectUtil.equals(submitType,ProcessSubmitTypeEnum.ROLLBACK_TO_OPERATOR.getCode())){
            // 退回发起人
            flowEngine.executeAndJumpToFirstTaskNode(processTaskId,operator,args);
        } else if(ObjectUtil.equals(submitType,ProcessSubmitTypeEnum.COUNTERSIGN_DISAGREE.getCode())) {
            // 会签不同意，追加不同意标识
            args.put(FlowConst.COUNTERSIGN_DISAGREE_FLAG,1);
            flowEngine.executeProcessTask(processTaskId,operator,args);
        }  else {
            // 默认执行
            flowEngine.executeProcessTask(processTaskId,operator,args);
        }
        // 存在抄送
        Object ccUserIds = args.get(FlowConst.CC_ACTORS);
        if(ObjectUtil.isNotEmpty(ccUserIds)) {
            Long processInstanceId = args.getLong(FlowConst.PROCESS_INSTANCE_ID_KEY);
            // 抄送人列表
            if(ccUserIds instanceof String) {
                flowEngine.processInstanceService().createCCInstance(processInstanceId,operator,
                        ((String) ccUserIds).split(","));
            } else if(ccUserIds instanceof Collection) {
                flowEngine.processInstanceService().createCCInstance(processInstanceId,operator,
                        ArrayUtil.toArray((Collection) ccUserIds,String.class));
            }
        }
        return CommonResult.ok();
    }
    /**
     *获取可跳转的任务节点名称
     * @param args
     * @return
     */
    @PostMapping("/wf/processTask/jumpAbleTaskNameList")
    @Operation(summary = "获取可跳转的任务节点名称")
    @SaCheckPermission("wf:processTask:execute")
    public CommonResult<List<LabelValueVO>> jumpAbleTaskNameList(@RequestBody Dict args) {
        Long processInstanceId = args.getLong(FlowConst.PROCESS_INSTANCE_ID_KEY);
        return CommonResult.data(processTaskService.jumpAbleTaskNameList(processInstanceId));
    }
    /**
     * 获取执行候选人
     * @param query
     * @return
     */
    @PostMapping("/wf/processTask/candidatePage")
    @Operation(summary = "获取执行候选人")
    @SaCheckPermission(value = {"wf:processTask:execute","wf:processTask:candidatePage"},mode = SaMode.OR)
    public CommonResult<CommonPage<Map<String,Object>>> candidatePage(@RequestBody Dict query) {
        return CommonResult.data(processTaskService.candidatePage(query));
    }
    /**
     * 委托
     * @param args
     * @return
     */
    @PostMapping("/wf/processTask/surrogate")
    @Operation(summary = "委托")
    @SaCheckPermission("wf:processTask:surrogate")
    public CommonResult<?> surrogate(@RequestBody Dict args) {
        Long processTaskId = args.getLong(FlowConst.PROCESS_TASK_ID_KEY);
        List<String> actors = Convert.toList(String.class,args.get(FlowConst.ACTOR_IDS_KEY));
        processTaskService.addTaskActor(processTaskId, actors);
        return CommonResult.ok();
    }
    /**
     * 加签
     * @param args
     * @return
     */
    @PostMapping("/wf/processTask/addCandidate")
    @Operation(summary = "加签")
    public CommonResult<?> addCandidate(@RequestBody Dict args) {
        Long processTaskId = args.getLong(FlowConst.PROCESS_TASK_ID_KEY);
        List<String> actors = Convert.toList(String.class,args.get(FlowConst.ACTOR_IDS_KEY));
        processTaskService.addCandidateActor(processTaskId, actors);
        return CommonResult.ok();
    }
    /**
     * 根据流程实例ID获取最新的进行中的任务
     * @param args
     * @return
     */
    @PostMapping("/wf/processTask/latest")
    @Operation(summary = "根据流程实例ID获取最新的进行中的任务")
    public CommonResult<ProcessTaskVO> latest(@RequestBody Dict args) {
        Long processInstanceId = args.getLong(FlowConst.PROCESS_INSTANCE_ID_KEY);
        return CommonResult.data(processTaskService.latest(processInstanceId));
    }
    /**
     * 已办撤回（issues/246）：办理人收回自己已办结的那一手，同实例内复活重办。
     * 权限码走 orRules 复用 execute（不建菜单按钮种子行，与 candidatePage 现状惯例一致）。
     * @param args
     * @return
     */
    @PostMapping("/wf/processTask/recall")
    @Operation(summary = "已办撤回")
    @SaCheckPermission(value = {"wf:processTask:execute","wf:processTask:recall"},mode = SaMode.OR)
    public CommonResult<?> recall(@RequestBody Dict args) {
        Long processTaskId = args.getLong(FlowConst.PROCESS_TASK_ID_KEY);
        String operator = LoginUserHolder.getUserId().toString();
        com.mldong.modules.wf.entity.ProcessTask resurrected = flowEngine.recallTask(processTaskId, operator);
        // processTaskId 转字符串防 JS 精度丢失（雪花 id），与 jeeflow 门面信封同形
        return CommonResult.data(Dict.create()
                .set("processTaskId", String.valueOf(resurrected.getId()))
                .set("taskState", resurrected.getTaskState()));
    }
    /**
     * 转办（issues/115）：摘原办理人＋换新参与人，同一任务不新建行（区别于 surrogate 加签的只追加）。
     * 权限码走 orRules 复用 execute（不建菜单按钮种子行，与 recall/candidatePage 现状惯例一致）。
     * @param args
     * @return
     */
    @PostMapping("/wf/processTask/transfer")
    @Operation(summary = "转办")
    @SaCheckPermission(value = {"wf:processTask:execute","wf:processTask:transfer"},mode = SaMode.OR)
    public CommonResult<?> transfer(@RequestBody Dict args) {
        Long processTaskId = args.getLong(FlowConst.PROCESS_TASK_ID_KEY);
        String operator = LoginUserHolder.getUserId().toString();
        processTaskService.transferTask(processTaskId, args.getStr("fromActor"), args.getStr("toActor"),
                args.getStr("reason"), operator);
        return CommonResult.ok();
    }
    /**
     * 动态协办（issues/253）：主办把"这活"交给别人干——按人派生 task_type=1 协办子行，
     * 主办行原样保留 DOING，节点推进仍由主办行办结触发；waitCompletion=true 时主办办结前加等待闸。
     * 权限码走 orRules 复用 execute（不建菜单按钮种子行，与 recall/transfer 现状惯例一致）。
     * @param args
     * @return
     */
    @PostMapping("/wf/processTask/aidant")
    @Operation(summary = "动态协办")
    @SaCheckPermission(value = {"wf:processTask:execute","wf:processTask:aidant"},mode = SaMode.OR)
    public CommonResult<?> aidant(@RequestBody Dict args) {
        Long processTaskId = args.getLong(FlowConst.PROCESS_TASK_ID_KEY);
        String operator = LoginUserHolder.getUserId().toString();
        // 逗号串与数组两形共用 §2.11 归一单点（引擎内还会再归一一次，幂等）
        List<String> actorIds = AddSignSupport.normalizeActorArg(args.get(FlowConst.ACTOR_IDS_KEY));
        boolean waitCompletion = AidantSupport.parseWaitCompletion(args.get("waitCompletion"));
        flowEngine.aidantTask(processTaskId, actorIds, args.getStr("reason"), waitCompletion, operator);
        return CommonResult.ok();
    }
    /**
     * 撤回动态会签（issues/247）：废弃主办行下全部未答成员行，已交意见行原样保留，轮次不消耗。
     * 独立 action 不进 execute 参数空间（撤回不是办结动作，语义属任务操作族）。
     * @param args
     * @return
     */
    @PostMapping("/wf/processTask/revokeDynamicCountersign")
    @Operation(summary = "撤回动态会签")
    @SaCheckPermission(value = {"wf:processTask:execute","wf:processTask:revokeDynamicCountersign"},mode = SaMode.OR)
    public CommonResult<?> revokeDynamicCountersign(@RequestBody Dict args) {
        Long processTaskId = args.getLong(FlowConst.PROCESS_TASK_ID_KEY);
        String operator = LoginUserHolder.getUserId().toString();
        String reason = args.getStr("reason");
        List<String> revokedActors = flowEngine.revokeDynamicCountersign(processTaskId, operator, reason);
        return CommonResult.data(Dict.create()
                .set("revoked", revokedActors.size())
                .set("actors", revokedActors));
    }

}
