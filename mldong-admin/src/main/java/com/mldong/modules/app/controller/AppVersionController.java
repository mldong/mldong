package com.mldong.modules.app.controller;

import cn.dev33.satoken.annotation.SaIgnore;
import com.mldong.base.CommonResult;
import com.mldong.modules.app.dto.AppVersionCheckParam;
import com.mldong.modules.app.service.AppVersionService;
import com.mldong.modules.app.vo.AppVersionCheckVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/**
 * <p>
 * APP 版本 前端控制器（UC-0610）
 * </p>
 * 免登录公开端点：@SaIgnore（AuthInterceptor 优先放行）+ application.yml 的 g.ignoreUrlList
 * 白名单双保险；契约要求 HTTP 恒 200，参数错走 code=99999999（GlobalExceptionHandler 对
 * MethodArgumentNotValidException 的既有映射，不自造码），其余一切情况为 code=0 + 字面 "data":null。
 *
 * @author mldong
 * @since 2026-09-21
 */
@Slf4j
@RestController
@Tag(name = "APP版本")
@RequiredArgsConstructor
public class AppVersionController {
    private final AppVersionService appVersionService;

    /**
     * APP 检查升级（不查库，数据源蒲公英）
     *
     * @param param platform + versionCode
     * @return 有更新时为 AppVersionCheckVO，无更新/任何降级时为 data=null
     */
    @PostMapping("/app/appVersion/check")
    @Operation(summary = "APP检查升级（免登录，数据源蒲公英）")
    @SaIgnore
    public CommonResult<?> check(@RequestBody @Validated AppVersionCheckParam param) {
        AppVersionCheckVO vo;
        try {
            vo = appVersionService.check(param.getPlatform(), param.getVersionCode());
        } catch (Exception e) {
            // 兜底：升级检查任何异常一律按"无更新"返回，绝不外泄为错误码（service 内部已全降级）
            log.error("[appVersion] 检查异常，降级为无更新", e);
            vo = null;
        }
        // vo 为 null 时 CommonResult 仍带 data 键（本栈无全局 NON_NULL），契约要求"无更新"= 字面 data:null
        return CommonResult.data(vo);
    }
}
