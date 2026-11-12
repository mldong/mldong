package com.mldong.modules.wf.engine.core;

import cn.hutool.core.lang.Dict;
import com.mldong.modules.wf.enums.FlowConst;
import com.mldong.modules.wf.enums.ProcessSubmitTypeEnum;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 转办（issues/115）的逐字文案与账本读写：全部纯函数，由
 * {@code ProcessTaskServiceImpl#transferTask} 在判据全过之后调用。
 *
 * <p>语义照 jeeflow 参考实现 {@code JeeflowFacade#taskTransfer} 与 spec 06
 * §processTask/transfer 同尺移植，<b>零自创</b>：转办＝摘原办理人＋换新参与人（同一任务行，
 * 不新建），区别于 {@code processTask/surrogate} 加签的"只追加"（加签后原人保留可办）。</p>
 *
 * <p>挂法照 {@link RecallSupport}／{@link AddSignSupport}：文案常量集中一处供引擎与测试共用，
 * 时间格式走全生态 {@code yyyy-MM-dd HH:mm:ss}（规范 §2.4），账本只追加不覆盖。
 * boot3 特有腿：hutool6 读回的标量/列表是 JSONPrimitive/JSONArray 包装，
 * 账本既往各跳先经 {@link AddSignSupport#plainValue} 拆成纯 Java 值再收（照 AddSignSupport 同尺）。</p>
 *
 * @author mldong
 */
public final class TransferSupport {

    /** 逐字判据文案（跨栈统一，与 jeeflow 参考实现／spec 06 §processTask/transfer 失败文案表同尺） */
    public static final String MSG_OPERATOR_REQUIRED = "operator 必填";
    public static final String MSG_FROM_ACTOR_REQUIRED = "fromActor 必填";
    public static final String MSG_TO_ACTOR_REQUIRED = "toActor 必填";
    public static final String MSG_TASK_NOT_FOUND = "任务不存在";
    public static final String MSG_NO_PERMISSION = "无权限转办该任务";
    public static final String MSG_NOT_DOING = "任务非进行中，不可转办";
    public static final String MSG_FROM_NOT_ACTOR = "原办理人不是该任务参与人";
    public static final String MSG_TO_ALREADY_ACTOR = "目标人已是该任务参与人";

    /** 全生态时间格式（规范 §2.4），与 tf_recallHistory / tf_addSignHistory 同尺 */
    private static final String TIME_FORMAT = "yyyy-MM-dd HH:mm:ss";

    private TransferSupport() {
    }

    /** 原因兜底：无值写 "" 不写 null（契约条款 4 的账本六键之一）。 */
    public static String reasonOrEmpty(String reason) {
        return reason == null || reason.trim().isEmpty() ? "" : reason;
    }

    /**
     * 末跳可读文案（契约第 4 条③）：{@code "{from} 转办给 {to}"}，reason 非空时追加 {@code "（{reason}）"}。
     * 「转办」二字取自 {@link ProcessSubmitTypeEnum#TRANSFER} 的 message，不另写字面量。
     * 多跳时它只留末跳，全量账本以 {@code tf_transferHistory} 为准。
     */
    public static String comment(String fromActor, String toActor, String reason) {
        return fromActor + " " + ProcessSubmitTypeEnum.TRANSFER.getMessage() + "给 " + toActor
                + (reasonOrEmpty(reason).isEmpty() ? "" : "（" + reason + "）");
    }

    /**
     * 账本追加（只追加不覆盖），返回追加后的完整账本，调用方写回<b>同一任务行</b>变量。
     *
     * <p>为什么必须是追加式列表而非单跳键：本家族审批记录的槽位就是任务行本身，B 办结时
     * {@code submitType} 会被 B 的办理参数覆盖；没有追加式账本，多跳转办只剩末跳、
     * 办结后转办事实整体消失。既往各跳原样带过来，不重排不裁剪。</p>
     *
     * <p>每跳 {@link LinkedHashMap} 锁定键序 {@code {submitType,fromActor,toActor,reason,time,operator}}，
     * 与契约同序序列化；{@code time} 一律 {@code yyyy-MM-dd HH:mm:ss} 字符串，
     * 不用 ISO 方言（带 T 和小数秒）也不塞时刻对象——账本要跨栈同形。</p>
     */
    @SuppressWarnings("unchecked")
    public static List<Map<String, Object>> appendTransferHistory(Dict vars, String fromActor, String toActor,
                                                                 String reason, String operator) {
        List<Map<String, Object>> history = new ArrayList<>();
        if (vars != null) {
            // boot3：hutool6 读回是 JSONArray/JSONObject 包装，先 plainValue 递归拆成纯 Java 值
            Object existing = AddSignSupport.plainValue(vars.get(FlowConst.TRANSFER_HISTORY));
            if (existing instanceof Collection) {
                for (Object item : (Collection<?>) existing) {
                    if (item instanceof Map) {
                        history.add(new LinkedHashMap<>((Map<String, Object>) item));
                    }
                }
            }
        }
        Map<String, Object> hop = new LinkedHashMap<>();
        hop.put(FlowConst.SUBMIT_TYPE, ProcessSubmitTypeEnum.TRANSFER.getCode());
        hop.put("fromActor", fromActor);
        hop.put("toActor", toActor);
        hop.put("reason", reasonOrEmpty(reason));
        hop.put("time", new SimpleDateFormat(TIME_FORMAT).format(new Date()));
        hop.put("operator", operator);
        history.add(hop);
        return history;
    }
}