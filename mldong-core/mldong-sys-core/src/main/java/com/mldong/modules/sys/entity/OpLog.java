package com.mldong.modules.sys.entity;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.io.Serializable;
import java.util.Date;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Getter;
import lombok.Setter;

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
@ApiModel(value = "OpLog对象", description = "系统操作日志表")
public class OpLog implements Serializable  {

    private static final long serialVersionUID = 1L;

    @ApiModelProperty("主键")
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @ApiModelProperty("名称")
    private String name;

    @ApiModelProperty("操作类型")
    private Byte opType;

    @ApiModelProperty("是否执行成功（Y-是，N-否）")
    private String success;

    @ApiModelProperty("具体消息")
    private String message;

    @ApiModelProperty("ip")
    private String ip;

    @ApiModelProperty("地址")
    private String location;

    @ApiModelProperty("浏览器")
    private String browser;

    @ApiModelProperty("操作系统")
    private String os;

    @ApiModelProperty("请求地址")
    private String url;

    @ApiModelProperty("类名称")
    private String className;

    @ApiModelProperty("方法名称")
    private String methodName;

    @ApiModelProperty("请求方式（GET POST PUT DELETE)")
    private String reqMethod;

    @ApiModelProperty("请求参数")
    private String param;

    @ApiModelProperty("返回结果")
    private String result;

    @ApiModelProperty("操作时间")
    private Date opTime;

    @ApiModelProperty("操作账号")
    private String account;

    @ApiModelProperty("扮演者账号")
    private String playUserAccount;

    @ApiModelProperty("请求编号")
    private String requestNo;

    @ApiModelProperty("签名数据（除ID外）")
    private String signValue;

}
