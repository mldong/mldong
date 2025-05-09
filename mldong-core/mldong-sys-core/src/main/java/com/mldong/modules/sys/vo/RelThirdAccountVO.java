package com.mldong.modules.sys.vo;

import com.mldong.modules.sys.entity.RelThirdAccount;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * <p>
 * 关联的第三方账号
 * </p>
 *
 * @author mldong
 * @since 2024-08-19
 */
@Data
@Schema(name = "RelThirdAccountVO对象", description = "关联的第三方账号VO")
public class RelThirdAccountVO extends RelThirdAccount {
}
