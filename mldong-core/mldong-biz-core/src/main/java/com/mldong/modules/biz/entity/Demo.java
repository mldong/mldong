package com.mldong.modules.biz.entity;
import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import java.io.Serializable;
import java.util.Date;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.Setter;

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
@Schema(name = "Demo对象", description = "演示")
public class Demo implements Serializable  {

    private static final long serialVersionUID = 1L;

    @Schema(description = "主键id")
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @Schema(description = "名称")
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

    @Schema(description = "创建时间")
    @TableField(fill = FieldFill.INSERT)
    private Date createTime;

    @Schema(description = "创建人")
    @TableField(fill = FieldFill.INSERT)
    private Long createUser;

    @Schema(description = "修改时间")
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private Date updateTime;

    @Schema(description = "修改人")
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private Long updateUser;

    @Schema(description = "是否删除")
    @TableField(fill = FieldFill.INSERT)
    @TableLogic
    private Integer isDeleted;

}
