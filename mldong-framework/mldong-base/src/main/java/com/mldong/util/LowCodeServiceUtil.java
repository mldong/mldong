package com.mldong.util;

import cn.hutool.cache.CacheUtil;
import cn.hutool.cache.impl.TimedCache;
import cn.hutool.core.annotation.AnnotationUtil;
import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.convert.Convert;
import cn.hutool.core.date.DateUnit;
import cn.hutool.core.date.DateUtil;
import cn.hutool.core.lang.Dict;
import cn.hutool.core.lang.TypeReference;
import cn.hutool.core.util.ClassUtil;
import cn.hutool.core.util.ObjectUtil;
import cn.hutool.core.util.ReflectUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.extra.spring.SpringUtil;
import cn.hutool.json.JSONUtil;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.baomidou.mybatisplus.extension.toolkit.SqlHelper;
import com.mldong.annotation.DataScope;
import com.mldong.auth.LoginUser;
import com.mldong.auth.data.DataAuthSqlBuilder;
import com.mldong.auth.data.builder.DefaultDataAuthSqlBuilder;
import com.mldong.base.*;
import com.mldong.consts.CommonConstant;
import com.mldong.context.constant.ConstantContextHolder;
import com.mldong.excel.IMyExcelExportServer;
import com.mldong.exception.ServiceException;
import com.mldong.mapper.LowCodeMapper;
import com.mldong.web.LoginUserHolder;
import com.mldong.web.QueryParamHolder;
import org.springframework.data.redis.core.RedisTemplate;

import java.io.Serializable;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * 低代服务工具类
 *
 * @author mldong
 * @date 2023/2/22
 */
public class LowCodeServiceUtil {
    private LowCodeServiceUtil() {
    }

    /**
     * 处理一对多表入库
     *
     * @param mainId                       主表id
     * @param refMainIdColumnName          关联的id在子表中的列名
     * @param subList                      子表数据
     * @param baseMapper                   操作子表的mapper
     * @param isUpdate                     是否为更新操作
     * @param mDict                        额外参数
     * @param lowCodeOneToManyExpandHandle 增强处理类
     * @param <T>                          ids:String,data:List<T>,……
     * @return
     */
    public static <T> Dict oneToManySaveOrUpdate(Long mainId, String refMainIdColumnName, List<T> subList, BaseMapper<T> baseMapper, boolean isUpdate, Dict mDict, LowCodeOneToManyExpandHandle lowCodeOneToManyExpandHandle) {
        Dict dict = Dict.create();
        if (subList == null) {
            QueryWrapper wrapper = new QueryWrapper<>();
            wrapper.eq(StrUtil.toUnderlineCase(refMainIdColumnName), mainId);
            List<T> data = baseMapper.selectList(wrapper);
            String ids = data.stream().map(item -> {
                return ReflectUtil.getFieldValue(item, "id").toString();
            }).collect(Collectors.joining(","));
            dict.put("ids", ids);
            dict.put("data", data);
            if (lowCodeOneToManyExpandHandle != null) {
                dict.putAll(lowCodeOneToManyExpandHandle.handle(mainId, refMainIdColumnName, null, baseMapper, isUpdate, mDict));
            }
            return dict;
        }
        if (subList.isEmpty()) {
            // 清空
            QueryWrapper delWrapper = new QueryWrapper<>();
            delWrapper.eq(StrUtil.toUnderlineCase(refMainIdColumnName), mainId);
            if (lowCodeOneToManyExpandHandle != null) {
                lowCodeOneToManyExpandHandle.delWrapper(mDict, delWrapper);
            }
            baseMapper.delete(delWrapper);
            dict.put("ids", "");
            dict.put("data", new ArrayList<T>());
            if (lowCodeOneToManyExpandHandle != null) {
                dict.putAll(lowCodeOneToManyExpandHandle.handle(mainId, refMainIdColumnName, subList, baseMapper, isUpdate, mDict));
            }
            return dict;
        }
        List<String> ignoreDelIdList = new ArrayList<>();
        if (isUpdate) {
            subList.forEach(item -> {
                Object id = ReflectUtil.getFieldValue(item, "id");
                ReflectUtil.setFieldValue(item, StrUtil.toCamelCase(refMainIdColumnName), mainId);
                T selectId = baseMapper.selectById((Serializable) id);
                if (ObjectUtil.isNull(id)) {
                    baseMapper.insert(item);
                    id = ReflectUtil.getFieldValue(item, "id");
                } else if (ObjectUtil.isEmpty(selectId)) {
                    baseMapper.insert(item);
                    id = ReflectUtil.getFieldValue(item, "id");
                } else {
                    baseMapper.updateById(item);
                }
                ignoreDelIdList.add(id.toString());
            });
        } else {
            subList.forEach(item -> {
                ReflectUtil.setFieldValue(item, StrUtil.toCamelCase(refMainIdColumnName), mainId);
                baseMapper.insert(item);
                Object id = ReflectUtil.getFieldValue(item, "id");
                ignoreDelIdList.add(id.toString());
            });
        }
        // 删除冗余数据
        QueryWrapper delWrapper = new QueryWrapper<>();
        delWrapper.eq(StrUtil.toUnderlineCase(refMainIdColumnName), mainId);
        delWrapper.notIn("id", ignoreDelIdList);
        if (lowCodeOneToManyExpandHandle != null) {
            lowCodeOneToManyExpandHandle.delWrapper(mDict, delWrapper);
        }
        baseMapper.delete(delWrapper);
        dict.put("ids", CollectionUtil.join(ignoreDelIdList, ","));
        dict.put("data", subList);
        if (lowCodeOneToManyExpandHandle != null) {
            dict.putAll(lowCodeOneToManyExpandHandle.handle(mainId, refMainIdColumnName, subList, baseMapper, isUpdate, mDict));
        }
        return dict;
    }

    /**
     * 处理一对多表入库
     *
     * @param mainId                       主表id
     * @param refMainIdColumnName          关联的id在子表中的列名
     * @param subList                      子表数据
     * @param baseMapper                   操作子表的mapper
     * @param isUpdate                     是否为更新操作
     * @param lowCodeOneToManyExpandHandle 增强处理类
     * @param <T>                          ids:String,data:List<T>,……
     * @return
     */
    public static <T> Dict oneToManySaveOrUpdate(Long mainId, String refMainIdColumnName, List<T> subList, BaseMapper<T> baseMapper, boolean isUpdate, LowCodeOneToManyExpandHandle lowCodeOneToManyExpandHandle) {
        return oneToManySaveOrUpdate(mainId, refMainIdColumnName, subList, baseMapper, isUpdate, null, lowCodeOneToManyExpandHandle);
    }
    /**
     * 按ID更新，并设置指定字段为空
     *
     * @param baseMapper           执行类
     * @param entity               实体
     * @param pClass 入参实体类型
     * @param <T>
     * @return
     */
    public static <T,P> boolean updateById(BaseMapper<T> baseMapper, T entity, Class<P> pClass) {
        return updateById(baseMapper, entity, pClass, CollectionUtil.newArrayList("id"));
    }
    /**
     * 按ID更新，并设置指定字段为空
     *
     * @param baseMapper           执行类
     * @param entity               实体
     * @param pClass 入参实体类型
     * @param ignoreFieldNameList 忽略字段
     * @param <T>
     * @return
     */
    public static <T,P> boolean updateById(BaseMapper<T> baseMapper, T entity, Class<P> pClass,List<String> ignoreFieldNameList) {
        List<String> setNullFieldNameList = Arrays.stream(ReflectUtil.getFields(pClass)).filter(item->{
            return !CollectionUtil.contains(ignoreFieldNameList, item.getName());
        }).map(Field::getName).collect(Collectors.toList());
        return updateById(baseMapper, entity, setNullFieldNameList, true);
    }
    /**
     * @param mainId
     * @param refMainIdColumnName
     * @param subList
     * @param baseMapper
     * @param isUpdate
     * @param <T>
     * @return
     */
    public static <T> Dict oneToManySaveOrUpdate(Long mainId, String refMainIdColumnName, List<T> subList, BaseMapper<T> baseMapper, boolean isUpdate) {
        return oneToManySaveOrUpdate(mainId, refMainIdColumnName, subList, baseMapper, isUpdate, null);
    }

    /**
     * 按ID更新，并设置指定字段为空
     *
     * @param baseMapper           执行类
     * @param entity               实体
     * @param setNullFieldNameList 要置空的列
     * @param <T>
     * @return
     */
    public static <T> boolean updateById(BaseMapper<T> baseMapper, T entity, List<String> setNullFieldNameList) {
        return updateById(baseMapper, entity, setNullFieldNameList, false);
    }

    ;

    /**
     * 按ID更新，并设置指定字段为空
     *
     * @param baseMapper           执行类
     * @param entity               实体
     * @param setNullFieldNameList 要置空的列
     * @param judgeNull            是否判断null值
     * @param <T>
     * @return
     */
    public static <T> boolean updateById(BaseMapper<T> baseMapper, T entity, List<String> setNullFieldNameList, boolean judgeNull) {
        UpdateWrapper<T> updateWrapper = new UpdateWrapper();
        Object id = ReflectUtil.getFieldValue(entity, "id");
        updateWrapper.eq("id", id);
        setNullFieldNameList.forEach((fieldName) -> {
            String camelCaseFieldName = StrUtil.toCamelCase(fieldName);
            if (ReflectUtil.hasField(entity.getClass(), camelCaseFieldName)) {
                if (judgeNull) {
                    // 是否判断null
                    if (ObjectUtil.isNull(ReflectUtil.getFieldValue(entity, camelCaseFieldName))) {
                        ReflectUtil.setFieldValue(entity, camelCaseFieldName, null);
                        updateWrapper.set(StrUtil.toUnderlineCase(fieldName), null);
                    }
                } else {
                    ReflectUtil.setFieldValue(entity, camelCaseFieldName, null);
                    updateWrapper.set(StrUtil.toUnderlineCase(fieldName), null);
                }
            }
        });
        return SqlHelper.retBool(baseMapper.update(entity, updateWrapper));
    }

    /**
     * 一对多处理类增强接口
     *
     * @param <T>
     */
    public interface LowCodeOneToManyExpandHandle<T> {
        Dict handle(Long mainId, String refMainIdColumnName, List<T> subList, BaseMapper<T> baseMapper, boolean isUpdate, Dict dict);

        /**
         * 删除条件处理
         *
         * @param dict
         * @param delWrapper
         * @return
         */
        default QueryWrapper delWrapper(Dict dict, QueryWrapper delWrapper) {
            return delWrapper;
        }
    }

    /**
     * 处理子表-新增
     * @param clazz
     */
    public static <T> void callOneToManySave(Class<?> clazz, T t) {
        Map<String,IOneToManyHandler> handlerMap = SpringUtil.getBeansOfType(IOneToManyHandler.class);
        handlerMap.forEach((k,v)->{
            if(ObjectUtil.equals(clazz,v.getServiceClass())) {
                v.saveOrUpdate(t, false);
            }
        });
    }

    /**
     * 处理子表-新增
     * @param t
     * @param oneToManyHandler 处理类
     * @param <T>
     */
    public static <T> void callOneToManySave(T t,IOneToManyHandler ...oneToManyHandler){
        if(ObjectUtil.isNotEmpty(oneToManyHandler)) {
            Arrays.stream(oneToManyHandler).forEach(item->{
                item.saveOrUpdate(t, false);
            });
        }
    }

    /**
     * 处理子表-修改
     * @param clazz
     */
    public static <T> void callOneToManyUpdate(Class<?> clazz, T t) {
        Map<String,IOneToManyHandler> handlerMap = SpringUtil.getBeansOfType(IOneToManyHandler.class);
        handlerMap.forEach((k,v)->{
            if(ObjectUtil.equals(clazz,v.getServiceClass())) {
                v.saveOrUpdate(t, true);
            }
        });
    }
    /**
     * 处理子表-修改
     * @param t
     * @param oneToManyHandler 处理类
     * @param <T>
     */
    public static <T> void callOneToManyUpdate(T t,IOneToManyHandler ...oneToManyHandler){
        if(ObjectUtil.isNotEmpty(oneToManyHandler)) {
            Arrays.stream(oneToManyHandler).forEach(item->{
                item.saveOrUpdate(t, true);
            });
        }
    }
    /**
     * 处理子表-查询
     * @param clazz
     */
    public static <T> void callOneToManyWrap(Class<?> clazz,T t) {
        Map<String,IOneToManyHandler> handlerMap = SpringUtil.getBeansOfType(IOneToManyHandler.class);
        handlerMap.forEach((k,v)->{
            if(ObjectUtil.equals(clazz,v.getServiceClass())) {
                v.wrap(t);
            }
        });
    }
    /**
     * 处理子表-查询
     * @param t
     * @param oneToManyHandler 处理类
     * @param <T>
     */
    public static <T> void callOneToManyWrap(T t,IOneToManyHandler ...oneToManyHandler){
        if(ObjectUtil.isNotEmpty(oneToManyHandler)) {
            Arrays.stream(oneToManyHandler).forEach(item->{
                item.wrap(t);
            });
        }
    }
    /**
     * 处理子表列表-查询
     * @param t
     * @param oneToManyHandler 处理类
     * @param <T>
     */
    public static <T> void callOneToManyWrapList(T t,IOneToManyHandler ...oneToManyHandler){
        if(ObjectUtil.isNotEmpty(oneToManyHandler)) {
            Arrays.stream(oneToManyHandler).forEach(item->{
                item.wrapList(t);
            });
        }
    }
    /**
     * 处理子表详情-查询
     * @param t
     * @param oneToManyHandler 处理类
     * @param <T>
     */
    public static <T> void callOneToManyWrapDetail(T t,IOneToManyHandler ...oneToManyHandler){
        if(ObjectUtil.isNotEmpty(oneToManyHandler)) {
            Arrays.stream(oneToManyHandler).forEach(item->{
                item.wrapDetail(t);
            });
        }
    }
    /**
     * 处理子表导出-查询
     * @param t
     * @param oneToManyHandler 处理类
     * @param <T>
     */
    public static <T> void callOneToManyWrapExport(T t,IOneToManyHandler ...oneToManyHandler){
        if(ObjectUtil.isNotEmpty(oneToManyHandler)) {
            Arrays.stream(oneToManyHandler).forEach(item->{
                item.wrapExport(t);
            });
        }
    }
    /**
     * 下拉选择
     * @param baseMapper
     * @param param
     * @param labelKey
     * @param valueKey
     * @param <T>
     * @return
     */
    public static <T> List<LabelValueVO> select(BaseMapper<T> baseMapper, PageParam<T> param, String labelKey, String valueKey) {
        return select(baseMapper,param,labelKey,valueKey, null);
    }
    /**
     * 下拉选择
     * @param baseMapper
     * @param param
     * @param labelKey
     * @param valueKey
     * @param consumer
     * @param <T>
     * @return
     */
    public static <T> List<LabelValueVO> select(BaseMapper<T> baseMapper, PageParam<T> param, String labelKey, String valueKey, MConsumer<QueryWrapper<T>> consumer) {
        QueryWrapper<T> queryWrapper = param.buildQueryWrapper();
        if(consumer!=null && consumer.has()) {
            queryWrapper.and(consumer);
        }
        List<LabelValueVO> voList = new ArrayList<>();
        List<T> records = new ArrayList<>();
        String extFieldNames = param.getExtFieldNames();
        if(ObjectUtil.equal(param.getIncludeType(),1)) {
            IPage<T> page = param.buildMpPage();
            baseMapper.selectPage(page,queryWrapper);
            if (CollUtil.isNotEmpty(param.getIncludeIds())) {
                List<T> includeIds = baseMapper.selectBatchIds(param.getIncludeIds());
                if (CollUtil.isNotEmpty(page.getRecords())) {
                    page.getRecords().removeIf(v -> param.getIncludeIds().contains(StrUtil.toString(ReflectUtil.getFieldValue(v,valueKey))));
                    page.getRecords().addAll(includeIds);
                } else {
                    page.setRecords(includeIds);
                }
            }
            records.addAll(page.getRecords());
        } else if(ObjectUtil.equal(param.getIncludeType(),2)){
            if(CollectionUtil.isNotEmpty(param.getIncludeIds())){
                queryWrapper.in(valueKey,param.getIncludeIds());
                List<T> list=baseMapper.selectList(queryWrapper);
                records.addAll(list);
            }
        } else {
            IPage<T> page = param.buildMpPage();
            baseMapper.selectPage(page,queryWrapper);
            records.addAll(page.getRecords());
        }
        records.forEach(item->{
            LabelValueVO vo = LabelValueVO.builder().label(Convert.toStr(ReflectUtil.getFieldValue(item,labelKey)))
                    .value(ReflectUtil.getFieldValue(item,valueKey)).ext(Dict.create()).build();
            if(StrUtil.isNotEmpty(extFieldNames)) {
                // 追加扩展信息
                Arrays.stream(extFieldNames.split(",")).forEach(fieldName->{
                    String camelCaseName = StrUtil.toCamelCase(fieldName);
                    vo.getExt().put(camelCaseName,ReflectUtil.getFieldValue(item,camelCaseName));
                });
            }
            voList.add(vo);

        });
        if(StrUtil.isEmpty(param.getTableName())){
            param.setTableName(StrUtil.toUnderlineCase(param.getClass().getSimpleName().replace("PageParam", "")));
        }
        DesensitizeUtil.applyDesensitization(voList, param.getTableName(), labelKey, valueKey, extFieldNames);
        return voList;
    }
    public interface MConsumer<T> extends Consumer<T>{
        boolean has();
    }

    /**
     * 提交给控制层调用
     * @param module
     * @param tableName
     * @param param
     * @return
     */
    public static List<LabelValueVO> select(String module,String tableName,Dict param) {
        String name = StrUtil.upperFirst(tableName);
        BaseMapper baseMapper = SpringUtil.getBean(tableName+"Mapper");
        String className = StrUtil.format("{}.modules.{}.dto.{}PageParam",
                CommonConstant.DEFAULT_PACKAGE_NAME,module,name);
        Class<?> clazz = ClassUtil.loadClass(className);
        Object object = BeanUtil.toBean(param,clazz);
        String labelKey = param.get("labelKey","name");
        String valueKey = param.get("valueKey","id");
        String serviceName = StrUtil.format("{}ServiceImpl",tableName);
        List<LabelValueVO> res;
        try{
            Object serviceObject = SpringUtil.getBean(serviceName);
            Method method = ReflectUtil.getMethodByName(serviceObject.getClass(),"select");
            if(method!=null) {
                res= (List<LabelValueVO>) ReflectUtil.invoke(serviceObject, "select",object);
            }
        } catch (Exception ignore){}
        PageParam pageParam = (PageParam)object;
        pageParam.setTableName(StrUtil.format("{}_{}",StrUtil.toUnderlineCase(module),StrUtil.toUnderlineCase(tableName)));
        res = select(baseMapper, pageParam,labelKey,valueKey);
        return res;
    }

    /**
     * 校验唯一性
     * @param baseMapper
     * @param column 列名
     * @param value 值
     * @param id 当前行id,更新时
     * @param <T>
     * @return
     */
    public static <T> void checkUnique(BaseMapper<T> baseMapper, String column,Object value, Long id,String error) {
        checkUnique(baseMapper,column,value,id,error,null);
    }
    /**
     * 校验唯一性
     * @param baseMapper
     * @param column 列名
     * @param value 值
     * @param id 当前行id,更新时
     * @param customQuery 自定义查询条件
     * @param <T>
     * @return
     */
    public static <T> void checkUnique(BaseMapper<T> baseMapper, String column,Object value, Long id,String error,ICheckUniqueCustomQuery<T> customQuery) {
        QueryWrapper<T> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq(StrUtil.toUnderlineCase(column),value);
        if(id!=null) {
            queryWrapper.ne("id",id);
        }
        if(customQuery!=null){
            queryWrapper = customQuery.query(queryWrapper);
        }
        long count  = baseMapper.selectCount(queryWrapper);
        if(count>0) {
            ServiceException.throwBiz(99999999,error);
        }
    }

    // 缓存高级查询元数据
    private static final Map<String,List<Dict>> QUERY_SCHEMA_MAP = new HashMap<>();
    /**
     * 构建查询元数据
     * @param module
     * @param tableName
     * @return
     */
    public static List<Dict> buildQuerySchema(String module,String tableName) {
        String key = module+tableName;
        List<Dict> res = QUERY_SCHEMA_MAP.get(key);
        if(CollectionUtil.isNotEmpty(res)) return res;
        String name = StrUtil.upperFirst(tableName);
        String className = StrUtil.format("{}.modules.{}.dto.{}PageParam",
                CommonConstant.DEFAULT_PACKAGE_NAME,module,name);
        Class<?> clazz = ClassUtil.loadClass(className);
        Object object = ReflectUtil.newInstance(clazz);
        Map<String,List<Dict>> querySchema = ((PageParam) object).buildQuerySchema();
        List<Dict> finalRes = new ArrayList<>();
        querySchema.forEach((k, v)->{
            Dict dict = Dict.create();
            dict.put("remark",k);
            dict.put("queryFieldList",v);
            finalRes.add(dict);
        });
        QUERY_SCHEMA_MAP.put(key,finalRes);
        return finalRes;
    }

    /**
     * 构造导出下载url
     * @param module
     * @param tableName
     * @return
     */
    public static Dict generateExportUrl(String module,String tableName) {
        RedisTemplate<String,String> redisTemplate = SpringUtil.getBean(
                new TypeReference<RedisTemplate<String,String>>(){}
        );
        String uuid = StrUtil.uuid();
        String url = "";
        // 如果为导出模板，则看配置中是否存在指定模板url,存在则使用，不存在则用导出模板的url
        if(ObjectUtil.equals(QueryParamHolder.me().getStr("exportScope"),"0")){
            String key = StrUtil.format("{}_{}_import_template",module,tableName).toUpperCase();
            String configUrl = ConstantContextHolder.getSysConfig(key, String.class, false);
            if(StrUtil.isNotEmpty(configUrl)){
                url = configUrl;
            }
        }
        if(StrUtil.isEmpty(url)){
            String baseUrl = QueryParamHolder.me().getStr("baseUrl");
            url = StrUtil.format("{}/{}/{}/export?token={}", baseUrl,module, tableName, uuid);
        }
        Dict dict = Dict.create();
        dict.put("url",url);
        QueryParamHolder.me().put("USER_LOGIN",LoginUserHolder.me());
        redisTemplate.opsForValue().set("export-url:"+uuid, JSONUtil.toJsonStr(QueryParamHolder.me()),3, TimeUnit.MINUTES);
        return dict;
    }
    // 导出接口
    public static void export(String module,String tableName, String token) {
        String name = StrUtil.upperFirst(tableName);
        RedisTemplate<String,String> redisTemplate = SpringUtil.getBean(
                new TypeReference<RedisTemplate<String,String>>(){}
        );
        String json = redisTemplate.opsForValue().get("export-url:"+token);
        if(ObjectUtil.isEmpty(json)) {
            ServiceException.throwBiz(99999999,"导出链接已失效");
        }
        // 设置当前用户信息
        String className = StrUtil.format("{}.modules.{}.dto.{}PageParam",
                CommonConstant.DEFAULT_PACKAGE_NAME,module,name);
        Class<?> clazz = ClassUtil.loadClass(className);
        Object object = JSONUtil.toBean(json,clazz);
        PageParam param = (PageParam) object;
        String serviceName = StrUtil.format("{}ServiceImpl",tableName);
        QueryParamHolder.set(JSONUtil.toBean(json,Dict.class));
        LoginUserHolder.set(BeanUtil.toBean(QueryParamHolder.me().get("USER_LOGIN"), LoginUser.class));

        Object service = SpringUtil.getBean(serviceName);
        IMyExcelExportServer excelExportServer = null;
        String excelName = param.getExcelName();
        if(StrUtil.isEmpty(excelName)){
            param.setExcelName(StrUtil.format("{}_{}",module,StrUtil.toUnderlineCase(tableName)));
        }
        if(service instanceof IMyExcelExportServer) {
            // 如果服务类实现了导出查询服务接口，则使用导出查询服务接口导出
            excelExportServer = (IMyExcelExportServer) service;
            // 0==>导出模板
            if(ObjectUtil.equals(param.getExportScope(),"0")){
                param.setExcelName(param.getExcelName()+"-模板");
                excelExportServer = new IMyExcelExportServer() {
                    @Override
                    public List selectListForExcelExport(Object pageParam, int pageNum) {
                        return Collections.emptyList();
                    }
                };
            } else if(ObjectUtil.equals(param.getExportScope(),"2")){
                // 导出部分
                QueryParamHolder.set(JSONUtil.toBean(json,Dict.class));
            } else {
                // 导出所有
                QueryParamHolder.set(Dict.create());
            }
            PoiUtil.exportExcelBigWithStream(StrUtil.format("{}-{}.xlsx", param.getExcelName(), DateUtil.formatDate(DateUtil.date())), excelExportServer, param);
        } else {
            // 使用反射调用分页接口导出
            PoiUtil.exportExcelBigWithStream(StrUtil.format("{}-{}.xlsx", param.getExcelName(), DateUtil.formatDate(DateUtil.date())), (IMyExcelExportServer<Object, PageParam>) (pageParam, pageNum) -> {
                // 0==>导出模板
                if(ObjectUtil.equals(pageParam.getExportScope(),"0")){
                    param.setExcelName(param.getExcelName()+"-模板");
                    return new ArrayList<>();
                }
                pageParam.setPageNum(pageNum);
                pageParam.setPageSize(1000);
                pageParam.setIsCount(YesNoEnum.NO);
                if(!ObjectUtil.equals(pageParam.getExportScope(),"1")) {
                    // 1==>导出全部数据；2==>当前筛选结果
                    QueryParamHolder.set(JSONUtil.toBean(json,Dict.class));
                } else {
                    QueryParamHolder.set(Dict.create());
                }
                CommonPage<Object> commonPage = ReflectUtil.invoke(service,"page",pageParam);
                return commonPage.getRows();
            }, param);
        }
    }
    // 缓存数据，数据只缓存一分钟，相当于同一次导入、导出相同key的缓存
    private static final TimedCache<String,String> timedCacheLabel = CacheUtil.newTimedCache(DateUnit.MINUTE.getMillis());
    /**
     * 字典值转标签
     * @param dictType
     * @param value
     * @return
     */
    public static String dictValueToLabel(String dictType,Object value) {
        String key = StrUtil.format("{}-{}",dictType,value);
        if(timedCacheLabel.containsKey(key)) {
            return timedCacheLabel.get(key);
        }
        Object object = SpringUtil.getBean("dictServiceImpl");
        String label = ReflectUtil.invoke(object,"toLabel",dictType,value);
        timedCacheLabel.put(key,label);
        return label;
    }
    // 缓存数据，数据只缓存一分钟，相当于同一次导入、导出相同key的缓存
    private static final TimedCache<String,Object> timedCacheValue = CacheUtil.newTimedCache(DateUnit.MINUTE.getMillis());
    /**
     * 字典标签转值
     * @param dictType
     * @param label
     * @return
     */
    public static Object dictLabelToValue(String dictType,String label) {
        String key = StrUtil.format("{}-{}",dictType,label);
        if(timedCacheValue.containsKey(key)) {
            return timedCacheValue.get(key);
        }
        Object object = SpringUtil.getBean("dictServiceImpl");
        Object value = ReflectUtil.invoke(object,"toValue",dictType,label);
        timedCacheValue.put(key,value);
        return value;
    }
    /**
     * 追加数据权限查询条件
     * @param queryWrapper
     * @param clazz 数据权限sql构造器
     */
    public static void applyDataPermissionWhere(QueryWrapper queryWrapper,Class<? extends DataAuthSqlBuilder> clazz) {
        applyDataPermissionWhere(queryWrapper,null,null,null, clazz);
    }
    /**
     * 追加数据权限查询条件
     * @param queryWrapper
     */
    public static void applyDataPermissionWhere(QueryWrapper queryWrapper) {
        applyDataPermissionWhere(queryWrapper,null,null,null, DefaultDataAuthSqlBuilder.class);
    }

        /**
         * 追加数据权限查询条件
         * @param queryWrapper
         * @param tableAlias
         * @param deptFieldName
         * @param userFieldName
         */
    public static void applyDataPermissionWhere(QueryWrapper queryWrapper,String tableAlias,String deptFieldName,String userFieldName,Class<? extends DataAuthSqlBuilder> clazz) {
        LoginUser loginUser = LoginUserHolder.me();
        if(loginUser==null) return;
        if(loginUser.isSuperAdmin()) return;
        tableAlias = Convert.toStr(tableAlias,"");
        deptFieldName = Convert.toStr(deptFieldName,"deptId");
        userFieldName = Convert.toStr(userFieldName,"createUser");
        DataAuthSqlBuilder builder = SpringUtil.getBean(clazz);
        // 构造注解参数
        Map<String, Object> values = new HashMap<>();
        values.put("deptFieldName", deptFieldName);
        values.put("tableAlias", tableAlias);
        values.put("ignore", false);
        values.put("userFieldName", userFieldName);
        values.put("clazz", clazz);
        // 创建 DataScope 注解实例
        InvocationHandler handler = (proxy, method, args) -> {
            if (method.getName().equals("annotationType")) {
                return DataScope.class;
            }
            return values.getOrDefault(method.getName(), method.getDefaultValue());
        };
        DataScope dataScope = (DataScope) Proxy.newProxyInstance(
                AnnotationUtil.class.getClassLoader(),
                new Class<?>[]{DataScope.class},
                handler
        );
        queryWrapper.apply(builder.build(loginUser,dataScope));
    }
    /**
     * 工作流通用动态插入
     * 1. 自动去掉前端 f_ 前缀
     * 2. 驼峰转下划线
     * 3. 自动填充 create_user / update_user / is_deleted
     * 4. 注意：不会自动过滤字段，请在上游确保传入的字段都是表中存在的
     *
     * @param tableName 表名
     * @param formData 表单数据（已过滤后的数据）
     */
    public static void tableInsert(String tableName, Dict formData) {
        // 验证表名称
        validateTableName(tableName);
        try {
            Dict realData = Dict.create();
            for (String rawKey : formData.keySet()) {
                // 验证字段名称
                validateColumnName(rawKey);
                String dbField = StrUtil.toUnderlineCase(rawKey);
                realData.set(dbField, formData.get(rawKey));
            }

            if (realData.isEmpty()) {
                return;
            }

            LowCodeMapper lowCodeMapper = SpringUtil.getBean(LowCodeMapper.class);
            realData.put("id", IdWorker.getId());
            lowCodeMapper.dynamicInsert(tableName, realData);
        } catch (ServiceException e) {
            throw e;
        } catch (Exception e) {
            throw new ServiceException(99999999, "表[" + tableName + "]插入数据失败: " + e.getMessage());
        }
    }
    /**
     * 基于表名称通用详情查询
     * 自动过滤逻辑删除
     *
     * @param tableName 表名
     * @param rowId 行ID
     * @return 详情数据（键为驼峰命名）
     */
    public static Dict tableDetail(String tableName, Serializable rowId) {
        // 验证表名称
        validateTableName(tableName);
        try {
            LowCodeMapper lowCodeMapper = SpringUtil.getBean(LowCodeMapper.class);
            Map<String, Object> resultMap = lowCodeMapper.dynamicSelectOne(tableName, rowId);
            if (resultMap == null || resultMap.isEmpty()) {
                return null;
            }
            Dict result = Dict.create();
            result.putAll(resultMap);
            return convertUnderlineToCamel(result);
        } catch (ServiceException e) {
            throw e;
        } catch (Exception e) {
            throw new ServiceException(99999999, "表[" + tableName + "]查询详情失败: " + e.getMessage());
        }
    }
    /**
     * 基于表名称通用分页
     * 支持：
     * 1. m_EQ_xxx / m_LIKE_xxx 动态条件
     * 2. orderBy 排序
     * 3. 数据权限
     * 4. 逻辑删除
     *
     * @param tableName 表名
     * @param pageParam 分页参数
     * @return 分页结果（键为驼峰命名）
     */
    public static CommonPage<Dict> tablePage(String tableName, PageParam<?> pageParam) {
        return tablePage(tableName, pageParam, null, null);
    }
    /**
     * 基于表名称通用分页
     * 支持：
     * 1. m_EQ_xxx / m_LIKE_xxx 动态条件
     * 2. orderBy 排序
     * 3. 数据权限
     * 4. 逻辑删除
     *
     * @param tableName 表名
     * @param pageParam 分页参数
     * @param deptFieldName 数据权限部门字段
     * @param userFieldName 数据权限用户字段
     * @return 分页结果（键为驼峰命名）
     */
    public static CommonPage<Dict> tablePage(String tableName, PageParam<?> pageParam, String deptFieldName,String userFieldName) {
        // 验证表名称
        validateTableName(tableName);
        try {
            LowCodeMapper lowCodeMapper = SpringUtil.getBean(LowCodeMapper.class);
            if(StrUtil.isEmpty(pageParam.getOrderBy())){
                pageParam.setOrderBy("id desc");
            }
            IPage<Dict> page = pageParam.buildMpPage();
            QueryWrapper<Dict> queryWrapper = pageParam.buildQueryWrapper();
            if(StrUtil.isNotEmpty(deptFieldName) && StrUtil.isNotEmpty(userFieldName)){
                applyDataPermissionWhere(queryWrapper, null,deptFieldName,userFieldName, DefaultDataAuthSqlBuilder.class);
            }

            List<Dict> records = lowCodeMapper.dynamicSelectPage(page, tableName, queryWrapper);

            Long total = lowCodeMapper.dynamicSelectCount(tableName, queryWrapper);

            List<Dict> camelRecords = new ArrayList<>();
            if (records != null) {
                for (Dict record : records) {
                    if (record != null && !record.isEmpty()) {
                        Dict dict = Dict.create();
                        dict.putAll(record);
                        camelRecords.add(convertUnderlineToCamel(dict));
                    }
                }
            }

            CommonPage<Dict> result = new CommonPage<>();
            result.setRecordCount(total != null ? total.intValue() : 0);
            result.setTotalPage((int) Math.ceil((double) (total != null ? total : 0) / page.getSize()));
            result.setPageSize(Long.valueOf(page.getSize()).intValue());
            result.setPageNum(Long.valueOf(page.getCurrent()).intValue());
            result.setRows(camelRecords);
            result.setRainbow(cn.hutool.core.util.PageUtil.rainbow(
                    Convert.toInt(page.getCurrent()),
                    Convert.toInt(result.getTotalPage()),
                    CommonPage.RAINBOW_NUM
            ));
            result.setExt(Dict.create());

            return result;
        } catch (ServiceException e) {
            throw e;
        } catch (Exception e) {
            throw new ServiceException(99999999, "表[" + tableName + "]分页查询失败: " + e.getMessage());
        }
    }

    /**
     * 将 Dict 中的下划线键转换为驼峰命名
     * 注意：MyBatis-Plus 的 map-underscore-to-camel-case 配置只对 JavaBean 生效，
     * 对 Dict/Map 类型不生效，所以需要手动转换
     *
     * @param underlineDict 下划线命名的 Dict
     * @return 驼峰命名的 Dict
     */
    private static Dict convertUnderlineToCamel(Dict underlineDict) {
        if (underlineDict == null) {
            return Dict.create();
        }

        if (underlineDict.isEmpty()) {
            return underlineDict;
        }

        Dict camelDict = Dict.create();
        underlineDict.forEach((key, value) -> {
            if (key != null && value!= null) {
                String camelKey = StrUtil.toCamelCase(key.toString());
                // 处理布尔值转换为数字
                Object convertedValue = value;
                if (value instanceof Boolean) {
                    convertedValue = (Boolean) value ? 1 : 0;
                } else if (value instanceof java.time.LocalDateTime) {
                    // 只处理 LocalDateTime，格式化为 yyyy-MM-dd HH:mm:ss
                    // LocalDate 和 Date 由 Jackson 全局配置处理，不需要这里干预
                    convertedValue = ((java.time.LocalDateTime) value)
                            .format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
                }
                camelDict.set(camelKey, convertedValue);
            }
        });
        return camelDict;
    }
    /**
     * 表和字段名校验正则：
     * - 只能包含字母、数字、下划线
     * - 必须以字母或下划线开头
     * - 长度 1-64 个字符（MySQL 限制）
     * - 不允许空格、点号等特殊字符
     */
    private static final Pattern TABLE_OR_COLUMN_PATTERN =
            Pattern.compile("^[a-zA-Z_][a-zA-Z0-9_]{0,63}$");

    /**
     * 校验表名合法性
     */
    private static void validateTableName(String tableName) {
        if (StrUtil.isBlank(tableName) || !TABLE_OR_COLUMN_PATTERN.matcher(tableName).matches()) {
            throw new ServiceException(99999999, "表名格式不合法: " + tableName);
        }
    }

    /**
     * 校验字段名合法性
     */
    private static void validateColumnName(String columnName) {
        if (StrUtil.isBlank(columnName) || !TABLE_OR_COLUMN_PATTERN.matcher(columnName).matches()) {
            throw new ServiceException(99999999, "字段名格式不合法: " + columnName);
        }
    }
    /**
     * 基于表名称通用下拉选择
     * 支持：
     * 1. 动态查询条件（通过 QueryParamHolder）
     * 2. 数据权限
     * 3. 逻辑删除
     * 4. 包含指定ID的数据
     *
     * @param tableName 表名
     * @param labelKey 显示字段（如 name）
     * @param valueKey 值字段（如 id）
     * @param param 分页参数（可包含 includeIds、includeType 等）
     * @return 下拉选项列表
     */
    public static List<LabelValueVO> tableSelect(String tableName, String labelKey, String valueKey, PageParam<?> param) {
        return tableSelect(tableName, labelKey, valueKey, param, null, null);
    }
    /**
     * 基于表名称通用下拉选择（带数据权限）
     *
     * @param tableName 表名
     * @param labelKey 显示字段（如 name）
     * @param valueKey 值字段（如 id）
     * @param param 分页参数（可包含 includeIds、includeType 等）
     * @param deptFieldName 数据权限部门字段
     * @param userFieldName 数据权限用户字段
     * @return 下拉选项列表
     */
    public static List<LabelValueVO> tableSelect(String tableName, String labelKey, String valueKey,
                                                 PageParam<?> param, String deptFieldName, String userFieldName) {
        // 验证表名称和字段名称
        validateTableName(tableName);
        validateColumnName(labelKey);
        validateColumnName(valueKey);
        try {

            LowCodeMapper lowCodeMapper = SpringUtil.getBean(LowCodeMapper.class);

            // 构建查询条件
            QueryWrapper<Dict> queryWrapper = param.buildQueryWrapper();

            // 应用数据权限
            if (StrUtil.isNotEmpty(deptFieldName) && StrUtil.isNotEmpty(userFieldName)) {
                applyDataPermissionWhere(queryWrapper, null, deptFieldName, userFieldName, DefaultDataAuthSqlBuilder.class);
            } else {
                applyDataPermissionWhere(queryWrapper);
            }

            // 处理包含指定ID的逻辑
            List<Dict> records = new ArrayList<>();
            String extFieldNames = param.getExtFieldNames();

            if (ObjectUtil.equal(param.getIncludeType(), 1)) {
                // 包含指定ID，并排除已选中的
                IPage<Dict> page = param.buildMpPage();
                records = lowCodeMapper.dynamicSelectPage(page, tableName, queryWrapper);

                if (CollUtil.isNotEmpty(param.getIncludeIds())) {
                    QueryWrapper<Dict> includeWrapper = new QueryWrapper<>();
                    includeWrapper.in(StrUtil.toUnderlineCase(valueKey), param.getIncludeIds());
                    List<Dict> includeRecords = lowCodeMapper.dynamicSelectList(tableName, includeWrapper);

                    if (CollUtil.isNotEmpty(records)) {
                        records.removeIf(v -> param.getIncludeIds().contains(StrUtil.toString(v.get(StrUtil.toUnderlineCase(valueKey)))));
                        records.addAll(includeRecords);
                    } else {
                        records = includeRecords;
                    }
                }
            } else if (ObjectUtil.equal(param.getIncludeType(), 2)) {
                // 只查询指定ID
                if (CollectionUtil.isNotEmpty(param.getIncludeIds())) {
                    queryWrapper.in(StrUtil.toUnderlineCase(valueKey), param.getIncludeIds());
                    records = lowCodeMapper.dynamicSelectList(tableName, queryWrapper);
                }
            } else {
                // 普通分页查询
                IPage<Dict> page = param.buildMpPage();
                records = lowCodeMapper.dynamicSelectPage(page, tableName, queryWrapper);
            }

            // 先统一转换数据集为驼峰命名
            List<Dict> camelRecords = new ArrayList<>();
            for (Dict record : records) {
                if (record != null && !record.isEmpty()) {
                    Dict dict = Dict.create();
                    dict.putAll(record);
                    camelRecords.add(convertUnderlineToCamel(dict));
                }
            }

            // 解析扩展字段名
            final List<String> extFieldList = StrUtil.isNotEmpty(extFieldNames)
                    ? Arrays.asList(extFieldNames.split(","))
                    : Collections.emptyList();

            // 转换为 LabelValueVO（使用驼峰字段名取值）
            List<LabelValueVO> voList = new ArrayList<>();
            camelRecords.forEach(item -> {
                // 从 Dict 中取驼峰命名的字段值
                Object labelValue = item.get(labelKey);
                Object valueValue = item.get(valueKey);

                LabelValueVO vo = LabelValueVO.builder()
                        .label(Convert.toStr(labelValue))
                        .value(valueValue)
                        .ext(Dict.create())
                        .build();

                // 追加扩展字段（直接使用驼峰字段名取值）
                if (CollectionUtil.isNotEmpty(extFieldList)) {
                    extFieldList.forEach(fieldName -> {
                        String camelCaseName = StrUtil.toCamelCase(fieldName);
                        Object fieldValue = item.get(camelCaseName);
                        vo.getExt().put(camelCaseName, fieldValue);
                    });
                }

                voList.add(vo);
            });
            return voList;
        } catch (ServiceException e) {
            throw e;
        } catch (Exception e) {
            throw new ServiceException(99999999, "表[" + tableName + "]下拉查询失败: " + e.getMessage());
        }
    }
}
