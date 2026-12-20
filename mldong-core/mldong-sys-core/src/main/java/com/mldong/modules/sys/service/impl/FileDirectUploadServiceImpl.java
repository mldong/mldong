package com.mldong.modules.sys.service.impl;

import cn.hutool.core.date.DateUtil;
import cn.hutool.core.io.FileUtil;
import cn.hutool.core.io.file.FileNameUtil;
import cn.hutool.core.lang.Dict;
import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.mldong.exception.ServiceException;
import com.mldong.modules.sys.entity.FileInfo;
import com.mldong.modules.sys.service.FileDirectUploadService;
import com.mldong.modules.sys.service.FileInfoService;
import com.mldong.modules.sys.support.DirectUploadSupport;
import com.mldong.util.UrlWrapUtil;
import com.mldong.web.LoginUserHolder;
import org.dromara.x.file.storage.core.FileStorageService;
import org.dromara.x.file.storage.core.constant.Constant;
import org.dromara.x.file.storage.core.get.RemoteFileInfo;
import org.dromara.x.file.storage.core.platform.FileStorage;
import org.dromara.x.file.storage.core.platform.MinioFileStorage;
import org.dromara.x.file.storage.core.presigned.GeneratePresignedUrlResult;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.Date;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 客户端直传三端点（2026-12-20 直传立案 §3）：pending 会话复用 sys_file_info.attr，
 * 预签名上传复用 x-file-storage 2.2.0 已有的 generatePresignedUrl(PUT)/getFile stat。
 */
@Service
public class FileDirectUploadServiceImpl implements FileDirectUploadService {

    private final FileInfoService fileInfoService;
    private final FileStorageService fileStorageService;
    private final int configuredExpiresSeconds;

    public FileDirectUploadServiceImpl(FileInfoService fileInfoService,
                                       FileStorageService fileStorageService,
                                       @Value("${upload.direct.expires-seconds:900}") int configuredExpiresSeconds) {
        this.fileInfoService = fileInfoService;
        this.fileStorageService = fileStorageService;
        this.configuredExpiresSeconds = configuredExpiresSeconds;
    }

    @Override
    public Dict initiateDirectUpload(Map<String, Object> body) {
        DirectUploadSupport.InitParams params = DirectUploadSupport.parseInit(body);
        int expiresIn = resolveExpiresSeconds();
        String platform = defaultPlatform();
        FileStorage storage = fileStorageService.getFileStorage(platform);
        if (storage == null || !fileStorageService.isSupportPresignedUrl(storage)) {
            ServiceException.throwBiz(99999999, DirectUploadSupport.MSG_UNSUPPORTED);
        }

        Long objectId = IdWorker.getId();
        String ext = FileNameUtil.getSuffix(params.getOriginalFilename());
        if (ext == null) {
            ext = "";
        }
        String saveFilename = ext.isEmpty() ? String.valueOf(objectId) : objectId + "." + ext;
        String monthDir = DateUtil.format(new Date(), "yyyyMM");
        String path = monthDir + "/";

        GeneratePresignedUrlResult presigned;
        try {
            presigned = fileStorageService.generatePresignedUrl()
                    .setPlatform(platform)
                    .setPath(path)
                    .setFilename(saveFilename)
                    .setExpiration(new Date(System.currentTimeMillis() + expiresIn * 1000L))
                    .setMethod(Constant.GeneratePresignedUrl.Method.PUT)
                    .putHeaders("Content-Type", params.getContentType())
                    .generatePresignedUrl();
        } catch (Exception e) {
            ServiceException.throwBiz(99999999, DirectUploadSupport.MSG_SIGN_FAILED);
            return null;
        }
        if (presigned == null || StrUtil.isBlank(presigned.getUrl())) {
            ServiceException.throwBiz(99999999, DirectUploadSupport.MSG_SIGN_FAILED);
        }

        String basePath = presigned.getBasePath() == null ? "" : presigned.getBasePath();
        String objectKey = basePath + path + saveFilename;
        DirectUploadSupport.DirectUploadSession session = new DirectUploadSupport.DirectUploadSession(
                DirectUploadSupport.STATUS_PENDING, objectKey, params.getSize(), expiresIn);
        String attr = DirectUploadSupport.buildDirectUploadAttr(params.getObjectType(), session);

        Long uid = LoginUserHolder.getUserId();
        Date now = new Date();
        FileInfo entity = new FileInfo();
        entity.setId(objectId);
        // pending 行不预填可用 URL（url 列 NOT NULL），complete 校验通过后再回填
        entity.setUrl("");
        entity.setSize(params.getSize());
        entity.setSizeInfo(FileUtil.readableFileSize(params.getSize()));
        entity.setFilename(saveFilename);
        entity.setOriginalFilename(params.getOriginalFilename());
        entity.setBasePath(basePath);
        entity.setPath(path);
        entity.setExt(ext);
        entity.setContentType(params.getContentType());
        entity.setPlatform(platform);
        entity.setObjectId(String.valueOf(objectId));
        entity.setObjectType(params.getObjectType());
        entity.setAttr(attr);
        entity.setCreateTime(now);
        entity.setCreateUser(uid);
        entity.setUpdateTime(now);
        entity.setUpdateUser(uid);
        if (!fileInfoService.save(entity)) {
            ServiceException.throwBiz(99999999, "保存文件信息失败");
        }

        Dict result = Dict.create();
        result.set("fileInfoId", objectId);
        result.set("objectKey", objectKey);
        result.set("uploadMethod", "PUT");
        result.set("uploadUrl", presigned.getUrl());
        result.set("uploadHeaders", DirectUploadSupport.sanitizeUploadHeaders(
                presigned.getHeaders(), params.getContentType()));
        result.set("uploadFields", new LinkedHashMap<String, String>());
        result.set("fileFieldName", "file");
        result.set("expiresIn", expiresIn);
        return result;
    }

    @Override
    public Dict completeDirectUpload(Map<String, Object> body) {
        Long fileInfoId = DirectUploadSupport.parseFileInfoId(body);
        Long uid = LoginUserHolder.getUserId();
        FileInfo row = fileInfoService.getById(fileInfoId);
        if (row == null || uid == null || !uid.equals(row.getCreateUser())) {
            ServiceException.throwBiz(99999999, DirectUploadSupport.MSG_SESSION_MISSING);
        }
        DirectUploadSupport.DirectUploadAttr parsed =
                DirectUploadSupport.parseDirectUploadAttr(row.getAttr());
        if (parsed == null || parsed.getDirectUpload() == null) {
            ServiceException.throwBiz(99999999, DirectUploadSupport.MSG_SESSION_MISSING);
        }
        DirectUploadSupport.DirectUploadSession session = parsed.getDirectUpload();
        String platform = StrUtil.isNotBlank(row.getPlatform()) ? row.getPlatform() : defaultPlatform();

        if (DirectUploadSupport.STATUS_COMPLETED.equals(session.getStatus())) {
            return buildUploadResult(row.getId(), existingUrl(row, platform, session));
        }
        if (!DirectUploadSupport.STATUS_PENDING.equals(session.getStatus())) {
            ServiceException.throwBiz(99999999, DirectUploadSupport.MSG_SESSION_MISSING);
        }

        FileStorage storage = fileStorageService.getFileStorage(platform);
        if (storage == null || !fileStorageService.isSupportPresignedUrl(storage)) {
            ServiceException.throwBiz(99999999, DirectUploadSupport.MSG_UNSUPPORTED);
        }

        RemoteFileInfo remote;
        try {
            String basePath = storage instanceof MinioFileStorage
                    ? StrUtil.nullToEmpty(((MinioFileStorage) storage).getBasePath()) : null;
            String statPath;
            String statFilename;
            if (basePath != null) {
                String relative = session.getObjectKey();
                if (!basePath.isEmpty() && relative.startsWith(basePath)) {
                    relative = relative.substring(basePath.length());
                }
                int slash = relative.lastIndexOf('/');
                statPath = slash >= 0 ? relative.substring(0, slash + 1) : "";
                statFilename = slash >= 0 ? relative.substring(slash + 1) : relative;
            } else {
                statPath = StrUtil.nullToEmpty(row.getPath());
                statFilename = StrUtil.nullToEmpty(row.getFilename());
            }
            if (StrUtil.isBlank(statFilename)) {
                statPath = "";
                statFilename = session.getObjectKey();
            }
            remote = fileStorageService.getFile()
                    .setPlatform(platform)
                    .setPath(statPath)
                    .setFilename(statFilename)
                    .getFile();
        } catch (Exception e) {
            remote = null;
        }
        if (remote == null) {
            ServiceException.throwBiz(99999999, DirectUploadSupport.MSG_OBJECT_MISSING);
        }
        Long actualSize = remote.getSize();
        if (actualSize == null || actualSize.longValue() != session.getSize()) {
            ServiceException.throwBiz(99999999, DirectUploadSupport.MSG_SIZE_MISMATCH);
        }

        String url = remote.getUrl();
        if (StrUtil.isBlank(url)) {
            url = StrUtil.nullToEmpty(row.getBasePath())
                    + StrUtil.nullToEmpty(row.getPath())
                    + StrUtil.nullToEmpty(row.getFilename());
        }
        String objectType = StrUtil.isNotBlank(row.getObjectType())
                ? row.getObjectType() : StrUtil.nullToEmpty(parsed.getObjectType());
        DirectUploadSupport.DirectUploadSession completed = new DirectUploadSupport.DirectUploadSession(
                DirectUploadSupport.STATUS_COMPLETED, session.getObjectKey(), actualSize, session.getExpiresIn());

        row.setUrl(url);
        row.setSize(actualSize);
        row.setSizeInfo(FileUtil.readableFileSize(actualSize));
        if (StrUtil.isBlank(row.getFilename())) {
            row.setFilename(StrUtil.blankToDefault(row.getPath(), session.getObjectKey()));
        }
        if (StrUtil.isBlank(row.getOriginalFilename())) {
            row.setOriginalFilename(StrUtil.blankToDefault(row.getFilename(), "file"));
        }
        if (StrUtil.isBlank(row.getContentType())) {
            row.setContentType("application/octet-stream");
        }
        if (StrUtil.isBlank(row.getPlatform())) {
            row.setPlatform(platform);
        }
        row.setObjectType(objectType.isEmpty() ? "default" : objectType);
        row.setAttr(DirectUploadSupport.buildDirectUploadAttr(row.getObjectType(), completed));
        row.setUpdateUser(uid);
        row.setUpdateTime(new Date());
        if (!fileInfoService.updateById(row)) {
            ServiceException.throwBiz(99999999, "更新文件信息失败");
        }
        return buildUploadResult(row.getId(), url);
    }

    @Override
    public void abortDirectUpload(Map<String, Object> body) {
        Long fileInfoId = DirectUploadSupport.parseFileInfoId(body);
        Long uid = LoginUserHolder.getUserId();
        FileInfo row = fileInfoService.getById(fileInfoId);
        if (row == null || uid == null || !uid.equals(row.getCreateUser())) {
            ServiceException.throwBiz(99999999, DirectUploadSupport.MSG_SESSION_MISSING);
        }
        DirectUploadSupport.DirectUploadAttr parsed =
                DirectUploadSupport.parseDirectUploadAttr(row.getAttr());
        if (parsed == null || parsed.getDirectUpload() == null) {
            ServiceException.throwBiz(99999999, DirectUploadSupport.MSG_SESSION_MISSING);
        }
        DirectUploadSupport.DirectUploadSession session = parsed.getDirectUpload();
        if (DirectUploadSupport.STATUS_COMPLETED.equals(session.getStatus())) {
            ServiceException.throwBiz(99999999, DirectUploadSupport.MSG_COMPLETED_ABORT);
        }
        if (!DirectUploadSupport.STATUS_PENDING.equals(session.getStatus())) {
            ServiceException.throwBiz(99999999, DirectUploadSupport.MSG_SESSION_MISSING);
        }

        String platform = StrUtil.isNotBlank(row.getPlatform()) ? row.getPlatform() : defaultPlatform();
        if (StrUtil.isNotBlank(session.getObjectKey())) {
            try {
                FileStorage storage = fileStorageService.getFileStorage(platform);
                if (storage != null) {
                    // 直接调用平台删除：绕开 FileRecorder，避免按空 url 误删其他 pending 行
                    org.dromara.x.file.storage.core.FileInfo deleteTarget =
                            new org.dromara.x.file.storage.core.FileInfo();
                    deleteTarget.setPlatform(platform);
                    deleteTarget.setBasePath("");
                    deleteTarget.setPath("");
                    deleteTarget.setFilename(session.getObjectKey());
                    storage.delete(deleteTarget);
                }
            } catch (Exception ignored) {
                // 尽力删除对象，对象不存在按成功
            }
        }
        fileInfoService.removeById(fileInfoId);
    }

    private int resolveExpiresSeconds() {
        return configuredExpiresSeconds <= 0
                ? DirectUploadSupport.DEFAULT_EXPIRES_SECONDS : configuredExpiresSeconds;
    }

    private String defaultPlatform() {
        return fileStorageService.getProperties().getDefaultPlatform();
    }

    private String existingUrl(FileInfo row, String platform, DirectUploadSupport.DirectUploadSession session) {
        if (StrUtil.isNotBlank(row.getUrl())) {
            return row.getUrl();
        }
        return session.getObjectKey();
    }

    private Dict buildUploadResult(Long fileInfoId, String url) {
        Dict result = Dict.create();
        result.set("fullUrl", UrlWrapUtil.wrap(url));
        result.set("url", url);
        result.set("fileInfoId", fileInfoId);
        return result;
    }
}
