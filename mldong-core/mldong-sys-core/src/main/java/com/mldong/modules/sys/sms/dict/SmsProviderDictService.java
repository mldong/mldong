package com.mldong.modules.sys.sms.dict;

import cn.hutool.core.convert.Convert;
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

    /** 短信厂商字典 key，供 getByDictKey 守卫判断使用 */
    static final String DICT_KEY_SMS_PROVIDER = "sys_sms_provider";

    private final SmsSenderHolder smsSenderHolder;

    @Override
    public DictModel getByDictKey(Map<String, Object> args) {
        // 守卫：仅当请求的 dictType 匹配 "sys_sms_provider" 时才返回数据
        if (!DICT_KEY_SMS_PROVIDER.equalsIgnoreCase(Convert.toStr(args.get("dictType")))) {
            return null;
        }
        return buildDictModel();
    }

    @Override
    public DictModel getDictModel() {
        return buildDictModel();
    }

    private DictModel buildDictModel() {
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
        dictModel.setDictKey(DICT_KEY_SMS_PROVIDER);
        // UC-0431：provider 取自代码里注册的 SmsSender Bean（不是库表），值就是厂商 key 字符串
        // ⇒ 静态字典，声明 dataType。播种器据此把 sys_dict.data_type 填成 1(字符串)。
        dictModel.setDataType(DictModel.DATA_TYPE_STRING);
        dictModel.setItems(items);
        return dictModel;
    }
}
