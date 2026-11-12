package com.mldong.modules.wf.engine.core;

import cn.hutool.core.convert.Convert;
import cn.hutool.core.lang.Dict;
import org.dromara.hutool.json.JSONPrimitive;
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
import java.util.Collection;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 后加签（可重复）的配置解析、写入口校验、轮次与账本读写（内置引擎版）。
 *
 * <p>挂法照 {@link ReapplySupport}：配置键解析进 {@code TaskModel} 字段、
 * 报错走内置引擎既有出口 {@link ServiceException#throwBiz}、状态寄存任务变量 JSON。</p>
 *
 * <p><b>为什么校验一律排在改动状态之前</b>：四判据（互斥／开关未开／加给自己／超上限）
 * 一旦放在 {@code finishProcessTask} 之后，那条任务行已经落库成"已完成"，
 * 报错就成了"流程报错但审批已白办"。{@link #validateSubmission} 因此由
 * {@code FlowEngineImpl#execute} 在 {@code finishProcessTask} 之前调用，
 * 而不是放进 {@code AddSignHandler}。</p>
 *
 * @author mldong
 */
public final class AddSignSupport {

    /** 节点属性键：后加签开关（{@code properties} 平铺层，缺省 false） */
    public static final String PROP_ALLOW_ADD_SIGN = "allowAddSign";
    /** 节点属性键：加签轮次上限（0＝不限，缺省 0） */
    public static final String PROP_ADD_SIGN_MAX_ROUNDS = "addSignMaxRounds";

    /** 逐字判据文案（跨栈统一，与 jeeflow 参考实现同尺） */
    public static final String MSG_MUTEX = "tf_addSignOperators 与 tf_nextNodeOperator 互斥，不能同时提交";
    public static final String MSG_SWITCH_OFF = "节点[%s]未开启 allowAddSign，不接受 tf_addSignOperators";
    public static final String MSG_SELF = "不能把任务加签给自己";
    public static final String MSG_MAX_ROUNDS = "节点[%s]的加签轮次已达上限 %d，本次提交被拒绝";

    /** 全生态时间格式（规范 §2.4），与 {@code tf_transferHistory} 同尺 */
    private static final String TIME_FORMAT = "yyyy-MM-dd HH:mm:ss";

    private AddSignSupport() {
    }

    /** 解析 {@code allowAddSign}：缺省 false；非布尔报配置错误，不得静默当缺省。 */
    public static boolean parseAllow(Object value, String nodeName) {
        return parseAllow(value, nodeName, PROP_ALLOW_ADD_SIGN);
    }

    /**
     * 解析布尔型节点属性（issues/246 归一签名：属性名进文案，allowRecall／dynamicCountersign
     * 共用同一把尺）：缺省 false；非布尔报配置错误，不得静默当缺省。
     */
    public static boolean parseAllow(Object value, String nodeName, String propName) {
        if (value == null) {
            return false;
        }
        if (value instanceof Boolean) {
            return (Boolean) value;
        }
        String v = String.valueOf(value).trim();
        if (v.isEmpty()) {
            return false;
        }
        if ("true".equalsIgnoreCase(v)) {
            return true;
        }
        if ("false".equalsIgnoreCase(v)) {
            return false;
        }
        ServiceException.throwBiz(99999999, "节点[" + nodeName + "]的 " + propName + " 配置非法: " + v);
        return false;
    }

    /** 解析 {@code addSignMaxRounds}：缺省 0＝不限；非整数或负数报配置错误。 */
    public static int parseMaxRounds(Object value, String nodeName) {
        if (value == null) {
            return 0;
        }
        if (value instanceof Number) {
            int n = ((Number) value).intValue();
            if (((Number) value).doubleValue() != n) {
                ServiceException.throwBiz(99999999, "节点[" + nodeName + "]的 " + PROP_ADD_SIGN_MAX_ROUNDS
                        + " 配置非法: " + value + "（必须是整数）");
            }
            if (n < 0) {
                ServiceException.throwBiz(99999999, "节点[" + nodeName + "]的 " + PROP_ADD_SIGN_MAX_ROUNDS
                        + " 配置非法: " + n + "（不得为负，0 表示不限）");
            }
            return n;
        }
        String v = String.valueOf(value).trim();
        if (v.isEmpty()) {
            return 0;
        }
        int n;
        try {
            n = Integer.parseInt(v);
        } catch (NumberFormatException e) {
            ServiceException.throwBiz(99999999, "节点[" + nodeName + "]的 " + PROP_ADD_SIGN_MAX_ROUNDS
                    + " 配置非法: " + v + "（必须是整数，0 表示不限）");
            return 0;
        }
        if (n < 0) {
            ServiceException.throwBiz(99999999, "节点[" + nodeName + "]的 " + PROP_ADD_SIGN_MAX_ROUNDS
                    + " 配置非法: " + n + "（不得为负，0 表示不限）");
        }
        return n;
    }

    /** 本次提交指定的加签人（逗号串与数组两形共用规范 §2.11 那枚归一单点；没点人返回空表）。 */
    public static List<String> operators(Dict args) {
        if (args == null) {
            return new ArrayList<>();
        }
        return normalizeActorArg(args.get(FlowConst.ADD_SIGN_OPERATORS));
    }

    /**
     * 入参形态收敛＋归一：逗号串与数组两形走同一枚尺子——逐元素转字符串、trim、
     * 空元素与 null 元素丢弃、保序去重。空串入参得到空集合（＝没传）。
     */
    public static List<String> normalizeActorArg(Object raw) {
        List<String> out = new ArrayList<>();
        if (raw == null) {
            return out;
        }
        List<String> values = new ArrayList<>();
        if (raw instanceof Collection) {
            for (Object o : (Collection<?>) raw) {
                // null 元素直接进"丢弃"档：严禁 String.valueOf(null) 把 "null" 落成参与者行
                // boot3 坑位：任务/实例变量经 hutool6 JSON 读回后元素是 JSONPrimitive 包装，
                // 裸 String.valueOf 会带上 JSON 引号（FlowUtil.toStringList 同条腿的病），先 plainValue 拆包装
                values.add(o == null ? null : String.valueOf(plainValue(o)));
            }
        } else if (raw instanceof String) {
            // java 坑位："".split(",") 得到的是「一个空元素」而不是零个 ⇒ 由 trim 后丢弃，两形同判据
            String[] parts = ((String) raw).split(",");
            for (String part : parts) {
                values.add(part);
            }
        } else {
            values.add(String.valueOf(plainValue(raw)));
        }
        for (String v : values) {
            if (v == null) {
                continue;
            }
            String trimmed = v.trim();
            if (trimmed.isEmpty()) {
                continue;
            }
            if (!out.contains(trimmed)) {
                out.add(trimmed);
            }
        }
        return out;
    }

    /** 单个归属值归一（标量档）：trim；空串/纯空白/null ⇒ null。 */
    public static String normalizeActor(Object raw) {
        if (raw == null) {
            return null;
        }
        String v = String.valueOf(plainValue(raw)).trim();
        return v.isEmpty() ? null : v;
    }

    /**
     * hutool6 JSON 拆包装（boot3 特有腿，判据语义与 boot2 逐字一致）：
     * {@code FlowUtil.variableToDict} 走 hutool6 解析后，标量是 {@link JSONPrimitive}
     * （{@code toString()} 带 JSON 引号）、列表/字典是 {@code JSONArray}/{@code JSONObject}。
     * 本方法递归拆成纯 Java 值（标量→原始值、List→ArrayList、Map→LinkedHashMap），
     * 纯值原样返回——boot2 线上没有这层包装，等价于直传。
     */
    @SuppressWarnings("unchecked")
    public static Object plainValue(Object v) {
        if (v instanceof JSONPrimitive) {
            return ((JSONPrimitive) v).getRaw();
        }
        if (v instanceof List) {
            List<Object> out = new ArrayList<>();
            for (Object item : (List<Object>) v) {
                out.add(plainValue(item));
            }
            return out;
        }
        if (v instanceof Map) {
            Map<Object, Object> out = new LinkedHashMap<>();
            for (Map.Entry<Object, Object> e : ((Map<Object, Object>) v).entrySet()) {
                out.put(e.getKey(), plainValue(e.getValue()));
            }
            return out;
        }
        return v;
    }

    /**
     * 写入口校验（互斥／开关未开／加给自己／超上限）。必须在改动任何状态之前调用。
     *
     * <p>互斥这一条的理由不是语义矛盾（一个管本节点再来一轮、一个管流出后交给谁，逻辑可共存），
     * 而是<b>参数生命周期</b>：加签使令牌停留本节点、流出发生在后续请求，届时先传的
     * {@code tf_nextNodeOperator} 已不可读——同传时它是死参数。静默择一＝用户选的
     * "下一节点处理人"无声消失，报错是把它变响话。</p>
     */
    public static void validateSubmission(ProcessModel model, ProcessTask task, Dict args, String operator) {
        if (args == null || task == null) {
            return;
        }
        List<String> ops = operators(args);
        Object nextOp = args.get(FlowConst.NEXT_NODE_OPERATOR);
        boolean nextPresent = normalizeActor(nextOp) != null;
        if (!ops.isEmpty() && nextPresent) {
            ServiceException.throwBiz(99999999, MSG_MUTEX);
        }
        if (ops.isEmpty()) {
            // 没点人＝正常流转档，其余判据不涉及（也不要求节点开开关）
            return;
        }
        NodeModel node = model == null ? null : model.getNode(task.getTaskName());
        if (!(node instanceof TaskModel) || !((TaskModel) node).isAllowAddSign()) {
            ServiceException.throwBiz(99999999, String.format(MSG_SWITCH_OFF, task.getTaskName()));
        }
        TaskModel tm = (TaskModel) node;
        String me = normalizeActor(operator);
        for (String actor : ops) {
            if (me != null && me.equals(actor)) {
                ServiceException.throwBiz(99999999, MSG_SELF);
            }
        }
        int max = tm.getAddSignMaxRounds();
        if (max > 0 && roundOf(task, tm.getName()) + 1 > max) {
            ServiceException.throwBiz(99999999, String.format(MSG_MAX_ROUNDS, tm.getName(), max));
        }
    }

    /**
     * 本节点是否还有未完成任务（刚办结那条此刻已是 FINISHED，不计入）。
     * 走仓储查询而不是 execution 内存集合——内置引擎的聚合根不持有全量任务集。
     * issues/253：协办行（task_type=1）不算"兄弟待办"——它不驱动流程、不是接力链的一环，
     * 加签推进闸不被协办行挡（协办行的等待由 {@link AidantSupport#gateWait} 单独裁决）。
     */
    public static boolean hasDoingOnNode(ProcessTaskService taskService, Long processInstanceId, String nodeName) {
        if (taskService == null || processInstanceId == null || nodeName == null) {
            return false;
        }
        List<ProcessTask> doing = taskService.getDoingTaskList(processInstanceId, new String[]{nodeName});
        return doing != null && doing.stream().anyMatch(t -> !AidantSupport.isAidantRow(t));
    }

    /**
     * 废弃本节点未完成的加签任务（拒绝／退回发起人时调用，不留孤儿待办）。
     * issues/247：条件扩成「allowAddSign 或 dynamicCountersign」——征询成员行同属本节点
     * 未完成行，离开本节点的路径上一样不留孤儿待办。会签节点的兄弟任务由既有会签腿管，不在此扩面。
     *
     * @return 实际废弃的行数
     */
    public static int abandonDoingOnNode(ProcessModel model, ProcessTaskService taskService,
                                         Long processInstanceId, String nodeName, String operator) {
        if (model == null || taskService == null || processInstanceId == null || nodeName == null) {
            return 0;
        }
        NodeModel node = model.getNode(nodeName);
        if (!(node instanceof TaskModel)
                || !(((TaskModel) node).isAllowAddSign() || ((TaskModel) node).isDynamicCountersign())) {
            return 0;
        }
        List<ProcessTask> doing = taskService.getDoingTaskList(processInstanceId, new String[]{nodeName});
        if (doing == null || doing.isEmpty()) {
            return 0;
        }
        int abandoned = 0;
        for (ProcessTask t : doing) {
            if (t == null || !ProcessTaskStateEnum.DOING.getCode().equals(t.getTaskState())) {
                continue;
            }
            // 废弃行不写办理者那一份提交参数：它不是"某人办的"，只记是谁触发了废弃
            taskService.abandonProcessTask(t.getId(), operator, Dict.create());
            abandoned++;
        }
        return abandoned;
    }

    /** 读轮次号：首圈（普通建单产生的那条）没有该键 ⇒ 0。 */
    public static int roundOf(ProcessTask task, String nodeName) {
        if (task == null || nodeName == null) {
            return 0;
        }
        Dict vars = FlowUtil.variableToDict(task.getVariable());
        if (vars == null) {
            return 0;
        }
        // boot3：hutool6 读回的标量是 JSONPrimitive 包装，Dict.getInt 的 Convert 不认它——先 plainValue 拆包装
        Integer v = Convert.toInt(plainValue(vars.get(FlowConst.ADD_SIGN_ROUND + "_" + nodeName)), null);
        return v == null ? 0 : v;
    }

    /** 读账本（测试与投影用）。 */
    @SuppressWarnings("unchecked")
    public static List<Map<String, Object>> historyOf(Dict vars) {
        List<Map<String, Object>> history = new ArrayList<>();
        if (vars == null) {
            return history;
        }
        // boot3：账本经 hutool6 JSON 读回是 JSONArray/JSONObject/JSONPrimitive 包装，
        // plainValue 递归拆成纯 Java 值后再逐条收（判据语义与 boot2 一致：只认 List<Map> 形状）
        Object existing = plainValue(vars.get(FlowConst.ADD_SIGN_HISTORY));
        if (existing instanceof List) {
            for (Object item : (List<Object>) existing) {
                Object plainItem = plainValue(item);
                if (plainItem instanceof Map) {
                    history.add(new LinkedHashMap<>((Map<String, Object>) plainItem));
                }
            }
        }
        return history;
    }

    /** 读已完成任务行上的账本。 */
    public static List<Map<String, Object>> historyOf(ProcessTask task) {
        if (task == null) {
            return new ArrayList<>();
        }
        return historyOf(FlowUtil.variableToDict(task.getVariable()));
    }

    /**
     * 账本追加（只追加不覆盖）：在 {@code vars} 上原地写回 {@code tf_addSignHistory}。
     * {@code tf_} 前缀使退回复活腿天然剔掉它，账本只留在已完成的历史行、不污染新待办。
     *
     * @return 追加后的账本（便于调用方直接写进增量变量）
     */
    public static List<Map<String, Object>> appendHistory(Dict vars, String operator,
                                                           List<String> toActors, int round) {
        List<Map<String, Object>> history = historyOf(vars);
        Map<String, Object> entry = new LinkedHashMap<>();
        entry.put("round", round);
        entry.put("fromActor", operator);
        entry.put("toActors", new ArrayList<>(toActors));
        entry.put("time", new SimpleDateFormat(TIME_FORMAT).format(new Date()));
        entry.put("operator", operator);
        history.add(entry);
        if (vars != null) {
            vars.put(FlowConst.ADD_SIGN_HISTORY, history);
        }
        return history;
    }
}
