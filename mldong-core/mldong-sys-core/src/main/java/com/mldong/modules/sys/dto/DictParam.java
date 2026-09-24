package com.mldong.modules.sys.dto;

import cn.afterturn.easypoi.excel.annotation.Excel;
import cn.afterturn.easypoi.excel.annotation.ExcelCollection;
import cn.afterturn.easypoi.excel.annotation.ExcelTarget;
import cn.hutool.core.lang.Dict;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.mldong.validation.Groups;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Getter;
import lombok.Setter;

import jakarta.validation.constraints.NotNull;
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
@Schema(name = "DictParam对象", description = "字典")
@ExcelTarget("DictParam")
public class DictParam implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "字典ID", required = true)
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @NotNull(message = "字典ID不能为空", groups = {Groups.Update.class})
    private Long id;

    @Schema(description = "字典名称", required = true)
    @NotBlank(message = "字典名称不能为空")
    @Excel(name = "字典名称")
    private String name;

    @Schema(description = "唯一编码", required = true)
    @NotBlank(message = "唯一编码不能为空")
    @Excel(name = "唯一编码")
    private String code;

    @Schema(description = "数据类型(1:字符串；2：整型)")
    @Excel(name = "数据类型")
    private Integer dataType;

    @Schema(description = "分组编码", required = true)
    @NotBlank(message = "分组编码不能为空")
    @Excel(name = "分组编码")
    private String groupCode;

    @Schema(description = "排序")
    @Excel(name = "排序")
    private Long sort;

    @Schema(description = "是否启用")
    @Excel(name = "是否启用",dict = "yes_no")
    private Integer enabled;

    @Schema(description = "备注")
    @Excel(name = "备注")
    private String remark;

    @Schema(description = "枚举编码")
    @NotBlank(message = "枚举编码不能为空",groups = {DictType.class})
    private String dictType;
    public interface DictType {}
    @Schema(description = "字典项",hidden = true)
    @ExcelCollection(name = "字典项")
    private List<DictItemParam> dictItemList;

    @Schema(description = "扩展参数")
    private Dict ext = Dict.create();

}
