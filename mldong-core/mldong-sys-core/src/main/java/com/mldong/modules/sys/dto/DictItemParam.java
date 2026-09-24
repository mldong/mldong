package com.mldong.modules.sys.dto;

import cn.hutool.core.lang.Dict;
import cn.afterturn.easypoi.excel.annotation.Excel;
import cn.afterturn.easypoi.excel.annotation.ExcelTarget;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.mldong.validation.Groups;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Getter;
import lombok.Setter;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import java.io.Serializable;
/**
 * <p>
 * 字典项
 * </p>
 *
 * @author mldong
 * @since 2023-09-21
 */
@Getter
@Setter
@TableName("sys_dict_item")
@ApiModel(value = "DictItemParam对象", description = "字典项")
@ExcelTarget("DictItemParam")
public class DictItemParam implements Serializable {

    private static final long serialVersionUID = 1L;

    @ApiModelProperty(value = "字典项ID", required = true)
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @NotNull(message = "字典项ID不能为空", groups = {Groups.Update.class})
    private Long id;

    @ApiModelProperty(value = "字典ID", required = true)
    @NotNull(message = "字典ID不能为空")
    private Long dictId;

    @ApiModelProperty(value = "字典项名称", required = true)
    @NotBlank(message = "字典项名称不能为空")
    @Excel(name = "字典项名称")
    private String name;

    @ApiModelProperty(value = "唯一编码", required = true)
    @NotBlank(message = "唯一编码不能为空")
    @Excel(name = "唯一编码")
    private String code;

    @ApiModelProperty(value = "排序")
    @Excel(name = "排序")
    private Long sort;

    @ApiModelProperty(value = "是否启用")
    @Excel(name = "是否启用",dict = "yes_no")
    private Integer enabled;

    @ApiModelProperty(value = "备注")
    @Excel(name = "备注")
    private String remark;

    @ApiModelProperty(value = "扩展字段")
    private Dict ext = Dict.create();

}
