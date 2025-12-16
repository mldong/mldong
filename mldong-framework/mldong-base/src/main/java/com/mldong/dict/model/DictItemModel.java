package com.mldong.dict.model;

import cn.hutool.core.lang.Dict;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;

@Data
public class DictItemModel implements Serializable {

	/**
	 * 
	 */
	private static final long serialVersionUID = -3597276140499576903L;
	@Schema(description = "字典项名称")
	private String name;
	@Schema(description = "字典项值")
	private Object dictItemValue;
	@Schema(description = "字典项键")
	private String dictItemKey;
	@Schema(description = "扩展字段")
	private Dict ext;
	public String getName() {
		return name;
	}
	public void setName(String name) {
		this.name = name;
	}
}
