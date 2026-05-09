package com.mldong.modules.sys.controller;

import cn.dev33.satoken.annotation.SaIgnore;
import cn.dev33.satoken.stp.StpUtil;
import cn.hutool.core.convert.Convert;
import cn.hutool.core.lang.Dict;
import cn.hutool.core.util.ObjectUtil;
import cn.hutool.core.util.StrUtil;
import com.mldong.badge.BadgeConfigAggregator;
import com.mldong.badge.MenuBadgeConfig;
import com.mldong.base.*;
import com.mldong.context.constant.ConstantContextHolder;
import com.mldong.modules.dev.service.SchemaService;
import com.mldong.util.DesensitizeUtil;
import com.mldong.util.LowCodeServiceUtil;
import com.mldong.web.LoginUserHolder;
import com.mldong.web.QueryParamHolder;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * @author mldong
 * @date 2023/9/22
 */
@RestController
@Tag(name = "低代码相关接口")
@RequiredArgsConstructor
public class LowCodeController {
    private final BadgeConfigAggregator badgeConfigAggregator;
    private final SchemaService schemaService;
    @PostMapping("/{module}/{tableName}/select")
    @Operation(summary = "通用下拉接口")
    public CommonResult<List<LabelValueVO>> defaultSelect(
            @PathVariable("module") String module,
            @PathVariable("tableName")String tableName,
            @RequestBody @Validated Dict param) {
        if(!param.containsKey("pageSize")){
            param.put("pageSize", 1000);
        }
        return CommonResult.data(LowCodeServiceUtil.select(module,tableName,param));
    }
    @PostMapping("/{module}/{tableName}/querySchema")
    @Operation(summary = "通用高级搜索元数据接口")
    public CommonResult<?> defaultQuerySchema(
            @PathVariable("module") String module,
            @PathVariable("tableName")String tableName) {
        return CommonResult.data(LowCodeServiceUtil.buildQuerySchema(module,tableName) );
    }
    @PostMapping("/{module}/{tableName}/generateExportUrl")
    @Operation(summary = "获取导出下载链接")
    public CommonResult<Dict> defaultGenerateExportUrl(@PathVariable("module") String module,
                                                       @PathVariable("tableName")String tableName) {
        // 这里做一下鉴权
        StpUtil.checkLogin();
        if(!LoginUserHolder.me().isSuperAdmin()) {
            StpUtil.checkPermissionOr(
                    StrUtil.format("{}:{}:export", module, tableName),
                    StrUtil.format("{}:{}:generateExportUrl", module, tableName)
            );
        }
        if(ObjectUtil.equals(QueryParamHolder.me().getStr("exportScope"),"0")){
            // 如果存在配置，则直接返回，这个是文件服务器直接下载的模板
            String importTemplateUrl = ConstantContextHolder.getSysConfig(
                    StrUtil.format("{}:{}_import_template_url", module, tableName)
                            .toUpperCase(),
                    String.class,false
            );
            if(StrUtil.isNotEmpty(importTemplateUrl)){
                return CommonResult.data(Dict.create().set("url",importTemplateUrl));
            }
        }
        return CommonResult.data(LowCodeServiceUtil.generateExportUrl(module,tableName));
    }
    /**
     * 导出演示
     * @return
     */
    @GetMapping("/{module}/{tableName}/export")
    @Operation(summary = "导出数据")
    @SaIgnore
    public void export(@PathVariable("module") String module,
                       @PathVariable("tableName")String tableName,
                       @RequestParam() String token) {
        LowCodeServiceUtil.export(module, tableName, token);
    }
    @PostMapping("/{module}/{tableName}/downloadImportTemplate")
    @Operation(summary = "获取导入模板链接")
    public CommonResult<Dict> downloadImportTemplate(@PathVariable("module") String module,
                                                     @PathVariable("tableName")String tableName) {
        // 这里做一下鉴权
        StpUtil.checkLogin();
        if(!LoginUserHolder.me().isSuperAdmin()) {
            StpUtil.checkPermissionOr(
                    StrUtil.format("{}:{}:export", module, tableName),
                    StrUtil.format("{}:{}:importTo", module, tableName),
                    StrUtil.format("{}:{}:downloadImportTemplate", module, tableName)
            );
        }
        QueryParamHolder.me().put("exportScope","0");
        return CommonResult.data(LowCodeServiceUtil.generateExportUrl(module,tableName));
    }
    @RequestMapping(value = "/badgeConfig", method = {RequestMethod.GET, RequestMethod.POST})
    @Operation(summary = "获取菜单徽标配置")
    public CommonResult<List<MenuBadgeConfig>> getBadgeConfig() {
        return CommonResult.data(badgeConfigAggregator.getAllBadgeConfigs());
    }
    @PostMapping("/lowCode/{tableName}/page")
    @Operation(summary="根据表名称分页查询")
    public CommonResult<CommonPage<Dict>> tablePage(
            @PathVariable("tableName") String tableName,
            @RequestBody PageParam<Dict> param) {
        if(!LoginUserHolder.me().isSuperAdmin()) {
            StpUtil.checkPermissionOr(StrUtil.format("lowCode:{}:page", tableName));
        }
        if(schemaService.validateTableField(tableName, "is_deleted")){
            // 增加逻辑删除条件
            QueryParamHolder.me().put("m_EQ_isDeleted", YesNoEnum.NO.getCode());
        }
        if(schemaService.validateTableField(tableName, "apply_dept_id","apply_user_id")){
            // 存在申请部门id和申请用户id，做数据权限
            return CommonResult.data(LowCodeServiceUtil.tablePage(tableName, param, "apply_dept_id", "apply_user_id"));
        }
        if(schemaService.validateTableField(tableName, "dept_id","user_id")){
            // 存在申请部门id和申请用户id，做数据权限
            return CommonResult.data(LowCodeServiceUtil.tablePage(tableName, param, "dept_id", "user_id"));
        }
        return CommonResult.data(LowCodeServiceUtil.tablePage(tableName, param));
    }
    @PostMapping("/lowCode/{tableName}/detail")
    @Operation(summary="根据表名称获取数据详情")
    public CommonResult<CommonPage<Dict>> tableDetail(
            @PathVariable("tableName") String tableName,
            @RequestBody IdParam param) {
        if(!LoginUserHolder.me().isSuperAdmin()) {
            StpUtil.checkPermissionOr(StrUtil.format("lowCode:{}:page", tableName), StrUtil.format("lowCode:{}:detail", tableName));
        }
        return CommonResult.data(LowCodeServiceUtil.tableDetail(tableName, param.getId()));
    }
    @PostMapping("/lowCode/{tableName}/select")
    @Operation(summary="基于表名称通用下拉接口")
    public CommonResult<List<LabelValueVO>> tableSelect(
            @PathVariable("tableName") String tableName,
            @RequestBody PageParam<Dict> param) {

        String labelKey = Convert.toStr(param.getLabelKey(), "name");
        String valueKey = Convert.toStr(param.getValueKey(), "id");

        // 根据表字段自动应用数据权限
        if(schemaService.validateTableField(tableName, "apply_dept_id", "apply_user_id")){
            return CommonResult.data(LowCodeServiceUtil.tableSelect(tableName, labelKey, valueKey, param, "apply_dept_id", "apply_user_id"));
        }

        if(schemaService.validateTableField(tableName, "dept_id", "user_id")){
            return CommonResult.data(LowCodeServiceUtil.tableSelect(tableName, labelKey, valueKey, param, "dept_id", "user_id"));
        }
        List<LabelValueVO> result = LowCodeServiceUtil.tableSelect(tableName, labelKey, valueKey, param);
        DesensitizeUtil.applyDesensitization(result, tableName, labelKey, valueKey, param.getExtFieldNames());
        return CommonResult.data(result);
    }
}
