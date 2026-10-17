package com.mldong.modules.wf.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.annotation.SaMode;
import cn.hutool.core.lang.Dict;
import com.mldong.base.*;
import com.mldong.modules.wf.dto.ProcessDefinePageParam;
import com.mldong.modules.wf.enums.FlowConst;
import com.mldong.modules.wf.service.ProcessDefineService;
import com.mldong.modules.wf.service.ProcessInstanceService;
import com.mldong.modules.wf.vo.ProcessDefineVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
/**
* <p>
    * 流程定义 前端控制器
    * </p>
*
* @author mldong
* @since 2023-09-26
*/
@RestController
@Tag(name = "流程定义管理")
@RequiredArgsConstructor
public class ProcessDefineController {
    private final ProcessDefineService processDefineService;
    private final ProcessInstanceService processInstanceService;

    /**
     * 删除流程定义
     * @param param
     * @return
     */
    @PostMapping("/wf/processDefine/remove")
    @Operation(summary = "删除流程定义")
    @SaCheckPermission("wf:processDefine:remove")
    public CommonResult<?> remove(@RequestBody @Validated IdsParam param) {
        processDefineService.removeBatchByIds(param.getIds());
        return CommonResult.ok();
    }
    /**
     * 查询单个流程定义
     * @param param
     * @return
     */
    @PostMapping("/wf/processDefine/detail")
    @Operation(summary = "查询单个流程定义")
    @SaCheckPermission(value = {"wf:processDefine:detail","wf:processDesign:listByType"},mode = SaMode.OR)
    public CommonResult<ProcessDefineVO> detail(@RequestBody IdParam param) {
        ProcessDefineVO processDefine = processDefineService.findById(param.getId());
        return CommonResult.data(processDefine);
    }
    /**
     *分页查询流程定义列表
     * @param param
     * @return
     */
    @PostMapping("/wf/processDefine/page")
    @Operation(summary = "分页查询流程定义列表")
    @SaCheckPermission("wf:processDefine:page")
    public CommonResult<CommonPage<ProcessDefineVO>> page(@RequestBody ProcessDefinePageParam param) {
        return CommonResult.data(processDefineService.page(param));
    }
    /**
     * 启用/禁用流程定义
     * @param param
     * @return
     */
    @PostMapping("/wf/processDefine/upAndDown")
    @Operation(summary = "启用/禁用流程定义")
    @SaCheckPermission("wf:processDefine:upAndDown")
    public CommonResult<?> upAndDown(@RequestBody @Validated UpAndDownParam param) {
        processDefineService.upAndDown(param);
        return CommonResult.ok();
    }
    /**
     * 启动流程实例
     * @param args
     * @return
     */
    @PostMapping("/wf/processDefine/startAndExecute")
    @Operation(summary = "启动流程实例")
    @SaCheckPermission(value = {"wf:processDefine:startAndExecute","wf:processDesign:listByType"}, mode = SaMode.OR)
    public CommonResult<?> startAndExecute(@RequestBody Dict args) {
        Long processDefineId = args.getLong(FlowConst.PROCESS_DEFINE_ID_KEY);
        args.remove(FlowConst.PROCESS_DEFINE_ID_KEY);
        processInstanceService.startAndExecute(processDefineId,args);
        return CommonResult.ok();
    }
    /**
     * 根据名称查询单个流程定义
     * @param param
     * @return
     */
    @PostMapping("/wf/processDefine/getLastByName")
    @Operation(summary = "根据名称查询单个流程定义")
    @SaCheckPermission(value = {"wf:processDefine:detail","wf:processDesign:listByType","wf:processDefine:getLastByName"},mode = SaMode.OR)
    public CommonResult<ProcessDefineVO> getLastByName(@RequestBody Dict param) {
        ProcessDefineVO processDefine = processDefineService.getLastByName(param.getStr("processDefineName"));
        return CommonResult.data(processDefine);
    }
}
