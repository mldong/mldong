package com.mldong.modules.sys.dto;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.io.Serializable;
import java.util.Date;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Getter;
import lombok.Setter;
import javax.validation.constraints.*;
import com.mldong.validation.Groups;
/**
 * <p>
 * 系统操作日志表
 * </p>
 *
 * @author mldong
 * @since 2025-12-16
 */
@Getter
@Setter
@TableName("sys_op_log")
@ApiModel(value = "OpLogParam对象", description = "系统操作日志表")
public class OpLogParam implements Serializable {

    private static final long serialVersionUID = 1L;

    @ApiModelProperty(value = "主键", required = true)
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @NotNull(message = "主键不能为空", groups = {Groups.Update.class})
    private Long id;

    @ApiModelProperty(value = "名称")
    private String name;

    @ApiModelProperty(value = "操作类型")
    private Byte opType;

    @ApiModelProperty(value = "是否执行成功（Y-是，N-否）")
    private String success;

    @ApiModelProperty(value = "具体消息")
    private String message;

    @ApiModelProperty(value = "ip")
    private String ip;

    @ApiModelProperty(value = "地址")
    private String location;

    @ApiModelProperty(value = "浏览器")
    private String browser;

    @ApiModelProperty(value = "操作系统")
    private String os;

    @ApiModelProperty(value = "请求地址")
    private String url;

    @ApiModelProperty(value = "类名称")
    private String className;

    @ApiModelProperty(value = "方法名称")
    private String methodName;

    @ApiModelProperty(value = "请求方式（GET POST PUT DELETE)")
    private String reqMethod;

    @ApiModelProperty(value = "请求参数")
    private String param;

    @ApiModelProperty(value = "返回结果")
    private String result;

    @ApiModelProperty(value = "操作时间")
    private Date opTime;

    @ApiModelProperty(value = "操作账号")
    private String account;

    @ApiModelProperty(value = "扮演者账号")
    private String playUserAccount;

    @ApiModelProperty(value = "请求编号")
    private String requestNo;

    @ApiModelProperty(value = "签名数据（除ID外）")
    private String signValue;


}
