package com.mldong.log;

import cn.hutool.core.io.IoUtil;
import jakarta.servlet.ReadListener;
import jakarta.servlet.ServletInputStream;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import lombok.Getter;
import org.dromara.hutool.http.server.servlet.ServletUtil;

import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.Charset;

/**
 * 日志-请求包装类
 */
public class LogRequestWrapper extends HttpServletRequestWrapper {
    @Getter
    private String body;
    private boolean flag = false;
    public LogRequestWrapper(HttpServletRequest request) throws IOException {
        super(request);
        if(!ServletUtil.isMultipart(request) && !"GET".equalsIgnoreCase(request.getMethod())) {
            this.body = IoUtil.readUtf8(request.getInputStream());
            this.flag = true;
        }
    }

    @Override
    public ServletInputStream getInputStream() throws IOException {
        if(this.flag) {
            final ByteArrayInputStream byteArrayInputStream = new ByteArrayInputStream(this.body.getBytes(Charset.defaultCharset()));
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

}
