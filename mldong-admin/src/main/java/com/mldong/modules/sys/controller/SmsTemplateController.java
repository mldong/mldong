package com.mldong.modules.sys.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.annotation.SaMode;
import com.mldong.base.CommonPage;
import com.mldong.base.CommonResult;
import com.mldong.base.IdParam;
import com.mldong.base.IdsParam;
import com.mldong.modules.sys.dto.SmsTemplatePageParam;
import com.mldong.modules.sys.dto.SmsTemplateParam;
import com.mldong.modules.sys.service.SmsTemplateService;
import com.mldong.modules.sys.vo.SmsTemplateVO;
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
    * 短信模板 前端控制器
    * </p>
*
* @author mldong
* @since 2026-07-23
*/
@RestController
@Tag(name = "短信模板管理")
@RequiredArgsConstructor
public class SmsTemplateController {
    private final SmsTemplateService smsTemplateService;
    /**
     * 添加短信模板
     * @param param
     * @return
     */
    @PostMapping("/sys/smsTemplate/save")
    @Operation(summary = "添加短信模板")
    @SaCheckPermission("sys:smsTemplate:save")
    public CommonResult<?> save(@RequestBody @Validated({Groups.Save.class}) SmsTemplateParam param) {
        smsTemplateService.save(param);
        return CommonResult.ok();
    }
    /**
     * 删除短信模板
     * @param param
     * @return
     */
    @PostMapping("/sys/smsTemplate/remove")
    @Operation(summary = "删除短信模板")
    @SaCheckPermission("sys:smsTemplate:remove")
    public CommonResult<?> remove(@RequestBody IdsParam param) {
        smsTemplateService.removeBatchByIds(param.getIds());
        return CommonResult.ok();
    }
    /**
     * 修改短信模板
     * @param param
     * @return
     */
    @PostMapping("/sys/smsTemplate/update")
    @Operation(summary = "修改短信模板")
    @SaCheckPermission("sys:smsTemplate:update")
    public CommonResult<?> update(@RequestBody @Validated({Groups.Update.class}) SmsTemplateParam param) {
        smsTemplateService.update(param);
        return CommonResult.ok();
    }
    /**
     * 查询单个短信模板
     * @param param
     * @return
     */
    @PostMapping("/sys/smsTemplate/detail")
    @Operation(summary = "查询单个短信模板")
    @SaCheckPermission(value={"sys:smsTemplate:detail","sys:smsTemplate:page"}, mode=SaMode.OR)
    public CommonResult<SmsTemplateVO> detail(@RequestBody IdParam param) {
        SmsTemplateVO smsTemplate = smsTemplateService.findById(param.getId());
        return CommonResult.data(smsTemplate);
    }
    /**
     *分页查询短信模板列表
     * @param param
     * @return
     */
    @PostMapping("/sys/smsTemplate/page")
    @Operation(summary = "分页查询短信模板列表")
    @SaCheckPermission("sys:smsTemplate:page")
    public CommonResult<CommonPage<SmsTemplateVO>> page(@RequestBody SmsTemplatePageParam param) {
        return CommonResult.data(smsTemplateService.page(param));
    }
}
