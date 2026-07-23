package com.mldong.modules.sys.sms.dict;

import com.mldong.dict.CustomDictService;
import com.mldong.dict.model.DictItemModel;
import com.mldong.dict.model.DictModel;
import com.mldong.modules.sys.sms.sender.SmsSenderHolder;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 短信厂商字典(动态获取已注册的 SmsSender)
 *
 * <p>从 {@link SmsSenderHolder} 获取所有已注册的 sender,
 * 前端下拉列表自动更新,新增 sender 无需改字典配置。</p>
 *
 * @author mldong
 * @date 2026-07-22
 */
@Component
@RequiredArgsConstructor
public class SmsProviderDictService implements CustomDictService {

    private final SmsSenderHolder smsSenderHolder;

    @Override
    public DictModel getByDictKey(Map<String, Object> args) {
        List<DictItemModel> items = smsSenderHolder.listProviders().stream()
                .map(name -> {
                    DictItemModel item = new DictItemModel();
                    item.setDictItemValue(name);
                    item.setName(smsSenderHolder.getProviderLabel(name));
                    return item;
                })
                .collect(Collectors.toList());

        DictModel dictModel = new DictModel();
        dictModel.setName("短信厂商");
        dictModel.setDictKey("sys_sms_provider");
        dictModel.setItems(items);
        return dictModel;
    }

    @Override
    public DictModel getDictModel() {
        return getByDictKey(null);
    }
}
