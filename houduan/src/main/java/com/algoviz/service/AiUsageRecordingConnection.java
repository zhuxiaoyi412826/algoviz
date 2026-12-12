package com.algoviz.service;

import java.io.ByteArrayOutputStream;
import java.io.FilterInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * AI 调用用量统计连接包装器
 *
 * <p>在不改动各业务调用方读流逻辑的前提下，透明捕获响应内容，
 * 在流关闭/读完时解析 usage 并异步落库。</p>
 */
public class AiUsageRecordingConnection extends HttpURLConnection {

    private final HttpURLConnection delegate;
    private final AiUsageRecorder recorder;
    private final AiUsageContext.Snapshot snapshot;
    private final String model;
    private final long startAt = System.currentTimeMillis();
    private final ByteArrayOutputStream captured = new ByteArrayOutputStream();
    private final AtomicBoolean recorded = new AtomicBoolean(false);
    private volatile int statusCode = -1;

    public AiUsageRecordingConnection(HttpURLConnection delegate,
                                      AiUsageRecorder recorder,
                                      AiUsageContext.Snapshot snapshot,
                                      String model) {
        super(delegate.getURL());
        this.delegate = delegate;
        this.recorder = recorder;
        this.snapshot = snapshot;
        this.model = model;
    }

    @Override
    public void connect() throws IOException {
        delegate.connect();
    }

    @Override
    public void disconnect() {
        try {
            finish();
        } finally {
            delegate.disconnect();
        }
    }

    @Override
    public boolean usingProxy() {
        return delegate.usingProxy();
    }

    @Override
    public int getResponseCode() throws IOException {
        int code = delegate.getResponseCode();
        this.statusCode = code;
        return code;
    }

    @Override
    public String getResponseMessage() throws IOException {
        return delegate.getResponseMessage();
    }

    @Override
    public InputStream getInputStream() throws IOException {
        return wrap(delegate.getInputStream());
    }

    @Override
    public InputStream getErrorStream() {
        return wrap(delegate.getErrorStream());
    }

    @Override
    public String getHeaderField(String name) {
        return delegate.getHeaderField(name);
    }

    @Override
    public String getHeaderField(int n) {
        return delegate.getHeaderField(n);
    }

    @Override
    public String getHeaderFieldKey(int n) {
        return delegate.getHeaderFieldKey(n);
    }

    @Override
    public Map<String, List<String>> getHeaderFields() {
        return delegate.getHeaderFields();
    }

    @Override
    public int getContentLength() {
        return delegate.getContentLength();
    }

    @Override
    public long getContentLengthLong() {
        return delegate.getContentLengthLong();
    }

    @Override
    public String getContentType() {
        return delegate.getContentType();
    }

    @Override
    public String getContentEncoding() {
        return delegate.getContentEncoding();
    }

    private InputStream wrap(InputStream in) {
        if (in == null) return null;
        return new FilterInputStream(in) {
            @Override
            public int read() throws IOException {
                int b = super.read();
                if (b < 0) finish();
                else captured.write(b);
                return b;
            }

            @Override
            public int read(byte[] b, int off, int len) throws IOException {
                int n = super.read(b, off, len);
                if (n < 0) finish();
                else if (n > 0) captured.write(b, off, n);
                return n;
            }

            @Override
            public void close() throws IOException {
                try {
                    super.close();
                } finally {
                    finish();
                }
            }
        };
    }

    private void finish() {
        if (!recorded.compareAndSet(false, true)) return;
        long duration = System.currentTimeMillis() - startAt;
        recorder.record(snapshot, model, statusCode, captured.toByteArray(), duration);
    }
}
