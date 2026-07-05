package com.mldong.web;

import org.junit.Test;

import jakarta.servlet.ReadListener;
import jakarta.servlet.ServletInputStream;
import jakarta.servlet.http.HttpServletRequest;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import static org.junit.Assert.assertArrayEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

public class MldongRequestWrapperTest {

    @Test
    public void scenarioA_usesUtf8FromContentType() throws IOException {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 200; i++) {
            sb.append("{\"name\":\"用户").append(i).append("\",\"code\":\"sys:user:").append(i).append("\"},");
        }
        String jsonBody = "[" + sb.substring(0, sb.length() - 1) + "]";
        byte[] originalUtf8 = jsonBody.getBytes(StandardCharsets.UTF_8);
        assert originalUtf8.length > 1024;

        HttpServletRequest req = mock(HttpServletRequest.class);
        when(req.getCharacterEncoding()).thenReturn("UTF-8");
        when(req.getInputStream()).thenReturn(toServletStream(originalUtf8));
        when(req.getContentType()).thenReturn("application/json;charset=utf-8");

        MldongRequestWrapper wrapper = new MldongRequestWrapper(req);
        byte[] roundTrip = readAll(wrapper.getInputStream());

        assertArrayEquals("wrapper.getInputStream() 必须返回与原 UTF-8 输入一致的字节", originalUtf8, roundTrip);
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

        assertArrayEquals("无 charset 声明时应 fallback UTF-8", originalUtf8, roundTrip);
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
            @Override public boolean isFinished() { return bais.available() == 0; }
            @Override public boolean isReady() { return true; }
            @Override public void setReadListener(ReadListener readListener) {}
            @Override public int read() throws IOException { return bais.read(); }
            @Override public int read(byte[] b, int off, int len) throws IOException { return bais.read(b, off, len); }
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