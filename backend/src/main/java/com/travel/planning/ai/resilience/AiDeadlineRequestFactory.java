package com.travel.planning.ai.resilience;

import com.travel.planning.retrieval.config.RagProperties;
import java.io.IOException;
import java.net.HttpURLConnection;
import java.net.SocketTimeoutException;
import org.springframework.http.client.SimpleClientHttpRequestFactory;

/**
 * HTTP RequestFactory gắn trực tiếp với AiRequestContext để ép connectTimeout và readTimeout
 * của từng lời gọi Gemini/AI không vượt quá phần ngân sách thời gian còn lại của request.
 */
public class AiDeadlineRequestFactory extends SimpleClientHttpRequestFactory {
    private final AiRequestContext context;
    private final RagProperties properties;

    public AiDeadlineRequestFactory(AiRequestContext context, RagProperties properties) {
        this.context = context;
        this.properties = properties;
    }

    @Override
    protected void prepareConnection(HttpURLConnection connection, String method) throws IOException {
        super.prepareConnection(connection, method);
        // Lấy giá trị nhỏ hơn giữa thời gian còn lại của request và callTimeoutMillis cấu hình.
        long remaining = Math.min(context.remainingMillis(), Math.max(2, properties.getCallTimeoutMillis()));
        if (remaining < 2) throw new SocketTimeoutException("AI deadline exceeded");
        // Chia tối đa 5s cho connectTimeout, phần còn lại dành cho readTimeout chờ AI phản hồi.
        int connect = (int) Math.min(5000, remaining / 2);
        int read = (int) Math.min(Integer.MAX_VALUE, remaining - connect);
        connection.setConnectTimeout(Math.max(1, connect));
        connection.setReadTimeout(Math.max(1, read));
    }
}
