package ${package.Entity?replace("entity","dto")};

import ${g.basePackage}.base.PageParam;
import ${package.Entity}.${entity};
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Data
<#if springdoc>
@Schema(name = "${entity}PageParam", description = "${table.comment!}")
<#elseif swagger>
@ApiModel(value = "${entity}PageParam对象", description = "${table.comment!}")
</#if>
public class ${entity}PageParam extends PageParam<${entity}> {
}