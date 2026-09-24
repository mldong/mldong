package com.mldong.modules.sys.service.impl;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.convert.Convert;
import cn.hutool.core.lang.Dict;
import cn.hutool.core.util.ObjectUtil;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.mldong.base.CommonPage;
import com.mldong.base.ICheckUniqueCustomQuery;
import com.mldong.base.YesNoEnum;
import com.mldong.consts.CommonConstant;
import com.mldong.modules.sys.cache.DictCache;
import com.mldong.modules.sys.dto.DictItemPageParam;
import com.mldong.modules.sys.dto.DictItemParam;
import com.mldong.modules.sys.entity.DictItem;
import com.mldong.modules.sys.enums.DictDataType;
import com.mldong.modules.sys.mapper.DictItemMapper;
import com.mldong.modules.sys.mapper.DictMapper;
import com.mldong.modules.sys.service.DictItemService;
import com.mldong.modules.sys.vo.DictItemVO;
import com.mldong.util.JsonTool;
import com.mldong.util.LowCodeServiceUtil;
import com.mldong.util.RedisUtil;
import lombok.RequiredArgsConstructor;
import org.dromara.hutool.json.JSONUtil;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.Serializable;
import java.util.Collection;
import java.util.List;
import java.util.stream.Collectors;

/**
 * <p>
 * 字典项 服务实现类
 * </p>
 *
 * @author mldong
 * @since 2023-09-21
 */
@Service
@RequiredArgsConstructor
public class DictItemServiceImpl extends ServiceImpl<DictItemMapper, DictItem> implements DictItemService {
    private final DictMapper dictMapper;
    private final DictCache dictCache;
    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean save(DictItemParam param) {
        com.mldong.modules.sys.entity.Dict dict = dictMapper.selectById(param.getDictId());
        if(dict == null) return false;
        param.setId(null);
        LowCodeServiceUtil.checkUnique(baseMapper, "code", param.getCode(), null, "唯一编码已存在，请检查code参数", new ICheckUniqueCustomQuery<DictItem>() {
            @Override
            public QueryWrapper<DictItem> query(QueryWrapper<DictItem> queryWrapper) {
                queryWrapper.eq("dict_id",param.getDictId());
                return queryWrapper;
            }
        });
        DictItem dictItem = new DictItem();
        BeanUtils.copyProperties(param, dictItem);
        dictItem.setVariable(JSONUtil.toJsonStr(param.getExt()));
        return RedisUtil.delayedDoubleRemove(dictCache,(com.mldong.modules.sys.entity.Dict object)->{
            boolean success = super.save(dictItem);
            if(success){
                param.setDictId(dictItem.getId());
            }
            return success;
        },dict,"code");
    }

    @Override
    public boolean update(DictItemParam param) {
        com.mldong.modules.sys.entity.Dict dict = dictMapper.selectById(param.getDictId());
        if(dict == null) return false;
        LowCodeServiceUtil.checkUnique(baseMapper, "code", param.getCode(), param.getId(), "唯一编码已存在，请检查code参数", new ICheckUniqueCustomQuery<DictItem>() {
            @Override
            public QueryWrapper<DictItem> query(QueryWrapper<DictItem> queryWrapper) {
                queryWrapper.eq("dict_id",param.getDictId());
                return queryWrapper;
            }
        });
        DictItem dictItem = new DictItem();
        BeanUtils.copyProperties(param, dictItem);
        dictItem.setVariable(JSONUtil.toJsonStr(param.getExt()));
        return RedisUtil.delayedDoubleRemove(dictCache,(com.mldong.modules.sys.entity.Dict object)->{
            return super.updateById(dictItem);
        },dict,"code");
    }

    @Override
    public CommonPage<DictItemVO> page(DictItemPageParam param) {
        IPage<DictItemVO> page = param.buildMpPage();
        QueryWrapper queryWrapper = param.buildQueryWrapper();
        queryWrapper.eq("t.is_deleted",YesNoEnum.NO);
        queryWrapper.orderByAsc("t.sort");
        List<DictItemVO> list = baseMapper.selectCustom(page, queryWrapper);
        page.setRecords(list);
        return CommonPage.toPage(page);
    }

    @Override
    public boolean removeByIds(Collection<?> list) {
        List<DictItem> dictItemList = baseMapper.selectBatchIds((Collection<? extends Serializable>) list);
        List<com.mldong.modules.sys.entity.Dict> dictList = dictMapper.selectBatchIds(dictItemList.stream().map(item->item.getDictId()).collect(Collectors.toList()));
        return RedisUtil.delayedDoubleRemove(dictCache,(List<com.mldong.modules.sys.entity.Dict> objects)->{
            return super.removeByIds(list);
        },dictList,"code");
    }

    @Override
    public DictItemVO findById(Long id) {
        return baseMapper.findById(id);
    }

    @Override
    public List<Dict> getDictItemListByDictId(Long dictId, DictDataType dictDataType) {
        List<DictItem> items = this.list(
                Wrappers.lambdaQuery(DictItem.class)
                        .eq(DictItem::getDictId, dictId)
                        .eq(DictItem::getEnabled,YesNoEnum.YES)
                        .orderByAsc(DictItem::getSort)
        );
        //抽取code和value封装到map返回
        List<Dict> dictList = CollUtil.newArrayList();
        items.forEach(item -> {
            Dict dict = Dict.create();
            if(ObjectUtil.equals(dictDataType,DictDataType.INTEGER)) {
                dict.put(CommonConstant.VALUE, Convert.toInt(item.getCode()));
            } else {
                dict.put(CommonConstant.VALUE, item.getCode());
            }
            dict.put(CommonConstant.LABEL, item.getName());
            // UC-0426：ext 必须是该行 sys_dict_item.variable 的真实投影，解析不出内容不出键
            if (JSONUtil.isTypeJSONObject(item.getVariable())) {
                Dict itemExt = JsonTool.fromJson(item.getVariable(), Dict.class);
                if (ObjectUtil.isNotEmpty(itemExt)) {
                    dict.put("ext", itemExt);
                }
            }
            dictList.add(dict);
        });

        return dictList;
    }

    @Override
    public List<DictItem> getDictItemListByDictId(Long dictId) {
        return baseMapper.selectList(Wrappers.lambdaQuery(DictItem.class).eq(DictItem::getDictId, dictId));
    }
}
