package com.mldong.base;

import lombok.Data;

import java.io.Serializable;
import java.util.Date;

@Data
public class AntUploadModel implements Serializable {
    private String id;
    private String uid;
    private String name;
    private String url;
    private String previewUrl;
    private String status;
    private String bizType;
    private String sizeInfo;
    private String ext;
    private Date createTime;
    private Long createUser;
    private Boolean isImage;
}
