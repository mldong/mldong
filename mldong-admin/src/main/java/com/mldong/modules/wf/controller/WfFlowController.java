package com.mldong.modules.wf.controller;

import cn.dev33.satoken.stp.StpUtil;
import cn.hutool.core.convert.Convert;
import com.mldong.jeeflow.core.ServiceContext;
import com.mldong.jeeflow.facade.JeeflowFacade;
import com.mldong.jeeflow.spi.IActionPermissionProvider;
import com.mldong.web.LoginUserHolder;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import javax.servlet.http.HttpServletRequest;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * jeeflow 统一门面转发控制器
 *
 * <p>一个 {@code /wf/**} 入口转发 {@link JeeflowFacade} 全部 action（对齐 boot2/boot3 端点）。
 * 权限码由 {@link IActionPermissionProvider} SPI 提供（引擎内置默认实现：默认
 * {@code wf:{action:/→:}}、boot3 注解 OR 语义、无注解放行），sa-token 执行校验。</p>
 *
 * <p>v1.8.3 起 facade 已内置：boot3 顶层 JSON（updateDefine）、批量删除/上下架（{ids}）、
 * bizData 读侧——本控制器仅保留 listByType 返回结构转换（facade 返回 Map&lt;type, items&gt;，
 * boot3 前端约定数组 [{type, title, items}]）。</p>
 *
 * @author mldong
 */
@RestController
@Api(tags = "工作流门面转发")
@RequiredArgsConstructor
public class WfFlowController {
    private final JeeflowFacade jeeflowFacade;

    /**
     * 统一入口
     */
    @ApiOperation("工作流统一入口")
    @PostMapping("/wf/**")
    public Map<String, Object> flow(HttpServletRequest request, @RequestBody(required = false) Map<String, Object> body) {
        String uri = request.getRequestURI();
        String contextPath = request.getContextPath();
        String action = uri.substring(contextPath.length() + "/wf/".length());
        // 1. 权限校验（权限码 SPI）
        checkPermission(action);
        // 2. 注入操作人（门面约定 args.operator）
        if (body == null) {
            body = new LinkedHashMap<>();
        }
        body.put("operator", LoginUserHolder.getUserId().toString());
        // 3. listByType 返回结构转换（其余 action 全部直接转发）
        if ("processDesign/listByType".equals(action)) {
            return designListByType(body);
        }
        // 4. 门面转发（字段契约已由 jeeflow 内置：ext/instanceExt/displayName/version/formData/taskFormData/
        //    jsonObject/activeTaskList/isFirstTaskNode/TIME_FMT/approvalRecord.ext，见 issue 05/15）
        return jeeflowFacade.flow(action, body);
    }

    /**
     * 权限校验：superAdmin 万能权限（框架语义）放行；其余按权限码 SPI（引擎内置默认）校验
     */
    private void checkPermission(String action) {
        // superAdmin 万能权限（与 AuthInterceptor 语义一致：手动校验需自行放行，sa-token 只认 permCode）
        com.mldong.auth.LoginUser loginUser = LoginUserHolder.me();
        if (loginUser != null && loginUser.isSuperAdmin()) {
            return;
        }
        IActionPermissionProvider provider = ServiceContext.find(IActionPermissionProvider.class);
        String[] codes = provider == null ? null : provider.permissionCodes(action);
        if (codes != null && codes.length > 0) {
            StpUtil.checkPermissionOr(codes);
        }
    }

    /**
     * processDesign/listByType 返回结构转换：facade 返回 {@code Map<type, items>}，
     * boot3 前端（apply-list.vue）约定数组 {@code [{type, title, items}]}（title 前端有字典 fallback）。
     * items 字段（processDefineId/displayName/icon/remark/jsonObject）由 facade 直接提供。
     */
    @SuppressWarnings("unchecked")
    private Map<String, Object> designListByType(Map<String, Object> body) {
        Map<String, Object> result = jeeflowFacade.flow("processDesign/listByType", body);
        if (!isOk(result)) {
            return result;
        }
        List<Map<String, Object>> res = new ArrayList<>();
        Object data = result.get("data");
        if (data instanceof Map) {
            // 契约分组序（issues/99）：引擎 map 遍历序不作契约，转数组前按
            // 「type 数值优先升序」排 key（六语言集成层同一契约，见 spec 06-facade）
            List<String> keys = new ArrayList<>(((Map<String, Object>) data).keySet());
            keys.sort(WfFlowController::typeCompare);
            for (String key : keys) {
                Object value = ((Map<String, Object>) data).get(key);
                Map<String, Object> typeVO = new LinkedHashMap<>();
                typeVO.put("type", key);
                typeVO.put("title", "");
                typeVO.put("items", value);
                res.add(typeVO);
            }
        }
        return ok(res);
    }

    /**
     * listByType 分组序契约比较器（issues/99）：type 可解析为整数按数值升序，
     * 否则按字符串升序；数值型 type 排前、非数值型排后。六语言集成层同一契约
     *（spec 06-facade §listByType 分组序契约）。
     */
    private static int typeCompare(String a, String b) {
        long an;
        boolean aInt;
        try {
            an = Long.parseLong(a);
            aInt = true;
        } catch (NumberFormatException e) {
            an = 0L;
            aInt = false;
        }
        long bn;
        boolean bInt;
        try {
            bn = Long.parseLong(b);
            bInt = true;
        } catch (NumberFormatException e) {
            bn = 0L;
            bInt = false;
        }
        if (aInt && bInt) {
            return Long.compare(an, bn);
        }
        if (aInt) {
            return -1;
        }
        if (bInt) {
            return 1;
        }
        return a.compareTo(b);
    }

    private Map<String, Object> ok() {
        Map<String, Object> ok = new LinkedHashMap<>();
        ok.put("code", 0);
        ok.put("msg", "成功");
        return ok;
    }

    private Map<String, Object> ok(Object data) {
        Map<String, Object> ok = ok();
        ok.put("data", data);
        return ok;
    }

    private boolean isOk(Map<String, Object> result) {
        return result != null && Convert.toInt(result.get("code"), -1) == 0;
    }
}
