package com.mldong.modules.sys.dto;

import cn.hutool.core.lang.Dict;
import cn.afterturn.easypoi.excel.annotation.Excel;
import cn.afterturn.easypoi.excel.annotation.ExcelCollection;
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
import java.util.List;
/**
 * <p>
 * 字典
 * </p>
 *
 * @author mldong
 * @since 2023-09-21
 */
@Getter
@Setter
@TableName("sys_dict")
@ApiModel(value = "DictParam对象", description = "字典")
@ExcelTarget("DictParam")
public class DictParam implements Serializable {

    private static final long serialVersionUID = 1L;

    @ApiModelProperty(value = "字典ID", required = true)
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @NotNull(message = "字典ID不能为空", groups = {Groups.Update.class})
    private Long id;

    @ApiModelProperty(value = "字典名称", required = true)
    @NotBlank(message = "字典名称不能为空")
    @Excel(name = "字典名称")
    private String name;

    @ApiModelProperty(value = "唯一编码", required = true)
    @NotBlank(message = "唯一编码不能为空")
    @Excel(name = "唯一编码")
    private String code;

    @ApiModelProperty(value = "数据类型(1:字符串；2：整型)")
    @Excel(name = "数据类型",dict = "sys_dict_data_type")
    private Integer dataType;

    @ApiModelProperty(value = "分组编码", required = true)
    @NotBlank(message = "分组编码不能为空")
    @Excel(name = "分组编码",dict = "sys_dict_group_code")
    private String groupCode;

    @ApiModelProperty(value = "排序")
    @Excel(name = "排序")
    private Long sort;

    @ApiModelProperty(value = "是否启用")
    @Excel(name = "是否启用",dict = "yes_no")
    private Integer enabled;

    @ApiModelProperty(value = "备注")
    @Excel(name = "备注")
    private String remark;

    @ApiModelProperty(value = "枚举编码")
    @NotBlank(message = "枚举编码不能为空",groups = {DictType.class})
    private String dictType;
    public interface DictType {}
    @ExcelCollection(name = "字典项")
    private List<DictItemParam> dictItemList;

    @ApiModelProperty(value = "扩展字段")
    private Dict ext = Dict.create();

}
