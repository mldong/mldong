package com.mldong.modules.wf.flow.interceptors;

import cn.hutool.core.convert.Convert;
import com.mldong.dict.CustomDictService;
import com.mldong.dict.model.DictItemModel;
import com.mldong.dict.model.DictModel;
import com.mldong.modules.wf.engine.FlowInterceptor;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
@Component
@RequiredArgsConstructor
public class PreProcessCustomService implements CustomDictService {
    private DictModel dictModel;
    private final FlowInterceptorScanner flowInterceptorScanner;
    @Override
    public DictModel getDictModel() {
        if(dictModel!=null) return dictModel;
        dictModel = new DictModel();
        dictModel.setName("PreProcessCustomService|流程前置拦截器");
        dictModel.setDictKey("wf_flow_interceptor_pre_process");
        // UC-0431：拦截器来自 FlowInterceptorScanner 扫到的 Bean（代码背书，非库表），值是类全名
        // 字符串 ⇒ 静态字典，声明 dataType。（boot4 无内置 wf 模块，同名实现见 jeeflow 集成壳）
        dictModel.setDataType(DictModel.DATA_TYPE_STRING);
        List<DictItemModel> items = new ArrayList<>();
        dictModel.setItems(items);
        List<FlowInterceptor> flowInterceptors = flowInterceptorScanner.getFlowInterceptors();
        flowInterceptors.sort(Comparator.comparingInt(FlowInterceptor::getOrder));
        flowInterceptors.stream().filter(item->item.getClass().getSimpleName().contains("Pre")).forEach(item->{
            DictItemModel dictItem = new DictItemModel();
            dictItem.setName(item.getMessage());
            dictItem.setDictItemKey(item.getClass().getName());
            dictItem.setDictItemValue(item.getClass().getName());
            items.add(dictItem);
        });
        return dictModel;
    }

    @Override
    public DictModel getByDictKey(Map<String, Object> args) {
        if ("wf_flow_interceptor_pre_process".equalsIgnoreCase(Convert.toStr(args.get("dictType")))){
            return getDictModel();
        }
        return null;
	}
}
