package com.mldong.modules.wf.engine.core;

import cn.hutool.core.lang.Dict;
import com.mldong.modules.wf.engine.model.ForkModel;
import com.mldong.modules.wf.engine.model.JoinModel;
import com.mldong.modules.wf.engine.model.NodeModel;
import com.mldong.modules.wf.engine.model.ProcessModel;
import com.mldong.modules.wf.engine.model.TaskModel;
import com.mldong.modules.wf.engine.model.TransitionModel;
import com.mldong.modules.wf.engine.util.FlowUtil;
import com.mldong.modules.wf.entity.ProcessTask;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 「退回修改、重提直返」的引擎内部状态读写与分支归属解析（内置引擎版）。
 *
 * <p>状态落点：不新增表/列，全部寄存在任务变量 JSON 的保留键里；
 * 存量任务无这些键时回落旧行为。</p>
 *
 * @author mldong
 */
public final class ReapplySupport {

    public static final String PROP_REAPPLY_MODE = "reapplyMode";
    public static final String VAR_BRANCH_CTX = "_branchCtx";
    public static final String VAR_REAPPLY_CTX = "_reapplyContext";

    public static final String KEY_MODE = "mode";
    public static final String KEY_SOURCE_TASK = "sourceTaskId";
    public static final String KEY_SOURCE_NODE = "sourceNode";
    public static final String KEY_BRANCH = "branch";
    public static final String KEY_FORK = "fork";
    public static final String KEY_JOIN = "join";
    public static final String KEY_ROUND = "round";
    public static final String KEY_ROOT = "root";

    private ReapplySupport() {
    }

    // ═══ 模型静态分析 ═══

    public static List<Map<String, Object>> staticScopes(ProcessModel model, String nodeName) {
        List<Map<String, Object>> result = new ArrayList<>();
        if (model == null || nodeName == null || model.getNodes() == null) {
            return result;
        }
        List<Object[]> matched = new ArrayList<>();
        for (NodeModel node : model.getNodes()) {
            if (!(node instanceof JoinModel)) {
                continue;
            }
            String fork = findForkName(model, node);
            if (fork == null) {
                continue;
            }
            // 回溯到与该汇合点配对的分叉为止：嵌套时可穿过内层 fork，否则内层分支根会被漏掉
            Set<String> inside = backwardTaskNames(node, fork);
            if (inside.contains(nodeName)) {
                matched.add(new Object[]{fork, node.getName(), inside.size()});
            }
        }
        matched.sort((a, b) -> Integer.compare((Integer) b[2], (Integer) a[2]));
        for (Object[] m : matched) {
            result.add(scope((String) m[0], (String) m[1], 0L, 0L));
        }
        return result;
    }

    /** 从节点回溯到指定分叉之间的任务节点名集合（可穿过嵌套分叉，遇到 stopFork 即止） */
    private static Set<String> backwardTaskNames(NodeModel node, String stopFork) {
        Set<String> names = new LinkedHashSet<>();
        List<NodeModel> stack = new ArrayList<>();
        for (TransitionModel tm : node.getInputs()) {
            if (tm.getSource() != null) {
                stack.add(tm.getSource());
            }
        }
        Set<String> visited = new LinkedHashSet<>();
        while (!stack.isEmpty()) {
            NodeModel cur = stack.remove(stack.size() - 1);
            if (cur == null || !visited.add(cur.getName())) {
                continue;
            }
            if (cur instanceof ForkModel && cur.getName().equals(stopFork)) {
                continue;
            }
            if (cur instanceof TaskModel) {
                names.add(cur.getName());
            }
            for (TransitionModel tm : cur.getInputs()) {
                if (tm.getSource() != null) {
                    stack.add(tm.getSource());
                }
            }
        }
        return names;
    }

    /**
     * 汇合点对应的分叉节点名。不能取"回溯遇到的第一个 fork"——嵌套并行时外层汇合点沿内层分支
     * 回溯会先撞到内层 fork。判据：先求每个 fork 的最近后支配汇合点，再反查哪个 fork 把它当作
     * 最近汇合点；同一汇合点有多个候选时取最外层。
     */
    private static String findForkName(ProcessModel model, NodeModel join) {
        String best = null;
        int bestDepth = -1;
        Set<String> joins = new LinkedHashSet<>();
        for (NodeModel node : model.getNodes()) {
            if (node instanceof JoinModel) {
                joins.add(node.getName());
            }
        }
        for (NodeModel node : model.getNodes()) {
            if (!(node instanceof ForkModel)) {
                continue;
            }
            String nearest = nearestPostDominatingJoin(node, joins);
            if (join.getName().equals(nearest)) {
                int depth = maxDistanceToJoin(node, join.getName());
                if (depth > bestDepth) {
                    bestDepth = depth;
                    best = node.getName();
                }
            }
        }
        return best;
    }

    private static String nearestPostDominatingJoin(NodeModel fork, Set<String> joins) {
        String best = null;
        int bestMax = Integer.MAX_VALUE;
        for (String j : joins) {
            if (!postDominates(fork, j)) {
                continue;
            }
            int d = maxDistanceToJoin(fork, j);
            if (d >= 0 && d < bestMax) {
                bestMax = d;
                best = j;
            }
        }
        return best;
    }

    /** 屏蔽该汇合点后，fork 的任一分支仍能走到末端 ⇒ 不是后支配 */
    private static boolean postDominates(NodeModel fork, String joinName) {
        List<NodeModel> stack = new ArrayList<>();
        for (TransitionModel out : fork.getOutputs()) {
            if (out.getTarget() != null) {
                stack.add(out.getTarget());
            }
        }
        Set<String> visited = new LinkedHashSet<>();
        boolean reachesEnd = false;
        while (!stack.isEmpty()) {
            NodeModel cur = stack.remove(stack.size() - 1);
            if (cur == null || joinName.equals(cur.getName()) || !visited.add(cur.getName())) {
                continue;
            }
            if (cur.getOutputs() == null || cur.getOutputs().isEmpty()) {
                reachesEnd = true;
                break;
            }
            for (TransitionModel tm : cur.getOutputs()) {
                if (tm.getTarget() != null) {
                    stack.add(tm.getTarget());
                }
            }
        }
        return !reachesEnd;
    }

    /** 分支走到汇合点的最大跳数（衡量"外层程度"）；不可达返回 -1 */
    private static int maxDistanceToJoin(NodeModel fork, String joinName) {
        List<NodeModel> frontier = new ArrayList<>();
        Set<String> visited = new LinkedHashSet<>();
        for (TransitionModel out : fork.getOutputs()) {
            if (out.getTarget() != null && visited.add(out.getTarget().getName())) {
                frontier.add(out.getTarget());
            }
        }
        int d = 1;
        int found = -1;
        while (!frontier.isEmpty()) {
            List<NodeModel> next = new ArrayList<>();
            for (NodeModel cur : frontier) {
                if (joinName.equals(cur.getName())) {
                    found = Math.max(found, d);
                }
                for (TransitionModel tm : cur.getOutputs()) {
                    NodeModel target = tm.getTarget();
                    if (target != null && visited.add(target.getName())) {
                        next.add(target);
                    }
                }
            }
            frontier = next;
            d++;
        }
        return found;
    }

    // ═══ 任务变量读写 ═══

    public static Dict varsOf(ProcessTask task) {
        if (task == null) {
            return Dict.create();
        }
        Dict vars = FlowUtil.variableToDict(task.getVariable());
        return vars == null ? Dict.create() : vars;
    }

    @SuppressWarnings("unchecked")
    public static List<Map<String, Object>> scopesOf(Dict vars) {
        List<Map<String, Object>> result = new ArrayList<>();
        if (vars == null) {
            return result;
        }
        Object raw = vars.get(VAR_BRANCH_CTX);
        if (!(raw instanceof List)) {
            return result;
        }
        for (Object item : (List<Object>) raw) {
            if (item instanceof Map) {
                result.add(new LinkedHashMap<>((Map<String, Object>) item));
            }
        }
        return result;
    }

    public static List<Map<String, Object>> scopesOf(ProcessTask task) {
        return scopesOf(varsOf(task));
    }

    public static void putScopes(Dict vars, List<Map<String, Object>> scopes) {
        vars.put(VAR_BRANCH_CTX, scopes == null ? new ArrayList<>() : scopes);
    }

    @SuppressWarnings("unchecked")
    public static Map<String, Object> reapplyOf(Dict vars) {
        if (vars == null) {
            return null;
        }
        Object raw = vars.get(VAR_REAPPLY_CTX);
        if (!(raw instanceof Map)) {
            return null;
        }
        Map<String, Object> ctx = new LinkedHashMap<>((Map<String, Object>) raw);
        return ctx.isEmpty() ? null : ctx;
    }

    public static Map<String, Object> reapplyOf(ProcessTask task) {
        return reapplyOf(varsOf(task));
    }

    @SuppressWarnings("unchecked")
    public static List<Map<String, Object>> branchOf(Map<String, Object> reapply) {
        List<Map<String, Object>> result = new ArrayList<>();
        if (reapply == null) {
            return result;
        }
        Object raw = reapply.get(KEY_BRANCH);
        if (!(raw instanceof List)) {
            return result;
        }
        for (Object item : (List<Object>) raw) {
            if (item instanceof Map) {
                result.add(new LinkedHashMap<>((Map<String, Object>) item));
            }
        }
        return result;
    }

    public static Map<String, Object> findScope(List<Map<String, Object>> scopes, String joinName) {
        if (scopes == null || joinName == null) {
            return null;
        }
        for (Map<String, Object> s : scopes) {
            if (joinName.equals(asStr(s.get(KEY_JOIN)))) {
                return s;
            }
        }
        return null;
    }

    // ═══ 建单时计算分支归属 ═══

    public static List<Map<String, Object>> buildScopes(ProcessTask parent, ProcessModel model,
                                                        String nodeName, Long selfTaskId) {
        List<Map<String, Object>> statics = staticScopes(model, nodeName);
        if (statics.isEmpty()) {
            return statics;
        }
        List<Map<String, Object>> parentScopes = scopesOf(parent);
        long parentId = parent != null && parent.getId() != null ? parent.getId() : 0L;
        long selfId = selfTaskId != null ? selfTaskId : 0L;
        List<Map<String, Object>> result = new ArrayList<>();
        for (Map<String, Object> s : statics) {
            String fork = asStr(s.get(KEY_FORK));
            String join = asStr(s.get(KEY_JOIN));
            Map<String, Object> inherited = null;
            for (Map<String, Object> p : parentScopes) {
                if (fork.equals(asStr(p.get(KEY_FORK))) && join.equals(asStr(p.get(KEY_JOIN)))) {
                    inherited = p;
                    break;
                }
            }
            if (inherited != null) {
                result.add(scope(fork, join, asLong(inherited.get(KEY_ROUND)), asLong(inherited.get(KEY_ROOT))));
            } else {
                result.add(scope(fork, join, parentId, selfId));
            }
        }
        return result;
    }

    /** 分支根任务落库拿到 ID 后回填自身 root；返回是否发生回填 */
    public static boolean fillRootSelf(Dict vars, Long taskId) {
        if (vars == null || taskId == null) {
            return false;
        }
        List<Map<String, Object>> scopes = scopesOf(vars);
        boolean changed = false;
        for (Map<String, Object> s : scopes) {
            if (asLong(s.get(KEY_ROOT)) == 0L) {
                s.put(KEY_ROOT, taskId);
                changed = true;
            }
        }
        if (changed) {
            putScopes(vars, scopes);
        }
        return changed;
    }

    // ═══ 直返上下文 ═══

    public static Map<String, Object> newReapplyContext(String mode, Long sourceTaskId,
                                                        String sourceNode, List<Map<String, Object>> branch) {
        Map<String, Object> ctx = new LinkedHashMap<>();
        ctx.put(KEY_MODE, mode);
        ctx.put(KEY_SOURCE_TASK, sourceTaskId == null ? null : String.valueOf(sourceTaskId));
        ctx.put(KEY_SOURCE_NODE, sourceNode);
        ctx.put(KEY_BRANCH, branch == null ? new ArrayList<>() : branch);
        return ctx;
    }

    public static Dict stripReserved(Dict args) {
        if (args == null) {
            return Dict.create();
        }
        args.remove(VAR_BRANCH_CTX);
        args.remove(VAR_REAPPLY_CTX);
        return args;
    }

    public static Long requireSourceTaskId(Map<String, Object> ctx) {
        Long id = asLongObj(ctx.get(KEY_SOURCE_TASK));
        if (id == null || id <= 0L) {
            com.mldong.exception.ServiceException.throwBiz(99999999, "重提直返上下文缺少有效来源任务");
        }
        return id;
    }

    // ═══ 基础转换 ═══

    public static long asLong(Object v) {
        Long r = asLongObj(v);
        return r == null ? 0L : r;
    }

    public static Long asLongObj(Object v) {
        if (v == null) {
            return null;
        }
        if (v instanceof Number) {
            return ((Number) v).longValue();
        }
        String s = asStr(v).trim();
        if (s.isEmpty()) {
            return null;
        }
        try {
            return Long.parseLong(s);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /**
     * 字符串归一：某些栈的任务变量 JSON 往返后会把值二次编码成带引号的形态（如 "\"join1\""），
     * 直接比较会漏配分支归属，这里剥掉一层外层引号再比较。
     */
    public static String asStr(Object v) {
        if (v == null) {
            return null;
        }
        String s = String.valueOf(v);
        if (s.length() >= 2 && s.charAt(0) == '"' && s.charAt(s.length() - 1) == '"') {
            s = s.substring(1, s.length() - 1);
        }
        return s;
    }

    private static Map<String, Object> scope(String fork, String join, long round, long root) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put(KEY_FORK, fork);
        m.put(KEY_JOIN, join);
        m.put(KEY_ROUND, round);
        m.put(KEY_ROOT, root);
        return m;
    }

    public static List<Map<String, Object>> emptyScopes() {
        return Collections.emptyList();
    }
}
