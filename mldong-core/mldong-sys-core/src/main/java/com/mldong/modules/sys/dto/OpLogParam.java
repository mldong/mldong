package com.mldong.modules.sys.dto;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.io.Serializable;
import java.util.Date;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.Setter;
import jakarta.validation.constraints.*;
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
@Schema(name = "OpLogParam", description = "系统操作日志表")
public class OpLogParam implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "主键")
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @NotNull(message = "主键不能为空", groups = {Groups.Update.class})
    private Long id;

    @Schema(description = "名称")
    private String name;

    @Schema(description = "操作类型")
    private Byte opType;

    @Schema(description = "是否执行成功（Y-是，N-否）")
    private String success;

    @Schema(description = "具体消息")
    private String message;

    @Schema(description = "ip")
    private String ip;

    @Schema(description = "地址")
    private String location;

    @Schema(description = "浏览器")
    private String browser;

    @Schema(description = "操作系统")
    private String os;

    @Schema(description = "请求地址")
    private String url;

    @Schema(description = "类名称")
    private String className;

    @Schema(description = "方法名称")
    private String methodName;

    @Schema(description = "请求方式（GET POST PUT DELETE)")
    private String reqMethod;

    @Schema(description = "请求参数")
    private String param;

    @Schema(description = "返回结果")
    private String result;

    @Schema(description = "操作时间")
    private Date opTime;

    @Schema(description = "操作账号")
    private String account;

    @Schema(description = "扮演者账号")
    private String playUserAccount;

    @Schema(description = "请求编号")
    private String requestNo;

    @Schema(description = "签名数据（除ID外）")
    private String signValue;


}
