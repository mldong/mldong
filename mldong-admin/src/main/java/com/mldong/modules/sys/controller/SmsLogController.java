package com.mldong.modules.sys.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.annotation.SaMode;
import com.mldong.base.CommonPage;
import com.mldong.base.CommonResult;
import com.mldong.base.IdParam;
import com.mldong.base.IdsParam;
import com.mldong.modules.sys.dto.SmsLogPageParam;
import com.mldong.modules.sys.dto.SmsLogParam;
import com.mldong.modules.sys.service.SmsLogService;
import com.mldong.modules.sys.vo.SmsLogVO;
import com.mldong.validation.Groups;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
/**
* <p>
    * 短信发送日志 前端控制器
    * </p>
*
* @author mldong
* @since 2026-07-23
*/
@RestController
@Tag(name = "短信发送日志管理")
@RequiredArgsConstructor
public class SmsLogController {
    private final SmsLogService smsLogService;
    /**
     * 添加短信发送日志
     * @param param
     * @return
     */
    @PostMapping("/sys/smsLog/save")
    @Operation(summary = "添加短信发送日志")
    @SaCheckPermission("sys:smsLog:save")
    public CommonResult<?> save(@RequestBody @Validated({Groups.Save.class}) SmsLogParam param) {
        smsLogService.save(param);
        return CommonResult.ok();
    }
    /**
     * 删除短信发送日志
     * @param param
     * @return
     */
    @PostMapping("/sys/smsLog/remove")
    @Operation(summary = "删除短信发送日志")
    @SaCheckPermission("sys:smsLog:remove")
    public CommonResult<?> remove(@RequestBody IdsParam param) {
        smsLogService.removeBatchByIds(param.getIds());
        return CommonResult.ok();
    }
    /**
     * 修改短信发送日志
     * @param param
     * @return
     */
    @PostMapping("/sys/smsLog/update")
    @Operation(summary = "修改短信发送日志")
    @SaCheckPermission("sys:smsLog:update")
    public CommonResult<?> update(@RequestBody @Validated({Groups.Update.class}) SmsLogParam param) {
        smsLogService.update(param);
        return CommonResult.ok();
    }
    /**
     * 查询单个短信发送日志
     * @param param
     * @return
     */
    @PostMapping("/sys/smsLog/detail")
    @Operation(summary = "查询单个短信发送日志")
    @SaCheckPermission(value={"sys:smsLog:detail","sys:smsLog:page"}, mode=SaMode.OR)
    public CommonResult<SmsLogVO> detail(@RequestBody IdParam param) {
        SmsLogVO smsLog = smsLogService.findById(param.getId());
        return CommonResult.data(smsLog);
    }
    /**
     *分页查询短信发送日志列表
     * @param param
     * @return
     */
    @PostMapping("/sys/smsLog/page")
    @Operation(summary = "分页查询短信发送日志列表")
    @SaCheckPermission("sys:smsLog:page")
    public CommonResult<CommonPage<SmsLogVO>> page(@RequestBody SmsLogPageParam param) {
        return CommonResult.data(smsLogService.page(param));
    }
}
