package com.mldong.dict.model;

import cn.hutool.core.collection.CollectionUtil;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.mldong.base.LabelValueVO;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;
import java.util.List;
import java.util.stream.Collectors;

@Data
public class DictModel implements Serializable{

	private static final long serialVersionUID = -832930180178912158L;

	/**
	 * 数据类型码表：字符串。
	 * <p>UC-0431：与 {@code sys_dict.data_type}、sys 模块 {@code DictDataType} 同码表。
	 * DictScanner 在 mldong-base，不能反向依赖 mldong-sys-core 的枚举，故码表常量落在这里。</p>
	 */
	public static final int DATA_TYPE_STRING = 1;
	/**
	 * 数据类型码表：数值（同 {@link #DATA_TYPE_STRING} 的来源说明）
	 */
	public static final int DATA_TYPE_NUMBER = 2;

	@Schema(description = "字典名称")
	private String name;

	@Schema(description = "字典唯一编码")
	private String dictKey;
	/**
	 * 数据类型(1:字符串;2:数值)，与 sys_dict.data_type 同码表。
	 * <p>UC-0431（framework issue 2026-09-26）：{@code enumDictList}/{@code customDictList} 是
	 * i18n 枚举入库播种器的唯一采集源，种子行必须忠实回填 data_type——缺这个值播种器只能靠
	 * "值是不是全数字"猜，{@code "0"}/{@code "1"} 这类字符串值必撞车，猜错则 getByDictType 走 DB
	 * 命中后 coerce 出 {@code 1} vs {@code "1"} 的静默错位。</p>
	 * <p>枚举路径由 {@code CodedEnum.getDataType()} 背书恒有值；SPI 路径由实现自己声明，
	 * 动态数据源实现留空，空值兼作「播种排除」标记（快照会过期的字典本就不该入库）。
	 * 留空时响应不出该键，禁止 {@code "dataType": null}。</p>
	 */
	@Schema(description = "数据类型(1:字符串;2:数值)，与 sys_dict.data_type 同码表；动态数据源留空且不出键")
	@JsonInclude(JsonInclude.Include.NON_NULL)
	private Integer dataType;
	/**
	 * 字典项
	 */
	@Schema(description = "字典项集合")
	private List<DictItemModel> items;

	/**
	 * 将label value转成dictModel
	 * @param list
	 * @return
	 */
	public static DictModel toDictModel(List<LabelValueVO> list) {
		if(CollectionUtil.isEmpty(list)) return null;
		DictModel dictModel = new DictModel();
		dictModel.setName("默认转换");
		dictModel.setDictKey("default");
		dictModel.setItems(list.stream().map(item->{
			DictItemModel vo = new DictItemModel();
			vo.setName(item.getLabel());
			vo.setDictItemValue(item.getValue());
			return vo;
		}).collect(Collectors.toList()));
		return dictModel;
	}
}
