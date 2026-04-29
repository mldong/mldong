package ${package.Controller};

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.annotation.SaMode;
import ${g.basePackage}.base.CommonPage;
import ${g.basePackage}.base.CommonResult;
import ${g.basePackage}.base.IdParam;
import ${g.basePackage}.base.IdsParam;
import ${package.Entity?replace("entity","dto")}.${entity}PageParam;
import ${package.Entity?replace("entity","dto")}.${entity}Param;
import ${package.Service}.${table.serviceName};
import ${package.Entity?replace("entity","vo")}.${entity}VO;
import ${g.basePackage}.validation.Groups;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
<#if isTree>
import java.util.List;
import ${package.Entity}.${entity};
import cn.hutool.core.util.StrUtil;
</#if>
/**
* <p>
    * ${table.comment!} 前端控制器
    * </p>
*
* @author ${author}
* @since ${date}
*/
@RestController
@Tag(name = "${table.comment!}管理")
@RequiredArgsConstructor
public class ${entity}Controller {
    private final ${entity}Service ${table.entityPath}Service;
    /**
     * 添加${table.comment!}
     * @param param
     * @return
     */
    @PostMapping("/${package.ModuleName}/${table.entityPath}/save")
    @Operation(summary = "添加${table.comment!}")
    @SaCheckPermission("${package.ModuleName}:${table.entityPath}:save")
    public CommonResult<?> save(@RequestBody @Validated({Groups.Save.class}) ${entity}Param param) {
        ${table.entityPath}Service.save(param);
        return CommonResult.ok();
    }
    /**
     * 删除${table.comment!}
     * @param param
     * @return
     */
    @PostMapping("/${package.ModuleName}/${table.entityPath}/remove")
    @Operation(summary = "删除${table.comment!}")
    @SaCheckPermission("${package.ModuleName}:${table.entityPath}:remove")
    public CommonResult<?> remove(@RequestBody IdsParam param) {
        ${table.entityPath}Service.removeBatchByIds(param.getIds());
        return CommonResult.ok();
    }
    /**
     * 修改${table.comment!}
     * @param param
     * @return
     */
    @PostMapping("/${package.ModuleName}/${table.entityPath}/update")
    @Operation(summary = "修改${table.comment!}")
    @SaCheckPermission("${package.ModuleName}:${table.entityPath}:update")
    public CommonResult<?> update(@RequestBody @Validated({Groups.Update.class}) ${entity}Param param) {
        ${table.entityPath}Service.update(param);
        return CommonResult.ok();
    }
    /**
     * 查询单个${table.comment!}
     * @param param
     * @return
     */
    @PostMapping("/${package.ModuleName}/${table.entityPath}/detail")
    @Operation(summary = "查询单个${table.comment!}")
    @SaCheckPermission(value={"${package.ModuleName}:${table.entityPath}:detail","${package.ModuleName}:${table.entityPath}:page"}, mode=SaMode.OR)
    public CommonResult<${entity}VO> detail(@RequestBody IdParam param) {
        ${entity}VO ${table.entityPath} = ${table.entityPath}Service.findById(param.getId());
        return CommonResult.data(${table.entityPath});
    }
    /**
     *分页查询${table.comment!}列表
     * @param param
     * @return
     */
    @PostMapping("/${package.ModuleName}/${table.entityPath}/page")
    @Operation(summary = "分页查询${table.comment!}列表")
    @SaCheckPermission("${package.ModuleName}:${table.entityPath}:page")
    public CommonResult<CommonPage<${entity}VO>> page(@RequestBody ${entity}PageParam param) {
        return CommonResult.data(${table.entityPath}Service.page(param));
    }
	<#if isTree>
    /**
     *查询${table.comment!}列表
     * @param param
     * @return
     */
    @PostMapping("/${package.ModuleName}/${table.entityPath}/list")
    @Operation(summary = "查询${table.comment!}列表")
    @SaCheckPermission("${package.ModuleName}:${table.entityPath}:list")
    public CommonResult<List<${entity}>> list(@RequestBody ${entity}PageParam param) {
        if(StrUtil.isEmpty(param.getOrderBy())){
            param.setOrderBy("sort asc");
        }
        return CommonResult.data(${table.entityPath}Service.list(param.buildQueryWrapper()));
    }
    /**
     *查询${table.comment!}树
     * @param param
     * @return
     */
    @PostMapping("/${package.ModuleName}/${table.entityPath}/tree")
    @Operation(summary = "查询${table.comment!}树")
    @SaCheckPermission("${package.ModuleName}:${table.entityPath}:tree")
    public CommonResult<List<${entity}>> tree(@RequestBody ${entity}PageParam param) {
        return CommonResult.data(${table.entityPath}Service.tree(param));
    }
    </#if>
}
