package com.mldong.modules.biz.dto;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.io.Serializable;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Getter;
import lombok.Setter;

import jakarta.validation.constraints.*;
import com.mldong.validation.Groups;
/**
 * <p>
 * 演示
 * </p>
 *
 * @author mldong
 * @since 2023-12-28
 */
@Getter
@Setter
@TableName("biz_demo")
@Schema(name = "DemoParam对象", description = "演示")
public class DemoParam implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "主键id", required = true)
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @NotNull(message = "主键id不能为空", groups = {Groups.Update.class})
    private Long id;

    @Schema(description = "名称", required = true)
    @NotBlank(message = "名称不能为空")
    private String name;

    @Schema(description = "多行文本")
    private String inputTextArea;

    @Schema(description = "自动完成")
    private String autoComplete;

    @Schema(description = "开关")
    @JsonProperty("mSwitch")
    private String mSwitch;

    @Schema(description = "分割线")
    private String divider;

    @Schema(description = "远程下拉")
    private String apiSelect;

    @Schema(description = "字典")
    private String dict;

    @Schema(description = "远程树")
    private String apiTreeSelect;

    @Schema(description = "远程单选组")
    private String apiRadioGroup;

    @Schema(description = "远程多选组")
    private String apiCheckboxGroup;

    @Schema(description = "日期")
    private String datePicker;

    @Schema(description = "日期区间选择")
    private String rangePicker;

    @Schema(description = "远程级联选择")
    private String apiCascader;

    @Schema(description = "文件上传")
    private String upload;


}
