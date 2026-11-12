package com.mldong.modules.wf;

import com.mldong.exception.ServiceException;
import com.mldong.modules.wf.engine.cfg.Configuration;
import com.mldong.modules.wf.engine.model.ProcessModel;
import com.mldong.modules.wf.engine.model.TaskModel;
import com.mldong.modules.wf.engine.parser.ModelParser;
import com.mldong.modules.wf.enums.ProcessTaskTypeEnum;
import org.junit.Before;
import org.junit.Test;

import java.nio.charset.StandardCharsets;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.fail;

/**
 * 「节点级协办禁配（issues/252）」内置引擎解析期守卫验收。
 *
 * <p>契约＝规范 02 §4.4 ＋ issues/252 §5：taskType 折到协办(1) 的输入形
 * （1／"1"／"协办"／"SECONDARY" 大小写不敏感）一律解析期报错，逐字文案
 * 「节点[节点名]不允许配置协办任务类型（taskType=1）」；其余不可识别值（含 "Aidant"）
 * 维持 codeOf 既有静默回落主办（issues/245 口径），RECORD(2)／custom 记录行不受影响。</p>
 *
 * <p>纯解析验收：只走 ModelParser.parse，不起引擎/不连库，报错零写入；
 * 夹具形状沿 RecallCollectTest 的内联 JSON，既有测试期望值零改动。</p>
 *
 * @author mldong
 */
public class TaskTypeParseTest {

    private static final String MSG_REVIEW = "节点[review]不允许配置协办任务类型（taskType=1）";

    @Before
    public void setUp() {
        new Configuration();
    }

    // ═══ 夹具 ═══

    private static String node(String id, String type, String props, String text) {
        return "{\"id\":\"" + id + "\",\"type\":\"" + type + "\",\"x\":0,\"y\":0,"
                + "\"properties\":{" + props + "},\"text\":{\"value\":\"" + text + "\"}}";
    }

    private static String edge(String id, String from, String to) {
        return "{\"id\":\"" + id + "\",\"type\":\"snaker:transition\",\"sourceNodeId\":\"" + from
                + "\",\"targetNodeId\":\"" + to + "\",\"properties\":{}}";
    }

    /** start → apply → review → end；taskTypeJson 为 review 节点 taskType 的原始 JSON 片段（空串＝缺省不写键）。 */
    private static String flow(String taskTypeJson) {
        String reviewProps = "\"form\":\"form-review\",\"assignee\":\"userA\",\"performType\":0"
                + (taskTypeJson.isEmpty() ? "" : "," + taskTypeJson);
        return "{\"name\":\"tt-parse\",\"displayName\":\"协办禁配夹具\",\"type\":\"approval\",\"nodes\":["
                + node("start", "snaker:start", "", "开始") + ","
                + node("apply", "snaker:task",
                        "\"form\":\"apply-form\",\"assignee\":\"applicant\",\"taskType\":0,\"performType\":0", "发起申请") + ","
                + node("review", "snaker:task", reviewProps, "审批") + ","
                + node("end", "snaker:end", "", "结束")
                + "],\"edges\":["
                + edge("e1", "start", "apply") + ","
                + edge("e2", "apply", "review") + ","
                + edge("e3", "review", "end")
                + "]}";
    }

    private static ProcessModel parse(String flowJson) {
        return ModelParser.parse(flowJson.getBytes(StandardCharsets.UTF_8));
    }

    private static TaskModel reviewOf(ProcessModel model) {
        return (TaskModel) model.getNode("review");
    }

    private static void assertBanned(String taskTypeJson, String expectedMsg) {
        try {
            parse(flow(taskTypeJson));
            fail("应报解析期协办禁配错误：" + taskTypeJson);
        } catch (ServiceException e) {
            assertEquals(expectedMsg, e.getMessage());
        }
    }

    // ═══ 正向：折到协办(1) 的输入形一律解析期报错 ═══

    /** 格1：int 1／"1"／"协办"／"SECONDARY"（含大小写变体）→ 逐字报错。 */
    @Test
    public void test01_secondaryFormsBanned() {
        assertBanned("\"taskType\":1", MSG_REVIEW);
        assertBanned("\"taskType\":\"1\"", MSG_REVIEW);
        assertBanned("\"taskType\":\"协办\"", MSG_REVIEW);
        assertBanned("\"taskType\":\"SECONDARY\"", MSG_REVIEW);
        assertBanned("\"taskType\":\"secondary\"", MSG_REVIEW);
        assertBanned("\"taskType\":\"Secondary\"", MSG_REVIEW);
    }

    /** 格2：禁配零副作用——报错后合法定义照常解析；申请节点同样禁配，节点名进文案。 */
    @Test
    public void test02_banZeroSideEffects() {
        assertBanned("\"taskType\":1", MSG_REVIEW);
        // 报错后紧接着解析合法定义：解析器注册表无全局污染
        ProcessModel model = parse(flow("\"taskType\":0"));
        assertEquals(ProcessTaskTypeEnum.MAJOR, reviewOf(model).getTaskType());
        // 申请节点（首任务）配协办同样解析期报错
        String applyBanned = "{\"name\":\"tt-apply\",\"displayName\":\"申请节点禁配\",\"type\":\"approval\",\"nodes\":["
                + node("start", "snaker:start", "", "开始") + ","
                + node("apply", "snaker:task",
                        "\"form\":\"apply-form\",\"assignee\":\"applicant\",\"taskType\":\"协办\",\"performType\":0", "发起申请") + ","
                + node("end", "snaker:end", "", "结束")
                + "],\"edges\":["
                + edge("e1", "start", "apply") + ","
                + edge("e2", "apply", "end")
                + "]}";
        try {
            parse(applyBanned);
            fail("申请节点配协办应报解析期错误");
        } catch (ServiceException e) {
            assertEquals("节点[apply]不允许配置协办任务类型（taskType=1）", e.getMessage());
        }
    }

    // ═══ 回归：静默回落主办不变 ═══

    /** 格3：0／"Major"／缺省／"Aidant" 等不可识别值仍解析成功且回落主办。 */
    @Test
    public void test03_majorFallbackUnchanged() {
        String[] forms = {
                "\"taskType\":0", "\"taskType\":\"0\"", "\"taskType\":\"Major\"",
                "\"taskType\":\"MAJOR\"", "\"taskType\":\"主办\"", "\"taskType\":\"Aidant\"",
                "\"taskType\":\"Foo\"", "\"taskType\":\"\"", ""
        };
        for (String form : forms) {
            ProcessModel model = parse(flow(form));
            assertEquals("回落主办不变：" + form,
                    ProcessTaskTypeEnum.MAJOR, reviewOf(model).getTaskType());
        }
    }

    /** 格4：RECORD(2) 档不受影响——2／"2"／"记录"／"RECORD" 仍解析为 RECORD。 */
    @Test
    public void test04_recordUnchanged() {
        String[] forms = {"\"taskType\":2", "\"taskType\":\"2\"", "\"taskType\":\"记录\"", "\"taskType\":\"RECORD\""};
        for (String form : forms) {
            ProcessModel model = parse(flow(form));
            assertEquals("RECORD 档不变：" + form,
                    ProcessTaskTypeEnum.RECORD, reviewOf(model).getTaskType());
        }
    }

    /** 格5：custom 节点不走 TaskParser——properties 带 taskType 不触发禁配，记录行档不受影响。 */
    @Test
    public void test05_customNodeUnaffected() {
        String flowJson = "{\"name\":\"tt-custom\",\"displayName\":\"custom回归\",\"type\":\"approval\",\"nodes\":["
                + node("start", "snaker:start", "", "开始") + ","
                + node("apply", "snaker:task",
                        "\"form\":\"apply-form\",\"assignee\":\"applicant\",\"taskType\":0,\"performType\":0", "发起申请") + ","
                + node("record", "snaker:custom",
                        "\"clazz\":\"com.mldong.modules.wf.flow.handlers.DemoHandler\",\"methodName\":\"handle\",\"taskType\":1", "记录") + ","
                + node("end", "snaker:end", "", "结束")
                + "],\"edges\":["
                + edge("e1", "start", "apply") + ","
                + edge("e2", "apply", "record") + ","
                + edge("e3", "record", "end")
                + "]}";
        ProcessModel model = parse(flowJson);
        assertFalse("custom 节点不是 TaskModel，不吃协办禁配",
                model.getNode("record") instanceof TaskModel);
    }
}