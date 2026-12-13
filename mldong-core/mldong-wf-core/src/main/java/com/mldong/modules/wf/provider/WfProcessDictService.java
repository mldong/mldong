package com.mldong.modules.wf.provider;

import cn.hutool.core.convert.Convert;
import cn.hutool.core.util.StrUtil;
import com.mldong.dict.CustomDictService;
import com.mldong.dict.model.DictItemModel;
import com.mldong.dict.model.DictModel;
import com.mldong.jeeflow.interceptor.AssignmentHandler;
import com.mldong.jeeflow.interceptor.CandidateHandler;
import com.mldong.jeeflow.interceptor.FlowInterceptor;
import com.mldong.jeeflow.metadata.EnumDictRegistry;
import com.mldong.jeeflow.metadata.HandlerMeta;
import com.mldong.jeeflow.metadata.HandlerRegistry;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 流程字典服务（v1.4.0 引擎元数据能力的消费端）
 *
 * <p>覆盖流程设计器与列表页依赖的字典：</p>
 * <ul>
 *   <li>引擎内置枚举字典（状态/提交类型等 7 个 key）——{@link EnumDictRegistry}，与引擎值天然一致</li>
 *   <li>SPI 实现清单（参与人/候选用户处理类、前置/后置拦截器 4 个 key）——{@link HandlerRegistry}，
 *       由业务模块注册自身 handler 元数据</li>
 * </ul>
 * <p>数据库字典（wf_process_type 等）与框架枚举（yes_no）不在此处理。</p>
 *
 * @author mldong
 */
@Component
@RequiredArgsConstructor
public class WfProcessDictService implements CustomDictService {
    private final HandlerRegistry handlerRegistry;
    private final EnumDictRegistry enumDictRegistry = new EnumDictRegistry();

    @Override
    public DictModel getByDictKey(Map<String, Object> args) {
        String dictType = Convert.toStr(args.get("dictType"));
        if (StrUtil.isBlank(dictType)) {
            return null;
        }
        // 1. 引擎内置枚举字典
        if (enumDictRegistry.listDictKeys().contains(dictType)) {
            return toDictModel(dictType, enumDictRegistry.getDict(dictType));
        }
        // 2. SPI 实现清单
        return handlerDictModel(dictType);
    }

    /**
     * UC-0432 声明腿（替代 getDictModel()=null 退役的清单出口 hack）：
     * 引擎内置枚举字典（7 个 key）进 customDictList——引用 {@link EnumDictRegistry#listDictKeys()}
     * 零硬码，引擎加 key 自动跟上；handler 4 key 只应答不曝光（owner 2026-09-26 拍板，
     * 未来真需曝光按契约补声明）。
     */
    @Override
    public List<DictModel> listDictModels() {
        List<DictModel> dictModels = new ArrayList<>();
        for (String dictKey : enumDictRegistry.listDictKeys()) {
            dictModels.add(toDictModel(dictKey, enumDictRegistry.getDict(dictKey)));
        }
        return dictModels;
    }

    @Override
    public DictModel getDictModel() {
        // 多 key 服务无"单一主模型"，返回 null（UC-0432 起清单接口不再读它）
        return null;
    }

    /**
     * SPI 实现清单字典（value = 类全名，运行时引擎 Class.forName 加载）
     */
    private DictModel handlerDictModel(String dictType) {
        List<HandlerMeta> metas;
        String name;
        switch (dictType) {
            case "wf_assignment_handler":
                metas = handlerRegistry.listHandlers(AssignmentHandler.class);
                name = "工作流参与者处理类";
                break;
            case "wf_candidate_handler":
                metas = handlerRegistry.listHandlers(CandidateHandler.class);
                name = "工作流候选用户处理类";
                break;
            case "wf_flow_interceptor_pre_process":
                metas = handlerRegistry.listHandlers(FlowInterceptor.class, "pre");
                name = "流程前置拦截器";
                break;
            case "wf_flow_interceptor_post_process":
                metas = handlerRegistry.listHandlers(FlowInterceptor.class, "post");
                name = "流程后置拦截器";
                break;
            default:
                return null;
        }
        DictModel dictModel = new DictModel();
        dictModel.setName(name);
        dictModel.setDictKey(dictType);
        List<DictItemModel> items = new ArrayList<>();
        metas.forEach(meta -> {
            DictItemModel item = new DictItemModel();
            item.setName(meta.getDisplayName());
            item.setDictItemKey(meta.getClassName());
            item.setDictItemValue(meta.getClassName());
            items.add(item);
        });
        dictModel.setItems(items);
        // UC-0431：SPI 清单腿的值由 HandlerRegistry（代码/引擎注册表背书，非库表）投出，
        // 且投的是 meta.getClassName() 类全名字符串 ⇒ 静态字典，声明 dataType（判定见 resolveDataType）；
        // 该 key 无注册项（空清单）⇒ 不写，出口不出 dataType 键。
        dictModel.setDataType(resolveDataType(items));
        return dictModel;
    }

    /**
     * 枚举字典项 → DictModel
     */
    private DictModel toDictModel(String dictType, List<EnumDictRegistry.DictItem> enumItems) {
        DictModel dictModel = new DictModel();
        dictModel.setName(dictType);
        dictModel.setDictKey(dictType);
        List<DictItemModel> items = new ArrayList<>();
        enumItems.forEach(item -> {
            DictItemModel dictItem = new DictItemModel();
            dictItem.setName(item.getLabel());
            String value = item.getValue();
            dictItem.setDictItemKey(value);
            // 引擎字段（state/submitType/taskType 等）为数值类型，字典 value 保持数值，
            // 前端 ApiDict 严格相等匹配（1 === "1" 会失败），与 boot3 @DictEnum(Integer code) 行为一致
            Integer num = Convert.toInt(value, null);
            dictItem.setDictItemValue(num != null ? num : value);
            items.add(dictItem);
        });
        dictModel.setItems(items);
        // UC-0431：枚举腿同样有 dataType——引擎 EnumDictRegistry 是代码背书的注册表（非库表），
        // 但本腿值类型不固定（Convert.toInt 转得动投 Integer、转不动投 String），故逐项动态判。
        dictModel.setDataType(resolveDataType(items));
        return dictModel;
    }

    /**
     * UC-0431：按「投影到 dictItemValue 上的实际值类型」判 dataType（整型码表 1=字符串、2=数值，
     * 与 sys_dict.data_type 同码表，常量取自基础仓 {@link DictModel#DATA_TYPE_STRING} /
     * {@link DictModel#DATA_TYPE_NUMBER}）。
     * <p>判据是出口 JSON 类型（{@code instanceof Number}），不是「字符串能不能 parse 成 int」——
     * 后者会把 Java 侧 Convert.toInt 的产物与其余语言栈原样投出的数字字符串混为一谈，
     * 而本字段的作用是让播种器把 sys_dict.data_type 回填成与出口一致的形态。</p>
     * <p>空字典（无任何字典项）⇒ 返回 {@code null}：{@code DictModel.dataType} 是
     * {@code Integer} + {@code @JsonInclude(NON_NULL)} ⇒ 出口根本不写这个键（契约禁 "dataType": null）。</p>
     * <p>本类两条腿（EnumDictRegistry / HandlerRegistry）都是代码背书 ⇒ 都声明而非留空；
     * DB 表背书的实现才留空。{@code getByDictType} 走
     * {@code DictServiceImpl.dictModelToDictList}（只投 label/value/ext），不受本字段影响。</p>
     */
    private static Integer resolveDataType(List<DictItemModel> items) {
        if (items == null || items.isEmpty()) {
            return null;
        }
        for (DictItemModel item : items) {
            if (!(item.getDictItemValue() instanceof Number)) {
                return DictModel.DATA_TYPE_STRING;
            }
        }
        return DictModel.DATA_TYPE_NUMBER;
    }
}
