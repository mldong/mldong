package com.mldong.modules.wf.engine.core;

import cn.hutool.core.lang.Dict;
import com.mldong.exception.ServiceException;
import com.mldong.modules.wf.engine.model.NodeModel;
import com.mldong.modules.wf.engine.model.ProcessModel;
import com.mldong.modules.wf.engine.model.TaskModel;
import com.mldong.modules.wf.engine.util.FlowUtil;
import com.mldong.modules.wf.entity.ProcessTask;
import com.mldong.modules.wf.enums.FlowConst;
import com.mldong.modules.wf.enums.ProcessTaskStateEnum;
import com.mldong.modules.wf.service.ProcessTaskService;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 动态会签（征询模式，issues/247）的判据、账本与投影：全部只读/纯函数，
 * 由引擎在聚合变更之前调用——"判据前置、报错即零写入"与后加签写入口同一规矩。
 * 语义照 jeeflow 参考实现 {@code com.mldong.jeeflow.core.CollectSupport} 同尺移植。
 *
 * @author mldong
 */
public final class DynamicCountersignSupport {

    /** 节点属性键：动态会签（征询模式）开关（properties 平铺层，缺省 false） */
    public static final String PROP_DYNAMIC_COUNTERSIGN = "dynamicCountersign";

    /** 逐字判据文案（跨栈统一，与 jeeflow 参考实现／spec 06 同尺） */
    public static final String MSG_PENDING = "节点[%s]动态会签意见未收齐（已提交 %d/%d），不能办理";
    public static final String MSG_DUPLICATE = "操作人[%s]已在节点[%s]的动态会签中";
    public static final String MSG_MEMBER_PULL = "动态会签成员任务不能发起加签";
    public static final String MSG_NO_PENDING = "节点[%s]没有进行中的动态会签";
    public static final String MSG_NO_PERMISSION_REVOKE = "无权限撤回该动态会签";

    /** 全生态时间格式（规范 §2.4），与 tf_addSignHistory / tf_transferHistory 同尺 */
    private static final String TIME_FORMAT = "yyyy-MM-dd HH:mm:ss";

    private DynamicCountersignSupport() {
    }

    /**
     * 成员行＝parent 指向主办行<b>且同节点同名</b>的行（成员不能再拉人 ⇒ 无更深层级）。
     * 同名过滤不可省：主办办结推进后，下一节点行的 parent 同样是主办行 id（建单不变量），
     * 只认 parent 会把下游行误当成员——撤回腿会误废弃它们。
     * issues/253：协办行（task_type=1）也满足 parent＋同节点同名，但它属另一族
     * ——征询收齐闸只数征询成员行（task_type=0），两闸各数各的（规范 04「与征询并存」）。
     */
    public static List<ProcessTask> memberRows(List<ProcessTask> tasks, ProcessTask host) {
        List<ProcessTask> out = new ArrayList<>();
        for (ProcessTask t : tasks) {
            if (host.getId() != null && host.getId().equals(t.getTaskParentId())
                    && host.getTaskName() != null && host.getTaskName().equals(t.getTaskName())
                    && !AidantSupport.isAidantRow(t)) {
                out.add(t);
            }
        }
        return out;
    }

    /**
     * 成员行判定：parent 指向同节点同名行（issues/247 §3.3；成员行禁带拉人参数的判据）。
     * issues/253：协办行（task_type=1）不是征询成员行——两族靠 task_type 分辨。
     */
    public static boolean isMemberRow(List<ProcessTask> tasks, ProcessTask row) {
        if (AidantSupport.isAidantRow(row)) {
            return false;
        }
        if (row.getTaskParentId() == null || row.getTaskParentId() == 0L) {
            return false;
        }
        for (ProcessTask t : tasks) {
            if (row.getTaskParentId().equals(t.getId()) && row.getTaskName().equals(t.getTaskName())) {
                return true;
            }
        }
        return false;
    }

    /**
     * 闸门原料：在册成员行总数与已提交（FINISHED）数——已废弃(99) 行（撤回腿清场的）不算在册；
     * 空集＝本行不是征询主办行。
     */
    public static int[] countMembers(List<ProcessTask> tasks, ProcessTask host) {
        int total = 0;
        int submitted = 0;
        for (ProcessTask t : memberRows(tasks, host)) {
            if (ProcessTaskStateEnum.ABANDON.getCode().equals(t.getTaskState())) {
                continue;
            }
            total++;
            if (ProcessTaskStateEnum.FINISHED.getCode().equals(t.getTaskState())) {
                submitted++;
            }
        }
        return new int[]{total, submitted};
    }

    /** 未答成员行（DOING），撤回接口的废弃集合。 */
    public static List<ProcessTask> pendingMembers(List<ProcessTask> tasks, ProcessTask host) {
        List<ProcessTask> out = new ArrayList<>();
        for (ProcessTask t : memberRows(tasks, host)) {
            if (ProcessTaskStateEnum.DOING.getCode().equals(t.getTaskState())) {
                out.add(t);
            }
        }
        return out;
    }

    /**
     * 闸门（挡<b>全部</b> submitType，含驳回；唯一出口＝撤回动态会签接口）。
     * 排在 {@code finishProcessTask} 与后加签写入口校验之前（jeeflow 门面同序：分流→闸门→写入口）。
     * 非征询节点原样放行；成员行不带拉人参数也放行（办自己那行）。
     */
    public static void gate(ProcessModel model, ProcessTask task, List<ProcessTask> rows, Dict args) {
        if (model == null || task == null || rows == null) {
            return;
        }
        NodeModel node = model.getNode(task.getTaskName());
        if (!(node instanceof TaskModel) || !((TaskModel) node).isDynamicCountersign()) {
            return;
        }
        if (isMemberRow(rows, task)) {
            if (!AddSignSupport.operators(args).isEmpty()) {
                ServiceException.throwBiz(99999999, MSG_MEMBER_PULL);
            }
            return;
        }
        // 收齐判据＝还有无 DOING 成员行（宽口径计数跳过撤回清场的 99 行）
        List<ProcessTask> pending = pendingMembers(rows, task);
        if (!pending.isEmpty()) {
            int[] count = countMembers(rows, task);
            ServiceException.throwBiz(99999999, String.format(MSG_PENDING,
                    task.getTaskName(), count[1], count[0]));
        }
    }

    /**
     * 投影（规范 06 §2.7）：征询主办行 ext.dynamicCountersign＝{active, round, total, submitted, actors}；
     * 无成员行 ⇒ null。actor 取参与者表首行（内置线名册在 wf_process_task_actor，不在行对象上）。
     */
    public static Map<String, Object> buildProjection(List<ProcessTask> rows, ProcessTask host,
                                                      ProcessTaskService taskService) {
        List<ProcessTask> members = memberRows(rows, host);
        if (members.isEmpty()) {
            return null;
        }
        int total = 0;
        int submitted = 0;
        List<Map<String, Object>> actors = new ArrayList<>();
        for (ProcessTask m : members) {
            if (ProcessTaskStateEnum.ABANDON.getCode().equals(m.getTaskState())) {
                continue; // 撤回清场的行不进投影
            }
            total++;
            if (ProcessTaskStateEnum.FINISHED.getCode().equals(m.getTaskState())) {
                submitted++;
            }
            Map<String, Object> a = new LinkedHashMap<>();
            List<String> mActors = taskService == null ? null : taskService.getTaskActors(m.getId());
            a.put("actor", mActors == null || mActors.isEmpty() ? null : mActors.get(0));
            a.put("taskId", m.getId());
            a.put("state", m.getTaskState());
            actors.add(a);
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("active", submitted < total);
        out.put("round", lastRound(FlowUtil.variableToDict(host.getVariable())));
        out.put("total", total);
        out.put("submitted", submitted);
        out.put("actors", actors);
        return out;
    }

    /** 主办行当前轮次＝账本条数（每次拉人追加一条＝轮次推进；撤回不消耗）。 */
    public static int lastRound(Dict vars) {
        List<Map<String, Object>> history = AddSignSupport.historyOf(vars);
        if (history.isEmpty()) {
            return 0;
        }
        Object r = history.get(history.size() - 1).get("round");
        return r instanceof Number ? ((Number) r).intValue() : 0;
    }

    /**
     * 发起会签账本追加（只追加不覆盖），返回追加后的完整账本，落<b>主办行</b>
     * （征询模式下主办行未办结，合并序保证账本活到办结后）；每条含 reason（选填）。
     */
    public static List<Map<String, Object>> appendCollectHistory(Dict vars, String operator,
                                                                 List<String> toActors, int round, String reason) {
        Map<String, Object> entry = baseEntry(operator, toActors, round);
        if (reason != null && !reason.isEmpty()) {
            entry.put("reason", reason);
        }
        return append(vars, entry);
    }

    /** 撤回会签账本追加：revoked＝true 标记本条是撤回（未答废弃），toActors＝被撤的人。 */
    public static List<Map<String, Object>> appendRevokeHistory(Dict vars, String operator,
                                                                List<String> revokedActors, int round, String reason) {
        Map<String, Object> entry = baseEntry(operator, revokedActors, round);
        entry.put("revoked", true);
        if (reason != null && !reason.isEmpty()) {
            entry.put("reason", reason);
        }
        return append(vars, entry);
    }

    private static Map<String, Object> baseEntry(String operator, List<String> toActors, int round) {
        Map<String, Object> entry = new LinkedHashMap<>();
        entry.put("round", round);
        entry.put("fromActor", operator);
        entry.put("toActors", new ArrayList<>(toActors));
        entry.put("time", new SimpleDateFormat(TIME_FORMAT).format(new Date()));
        entry.put("operator", operator);
        return entry;
    }

    private static List<Map<String, Object>> append(Dict vars, Map<String, Object> entry) {
        List<Map<String, Object>> history = AddSignSupport.historyOf(vars);
        history.add(entry);
        if (vars != null) {
            vars.put(FlowConst.ADD_SIGN_HISTORY, history);
        }
        return history;
    }
}
