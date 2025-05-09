package com.mldong.base;

import cn.hutool.core.lang.Dict;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Schema(description = "通用返回结果")
@Data
public class CommonResult<T> {
    @Schema(description = "状态码（0：成功，其他失败）")
    private int code;
    @Schema(description = "消息描述")
    private String msg;
    @Schema(description = "返回的数据")
    private T data;

    public CommonResult(int code, String msg, T data) {
        this.code = code;
        this.msg = msg;
        this.data = data;
    }

    /**
     * 返回成功-提交类
     * @return
     */
    public static CommonResult<?> ok() {
        return new CommonResult<>(0, "成功", null );
    }
    /**
     * 返回成功-提交类
     * @param msg
     * @return
     */
    public static CommonResult<?> ok(String msg) {
        return new CommonResult<>(0, msg, null );
    }
    /**
     * 返回失败
     * @param code
     * @param msg
     * @return
     */
    public static CommonResult<?> fail(int code, String msg) {
        return new CommonResult<>(code, msg, null );
    }
    /**
     * 返回失败
     * @param code
     * @param msg
     * @return
     */
    public static CommonResult<?> fail(int code, String msg, Dict dict) {
        return new CommonResult<>(code, msg, dict );
    }
    /**
     * 返回成功-提交类
     * @param errEnum
     * @return
     */
    public static CommonResult<?> fail(ErrEnum errEnum) {
        return fail(errEnum.getCode(), errEnum.getMessage());
    }
    /**
     * 返回失败
     * @param errEnum
     * @return
     */
    public static CommonResult<?> fail(ErrEnum errEnum,Dict dict) {
        return fail(errEnum.getCode(), errEnum.getMessage(), dict);
    }
    /**
     * 返回成功-提交类
     * @param msg
     * @return
     */
    public static CommonResult<?> fail(String msg) {
        return fail(99999999, msg);
    }
    /**
     * 返回成功-提交类
     * @return
     */
    public static CommonResult data(Object data) {
        return new CommonResult(0, "成功", data );
    }
}
