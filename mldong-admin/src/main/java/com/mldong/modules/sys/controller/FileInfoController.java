package com.mldong.modules.sys.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.date.DateUtil;
import cn.hutool.core.io.file.FileNameUtil;
import cn.hutool.core.lang.Dict;
import cn.hutool.core.util.CharsetUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.core.util.URLUtil;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.mldong.base.*;
import com.mldong.context.constant.ConstantContextHolder;
import com.mldong.exception.ServiceException;
import com.mldong.modules.sys.dto.FileInfoDownloadParam;
import com.mldong.modules.sys.dto.FileInfoPageParam;
import com.mldong.modules.sys.dto.FileInfoParam;
import com.mldong.modules.sys.service.FileInfoService;
import com.mldong.modules.sys.vo.FileInfoVO;
import com.mldong.util.ObjectTypeUtil;
import com.mldong.util.UrlWrapUtil;
import com.mldong.validation.Groups;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.RequiredArgsConstructor;
import org.dromara.x.file.storage.core.FileInfo;
import org.dromara.x.file.storage.core.FileStorageService;
import org.dromara.x.file.storage.core.upload.MultipartUploadSupportInfo;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

/**
* <p>
    * 文件信息 前端控制器
    * </p>
*
* @author mldong
* @since 2024-02-23
*/
@RestController
@Api(tags = "文件信息管理")
@RequiredArgsConstructor
public class FileInfoController {
    private final FileInfoService fileInfoService;
    private final FileStorageService fileStorageService;
    /**
     * 添加文件信息
     * @param param
     * @return
     */
    @PostMapping("/sys/fileInfo/save")
    @ApiOperation(value = "添加文件信息")
    @SaCheckPermission("sys:fileInfo:save")
    public CommonResult<?> save(@RequestBody @Validated({Groups.Save.class}) FileInfoParam param) {
        fileInfoService.save(param);
        return CommonResult.ok();
    }
    /**
     * 删除文件信息
     * @param param
     * @return
     */
    @PostMapping("/sys/fileInfo/remove")
    @ApiOperation(value = "删除文件信息")
    @SaCheckPermission("sys:fileInfo:remove")
    public CommonResult<?> remove(@RequestBody IdsParam param) {
        fileInfoService.removeBatchByIds(param.getIds());
        return CommonResult.ok();
    }
    /**
     * 修改文件信息
     * @param param
     * @return
     */
    @PostMapping("/sys/fileInfo/update")
    @ApiOperation(value = "修改文件信息")
    @SaCheckPermission("sys:fileInfo:update")
    public CommonResult<?> update(@RequestBody @Validated({Groups.Update.class}) FileInfoParam param) {
        fileInfoService.update(param);
        return CommonResult.ok();
    }
    /**
     * 查询单个文件信息
     * @param param
     * @return
     */
    @PostMapping("/sys/fileInfo/detail")
    @ApiOperation(value = "查询单个文件信息")
    @SaCheckPermission("sys:fileInfo:detail")
    public CommonResult<FileInfoVO> detail(@RequestBody @Validated IdParam param) {
        FileInfoVO fileInfo = fileInfoService.findById(param.getId());
        return CommonResult.data(fileInfo);
    }
    /**
     *分页查询文件信息列表
     * @param param
     * @return
     */
    @PostMapping("/sys/fileInfo/page")
    @ApiOperation(value = "分页查询文件信息列表")
    @SaCheckPermission("sys:fileInfo:page")
    public CommonResult<CommonPage<FileInfoVO>> page(@RequestBody FileInfoPageParam param) {
        return CommonResult.data(fileInfoService.page(param));
    }
    /**
     * 上传文件，成功返回文件 id/url
     */
    @PostMapping("/sys/fileInfo/upload")
    @ApiOperation(value="文件上传")
    public CommonResult<?> upload(MultipartFile file,
                                  @RequestParam(required = false,defaultValue = "default") String objectType,
                                  @RequestParam(required = false, defaultValue = "1") Integer persist
    ) {
        // UC-0601 写侧越界闸：objectType 是调用方直给的表单字段且要参与拼存储目录，
        // 在边界上过闸——非法值直接业务失败，不建目录、不落盘、不写 sys_file_info 行
        String safeObjectType = ObjectTypeUtil.normalize(objectType);
        String uploadBasePath = ConstantContextHolder.getUploadBasePath();
        String path = DateUtil.format(new Date(),"yyyyMM") + "/";
        if(StrUtil.isNotEmpty(uploadBasePath)) {
            uploadBasePath = StrUtil.removeSuffix(uploadBasePath,"/");
            uploadBasePath = StrUtil.removePrefix(uploadBasePath,"/");
            path = uploadBasePath + "/"+ path;
        }
        Long objectId = IdWorker.getId();
        String ext = FileNameUtil.getSuffix(file.getOriginalFilename());
        Dict attr = Dict.create();
        attr.put("ext",ext);
        attr.put("persist",persist);
        org.dromara.x.file.storage.core.FileInfo fileInfo = fileStorageService.of(file)
                .setPath(path)
                .setSaveFilename(objectId+"."+ext)
                .setObjectId(objectId)
                .setObjectType(safeObjectType)
                .setAttr(attr)
                .upload();  //将文件上传到对应地方
        if(fileInfo == null) {
            return CommonResult.fail("上传失败");
        }
        Dict dict = Dict.create();
        dict.put("fullUrl", UrlWrapUtil.wrap(fileInfo.getUrl()));
        dict.put("url", fileInfo.getUrl());
        dict.put("fileInfoId", fileInfo.getObjectId());
        return CommonResult.data(dict);
    }
    /**
     * 受控下载文件（2026-12-04 案卷 §4）
     * 鉴权与 upload 同形：仅登录态，不挂权限码、不动权限种子；业务判权由消费方端点自己做。
     * 本地存储＝流式回文件；已接对象存储的平台＝换短时签名 URL 后 302（原案 §3 C 分界）。
     * 旧的 /uploadfiles 静态直链保留不动（已发外链与 &lt;img&gt; 展示不能破）。
     */
    @PostMapping("/sys/fileInfo/download")
    @ApiOperation(value="受控下载文件")
    public void download(@RequestBody @Validated FileInfoDownloadParam param, HttpServletResponse response) throws IOException {
        org.dromara.x.file.storage.core.FileInfo fileInfo = fileInfoService.downloadFileInfo(param.getFileInfoId());
        String disposition = buildContentDisposition(
                StrUtil.emptyToDefault(fileInfo.getOriginalFilename(), StrUtil.emptyToDefault(fileInfo.getFilename(), "file")));

        if (StrUtil.isNotEmpty(fileInfo.getPlatform()) && fileStorageService.isSupportPresignedUrl(fileInfo.getPlatform())) {
            String url = fileStorageService.generatePresignedUrl(fileInfo, new Date(System.currentTimeMillis() + 3600_000L));
            response.setStatus(HttpServletResponse.SC_FOUND);
            response.setHeader("Location", url);
            response.setHeader("Content-Disposition", disposition);
            return;
        }

        response.reset();
        response.setHeader("Content-Disposition", disposition);
        if (StrUtil.isNotEmpty(fileInfo.getContentType())) {
            response.setContentType(fileInfo.getContentType());
        }
        if (fileInfo.getSize() != null) {
            response.setContentLengthLong(fileInfo.getSize());
        }
        fileStorageService.download(fileInfo).outputStream(response.getOutputStream());
    }

    /**
     * RFC 5987/6266 下载头：ASCII 兜底 filename ＋ UTF-8 真名 filename*，中文名不再靠前端 blob 兜底
     */
    private static String buildContentDisposition(String filename) {
        String ascii = filename.replaceAll("[^\\x20-\\x7E]", "").replace("\"", "").replace("\\", "").trim();
        if (ascii.isEmpty()) {
            ascii = "file";
        }
        return "attachment; filename=\"" + ascii + "\"; filename*=UTF-8''"
                + URLUtil.encode(filename, CharsetUtil.CHARSET_UTF_8).replace("+", "%20");
    }

    @PostMapping("/sys/fileInfo/getFileInfoByIds")
    @ApiOperation(value="根据文件信息id获取ant文件对象")
    public CommonResult<List<AntUploadModel>> getFileInfoByIds(@RequestBody  Dict dict) {
        List<AntUploadModel> res = new ArrayList<>();
        String fileInfoIds = dict.getStr("fileInfoIds");
        if(StrUtil.isNotEmpty(fileInfoIds)) {
            res.addAll(fileInfoService.fileInfoToAntUploadModel(CollectionUtil.toList(fileInfoIds.split(","))));
        }
        return CommonResult.data(res);
    }
    @PostMapping("/sys/fileInfo/initiateMultipartUpload")
    @ApiOperation(value="手动分片上传-初始化")
    public CommonResult<List<AntUploadModel>> initiateMultipartUpload(@RequestBody @Validated ({FileInfoParam.InitiateMultipartUpload.class}) FileInfoParam param) {
        MultipartUploadSupportInfo supportInfo = fileStorageService.isSupportMultipartUpload();
        if(!supportInfo.getIsSupport()){
            ServiceException.throwBiz(99999999,"不支持手动分片上传");
        }
        // UC-0604：分片初始化的 objectType 会连同 sys_file_info 行一起落库（合并时按库内 path 二次落盘），
        // 校验面同 UC-0601——在拼路径与建行之前过闸，非法值不建行
        String objectType = ObjectTypeUtil.normalize(param.getObjectType());
        String uploadBasePath = ConstantContextHolder.getUploadBasePath();
        String path = DateUtil.format(new Date(),"yyyyMM") + "/";
        if(StrUtil.isNotEmpty(uploadBasePath)) {
            uploadBasePath = StrUtil.removeSuffix(uploadBasePath,"/");
            uploadBasePath = StrUtil.removePrefix(uploadBasePath,"/");
            path = uploadBasePath + "/"+ path;
        }
        Long objectId = IdWorker.getId();
        String ext = FileNameUtil.getSuffix(param.getOriginalFilename());
        FileInfo fileInfo = fileStorageService.initiateMultipartUpload()
                .setPath(path)
                .setSaveFilename(objectId+"."+ext)
                .setObjectId(objectId)
                .setOriginalFilename(param.getOriginalFilename())
                .setObjectType(objectType)
                .setContentType(param.getContentType())
                .setSize(param.getSize())
                .setAttr(Dict.of("ext", ext))
                .init();
        Dict dict = Dict.create();
        dict.put("fileInfoId", objectId);
        dict.put("uploadId", fileInfo.getUploadId());
        return CommonResult.data(dict);
    }
    /**
     * 文件分片上传
     */
    @PostMapping("/sys/fileInfo/uploadPart")
    @ApiOperation(value="文件分片上传")
    public CommonResult<?> uploadPart(MultipartFile file,@RequestParam Integer partNumber, @RequestParam Long fileInfoId) throws IOException {
        FileInfo fileInfo = fileInfoService.toFileInfo(fileInfoId);
        if(fileInfo == null) {
            return CommonResult.fail("文件信息不存在");
        }
        fileStorageService.uploadPart(fileInfo,partNumber,file.getInputStream()).upload();
        return CommonResult.ok();
    }
    /**
     * 完成分片上传
     */
    @PostMapping("/sys/fileInfo/completeMultipartUpload")
    @ApiOperation(value="完成分片上传")
    public CommonResult<?> completeMultipartUpload(@RequestBody @Validated({FileInfoParam.FileInfoId.class}) FileInfoParam param){
        Long fileInfoId = param.getFileInfoId();
        FileInfo fileInfo = fileInfoService.toFileInfo(fileInfoId);
        fileInfo = fileStorageService.completeMultipartUpload(fileInfo).complete();
        Dict dict = Dict.create();
        dict.put("fullUrl", UrlWrapUtil.wrap(fileInfo.getUrl()));
        dict.put("url", fileInfo.getUrl());
        dict.put("fileInfoId", fileInfo.getId());
        return CommonResult.data(dict);
    }
    /**
     * 取消分片上传
     */
    @PostMapping("/sys/fileInfo/abortMultipartUpload")
    @ApiOperation(value="取消分片上传")
    public CommonResult<?> abortMultipartUpload(@RequestBody @Validated({FileInfoParam.FileInfoId.class}) FileInfoParam param) throws IOException {
        Long fileInfoId = param.getFileInfoId();
        FileInfo fileInfo = fileInfoService.toFileInfo(fileInfoId);
        fileStorageService.abortMultipartUpload(fileInfo).abort();
        fileInfoService.removeById(fileInfoId);
        return CommonResult.ok();
    }
}
