package com.travel.planning.ai.resilience;

import com.travel.planning.retrieval.config.RagProperties;

import java.util.*;
import java.util.function.LongSupplier;
import java.util.function.Supplier;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/**
 * Ngữ cảnh theo từng request AI (lưu qua ThreadLocal) để:
 * 1) Kiểm soát ngân sách thời gian tổng (requestDeadlineMillis) và hạn mức retry (tối đa 1 retry/request).
 * 2) Đo thời gian thực thi (elapsedNanos) và ghi nhận nguồn/phương thức/lỗi cho từng Stage.
 * 3) Tổng hợp thành Report gắn vào response và đẩy qua outbox phục vụ Telemetry.
 */
@Component
@Profile({"dev", "rag-demo", "planning-ai"})
public class AiRequestContext {
    /**
     * Các chặng xử lý trong đường ống lập kế hoạch AI.
     */
    public enum Stage {
        INTENT,
        RETRIEVAL,
        ALLOCATION,
        OPTIMIZATION,
        THEMES,
        WEATHER,
        ROUTING,
    }

    public record StageResult(Stage stage, String source, String method, String model, int attempts, int retries,
                              String reason, Integer lastProviderStatus, String retryDecision, long elapsedMillis) {
    }

    public record Report(String overallMode, long deadlineMillis, long elapsedMillis, int retriesUsed,
                         List<StageResult> stages) {
    }

    private final ThreadLocal<Budget> local = new ThreadLocal<>();
    private final RagProperties properties;
    private final LongSupplier nanoTime;

    @Autowired
    public AiRequestContext(RagProperties properties) {
        this(properties, System::nanoTime);
    }

    public AiRequestContext(RagProperties properties, LongSupplier nanoTime) {
        this.properties = properties;
        this.nanoTime = nanoTime;
    }

    /**
     * Mở scope cho request hiện tại nếu chưa có; dùng try-with-resources để tự dọn ThreadLocal khi xong.
     */
    public Scope ensure() {
        if (local.get() != null) return new Scope(false);
        local.set(new Budget(nanoTime.getAsLong(), Math.max(1, properties.getRequestDeadlineMillis())));
        return new Scope(true);
    }

    /**
     * Thời gian còn lại (ms) trước khi request chạm ngưỡng deadline tổng.
     */
    public long remainingMillis() {
        Budget b = local.get();
        return b == null ? properties.getRequestDeadlineMillis() : Math.max(0, b.limitMillis - elapsed(b));
    }

    /**
     * Chiếm quyền retry duy nhất của toàn request (chỉ cho phép tối đa 1 lần retry cho cả chuỗi AI).
     */
    public boolean claimRetry() {
        Budget b = required();
        if (b.retriesUsed >= 1) return false;
        b.retriesUsed++;
        return true;
    }

    public boolean canRetry() {
        return required().retriesUsed < 1;
    }

    public void retryDecision(Stage stage, String value) {
        state(stage).retryDecision = value;
    }

    /**
     * Ghi nhận một lượt gọi model (attempt) và tăng bộ đếm retry nếu là lượt thử lại.
     */
    public void attempt(Stage stage, String model, boolean retry) {
        var s = state(stage);
        s.model = model;
        s.attempts++;
        if (retry) s.retries++;
    }

    /**
     * Ghi nhận kết quả cuối cùng của chặng (AI, FALLBACK, USER_PROVIDED, EXTERNAL_API...).
     */
    public void record(Stage stage, String source, String method, String reason, Integer status) {
        var s = state(stage);
        s.source = source;
        s.method = method;
        s.reason = reason;
        if (status != null) s.status = status;
    }

    public void failure(Stage stage, String reason, Integer status) {
        record(stage, "UNAVAILABLE", "NONE", reason, status);
    }

    public String lastReason(Stage stage) {
        return state(stage).reason;
    }

    /**
     * Đo thời gian thực thi của một chặng bằng System.nanoTime() và cộng dồn vào Stage tương ứng.
     */
    public <T> T measure(Stage stage, Supplier<T> operation) {
        long started = nanoTime.getAsLong();
        try {
            return operation.get();
        } finally {
            state(stage).elapsedNanos += Math.max(0, nanoTime.getAsLong() - started);
        }
    }

    public void elapsedMillis(Stage stage, long millis) {
        state(stage).elapsedNanos = Math.max(0, millis) * 1_000_000;
    }

    public void reuseModel(Stage target, Stage source) {
        state(target).model = state(source).model;
    }

    /**
     * Tổng hợp báo cáo telemetry cho toàn bộ request và suy ra overallMode (AI_ASSISTED, AI_WITH_FALLBACK, FALLBACK...).
     */
    public Report report() {
        Budget b = required();
        var stages = Arrays.stream(Stage.values()).map(stage -> {
                    var s = b.stages.get(stage);
                    return new StageResult(stage, s.source, s.method, s.model, s.attempts, s.retries, s.reason, s.status,
                            s.retryDecision, s.elapsedNanos / 1_000_000);
                })
                .toList();
        boolean ai = stages.stream().anyMatch(s -> s.source().equals("AI") || s.source().equals("AI_WITH_FALLBACK"));
        boolean fallback = stages.stream().anyMatch(s -> s.source().equals("FALLBACK") || s.source().equals("AI_WITH_FALLBACK"));
        boolean input = stages.stream().anyMatch(s -> s.source().equals("USER_PROVIDED"));
        String overall = ai ? fallback ? "AI_WITH_FALLBACK" : "AI_ASSISTED" : fallback ? "FALLBACK" : input
                ? "USER_PROVIDED" : "UNAVAILABLE";
        return new Report(overall, b.limitMillis, elapsed(b), b.retriesUsed, stages);
    }

    private long elapsed(Budget b) {
        return Math.max(0, (nanoTime.getAsLong() - b.startNanos) / 1_000_000);
    }

    private Budget required() {
        Budget b = local.get();
        if (b == null) throw new IllegalStateException("No AI request scope");
        return b;
    }

    private MutableStage state(Stage stage) {
        return required().stages.get(stage);
    }

    private static class MutableStage {
        String source = "SKIPPED",
                method = "NONE",
                model,
                reason,
                retryDecision = "NONE";
        Integer status;
        int attempts, retries;
        long elapsedNanos;
    }

    private static class Budget {
        final long startNanos, limitMillis;
        int retriesUsed;
        final EnumMap<Stage, MutableStage> stages = new EnumMap<>(Stage.class);

        Budget(long start, long limit) {
            startNanos = start;
            limitMillis = limit;
            for (var s : Stage.values()) stages.put(s, new MutableStage());
        }
    }

    public final class Scope implements AutoCloseable {
        private final boolean owner;

        private Scope(boolean owner) {
            this.owner = owner;
        }

        @Override
        public void close() {
            if (owner) local.remove();
        }
    }
}
