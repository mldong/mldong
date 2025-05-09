package ${package.Entity?replace('entity','vo')};

import ${package.Entity}.${entity};
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * <p>
 * ${table.comment!}
 * </p>
 *
 * @author ${author}
 * @since ${date}
 */
@Data
@Schema(name = "${entity}VO对象", description = "${table.comment!}VO")
public class ${entity}VO extends ${entity} {
}
