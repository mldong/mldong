package com.mldong.modules.sys.vo;

import com.mldong.modules.sys.entity.Dict;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import java.util.List;

/**
 * <p>
 * 字典
 * </p>
 *
 * @author mldong
 * @since 2023-09-21
 */
@Data
@ApiModel(value = "DictVO对象", description = "字典VO")
public class DictVO extends Dict {
    @ApiModelProperty(value = "字典项")
    private List<DictItemVO> dictItemList;
}
