package com.mldong.modules.sys.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.hutool.core.lang.Dict;
import com.mldong.base.CommonPage;
import com.mldong.base.CommonResult;
import com.mldong.base.IdParam;
import com.mldong.base.IdsParam;
import com.mldong.dict.CustomDictService;
import com.mldong.dict.DictScanner;
import com.mldong.dict.model.DictModel;
import com.mldong.modules.sys.dto.DictPageParam;
import com.mldong.modules.sys.dto.DictParam;
import com.mldong.modules.sys.service.DictService;
import com.mldong.modules.sys.vo.DictVO;
import com.mldong.validation.Groups;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
* <p>
    * 字典 前端控制器
    * </p>
*
* @author mldong
* @since 2023-09-21
*/
@RestController
@Tag(name = "字典管理")
@RequiredArgsConstructor
public class DictController {
    private final DictService dictService;
    private final DictScanner dictScanner;
    private final List<CustomDictService> customDictServices;
    /**
     * 添加字典
     * @param param
     * @return
     */
    @PostMapping("/sys/dict/save")
    @Operation(summary = "添加字典")
    @SaCheckPermission("sys:dict:save")
    public CommonResult<?> save(@RequestBody @Validated({Groups.Save.class}) DictParam param) {
        dictService.save(param);
        return CommonResult.ok();
    }
    /**
     * 删除字典
     * @param param
     * @return
     */
    @PostMapping("/sys/dict/remove")
    @Operation(summary = "删除字典")
    @SaCheckPermission("sys:dict:remove")
    public CommonResult<?> remove(@RequestBody IdsParam param) {
        dictService.removeBatchByIds(param.getIds());
        return CommonResult.ok();
    }
    /**
     * 修改字典
     * @param param
     * @return
     */
    @PostMapping("/sys/dict/update")
    @Operation(summary = "修改字典")
    @SaCheckPermission("sys:dict:update")
    public CommonResult<?> update(@RequestBody @Validated({Groups.Update.class}) DictParam param) {
        dictService.update(param);
        return CommonResult.ok();
    }
    /**
     * 查询单个字典
     * @param param
     * @return
     */
    @PostMapping("/sys/dict/detail")
    @Operation(summary = "查询单个字典")
    @SaCheckPermission("sys:dict:detail")
    public CommonResult<DictVO> detail(@RequestBody IdParam param) {
        DictVO dict = dictService.findById(param.getId());
        return CommonResult.data(dict);
    }
    /**
     *分页查询字典列表
     * @param param
     * @return
     */
    @PostMapping("/sys/dict/page")
    @Operation(summary = "分页查询字典列表")
    @SaCheckPermission("sys:dict:page")
    public CommonResult<CommonPage<DictVO>> page(@RequestBody DictPageParam param) {
        return CommonResult.data(dictService.page(param));
    }
    @PostMapping("/sys/dict/getByDictType")
    @Operation(summary = "字典下拉")
    public CommonResult<List<Dict>> getByDictType(@RequestBody @Validated({DictParam.DictType.class}) DictParam param) {
        return CommonResult.data(dictService.getByDictType(param.getDictType()));
    }

    @PostMapping("/sys/dict/enumDictList")
    @Operation(summary = "枚举字典")
    public CommonResult<List<DictModel>> enumDictList() {
        return CommonResult.data(dictScanner.getDictList());
    }
    @PostMapping("/sys/dict/customDictList")
    @Operation(summary = "自定义字典")
    public CommonResult<List<DictModel>> customDictList() {
        // UC-0432 注册中心契约：清单请求时派生——每次现调 listDictModels() 聚合，
        // 一个服务多个字典属合法形态；getDictModel()!=null 的旧收集口退役
        //（其语义收敛为 default listDictModels() 的单主模型降级）。
        List<DictModel> dictList = new ArrayList<>();
        for (CustomDictService customDictService : customDictServices) {
            dictList.addAll(customDictService.listDictModels());
        }
        return CommonResult.data(dictList);
    }
    @PostMapping("/sys/dict/clearCache")
    @Operation(summary = "清空字典缓存")
    @SaCheckPermission("sys:dict:clearCache")
    public CommonResult<?> clearCache() {
        dictService.clearCache();
        return CommonResult.ok();
    }
    @PostMapping("/sys/dict/importTo")
    @Operation(summary = "导入字典数据")
    @SaCheckPermission(value = "sys:dict:importTo")
    public CommonResult<?> importTo(MultipartFile file) throws IOException {
        dictService.importTo(file.getInputStream());
        return CommonResult.ok();
    }
}
