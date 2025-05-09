package com.mldong.modules.wf.dto;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.mldong.validation.Groups;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Getter;
import lombok.Setter;

import javax.validation.constraints.NotNull;
import java.io.Serializable;
import java.util.Date;
/**
 * <p>
 * 流程委托代理
 * </p>
 *
 * @author mldong
 * @since 2023-12-06
 */
@Getter
@Setter
@TableName("wf_process_surrogate")
@Schema(name = "ProcessSurrogateParam对象", description = "流程委托代理")
public class ProcessSurrogateParam implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "主键", required = true)
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @NotNull(message = "主键不能为空", groups = {Groups.Update.class})
    private Long id;

    @Schema(description = "流程名称")
    private String processName;

    @Schema(description = "授权人", required = true)
    @NotBlank(message = "授权人不能为空")
    private String operator;

    @Schema(description = "代理人", required = true)
    @NotBlank(message = "代理人不能为空")
    private String surrogate;

    @Schema(description = "授权开始时间")
    private Date startTime;

    @Schema(description = "授权结束时间")
    private Date endTime;

    @Schema(description = "是否启用")
    private Integer enabled;


}
