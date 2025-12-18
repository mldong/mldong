package com.mldong.modules.wf.flow.interceptors;

import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.util.ArrayUtil;
import cn.hutool.core.util.ReflectUtil;
import com.mldong.consts.CommonConstant;
import com.mldong.modules.wf.engine.FlowInterceptor;
import jakarta.annotation.PostConstruct;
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

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

@Component
public class FlowInterceptorScanner implements ResourceLoaderAware {
    private ResourceLoader resourceLoader;

    private ResourcePatternResolver resolver = ResourcePatternUtils
            .getResourcePatternResolver(resourceLoader);
    private MetadataReaderFactory metadataReaderFactory = new CachingMetadataReaderFactory(
            resourceLoader);
    /**
     * 工作流参与者处理类
     */
    private List<FlowInterceptor> flowInterceptors = new ArrayList<>();
    private static final String FULLTEXT_SACN_PACKAGE_PATH = CommonConstant.DEFAULT_PACKAGE_NAME;
    @PostConstruct
    private void init() {
        doScan();
    }
    @Override
    public void setResourceLoader(ResourceLoader resourceLoader) {
        this.resourceLoader = resourceLoader;
    }
    private void doScan() {
        String packageSearchPath = ResourcePatternResolver.CLASSPATH_ALL_URL_PREFIX
                .concat(ClassUtils
                        .convertClassNameToResourcePath(
                                SystemPropertyUtils
                                        .resolvePlaceholders(FULLTEXT_SACN_PACKAGE_PATH))
                        .concat("/**/*.class"));
        try {
            Resource[] resources = resolver.getResources(packageSearchPath);
            MetadataReader metadataReader = null;
            for (Resource resource : resources) {
                if (resource.isReadable()) {
                    metadataReader = metadataReaderFactory
                            .getMetadataReader(resource);
                    if (ArrayUtil.contains(metadataReader.getClassMetadata().getInterfaceNames(), FlowInterceptor.class.getName())) {// 当类型不是抽象类或接口在添加到集合
                        Class<?> clazz = Class.forName(metadataReader.getClassMetadata().getClassName());
                        try{
                            FlowInterceptor flowInterceptor = (FlowInterceptor) ReflectUtil.newInstance(clazz);
                            flowInterceptors.add(flowInterceptor);
                            CollectionUtil.sort(flowInterceptors, Comparator.comparing(FlowInterceptor::getOrder));
                        } catch (Exception ignore){}

                    }
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
            throw new RuntimeException("字典扫描失败");
        }
    }

    /**
     * 获取枚举字典
     * @return
     */

    public List<FlowInterceptor> getFlowInterceptors() {
        return flowInterceptors;
    }


}

