package com.mldong.util;

import cn.hutool.core.convert.Convert;
import cn.hutool.core.date.DateUtil;
import cn.hutool.core.util.NumberUtil;
import cn.hutool.core.util.ObjectUtil;
import cn.hutool.core.util.ReflectUtil;
import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.mldong.context.constant.ConstantContextHolder;
import org.dromara.hutool.extra.spring.SpringUtil;
import org.dromara.x.file.storage.core.FileInfo;
import org.dromara.x.file.storage.core.FileStorageService;

import java.util.Arrays;
import java.util.Base64;
import java.util.Date;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 *
 * url包裹工具
 * @author mldong
 * @date 2023/7/2
 */
public class UrlWrapUtil {
    private UrlWrapUtil() {};

    /**
     * 文件地址包裹处理
     * @param url
     * @return
     */
    public static String wrap(String url) {
        if(StrUtil.isEmpty(url)) return null;
        String imgBaseUrl = ConstantContextHolder.getImgBaseUrl();
        // url1,url2,url3
        // url1;bizType1,url2;bizType2,url3;bizType3
        String [] urls = url.split(",");
        return Arrays.stream(urls).map(item->{
            String bizType = null;
            if(StrUtil.isNotEmpty(item)) {
                String [] splitItem = item.split(";");
                item = splitItem[0];
                if(splitItem.length == 2) {
                    bizType = splitItem[1];
                }
            }
            String wrapUrl = _wrap(imgBaseUrl, item);
            if(StrUtil.isNotEmpty(wrapUrl) && StrUtil.isNotEmpty(bizType)) {
                return wrapUrl +";"+ bizType;
            }
            return wrapUrl;
        }).filter(item->{
            return StrUtil.isNotEmpty(item);
        }).collect(Collectors.joining(","));
    }

    /**
     * 去掉baseUrl
     * @param url
     * @return
     */
    public static String unWrap(String url) {
        if(url == null) return null;
        if(StrUtil.isEmpty(url)) return "";
        String imgBaseUrl = ConstantContextHolder.getImgBaseUrl();
        String [] urls = url.split(",");
        return Arrays.stream(urls).map(item->{
            String bizType = null;
            if(StrUtil.isNotEmpty(item)) {
                String [] splitItem = item.split(";");
                item = splitItem[0];
                if(splitItem.length == 2) {
                    bizType = splitItem[1];
                }
            }
            String unWrapUrl =  _unWrap(imgBaseUrl, item);
            if(StrUtil.isNotEmpty(unWrapUrl) && StrUtil.isNotEmpty(bizType)) {
                return unWrapUrl +";"+ bizType;
            }
            return unWrapUrl;
        }).filter(item->{
            return StrUtil.isNotEmpty(item);
        }).collect(Collectors.joining(","));
    }

    /**
     * 文件地址包裹处理
     *
     * @param url
     * @return
     */
    public static String wrapInner(String url) {
        if (StrUtil.isEmpty(url)) return null;
        String imgBaseUrl = ConstantContextHolder.getImgBaseUrlInner();
        // url1,url2,url3
        // url1;bizType1,url2;bizType2,url3;bizType3
        String[] urls = url.split(",");
        return Arrays.stream(urls).map(item -> {
            String bizType = null;
            if (StrUtil.isNotEmpty(item)) {
                String[] splitItem = item.split(";");
                item = splitItem[0];
                if (splitItem.length == 2) {
                    bizType = splitItem[1];
                }
            }
            String wrapUrl = _wrap(imgBaseUrl, item);
            if (StrUtil.isNotEmpty(wrapUrl) && StrUtil.isNotEmpty(bizType)) {
                return wrapUrl + ";" + bizType;
            }
            return wrapUrl;
        }).filter(item -> {
            return StrUtil.isNotEmpty(item);
        }).collect(Collectors.joining(","));
    }

    /**
     * 去掉baseUrl
     *
     * @param url
     * @return
     */
    public static String unWrapInner(String url) {
        if (url == null) return null;
        if (StrUtil.isEmpty(url)) return "";
        String imgBaseUrl = ConstantContextHolder.getImgBaseUrlInner();
        String[] urls = url.split(",");
        return Arrays.stream(urls).map(item -> {
            String bizType = null;
            if (StrUtil.isNotEmpty(item)) {
                String[] splitItem = item.split(";");
                item = splitItem[0];
                if (splitItem.length == 2) {
                    bizType = splitItem[1];
                }
            }
            String unWrapUrl = _unWrap(imgBaseUrl, item);
            if (StrUtil.isNotEmpty(unWrapUrl) && StrUtil.isNotEmpty(bizType)) {
                return unWrapUrl + ";" + bizType;
            }
            return unWrapUrl;
        }).filter(item -> {
            return StrUtil.isNotEmpty(item);
        }).collect(Collectors.joining(","));
    }

    /**
     * id转成
     *
     * @param ids
     * @return
     */
    public static String idToFullUrl(String ids) {
        if (StrUtil.isEmpty(ids)) return "";
        return Arrays.asList(ids.split(",")).stream().map(item -> {
            if (StrUtil.isEmpty(item) || !NumberUtil.isNumber(item)) return null;
            Object object = SpringUtil.getBean("fileInfoServiceImpl");
            Object res = ReflectUtil.invoke(object, "findById", Convert.toLong(item));
            Object url = ReflectUtil.getFieldValue(res, "url");
            return UrlWrapUtil.wrap(StrUtil.toString(url));
        }).filter(item -> {
            return ObjectUtil.notEqual(item, "null");
        }).collect(Collectors.joining(","));
    }


    public static String idToFullInnerUrl(String ids) {
        if (StrUtil.isEmpty(ids)) return "";
        return Arrays.asList(ids.split(",")).stream().map(item -> {
            if (StrUtil.isEmpty(item) || !NumberUtil.isNumber(item)) return null;
            Object object = SpringUtil.getBean("fileInfoServiceImpl");
            Object res = ReflectUtil.invoke(object, "findById", Convert.toLong(item));
            Object url = ReflectUtil.getFieldValue(res, "url");
            return UrlWrapUtil.wrapInner(StrUtil.toString(url));
        }).filter(item -> {
            return ObjectUtil.notEqual(item, "null");
        }).collect(Collectors.joining(","));
    }

    private static String _wrap(String baseUrl,String url){
        if(StrUtil.isEmpty(url)) return null;
        if(url.startsWith("http")) return url;
        return baseUrl + url;
    }
    private static String _unWrap(String baseUrl,String url){
        if(StrUtil.isEmpty(url)) return null;
        return url.replace(baseUrl, "");
    }
    private static final String BASE64_IMAGE_PATTERN = "<img[^>]*src\\s*=\\s*['\"]data:(.+?);base64,(.+?)['\"][^>]*>";
    private static final Pattern pattern = Pattern.compile(BASE64_IMAGE_PATTERN);

    public static String optimizeBase64Images(String content) {
        if(StrUtil.isEmpty(content)) return content;
        Matcher matcher = pattern.matcher(content);
        StringBuffer sb = new StringBuffer();

        while (matcher.find()) {
            String base64Data = matcher.group(2);
            String mimeType = matcher.group(1);
            String newSrc = saveBase64Image(base64Data, mimeType);
            String imgTag = matcher.group(0);
            String newImgTag = imgTag.replaceFirst("['\"]data:" + Pattern.quote(mimeType) + ";base64," + Pattern.quote(base64Data) + "['\"]", "\"" + newSrc + "\"");
            matcher.appendReplacement(sb, newImgTag);
        }
        matcher.appendTail(sb);

        return sb.toString();
    }

    private static String saveBase64Image(String base64Data, String mimeType) {
        byte[] decodedBytes = Base64.getDecoder().decode(base64Data);
        String uploadBasePath = ConstantContextHolder.getUploadBasePath();
        String path = DateUtil.format(new Date(),"yyyyMM") + "/";
        if(StrUtil.isNotEmpty(uploadBasePath)) {
            uploadBasePath = StrUtil.removeSuffix(uploadBasePath,"/");
            uploadBasePath = StrUtil.removePrefix(uploadBasePath,"/");
            path = uploadBasePath + "/"+ path;
        }
        String objectType = "default";
        Long objectId = IdWorker.getId();
        String ext = mimeType.split("/")[1];
        FileStorageService fileStorageService = SpringUtil.getBean(FileStorageService.class);
        FileInfo fileInfo = fileStorageService.of(decodedBytes)
                .setPath(path)
                .setSaveFilename(objectId+"."+ext)
                .setObjectId(objectId)
                .setObjectType(objectType)
                .upload();  //将文件上传到对应地方
        return UrlWrapUtil.wrap(fileInfo.getUrl());
    }
    /**
     * 判断是否为图片文件
     *
     * @param ext 文件扩展名
     * @return 是否为图片
     */
    public static boolean isImageFile(String ext) {
        if (StrUtil.isEmpty(ext)) {
            return false;
        }
        // 常见图片格式
        List<String> imageExtensions = Arrays.asList("jpg", "jpeg", "png", "gif", "bmp", "webp", "svg");
        return imageExtensions.contains(ext.toLowerCase());
    }
}
