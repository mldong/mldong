package com.mldong.modules.sys.dto;

import com.mldong.base.PageParam;
import com.mldong.modules.sys.entity.Menu;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Schema(description = "菜单分页参数")
@Data
// ==
public class MenuPageParam extends PageParam<Menu> {
    private Integer filterByUser;
    private String m_EQ_appCode;
}