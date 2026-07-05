package com.mldong.web;

import org.junit.Test;

import javax.servlet.ReadListener;
import javax.servlet.ServletInputStream;
import javax.servlet.http.HttpServletRequest;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import static org.junit.Assert.assertArrayEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 验证 MldongRequestWrapper 修复后的 charset 选择逻辑:
 * - 不再使用 Charset.defaultCharset()(Windows 中文系统默认 GBK,会导致 JSON 二次编码错乱)
 * - 优先取 Content-Type 声明的 charset,fallback UTF-8
 *
 * 三个场景:
 * A · Content-Type=application/json;charset=utf-8 时,wrapper 不会改变 body 字节
 * B · Content-Type 没 charset 时,wrapper fallback UTF-8
 * C · multipart 请求不走 wrapper,getInputStream 返回原 stream(回归)
 */
public class MldongRequestWrapperTest {

    @Test
    public void scenarioA_usesUtf8FromContentType() throws IOException {
        // 构造 >1KB 的 UTF-8 中文 body,模拟业务方路由同步请求
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 200; i++) {
            sb.append("{\"name\":\"用户").append(i).append("\",\"code\":\"sys:user:").append(i).append("\"},");
        }
        String jsonBody = "[" + sb.substring(0, sb.length() - 1) + "]";
        byte[] originalUtf8 = jsonBody.getBytes(StandardCharsets.UTF_8);
        assert originalUtf8.length > 1024 : "测试 body 必须 >1KB 才能复现 0xb8 冲突";

        HttpServletRequest req = mock(HttpServletRequest.class);
        when(req.getCharacterEncoding()).thenReturn("UTF-8");
        when(req.getInputStream()).thenReturn(toServletStream(originalUtf8));
        when(req.getContentType()).thenReturn("application/json;charset=utf-8");

        MldongRequestWrapper wrapper = new MldongRequestWrapper(req);
        byte[] roundTrip = readAll(wrapper.getInputStream());

        assertArrayEquals("wrapper.getInputStream() 必须返回与原 UTF-8 输入一致的字节(不应被 GBK 二次编码错乱)",
                originalUtf8, roundTrip);
    }

    @Test
    public void scenarioB_fallbackUtf8WhenNoCharset() throws IOException {
        String jsonBody = "[{\"name\":\"测试用户\",\"code\":\"sys:user:save\"}]";
        byte[] originalUtf8 = jsonBody.getBytes(StandardCharsets.UTF_8);

        HttpServletRequest req = mock(HttpServletRequest.class);
        when(req.getCharacterEncoding()).thenReturn(null);
        when(req.getInputStream()).thenReturn(toServletStream(originalUtf8));
        when(req.getContentType()).thenReturn("application/json");

        MldongRequestWrapper wrapper = new MldongRequestWrapper(req);
        byte[] roundTrip = readAll(wrapper.getInputStream());

        assertArrayEquals("无 charset 声明时应 fallback UTF-8,不能走 JVM 默认 charset(可能 GBK)",
                originalUtf8, roundTrip);
    }

    @Test
    public void scenarioC_multipartNotWrapped() throws IOException {
        byte[] multipartBytes = "fake-multipart-body".getBytes(StandardCharsets.UTF_8);
        ServletInputStream original = toServletStream(multipartBytes);

        HttpServletRequest req = mock(HttpServletRequest.class);
        when(req.getCharacterEncoding()).thenReturn("UTF-8");
        when(req.getInputStream()).thenReturn(original);
        when(req.getContentType()).thenReturn("multipart/form-data; boundary=xxx");

        MldongRequestWrapper wrapper = new MldongRequestWrapper(req);
        byte[] roundTrip = readAll(wrapper.getInputStream());

        assertArrayEquals(multipartBytes, roundTrip);
    }

    private ServletInputStream toServletStream(byte[] bytes) {
        ByteArrayInputStream bais = new ByteArrayInputStream(bytes);
        return new ServletInputStream() {
            @Override
            public boolean isFinished() { return bais.available() == 0; }
            @Override
            public boolean isReady() { return true; }
            @Override
            public void setReadListener(ReadListener readListener) {}
            @Override
            public int read() throws IOException { return bais.read(); }
            @Override
            public int read(byte[] b, int off, int len) throws IOException { return bais.read(b, off, len); }
        };
    }

    private byte[] readAll(InputStream is) throws IOException {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        byte[] buf = new byte[1024];
        int n;
        while ((n = is.read(buf)) != -1) baos.write(buf, 0, n);
        return baos.toByteArray();
    }
}