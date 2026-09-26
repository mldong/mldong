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
public class PostProcessCustomService implements CustomDictService {
    private DictModel dictModel;
    private final FlowInterceptorScanner flowInterceptorScanner;
    @Override
    public DictModel getDictModel() {
        if(dictModel!=null) return dictModel;
        dictModel = new DictModel();
        dictModel.setName("PostProcessCustomService|流程后置拦截器");
        dictModel.setDictKey("wf_flow_interceptor_post_process");
        // UC-0431：同 PreProcessCustomService——扫描器背书的代码级注册表，值是类全名字符串 ⇒ 声明 dataType
        dictModel.setDataType(DictModel.DATA_TYPE_STRING);
        List<DictItemModel> items = new ArrayList<>();
        dictModel.setItems(items);
        List<FlowInterceptor> flowInterceptors = flowInterceptorScanner.getFlowInterceptors();
        flowInterceptors.sort(Comparator.comparingInt(FlowInterceptor::getOrder));
        flowInterceptors.stream().filter(item->item.getClass().getSimpleName().contains("Post")).forEach(item->{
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
        if ("wf_flow_interceptor_post_process".equalsIgnoreCase(Convert.toStr(args.get("dictType")))){
            return getDictModel();
        }
        return null;
	}
}
