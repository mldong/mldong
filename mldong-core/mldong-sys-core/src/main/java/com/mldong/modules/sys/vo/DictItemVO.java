package com.mldong.modules.sys.vo;

import com.mldong.modules.sys.entity.DictItem;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * <p>
 * 字典项
 * </p>
 *
 * @author mldong
 * @since 2023-09-21
 */
@Data
@Schema(name = "DictItemVO对象", description = "字典项VO")
public class DictItemVO extends DictItem {
}
