package com.mldong.modules.sys.dto;

import cn.afterturn.easypoi.excel.annotation.Excel;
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
@Schema(name = "DictItemParam对象", description = "字典项")
@ExcelTarget("DictItemParam")
public class DictItemParam implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "字典项ID", required = true)
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @NotNull(message = "字典项ID不能为空", groups = {Groups.Update.class})
    private Long id;

    @Schema(description = "字典ID", required = true)
    @NotNull(message = "字典ID不能为空")
    private Long dictId;

    @Schema(description = "字典项名称", required = true)
    @NotBlank(message = "字典项名称不能为空")
    @Excel(name = "字典项名称")
    private String name;

    @Schema(description = "唯一编码", required = true)
    @NotBlank(message = "唯一编码不能为空")
    @Excel(name = "唯一编码")
    private String code;

    @Schema(description = "排序")
    @Excel(name = "排序")
    private Long sort;

    @Schema(description = "是否启用")
    @Excel(name = "是否启用",dict = "yes_no")
    private Integer enabled;

    @Schema(description = "备注")
    @Excel(name = "备注")
    private String remark;

    @Schema(description = "扩展参数")
    private Dict ext = Dict.create();

}
