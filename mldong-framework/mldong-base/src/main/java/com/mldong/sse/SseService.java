package com.mldong.sse;

import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

public interface SseService {
    SseEmitter addEmitter(String token);
    void broadcast(SseModel model);
}
