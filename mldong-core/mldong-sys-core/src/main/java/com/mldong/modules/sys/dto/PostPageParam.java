package com.mldong.modules.sys.dto;

import com.mldong.base.PageParam;
import com.mldong.modules.sys.entity.Post;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Schema(description = "岗位分页参数")
@Data
// ==
public class PostPageParam extends PageParam<Post> {
}