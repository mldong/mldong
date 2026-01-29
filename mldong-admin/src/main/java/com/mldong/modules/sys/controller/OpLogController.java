package com.mldong.modules.sys.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.annotation.SaMode;
import com.mldong.base.CommonPage;
import com.mldong.base.CommonResult;
import com.mldong.base.IdParam;
import com.mldong.base.IdsParam;
import com.mldong.modules.sys.dto.OpLogPageParam;
import com.mldong.modules.sys.dto.OpLogParam;
import com.mldong.modules.sys.service.OpLogService;
import com.mldong.modules.sys.vo.OpLogVO;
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
    * 系统操作日志表 前端控制器
    * </p>
*
* @author mldong
* @since 2025-12-16
*/
@RestController
@Tag(name = "系统操作日志表管理")
@RequiredArgsConstructor
public class OpLogController {
    private final OpLogService opLogService;
    /**
     * 添加系统操作日志表
     * @param param
     * @return
     */
    @PostMapping("/sys/opLog/save")
    @Operation(summary = "添加系统操作日志表")
    @SaCheckPermission("sys:opLog:save")
    public CommonResult<?> save(@RequestBody @Validated({Groups.Save.class}) OpLogParam param) {
        opLogService.save(param);
        return CommonResult.ok();
    }
    /**
     * 删除系统操作日志表
     * @param param
     * @return
     */
    @PostMapping("/sys/opLog/remove")
    @Operation(summary = "删除系统操作日志表")
    @SaCheckPermission("sys:opLog:remove")
    public CommonResult<?> remove(@RequestBody IdsParam param) {
        opLogService.removeBatchByIds(param.getIds());
        return CommonResult.ok();
    }
    /**
     * 修改系统操作日志表
     * @param param
     * @return
     */
    @PostMapping("/sys/opLog/update")
    @Operation(summary = "修改系统操作日志表")
    @SaCheckPermission("sys:opLog:update")
    public CommonResult<?> update(@RequestBody @Validated({Groups.Update.class}) OpLogParam param) {
        opLogService.update(param);
        return CommonResult.ok();
    }
    /**
     * 查询单个系统操作日志表
     * @param param
     * @return
     */
    @PostMapping("/sys/opLog/detail")
    @Operation(summary = "查询单个系统操作日志表")
    @SaCheckPermission(value = { "sys:opLog:detail", "sys:opLog:page","sys:opLog:update"}, mode=SaMode.OR)
    public CommonResult<OpLogVO> detail(@RequestBody IdParam param) {
        OpLogVO opLog = opLogService.findById(param.getId());
        return CommonResult.data(opLog);
    }
    /**
     *分页查询系统操作日志表列表
     * @param param
     * @return
     */
    @PostMapping("/sys/opLog/page")
    @Operation(summary = "分页查询系统操作日志表列表")
    @SaCheckPermission("sys:opLog:page")
    public CommonResult<CommonPage<OpLogVO>> page(@RequestBody OpLogPageParam param) {
        return CommonResult.data(opLogService.page(param));
    }
}
