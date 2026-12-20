package com.mldong.modules.sys.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.annotation.SaIgnore;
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
import com.mldong.modules.sys.service.FileDirectUploadService;
import com.mldong.modules.sys.service.FileInfoService;
import com.mldong.modules.sys.vo.FileInfoVO;
import com.mldong.util.ObjectTypeUtil;
import com.mldong.util.PreviewLinkUtil;
import com.mldong.util.UrlWrapUtil;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.RequiredArgsConstructor;
import org.dromara.x.file.storage.core.FileInfo;
import org.dromara.x.file.storage.core.FileStorageService;
import org.dromara.x.file.storage.core.upload.MultipartUploadSupportInfo;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import javax.servlet.http.HttpServletRequest;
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
// 本表刻意不提供 save/update 入口（2026-12-05 拍）：url/path/attr 是存储坐标，直写等于把落盘位置交给调用方；元数据只能由 upload / 分片四件套派生。重生成 sys_file_info 时需摘掉这两段。
public class FileInfoController {
    private final FileInfoService fileInfoService;
    private final FileStorageService fileStorageService;
    private final FileDirectUploadService fileDirectUploadService;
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
        return buildContentDisposition(filename, "attachment");
    }

    /**
     * disposition="inline" 给外部预览取流用：预览服务要把字节当内容渲染，不能落成附件
     */
    private static String buildContentDisposition(String filename, String disposition) {
        String ascii = filename.replaceAll("[^\\x20-\\x7E]", "").replace("\"", "").replace("\\", "").trim();
        if (ascii.isEmpty()) {
            ascii = "file";
        }
        String type = "inline".equalsIgnoreCase(disposition) ? "inline" : "attachment";
        return type + "; filename=\"" + ascii + "\"; filename*=UTF-8''"
                + URLUtil.encode(filename, CharsetUtil.CHARSET_UTF_8).replace("+", "%20");
    }

    /**
     * 外部预览签名直链（框架 issue 2026-12-05）
     *
     * <p>鉴权与 upload/download 同形：仅登录态，不挂权限码。未配置 PREVIEW_SERVICE_URL /
     * PREVIEW_LINK_SECRET 时返回 externalPreviewUrl=null、expiresIn=0——不是错误，前端据此回落到「暂不支持在线预览」。
     * 地址由后端拼完（base64 与 urlencode 都在后端），前端不要自行加工。
     */
    @PostMapping("/sys/fileInfo/previewLink")
    @ApiOperation(value = "签发外部预览直链（kkFileView）")
    public CommonResult<Dict> previewLink(@RequestBody Dict dict, HttpServletRequest request) {
        String url = fileInfoService.externalPreviewUrl(dict.getLong("fileInfoId"), requestBaseUrl(request));
        Dict res = Dict.create();
        res.set("externalPreviewUrl", url);
        res.set("expiresIn", url == null ? 0 : (int) PreviewLinkUtil.LINK_TTL);
        return CommonResult.data(res);
    }

    /**
     * 预览服务免登录取流（框架 issue 2026-12-05，凭 HMAC 短链）
     *
     * <p>预览服务不带登录态，所以本端点是 SaIgnore，身份全在 token 的签名与有效期上。
     * 错误回真实 HTTP 状态：410 过期 / 403 签名非法或文档文件 / 404 文件不存在。
     * filename 只供预览服务认类型（无后缀它直接 500），下载名以库里 originalFilename 为准。
     */
    @SaIgnore
    @GetMapping("/sys/fileInfo/preview/{token}/{filename:.+}")
    @ApiOperation(value = "外部预览签名取流")
    public void previewStream(@PathVariable String token, @PathVariable String filename,
                              HttpServletResponse response) throws IOException {
        Long fileInfoId;
        try {
            fileInfoId = Long.valueOf(PreviewLinkUtil.verifyToken(token));
        } catch (PreviewLinkUtil.LinkExpired e) {
            writePreviewError(response, 410, "预览链接已过期");
            return;
        } catch (Exception e) {
            writePreviewError(response, 403, "预览链接无效");
            return;
        }
        com.mldong.modules.sys.entity.FileInfo entity = fileInfoService.getById(fileInfoId);
        if (entity == null) {
            writePreviewError(response, 404, "文件不存在");
            return;
        }
        if ("doc".equalsIgnoreCase(StrUtil.emptyToDefault(entity.getObjectType(), ""))) {
            writePreviewError(response, 403, "文档文件请从文档入口访问");
            return;
        }
        org.dromara.x.file.storage.core.FileInfo fileInfo = fileInfoService.toFileInfo(fileInfoId);
        if (fileInfo == null) {
            writePreviewError(response, 404, "文件不存在");
            return;
        }
        String disposition = buildContentDisposition(
                StrUtil.emptyToDefault(fileInfo.getOriginalFilename(),
                        StrUtil.emptyToDefault(fileInfo.getFilename(), "file")), "inline");
        response.reset();
        response.setHeader("Content-Disposition", disposition);

        if (StrUtil.isNotEmpty(fileInfo.getPlatform()) && fileStorageService.isSupportPresignedUrl(fileInfo.getPlatform())) {
            String url = fileStorageService.generatePresignedUrl(fileInfo, new Date(System.currentTimeMillis() + 3600_000L));
            response.setStatus(HttpServletResponse.SC_FOUND);
            response.setHeader("Location", url);
            return;
        }
        if (StrUtil.isNotEmpty(fileInfo.getContentType())) {
            response.setContentType(fileInfo.getContentType());
        }
        if (fileInfo.getSize() != null) {
            response.setContentLengthLong(fileInfo.getSize());
        }
        fileStorageService.download(fileInfo).outputStream(response.getOutputStream());
    }

    /**
     * 取流侧的错误要用真实 HTTP 状态回（预览服务只看状态码），不能套业务码 200 信封
     */
    private static void writePreviewError(HttpServletResponse response, int status, String msg) throws IOException {
        response.reset();
        response.setStatus(status);
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write("{\"code\":" + status + ",\"msg\":\"" + msg + "\"}");
    }

    /**
     * PUBLIC_BASE_URL 没配时的兜底：当前请求的 scheme://host[:port]
     */
    private static String requestBaseUrl(HttpServletRequest request) {
        String scheme = request.getScheme();
        StringBuilder base = new StringBuilder(scheme).append("://").append(request.getServerName());
        int port = request.getServerPort();
        boolean stdPort = ("http".equals(scheme) && port == 80) || ("https".equals(scheme) && port == 443);
        if (!stdPort) {
            base.append(":").append(port);
        }
        return base.toString();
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

    // ========== 客户端直传三端点（2026-12-20 直传立案 §3；仅登录态同 upload，不挂权限码） ==========

    @PostMapping("/sys/fileInfo/initiateDirectUpload")
    @ApiOperation(value="申请客户端直传凭证")
    public CommonResult<Dict> initiateDirectUpload(@RequestBody Dict dict) {
        return CommonResult.data(fileDirectUploadService.initiateDirectUpload(dict));
    }

    @PostMapping("/sys/fileInfo/completeDirectUpload")
    @ApiOperation(value="完成客户端直传登记")
    public CommonResult<Dict> completeDirectUpload(@RequestBody Dict dict) {
        return CommonResult.data(fileDirectUploadService.completeDirectUpload(dict));
    }

    @PostMapping("/sys/fileInfo/abortDirectUpload")
    @ApiOperation(value="取消客户端直传")
    public CommonResult<?> abortDirectUpload(@RequestBody Dict dict) {
        fileDirectUploadService.abortDirectUpload(dict);
        return CommonResult.ok();
    }
}
