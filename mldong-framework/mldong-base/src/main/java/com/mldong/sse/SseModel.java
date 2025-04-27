package com.mldong.sse;

import cn.hutool.core.lang.Dict;
import lombok.Builder;
import lombok.Data;

import java.io.Serializable;

@Data
@Builder
public class SseModel implements Serializable {
    private Long userId;
    private String type;
    private String msg;
    private Dict data;
}
