package com.mldong.web;

import cn.hutool.core.io.IoUtil;
import jakarta.servlet.ReadListener;
import jakarta.servlet.ServletInputStream;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import org.dromara.hutool.core.text.StrUtil;
import org.dromara.hutool.http.server.servlet.ServletUtil;

import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;

/**
 * @author mldong
 * @date 2023/9/20
 */
public class MldongRequestWrapper extends HttpServletRequestWrapper {
    private String body;
    private boolean flag = false;
    /**
     * 用于重新编码请求体的字符集。
     * 优先取请求 Content-Type 中的 charset,fallback UTF-8。
     * 绝对不要用 Charset.defaultCharset():Windows 中文系统默认 GBK,
     * 二次编码会导致 Jackson 解析 JSON 时报 Invalid UTF-8 start byte 0xb8。
     */
    private final Charset charset;

    public MldongRequestWrapper(HttpServletRequest request) throws IOException {
        super(request);
        if(!ServletUtil.isMultipart(request)) {
            this.body = IoUtil.readUtf8(request.getInputStream());
            String enc = request.getCharacterEncoding();
            this.charset = StrUtil.isNotBlank(enc) ? Charset.forName(enc) : StandardCharsets.UTF_8;
            flag = true;
        } else {
            this.charset = StandardCharsets.UTF_8;
        }
    }
    @Override
    public ServletInputStream getInputStream() throws IOException {
        if(this.flag) {
            final ByteArrayInputStream byteArrayInputStream = new ByteArrayInputStream(this.body.getBytes(this.charset));
            return new ServletInputStream() {
                @Override
                public boolean isFinished() {
                    return false;
                }

                @Override
                public boolean isReady() {
                    return false;
                }

                @Override
                public void setReadListener(ReadListener readListener) {

                }

                @Override
                public int read() throws IOException {
                    return byteArrayInputStream.read();
                }
            };
        }
        return super.getInputStream();
    }

    @Override
    public BufferedReader getReader() throws IOException {
        return new BufferedReader(new InputStreamReader(this.getInputStream()));
    }

    public String getBody() {
        return body;
    }
}
