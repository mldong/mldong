package com.mldong.modules.sys.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.annotation.SaIgnore;
import cn.dev33.satoken.stp.StpUtil;
import cn.hutool.core.lang.Dict;
import cn.hutool.core.util.StrUtil;
import com.mldong.base.CommonPage;
import com.mldong.base.CommonResult;
import com.mldong.base.IdParam;
import com.mldong.base.IdsParam;
import com.mldong.context.constant.ConstantContext;
import com.mldong.exception.ServiceException;
import com.mldong.modules.sys.dto.ConfigPageParam;
import com.mldong.modules.sys.dto.ConfigParam;
import com.mldong.modules.sys.dto.ConfigSingleParam;
import com.mldong.modules.sys.service.ConfigService;
import com.mldong.modules.sys.vo.ConfigVO;
import com.mldong.validation.Groups;
import com.mldong.web.LoginUserHolder;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.Locale;
import java.util.regex.Pattern;
/**
* <p>
    * 配置 前端控制器
    * </p>
*
* @author mldong
* @since 2023-09-21
*/
@RestController
@Tag(name = "配置管理")
@RequiredArgsConstructor
public class ConfigController {
    private static final Pattern CONFIG_CODE_PATTERN = Pattern.compile("^[A-Z][A-Z0-9_]*$");
    private final ConfigService configService;
    /**
     * 添加配置
     * @param param
     * @return
     */
    @PostMapping("/sys/config/save")
    @Operation(summary = "添加配置")
    @SaCheckPermission("sys:config:save")
    public CommonResult<?> save(@RequestBody @Validated({Groups.Save.class}) ConfigParam param) {
        configService.save(param);
        return CommonResult.ok();
    }
    /**
     * 删除配置
     * @param param
     * @return
     */
    @PostMapping("/sys/config/remove")
    @Operation(summary = "删除配置")
    @SaCheckPermission("sys:config:remove")
    public CommonResult<?> remove(@RequestBody IdsParam param) {
        configService.removeBatchByIds(param.getIds());
        return CommonResult.ok();
    }
    /**
     * 修改配置
     * @param param
     * @return
     */
    @PostMapping("/sys/config/update")
    @Operation(summary = "修改配置")
    @SaCheckPermission("sys:config:update")
    public CommonResult<?> update(@RequestBody @Validated({Groups.Update.class}) ConfigParam param) {
        configService.update(param);
        return CommonResult.ok();
    }
    /**
     * 查询单个配置
     * @param param
     * @return
     */
    @PostMapping("/sys/config/detail")
    @Operation(summary = "查询单个配置")
    @SaCheckPermission("sys:config:detail")
    public CommonResult<ConfigVO> detail(@RequestBody IdParam param) {
        ConfigVO config = configService.findById(param.getId());
        return CommonResult.data(config);
    }
    /**
     * 查询单配置详情（动态菜单 single 组件）
     * @param param
     * @return
     */
    @PostMapping("/sys/config/singleDetail")
    @Operation(summary = "查询单配置详情")
    public CommonResult<ConfigVO> singleDetail(@RequestBody ConfigSingleParam param) {
        checkSinglePermission(param.getCode());
        ConfigVO config = configService.findByCode(param.getCode());
        if (config == null) {
            ServiceException.throwBiz(99999999, "配置不存在");
        }
        return CommonResult.data(config);
    }
    /**
     * 更新单配置内容（动态菜单 single 组件，仅更新 content）
     * @param param
     * @return
     */
    @PostMapping("/sys/config/singleUpdate")
    @Operation(summary = "更新单配置内容")
    public CommonResult<?> singleUpdate(@RequestBody ConfigSingleParam param) {
        checkSinglePermission(param.getCode());
        if (configService.findByCode(param.getCode()) == null) {
            ServiceException.throwBiz(99999999, "配置不存在");
        }
        boolean success = configService.updateSingleContent(param.getCode(), param.getContent());
        if (!success) {
            ServiceException.throwBiz(99999999, "更新配置失败");
        }
        return CommonResult.ok();
    }
    /**
     * 单配置接口权限校验：仅要求登录态，进入方法后按配置编码派生权限码 sys:config:{slug}
     * @param code
     */
    private void checkSinglePermission(String code) {
        StpUtil.checkLogin();
        if (StrUtil.isBlank(code) || !CONFIG_CODE_PATTERN.matcher(code).matches()) {
            ServiceException.throwBiz(99999999, "配置编码格式不正确");
        }
        if (LoginUserHolder.me() == null || !LoginUserHolder.me().isSuperAdmin()) {
            String slug = code.toLowerCase(Locale.ROOT).replace('_', '-');
            StpUtil.checkPermissionOr(StrUtil.format("sys:config:{}", slug));
        }
    }
    /**
     *分页查询配置列表
     * @param param
     * @return
     */
    @PostMapping("/sys/config/page")
    @Operation(summary = "分页查询配置列表")
    @SaCheckPermission("sys:config:page")
    public CommonResult<CommonPage<ConfigVO>> page(@RequestBody ConfigPageParam param) {
        return CommonResult.data(configService.page(param));
    }
    /**
     * 查询公开配置
     * @return
     */
    @PostMapping("/sys/config/public")
    @Operation(summary = "查询公开配置")
    @SaIgnore
    public CommonResult<Dict> publicMap() {
        Dict publicMap = Dict.create();
        ConstantContext.me().forEach((k, v)->{
            if(StrUtil.startWithAnyIgnoreCase(k,"PUBLIC")){
                publicMap.put(k,v);
            }
        });
        return CommonResult.data(publicMap);
    }
}
