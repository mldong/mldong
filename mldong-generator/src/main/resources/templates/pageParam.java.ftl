package ${package.Other};

import ${g.basePackage}.base.PageParam;
import ${package.Entity}.${entity};
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@ApiModel
@Data
// ==
public class ${entity}PageParam extends PageParam<${entity}> {
}