package com.mldong.modules.sys.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.mldong.base.AntUploadModel;
import com.mldong.base.CommonPage;
import com.mldong.modules.sys.dto.FileInfoPageParam;
import com.mldong.modules.sys.entity.FileInfo;
import com.mldong.modules.sys.vo.FileInfoVO;

import java.util.List;

/**
 * <p>
 * 文件信息 服务类
 * </p>
 *
 * @author mldong
 * @since 2024-02-23
 */
public interface FileInfoService extends IService<FileInfo> {
    /**
    * 自定义分页查询文件信息
    * @param param
    * @return
    */
    CommonPage<FileInfoVO> page(FileInfoPageParam param);
    /**
    * 通过id查询
    * @param id
    * @return
    */
    FileInfoVO findById(Long id);
    /**
     * 文件信息转成文件对象
     * @param ids
     * @return
     */
    List<AntUploadModel> fileInfoToAntUploadModel(List<String> ids);
    /**
     * 文件信息转成文件对象
     * @param fileInfoId
     * @return
     */
    org.dromara.x.file.storage.core.FileInfo toFileInfo(Long fileInfoId);

    /**
     * 受控下载取存储层文件对象：记录不存在直接走统一业务失败出口「文件不存在」
     * @param fileInfoId
     * @return
     */
    org.dromara.x.file.storage.core.FileInfo downloadFileInfo(Long fileInfoId);

    /**
     * 签发外部预览直链（框架 issue 2026-12-05）。
     *
     * objectType=doc 是文档域的受管文件，通用端点必须拒绝，否则会绕过文档 ACL；
     * 拒绝走统一业务出口而非私造新码段（12-04 案卷 §4 同形）。未配预览服务/密钥返回 null。
     *
     * @param requestBaseUrl PUBLIC_BASE_URL 没配时的兜底 origin，由控制器从当前请求算好传入
     */
    String externalPreviewUrl(Long fileInfoId, String requestBaseUrl);
}
