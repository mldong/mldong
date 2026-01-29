package com.mldong.modules.sys.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.annotation.SaMode;
import com.mldong.base.CommonPage;
import com.mldong.base.CommonResult;
import com.mldong.base.IdParam;
import com.mldong.base.IdsParam;
import com.mldong.modules.sys.dto.VisLogPageParam;
import com.mldong.modules.sys.dto.VisLogParam;
import com.mldong.modules.sys.service.VisLogService;
import com.mldong.modules.sys.vo.VisLogVO;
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
    * 系统访问日志表 前端控制器
    * </p>
*
* @author mldong
* @since 2024-02-06
*/
@RestController
@Tag(name = "系统访问日志表管理")
@RequiredArgsConstructor
public class VisLogController {
    private final VisLogService visLogService;
    /**
     * 添加系统访问日志表
     * @param param
     * @return
     */
    @PostMapping("/sys/visLog/save")
    @Operation(summary = "添加系统访问日志表")
    @SaCheckPermission("sys:visLog:save")
    public CommonResult<?> save(@RequestBody @Validated({Groups.Save.class}) VisLogParam param) {
        visLogService.save(param);
        return CommonResult.ok();
    }
    /**
     * 删除系统访问日志表
     * @param param
     * @return
     */
    @PostMapping("/sys/visLog/remove")
    @Operation(summary = "删除系统访问日志表")
    @SaCheckPermission("sys:visLog:remove")
    public CommonResult<?> remove(@RequestBody IdsParam param) {
        visLogService.removeBatchByIds(param.getIds());
        return CommonResult.ok();
    }
    /**
     * 修改系统访问日志表
     * @param param
     * @return
     */
    @PostMapping("/sys/visLog/update")
    @Operation(summary = "修改系统访问日志表")
    @SaCheckPermission("sys:visLog:update")
    public CommonResult<?> update(@RequestBody @Validated({Groups.Update.class}) VisLogParam param) {
        visLogService.update(param);
        return CommonResult.ok();
    }
    /**
     * 查询单个系统访问日志表
     * @param param
     * @return
     */
    @PostMapping("/sys/visLog/detail")
    @Operation(summary = "查询单个系统访问日志表")
    @SaCheckPermission(value ={ "sys:visLog:detail", "sys:visLog:page","sys:visLog:update"}, mode= SaMode.OR)
    public CommonResult<VisLogVO> detail(@RequestBody IdParam param) {
        VisLogVO visLog = visLogService.findById(param.getId());
        return CommonResult.data(visLog);
    }
    /**
     *分页查询系统访问日志表列表
     * @param param
     * @return
     */
    @PostMapping("/sys/visLog/page")
    @Operation(summary = "分页查询系统访问日志表列表")
    @SaCheckPermission("sys:visLog:page")
    public CommonResult<CommonPage<VisLogVO>> page(@RequestBody VisLogPageParam param) {
        return CommonResult.data(visLogService.page(param));
    }
}
