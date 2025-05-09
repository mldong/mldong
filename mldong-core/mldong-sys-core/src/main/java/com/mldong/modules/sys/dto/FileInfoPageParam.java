package com.mldong.modules.sys.dto;

import com.mldong.base.PageParam;
import com.mldong.modules.sys.entity.FileInfo;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Schema(description = "文件信息分页参数")
@Data
// ==
public class FileInfoPageParam extends PageParam<FileInfo> {
}