package com.mldong.dict;


import com.mldong.dict.model.DictModel;

import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * 自定义字典服务，由业务模块实现
 *
 * <p>UC-0432 自定义字典注册中心契约（2026-09-26）：注册中心存服务不存模型、清单请求时派生、
 * 声明即曝光。{@link #listDictModels()} 是曝光声明（customDictList 聚合 + i18n 播种采集），
 * {@link #getByDictKey(Map)} 是应答（解析链）；一个服务答多个 key 属合法形态，
 * 多 key 服务 override {@link #listDictModels()} 返回全部模型即可。</p>
 */
public interface CustomDictService {
    /**
     * @param args
     * @return
     */
    DictModel getByDictKey(Map<String, Object> args);

    /**
     * 获取当前模型（主模型语义，向后兼容）
     *
     * <p>UC-0432 起清单接口不再读它（改聚合 {@link #listDictModels()}）；
     * 返回 null 表示"无单一主模型"（多 key 服务），不再是清单出口 hack。</p>
     *
     * @return
     */
    DictModel getDictModel();

    /**
     * 获取当前服务提供的全部字典模型（customDictList 每次请求现调聚合，禁止启动快照）
     *
     * <p>默认 = 单主模型降级：{@link #getDictModel()} 非 null 时返回单元素列表，
     * 存量单 key 实现零改动；多 key 服务（如 jeeflow 集成壳）override 本方法。</p>
     *
     * @return
     */
    default List<DictModel> listDictModels() {
        DictModel dictModel = getDictModel();
        return dictModel == null ? Collections.emptyList() : Collections.singletonList(dictModel);
    }
}
