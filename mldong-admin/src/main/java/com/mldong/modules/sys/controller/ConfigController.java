package com.mldong.modules.sys.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.annotation.SaIgnore;
import cn.hutool.core.lang.Dict;
import cn.hutool.core.util.StrUtil;
import com.mldong.base.CommonPage;
import com.mldong.base.CommonResult;
import com.mldong.base.IdParam;
import com.mldong.base.IdsParam;
import com.mldong.context.constant.ConstantContext;
import com.mldong.modules.sys.dto.ConfigPageParam;
import com.mldong.modules.sys.dto.ConfigParam;
import com.mldong.modules.sys.service.ConfigService;
import com.mldong.modules.sys.vo.ConfigVO;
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
