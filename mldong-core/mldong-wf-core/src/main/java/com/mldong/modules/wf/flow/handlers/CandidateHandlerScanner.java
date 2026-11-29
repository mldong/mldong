package com.mldong.modules.wf.flow.handlers;

import cn.hutool.core.convert.Convert;
import cn.hutool.core.util.ReflectUtil;
import com.mldong.consts.CommonConstant;
import com.mldong.dict.CustomDictService;
import com.mldong.dict.model.DictItemModel;
import com.mldong.dict.model.DictModel;
import com.mldong.modules.wf.engine.CandidateHandler;
import org.springframework.context.ResourceLoaderAware;
import org.springframework.core.io.Resource;
import org.springframework.core.io.ResourceLoader;
import org.springframework.core.io.support.ResourcePatternResolver;
import org.springframework.core.io.support.ResourcePatternUtils;
import org.springframework.core.type.classreading.CachingMetadataReaderFactory;
import org.springframework.core.type.classreading.MetadataReader;
import org.springframework.core.type.classreading.MetadataReaderFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.ClassUtils;
import org.springframework.util.SystemPropertyUtils;

import jakarta.annotation.PostConstruct;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 扫描 {@link CandidateHandler} 实现并注册候选人处理类字典（issues/260）。
 *
 * @author mldong
 */
@Component
public class CandidateHandlerScanner implements ResourceLoaderAware, CustomDictService {
    private static final String SCAN_PACKAGE = CommonConstant.DEFAULT_PACKAGE_NAME;
    private static final String DICT_KEY = "wf_candidate_handler";

    private ResourceLoader resourceLoader;
    private ResourcePatternResolver resolver;
    private MetadataReaderFactory metadataReaderFactory;
    private final List<CandidateHandler> candidateHandlerList = new ArrayList<>();
    private DictModel dictModel;

    @PostConstruct
    private void init() {
        doScan();
    }

    @Override
    public void setResourceLoader(ResourceLoader resourceLoader) {
        this.resourceLoader = resourceLoader;
        this.resolver = ResourcePatternUtils.getResourcePatternResolver(resourceLoader);
        this.metadataReaderFactory = new CachingMetadataReaderFactory(resourceLoader);
    }

    private void doScan() {
        if (resolver == null || metadataReaderFactory == null) {
            throw new IllegalStateException("CandidateHandlerScanner 尚未设置 ResourceLoader");
        }
        String packageSearchPath = ResourcePatternResolver.CLASSPATH_ALL_URL_PREFIX
                .concat(ClassUtils.convertClassNameToResourcePath(
                        SystemPropertyUtils.resolvePlaceholders(SCAN_PACKAGE)))
                .concat("/**/*.class");
        try {
            Resource[] resources = resolver.getResources(packageSearchPath);
            Set<String> seen = new LinkedHashSet<>();
            for (Resource resource : resources) {
                if (!resource.isReadable()) {
                    continue;
                }
                MetadataReader reader = metadataReaderFactory.getMetadataReader(resource);
                String className = reader.getClassMetadata().getClassName();
                // 匿名／内部类不是可配置的顶层处理类；classpath 重复资源也只注册一次。
                if (className.contains("$") || !seen.add(className)
                        || reader.getClassMetadata().isInterface()
                        || reader.getClassMetadata().isAbstract()) {
                    continue;
                }
                if (!cn.hutool.core.util.ArrayUtil.contains(
                        reader.getClassMetadata().getInterfaceNames(), CandidateHandler.class.getName())) {
                    continue;
                }
                Class<?> clazz = Class.forName(className);
                if (!CandidateHandler.class.isAssignableFrom(clazz)) {
                    continue;
                }
                candidateHandlerList.add((CandidateHandler) ReflectUtil.newInstance(clazz));
            }
            candidateHandlerList.sort(Comparator.comparingInt(CandidateHandler::getOrder));
        } catch (Exception e) {
            throw new RuntimeException("候选人处理类字典扫描失败", e);
        }
    }

    @Override
    public DictModel getDictModel() {
        if (dictModel != null) {
            return dictModel;
        }
        dictModel = new DictModel();
        dictModel.setName("CandidateHandlerScanner|工作流候选人处理类");
        dictModel.setDictKey(DICT_KEY);
        dictModel.setDataType(DictModel.DATA_TYPE_STRING);
        List<DictItemModel> items = new ArrayList<>();
        dictModel.setItems(items);
        candidateHandlerList.sort(Comparator.comparingInt(CandidateHandler::getOrder));
        for (CandidateHandler handler : candidateHandlerList) {
            DictItemModel item = new DictItemModel();
            item.setName(handler.getMessage());
            item.setDictItemKey(handler.getClass().getName());
            item.setDictItemValue(handler.getClass().getName());
            items.add(item);
        }
        return dictModel;
    }

    public List<CandidateHandler> getCandidateHandlerList() {
        return candidateHandlerList;
    }

    @Override
    public DictModel getByDictKey(Map<String, Object> args) {
        if (args != null && DICT_KEY.equalsIgnoreCase(Convert.toStr(args.get("dictType")))) {
            return getDictModel();
        }
        return null;
    }
}
