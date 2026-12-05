package com.mldong.modules.sys.service.impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.codec.Base64Encoder;
import cn.hutool.core.convert.Convert;
import cn.hutool.core.io.FileUtil;
import cn.hutool.core.lang.Dict;
import cn.hutool.core.net.URLEncoder;
import cn.hutool.core.util.NumberUtil;
import cn.hutool.core.util.ObjectUtil;
import cn.hutool.core.util.StrUtil;
import com.mldong.util.PreviewLinkUtil;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.baomidou.mybatisplus.extension.toolkit.SqlHelper;
import com.mldong.base.AntUploadModel;
import com.mldong.base.CommonPage;
import com.mldong.context.constant.ConstantContextHolder;
import com.mldong.exception.ServiceException;
import com.mldong.modules.sys.dto.FileInfoPageParam;
import com.mldong.modules.sys.entity.FileInfo;
import com.mldong.modules.sys.mapper.FileInfoMapper;
import com.mldong.modules.sys.service.FileInfoService;
import com.mldong.modules.sys.vo.FileInfoVO;
import com.mldong.util.JsonTool;
import com.mldong.util.UrlWrapUtil;
import lombok.SneakyThrows;
import org.dromara.hutool.json.JSONUtil;
import org.dromara.x.file.storage.core.recorder.FileRecorder;
import org.dromara.x.file.storage.core.upload.FilePartInfo;
import org.springframework.stereotype.Service;

import java.nio.charset.Charset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
/**
 * <p>
 * 文件信息 服务实现类
 * </p>
 *
 * @author mldong
 * @since 2024-02-23
 */
@Service
public class FileInfoServiceImpl extends ServiceImpl<FileInfoMapper, FileInfo> implements FileInfoService, FileRecorder {
    @Override
    public CommonPage<FileInfoVO> page(FileInfoPageParam param) {
        IPage<FileInfoVO> page = param.buildMpPage();
        QueryWrapper queryWrapper = param.buildQueryWrapper();
        List<FileInfoVO> list = baseMapper.selectCustom(page, queryWrapper);
        page.setRecords(list);
        return CommonPage.toPage(page);
    }
    @Override
    public FileInfoVO findById(Long id) {
        return baseMapper.findById(id);
    }

    @Override
    public List<AntUploadModel> fileInfoToAntUploadModel(List<String> mIds) {
        // id1,id2,id3
        // id1;bizType1,id2;bizType2,id3;bizType3
        List<String> ids = new ArrayList<>();
        Map<String,String> map = new HashMap<>();
        mIds.forEach(id->{
            String idArr [] = id.split(";");
            if(NumberUtil.isNumber(idArr[0])) {
                ids.add(idArr[0]);
                if (idArr.length > 1) {
                    map.put(idArr[0], idArr[1]);
                }
            }
        });
        if(ids.isEmpty()) return new ArrayList<>();
        // 预览地址
        String filePreviewUrl = ConstantContextHolder.getSysConfigWithDefault("FILE_PREVIEW_URL", String.class, "");
        List<FileInfo> list = baseMapper.selectBatchIds(ids);
        return list.stream().map(item->{
            AntUploadModel antUploadModel = new AntUploadModel();
            antUploadModel.setId(item.getId().toString());
            antUploadModel.setUid(item.getId().toString());
            antUploadModel.setName(item.getOriginalFilename());
            antUploadModel.setBizType(map.get(item.getId().toString()));
            antUploadModel.setUrl(UrlWrapUtil.wrap(item.getUrl()));
            antUploadModel.setStatus("done");
            antUploadModel.setSizeInfo(item.getSizeInfo());
            antUploadModel.setExt(item.getExt());
            antUploadModel.setCreateTime(item.getCreateTime());
            antUploadModel.setCreateUser(item.getCreateUser());
            String base64Url = Base64Encoder.encode(UrlWrapUtil.wrapInner(item.getUrl()));
            antUploadModel.setPreviewUrl(StrUtil.format("{}?url={}", filePreviewUrl, URLEncoder.createQuery().encode(base64Url, Charset.defaultCharset())));
            // 这里判断一下，如果是图片，则设置预览地址为图片地址
            if (UrlWrapUtil.isImageFile(item.getExt())) {
                antUploadModel.setPreviewUrl(antUploadModel.getUrl());
                antUploadModel.setIsImage(true);
            } else {
                antUploadModel.setIsImage(false);
            }
            return antUploadModel;
        }).collect(Collectors.toList());
    }

    @Override
    public org.dromara.x.file.storage.core.FileInfo toFileInfo(Long fileInfoId) {
        FileInfo info = baseMapper.selectById(fileInfoId);
        if(info!=null) {
            org.dromara.x.file.storage.core.FileInfo fileInfo = new org.dromara.x.file.storage.core.FileInfo();
            BeanUtil.copyProperties(info, fileInfo,"id","attr");
            fileInfo.setId(info.getId().toString());
            fileInfo.setAttr(JsonTool.fromJson(info.getAttr(),Dict.class));
            fileInfo.setUploadId(fileInfo.getAttr().getStr("uploadId"));
            return fileInfo;
        }
        return null;
    }

    @Override
    public org.dromara.x.file.storage.core.FileInfo downloadFileInfo(Long fileInfoId) {
        org.dromara.x.file.storage.core.FileInfo fileInfo = toFileInfo(fileInfoId);
        if (fileInfo == null) {
            // 案卷 §4：不私造新码段，走统一业务失败出口「文件不存在」
            ServiceException.throwBiz(99999999, "文件不存在");
        }
        return fileInfo;
    }

    @Override
    public String externalPreviewUrl(Long fileInfoId, String requestBaseUrl) {
        FileInfo entity = fileInfoId == null ? null : getById(fileInfoId);
        if (entity == null) {
            ServiceException.throwBiz(99999999, "文件不存在");
        }
        if ("doc".equalsIgnoreCase(StrUtil.emptyToDefault(entity.getObjectType(), ""))) {
            ServiceException.throwBiz(99999999, "文档文件请从文档入口访问");
        }
        return PreviewLinkUtil.buildExternalPreviewUrl(
                String.valueOf(entity.getId()), entity.getOriginalFilename(), entity.getExt(), requestBaseUrl);
    }


    @Override
    public boolean save(org.dromara.x.file.storage.core.FileInfo fileInfo) {
        if (!ObjectUtil.equals(fileInfo.getAttr().get("persist", 1), 1)) return true;
        FileInfo info = new FileInfo();
        BeanUtil.copyProperties(fileInfo, info,"id","attr");
        fileInfo.getAttr().put("uploadId", fileInfo.getUploadId());
        info.setAttr(JSONUtil.toJsonStr(fileInfo.getAttr()));
        info.setId(Convert.toLong(fileInfo.getObjectId()));
        //计算文件大小信息
        if(info.getSize()!=null) {
            info.setSizeInfo(FileUtil.readableFileSize(info.getSize()));
        }
        if(info.getThSize()!=null) {
            info.setThSizeInfo(FileUtil.readableFileSize(info.getThSize()));
        }
        info.setExt(fileInfo.getAttr().getStr("ext"));
        return SqlHelper.retBool(baseMapper.insert(info));
    }

    @Override
    public void update(org.dromara.x.file.storage.core.FileInfo fileInfo) {
        FileInfo info = new FileInfo();
        BeanUtil.copyProperties(fileInfo, info,"id","attr");
        if(StrUtil.isNotEmpty(fileInfo.getUploadId())){
            fileInfo.getAttr().put("uploadId", fileInfo.getUploadId());
        }
        info.setAttr(JsonTool.toJson(fileInfo.getAttr()));
        info.setId(Convert.toLong(fileInfo.getObjectId()));
        baseMapper.updateById(info);
    }

    @SneakyThrows
    @Override
    public org.dromara.x.file.storage.core.FileInfo getByUrl(String url) {
        FileInfo info = baseMapper.selectOne(Wrappers.lambdaQuery(FileInfo.class).eq(FileInfo::getUrl,url));
        if(info!=null) {
            org.dromara.x.file.storage.core.FileInfo fileInfo = new org.dromara.x.file.storage.core.FileInfo();
            BeanUtil.copyProperties(fileInfo, info,"id","attr");
            fileInfo.setId(info.getId().toString());
            fileInfo.setAttr(JSONUtil.toBean(info.getAttr(), Dict.class));
            return fileInfo;
        }
        return null;
    }

    @Override
    public boolean delete(String url) {
        return SqlHelper.retBool(baseMapper.delete(Wrappers.lambdaQuery(FileInfo.class).eq(FileInfo::getUrl,url)));
    }

    @Override
    public void saveFilePart(FilePartInfo filePartInfo) {

    }

    @Override
    public void deleteFilePartByUploadId(String s) {

    }
}
