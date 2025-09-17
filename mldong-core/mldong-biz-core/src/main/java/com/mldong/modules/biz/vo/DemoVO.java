package com.mldong.modules.biz.vo;

import com.mldong.modules.biz.entity.Demo;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

/**
 * <p>
 * 演示
 * </p>
 *
 * @author mldong
 * @since 2023-12-28
 */
@Data
@Schema(name = "DemoVO对象", description = "演示VO")
public class DemoVO extends Demo {
    @Schema(description = "禁用的key列表")
    public List<String> $disabledKeyList;
    @Schema(description = "隐藏的key列表")
    public List<String> $hideKeyList;
    @Schema(description = "上传地址")
    private String uploadFullUrl;
}
