package com.mldong.modules.app.controller;

import cn.dev33.satoken.annotation.SaIgnore;
import com.mldong.base.CommonResult;
import com.mldong.modules.app.dto.AppVersionCheckParam;
import com.mldong.modules.app.service.AppVersionService;
import com.mldong.modules.app.vo.AppVersionCheckVO;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/**
 * <p>
 * APP 升级管理 前端控制器（UC-0610）
 * </p>
 * <p>
 * 公开端点，免登录：走 {@code g.ignoreUrlList} 白名单 + {@code @SaIgnore}（AuthInterceptor 优先放行）。
 * HTTP 恒 200，错误只进 body 的 {@code code}；参数校验失败由 GlobalExceptionHandler
 * 统一映射为 99999999，业务侧不抛异常。
 * </p>
 *
 * @author mldong
 * @since 2026-09-20
 */
@RestController
@Api(tags = "APP 升级管理")
@RequiredArgsConstructor
@Slf4j
public class AppVersionController {
    private final AppVersionService appVersionService;

    /**
     * C 端检查升级（免登录，数据源蒲公英，不查库）
     *
     * @param param 平台 + 当前版本号
     * @return data 为升级信息；data 为 null 即无更新（含全部降级场景）
     */
    @PostMapping("/app/appVersion/check")
    @ApiOperation(value = "C 端检查升级（免登录，数据源蒲公英）")
    @SaIgnore
    public CommonResult<?> check(@RequestBody @Validated AppVersionCheckParam param) {
        AppVersionCheckVO vo;
        try {
            vo = appVersionService.check(param.getPlatform(), param.getVersionCode());
        } catch (Exception e) {
            // 兜底降级：升级检查的任何异常一律按“无更新”返回，绝不返回错误码（service 内部已全量降级）
            log.error("[appVersion] 检查异常，降级为无更新", e);
            vo = null;
        }
        // vo 为 null 时 CommonResult.data 的 data 字段为 null，序列化保留字面 "data":null 键
        return CommonResult.data(vo);
    }
}
