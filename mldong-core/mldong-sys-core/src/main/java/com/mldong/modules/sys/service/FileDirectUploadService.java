package com.mldong.modules.sys.service;

import cn.hutool.core.lang.Dict;

import java.util.Map;

/**
 * 客户端直传三端点服务（2026-12-20 直传立案 §3）。
 */
public interface FileDirectUploadService {

    Dict initiateDirectUpload(Map<String, Object> body);

    Dict completeDirectUpload(Map<String, Object> body);

    void abortDirectUpload(Map<String, Object> body);
}
