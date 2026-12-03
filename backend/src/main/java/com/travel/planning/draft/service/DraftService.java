package com.travel.planning.draft.service;

import com.travel.common.exception.AppException;
import com.travel.common.exception.ErrorCode;
import com.travel.place.entity.Place;
import com.travel.place.repository.PlaceRepository;
import com.travel.planning.ai.intent.dto.response.IntentAnalysisResponse;
import com.travel.planning.ai.intent.dto.response.IntentSearchResponse;
import com.travel.planning.ai.intent.model.TravelIntent;
import com.travel.planning.ai.intent.service.TravelIntentService;
import com.travel.planning.ai.resilience.AiCallFailure;
import com.travel.planning.ai.resilience.AiRequestContext;
import com.travel.planning.draft.dto.request.GenerateDraftRequest;
import com.travel.planning.draft.dto.response.DraftResponse;
import com.travel.planning.draft.model.DraftLimits;
import com.travel.planning.draft.model.DraftTravelMatrix;
import com.travel.planning.retrieval.config.RagProperties;
import com.travel.planning.retrieval.dto.response.PlaceSearchResponse;
import com.travel.planning.retrieval.model.PlaceCandidate;
import com.travel.planning.retrieval.service.PlaceRetrievalService;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalTime;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

import static com.travel.planning.ai.resilience.AiRequestContext.Stage.*;
import static com.travel.planning.draft.dto.response.DraftResponse.*;

@Service
@Profile({"dev", "rag-demo", "planning-ai"})
public class DraftService {

    private final TravelIntentService intents;
    private final PlaceRetrievalService retrieval;
    private final PlaceRepository places;
    private final DraftAllocationService allocations;
    private final DraftSchedulingService scheduling;
    private final DraftThemeService themes;
    private final DraftWeatherService weather;
    private final RagProperties properties;
    private final AiRequestContext context;

    public DraftService(TravelIntentService intents, PlaceRetrievalService retrieval, PlaceRepository places,
                        DraftAllocationService allocations, DraftSchedulingService scheduling, DraftThemeService themes,
                        DraftWeatherService weather, RagProperties properties, AiRequestContext context) {
        this.intents = intents;
        this.retrieval = retrieval;
        this.places = places;
        this.allocations = allocations;
        this.scheduling = scheduling;
        this.themes = themes;
        this.weather = weather;
        this.properties = properties;
        this.context = context;
    }

    // Khởi tạo AiRequestContext (ThreadLocal) cho mỗi lượt tạo draft để đo thời gian từng bước và giới hạn deadline.
    public DraftResponse generate(GenerateDraftRequest request) {
        try (var scope = context.ensure()) {
            return generateWithinBudget(request);
        }
    }

    /**
     * Luồng chính tạo bản nháp:
     * 1) Phân tích & kiểm tra xung đột ý định (INTENT) -> thiếu/mâu thuẫn thì trả NEEDS_INPUT sớm.
     * 2) Truy xuất ứng viên từ danh mục đã duyệt bằng Hybrid RAG (RETRIEVAL).
     * 3) Kiểm tra lại DB và tính khả thi (số điểm bắt buộc, quỹ giờ) trước khi gọi AI phân bổ.
     */
    private DraftResponse generateWithinBudget(GenerateDraftRequest request) {
        Map<String, String> metadata = metadata(request);
        List<Problem> issues = new ArrayList<>();
        IntentAnalysisResponse analysis;

        try {
            // Bước 1 (INTENT): trích xuất ý định từ văn bản tự do hoặc kết hợp biểu mẫu preferences + mô tả thêm.
            analysis = context.measure(INTENT, () ->
                    request.preferences() == null ? intents.analyze(request.text())
                            : intents.analyze(request.preferences().toIntent(), request.additionalText())
            );

            context.record(
                    INTENT,
                    request.preferences() == null ? "AI" : request.additionalText() == null ? "USER_PROVIDED" : "AI_AND_USER_PROVIDED",
                    request.preferences() == null ? "GEMINI_STRUCTURED_EXTRACTION" : request.additionalText() == null
                            ? "STRUCTURED_PREFERENCES" : "STRUCTURED_WITH_SUPPLEMENTAL_EXTRACTION",
                    context.lastReason(INTENT),
                    null
            );
        } catch (AppException ex) {
            if (request.preferences() != null && request.additionalText() == null)
                throw ex;

            // Ghi nhận lỗi vào telemetry của stage INTENT trước khi trả fallback hướng dẫn người dùng.
            String reason = ex instanceof AiCallFailure failure ? failure.reason()
                    : ex.getErrorCode() == ErrorCode.AI_VALIDATION_FAILED ? "INVALID_RESPONSE" : "AI_UNAVAILABLE";
            context.failure(INTENT, reason, ex instanceof AiCallFailure failure ? failure.providerStatus() : null);

            if (request.preferences() != null) {
                metadata.put("nextAction", "RETRY_OR_REMOVE_SUPPLEMENTAL_TEXT");
                String explanation = "TIMEOUT".equals(reason)
                        ? "AI phản hồi quá lâu khi đọc mô tả bổ sung."
                        : "AI tạm thời chưa đọc được mô tả bổ sung.";
                issues.add(
                        new Problem("SUPPLEMENT_UNAVAILABLE", true, null,
                                explanation + " Hãy thử lại, hoặc chọn sở thích và các mục muốn tránh trong biểu mẫu rồi xóa phần mô tả và tạo lại.")
                );

                return response("NEEDS_INPUT", request, null, List.of(), List.of(), issues, DraftWeatherService.unknown(), metadata);
            }

            metadata.put("nextAction", "RESUBMIT_WITH_PREFERENCES");
            issues.add(
                    new Problem(
                            "INTENT_UNAVAILABLE",
                            true,
                            null,
                            "AI tạm thời chưa đọc được yêu cầu. Bạn có thể chọn nhu cầu bằng biểu mẫu để tiếp tục; hệ thống không tự đoán sở thích."
                    )
            );

            return response("NEEDS_STRUCTURED_INPUT", request, null, List.of(), List.of(), issues,
                    DraftWeatherService.unknown(), metadata);
        }

        // Nếu ý định chưa đủ thông tin hoặc có mâu thuẫn, trả về câu hỏi làm rõ ngay trước khi chạy RAG.
        var initial = new IntentSearchResponse(analysis.status(), analysis, null);
        if (!"READY_FOR_RETRIEVAL".equals(analysis.status())) {
            analysis.questions().forEach(q -> issues.add(new Problem("NEEDS_INPUT", true, null, q)));

            return response(analysis.status(), request, initial, List.of(), List.of(), issues,
                    DraftWeatherService.unknown(), metadata);
        }

        // Kiểm tra tính hợp lệ của ngày/giờ/ngân sách đầu vào trước khi tốn chi phí gọi embedding cho RAG.
        validatePlanningInput(request, analysis.intent(), issues);
        if (!issues.isEmpty())
            return response("NEEDS_INPUT", request, initial, List.of(), List.of(), issues, DraftWeatherService.unknown(), metadata);

        // Bước 2 (RETRIEVAL): tìm kiếm ứng viên địa điểm bằng Hybrid RAG (vector + lexical + RRF).
        var search = context.measure(RETRIEVAL, () -> intents.search(analysis, DraftLimits.CANDIDATE_LIMIT));

        if (search.candidates() != null) {
            var result = search.candidates();
            boolean hybrid = "HYBRID".equals(result.retrievalMode());

            context.record(RETRIEVAL, hybrid ? "AI" : "FALLBACK", hybrid ? "HYBRID_RRF" : "LEXICAL_DATABASE_SEARCH",
                    hybrid ? context.lastReason(RETRIEVAL) : result.fallbackReason(), null);
        }

        if (!"CANDIDATES_FOUND".equals(search.status())) {
            search.analysis().questions().forEach(q -> issues.add(new Problem("NEEDS_INPUT", true, null, q)));
            return response(search.status(), request, search, List.of(), List.of(), issues, DraftWeatherService.unknown(), metadata);
        }

        // Bước 3: đối chiếu lại danh sách ứng viên với dữ liệu DB mới nhất (lọc điểm đã ẩn/chưa duyệt).
        List<UUID> rankedIds = search.candidates().matches().stream().map(PlaceSearchResponse.Match::place)
                .map(PlaceCandidate::placeId).toList();

        Map<UUID, PlaceCandidate> current = retrieval.candidates(rankedIds, search.analysis().provinceCode()).stream()
                .collect(Collectors.toMap(PlaceCandidate::placeId, Function.identity()));

        List<PlaceCandidate> candidates = rankedIds.stream().map(current::get).filter(Objects::nonNull).toList();

        Set<UUID> required = analysis.mustVisitPlaces().stream().map(PlaceCandidate::placeId)
                .collect(Collectors.toCollection(LinkedHashSet::new));

        Map<UUID, Place> entities = places.findAllByIdIn(candidates.stream().map(PlaceCandidate::placeId).toList())
                .stream().collect(Collectors.toMap(Place::getId, Function.identity()));

        candidates = candidates.stream().filter(p -> entities.containsKey(p.placeId())).toList();

        Set<UUID> allowed = candidates.stream().map(PlaceCandidate::placeId).collect(Collectors.toSet());

        // Nếu có điểm bắt buộc (must-visit) không còn hợp lệ trong DB thì dừng và báo người dùng chọn lại.
        if (!allowed.containsAll(required)) {
            issues.add(
                    new Problem("STALE_REQUIRED_PLACE", true, null,
                            "Điểm bắt buộc đã thay đổi hoặc không còn được duyệt; hãy tạo lại yêu cầu.")
            );

            return response("NEEDS_INPUT", request, search, List.of(), List.of(), issues, DraftWeatherService.unknown(), metadata);
        }

        // Kiểm tra cận trên số điểm bắt buộc (tối đa MAX_STOPS_PER_DAY * số ngày) trước khi phân bổ.
        TravelIntent intent = analysis.intent();
        if (required.size() > intent.numberOfDays() * DraftLimits.MAX_STOPS_PER_DAY) {
            issues.add(
                    new Problem("REQUIRED_STOP_LIMIT", true, null,
                            "Có quá nhiều điểm bắt buộc cho số ngày đã chọn. Giảm số điểm cần ghé hoặc tăng thời lượng chuyến đi.")
            );

            return response("INFEASIBLE", request, search, List.of(),
                    candidates.stream().map(p -> new Unassigned(p, "REQUIRED_STOP_LIMIT")).toList(), issues,
                    DraftWeatherService.unknown(), metadata);
        }

        if (candidates.isEmpty())
            return response("NO_CANDIDATES", request, search, List.of(), List.of(), issues, DraftWeatherService.unknown(), metadata);

        // Kiểm tra cận dưới quỹ thời gian: tổng thời lượng tham quan điểm bắt buộc không được vượt tổng giờ các ngày.
        int requiredMinutes = candidates.stream().filter(p -> required.contains(p.placeId()))
                .mapToInt(PlaceCandidate::estimatedDurationMinutes).sum();

        long availableMinutes =
                Duration.between(LocalTime.parse(intent.dailyStartTime()), LocalTime.parse(intent.dailyEndTime())).toMinutes() *
                        intent.numberOfDays();

        if (requiredMinutes > availableMinutes) {
            issues.add(
                    new Problem("REQUIRED_TIME_LOWER_BOUND", true, null,
                            "Tổng thời lượng điểm bắt buộc đã vượt quỹ giờ, ngay cả khi chưa tính di chuyển/nghỉ. Cần đổi yêu cầu.")
            );

            return response("INFEASIBLE", request, search, List.of(),
                    candidates.stream().map(p -> new Unassigned(p, "REQUIRED_TIME_LOWER_BOUND")).toList(), issues,
                    DraftWeatherService.unknown(), metadata);
        }

        // Bước 4: đủ điều kiện khả thi -> chuyển sang hoàn thiện bản nháp (Weather + Allocation + Mapbox + Held-Karp).
        return complete(request, search, candidates, entities, required, issues, metadata);
    }

    /**
     * Tổng hợp bản nháp hoàn chỉnh: lấy thời tiết song song, phân bổ ngày (Gemini hoặc rule-based fallback),
     * lấy ma trận di chuyển (Mapbox hoặc Haversine 35 km/h), chạy Held-Karp tối ưu từng ngày,
     * gắn chủ đề/tóm tắt và ghép kết quả thời tiết cuối cùng.
     */
    private DraftResponse complete(GenerateDraftRequest request, IntentSearchResponse search,
                                   List<PlaceCandidate> candidates, Map<UUID, Place> entities, Set<UUID> required, List<Problem> issues,
                                   Map<String, String> metadata) {
        TravelIntent intent = search.analysis().intent();
        metadata.put("bufferMinutesBetweenStops", Integer.toString(scheduling.bufferMinutes(intent)));

        if (intent.travelPace() == null)
            issues.add(
                new Problem("PACE_NOT_SPECIFIED", false, null,
                        "Nhịp độ chưa nêu; hệ thống dùng phương án cân bằng để tạo lịch, không ghi thành sở thích của bạn."));

        // Bắt đầu gọi Open-Meteo bất đồng bộ (try-with-resources tự hủy nếu hàm thoát sớm ở dưới).
        try (var forecast = weather.start(request, intent.numberOfDays())) {
            // Bước 4.1 (ALLOCATION): phân bổ địa điểm vào từng ngày (ưu tiên AI, lỗi/thiếu thì fallback rule-based).
            var allocation = context.measure(ALLOCATION,
                    () -> allocations.allocate(candidates, required, intent, request.startDate()));

            boolean aiAllocation = "AI".equals(allocation.source());

            context.record(ALLOCATION, aiAllocation ? "AI" : "FALLBACK",
                    aiAllocation ? "GEMINI_VALIDATED_PLACE_REFS" : "RULE_BASED_LOAD_BALANCING",
                    aiAllocation ? context.lastReason(ALLOCATION) : allocation.reason(), null);

            metadata.put("allocationSource", allocation.source());
            if (!aiAllocation) issues.add(
                    new Problem("ALLOCATION_FALLBACK", false, null,
                            "Không sử dụng được đề xuất phân bổ AI; backend phân bổ cơ bản từ dữ liệu thật.")
            );

            // Bước 4.2 (ROUTING): lấy ma trận khoảng cách/thời gian di chuyển (Mapbox đường bộ hoặc ước lượng Haversine).
            var travel = context.measure(ROUTING, () -> scheduling.travelMatrix(request, candidates));
            boolean road = DraftTravelMatrix.ROAD.equals(travel.source());

            context.record(ROUTING,
                    !road ? "ESTIMATED" : travel.fallbackReason() == null ? "EXTERNAL_API" : "UNAVAILABLE",
                    "MAPBOX_DRIVING_MATRIX", travel.fallbackReason(), null);

            // Bước 4.3 (OPTIMIZATION): chạy Held-Karp tối ưu thứ tự tham quan từng ngày + bounded repair xử lý xung đột giờ/ngày.
            var schedule = context.measure(OPTIMIZATION,
                    () -> scheduling.schedule(request, intent, allocation, candidates, entities, required, travel));

            context.record(OPTIMIZATION, "DETERMINISTIC",
                    road ? "HELD_KARP_ROAD_DURATION_AND_TIMELINE_WITH_BOUNDED_REPAIR" : "HELD_KARP_AND_TIMELINE_WITH_BOUNDED_REPAIR",
                    schedule.fallbackReason(), null);

            metadata.put("routeSource", schedule.routeSource());
            metadata.put("optimizationScope", road ? "HELD_KARP_PER_DAY_ROAD_DURATION" : "HELD_KARP_PER_DAY_DISTANCE_ONLY");
            metadata.put(
                    "routeStatus",
                    schedule.days().stream().flatMap(d -> d.issues().stream())
                            .anyMatch(p -> "ROUTE_UNAVAILABLE".equals(p.code())) ? "UNREACHABLE" : road ? "AVAILABLE" : "ESTIMATED"
            );

            if (schedule.fallbackReason() != null)
                metadata.put("routeFallbackReason", schedule.fallbackReason());
            metadata.put("repairPasses", Integer.toString(schedule.repairPasses()));

            if (!road) issues.add(
                    new Problem(
                            "ESTIMATED_ROUTE",
                            false,
                            null,
                            "Chưa có dữ liệu Mapbox khả dụng; quãng đường dùng Haversine và thời gian theo 35 km/h, không phải tuyến đường bộ."
                    )
            );
            else issues.add(
                    new Problem(
                            "ROAD_ROUTE_ADVISORY",
                            false,
                            null,
                            "Thời gian và khoảng cách từ Mapbox theo đường ô tô; đây là dự kiến, không phải dự báo giao thông trực tiếp cho ngày đi."
                    )
            );

            // Nếu mọi ngày đều rỗng (không xếp được điểm nào hoặc bị chặn tuyến đường), hủy chờ thời tiết và trả kết quả sớm.
            if (schedule.days().stream().allMatch(d -> d.stops().isEmpty())) {
                boolean routeBlocked = schedule.days().stream().anyMatch(Day::blocked);
                schedule.days().forEach(d -> issues.addAll(d.issues()));
                if (!routeBlocked) issues.add(
                        new Problem(
                                "NO_SCHEDULED_PLACES",
                                true,
                                null,
                                "Chưa xếp được điểm phù hợp với yêu cầu trong kho địa điểm của tỉnh/thành này; hãy điều chỉnh sở thích hoặc điều kiện loại trừ."
                        )
                );

                context.record(WEATHER, "UNAVAILABLE", "CANCELLED", "NO_SCHEDULED_PLACES", null);

                return response(routeBlocked ? "CONFLICTS_DETECTED" : "NO_CANDIDATES", request, search,
                        routeBlocked ? schedule.days() : List.of(), schedule.unassigned(), issues,
                        DraftWeatherService.unknown(), metadata);
            }

            // Bước 4.4 (THEMES): sinh chủ đề và tóm tắt cho từng ngày từ kết quả phân bổ hoặc template fallback.
            var narration = context.measure(THEMES, () -> themes.narrate(schedule.days(), allocation));
            context.record(THEMES, narration.source(), "ALLOCATION_HINTS_AND_GROUNDED_TEMPLATE", narration.fallbackReason(), null);

            if (!"FALLBACK".equals(narration.source()))
                context.reuseModel(THEMES, ALLOCATION);

            if (!"AI".equals(narration.source())) issues.add(
                    new Problem("THEME_FALLBACK", false, null,
                            "Một hoặc nhiều chủ đề/tóm tắt dùng mẫu từ lịch cuối vì gợi ý AI không khả dụng hoặc không còn hợp lệ.")
            );
            narration.days().forEach(d -> issues.addAll(d.issues()));

            // Bước 4.5 (WEATHER): đợi kết quả dự báo thời tiết đã chạy song song từ đầu hàm và ghi telemetry.
            var weatherResult = forecast.await();
            boolean available = "AVAILABLE_ORIGIN_ONLY".equals(weatherResult.advice().status());
            context.elapsedMillis(WEATHER, weatherResult.elapsedMillis());
            context.record(WEATHER, available ? "EXTERNAL_API" : "UNAVAILABLE",
                    available ? "OPEN_METEO_ORIGIN_ONLY" : "NONE", weatherResult.reason(), null);

            issues.add(
                    new Problem(
                            "WEATHER_ADVISORY",
                            false,
                            null,
                            available
                                    ? "Thời tiết chỉ tham khảo tại tọa độ xuất phát; chưa xác minh theo từng điểm/khung tham quan, không bảo đảm an toàn hoạt động."
                                    : "Chưa có dự báo thật đầy đủ; không dùng dữ liệu thời tiết mô phỏng để đánh giá lịch."
                    )
            );

            // Chốt trạng thái bản nháp: có lỗi blocking -> CONFLICTS_DETECTED, ngược lại -> READY_WITH_WARNINGS.
            return response(issues.stream().anyMatch(Problem::blocking) ? "CONFLICTS_DETECTED" : "READY_WITH_WARNINGS",
                    request, search, narration.days(), schedule.unassigned(), issues, weatherResult.advice(), metadata);
        }
    }

    private void validatePlanningInput(GenerateDraftRequest request, TravelIntent intent, List<Problem> issues) {
        if (intent.numberOfDays() == null || intent.numberOfDays() < 1 || intent.numberOfDays() > DraftLimits.MAX_DAYS)
            issues.add(
                    new Problem("NUMBER_OF_DAYS", true, null, "Hãy nêu rõ chuyến đi từ một đến ba ngày trong yêu cầu.")
            );
        if (intent.dailyStartTime() == null || intent.dailyEndTime() == null) issues.add(
                new Problem("DAILY_WINDOW", true, null, "Hãy nêu giờ bắt đầu và kết thúc mỗi ngày; hệ thống không tự đoán.")
        );
    }

    private Map<String, String> metadata(GenerateDraftRequest request) {
        Map<String, String> metadata = new LinkedHashMap<>();
        metadata.put("model", properties.getIntentModel());
        metadata.put("routeSource", "NOT_CALCULATED");
        metadata.put("optimizationScope", "NOT_CALCULATED");
        metadata.put("persistence", "PREVIEW_ONLY");
        metadata.put("originSource", "USER_PROVIDED_ANCHOR_NOT_DB_PLACE");
        metadata.put("restPolicy", request.restMinutes() + " phút nghỉ sau hai điểm nếu còn điểm tiếp theo; đệm theo nhịp độ.");

        return metadata;
    }

    private DraftResponse response(String status, GenerateDraftRequest request, IntentSearchResponse search,
                                   List<Day> days, List<Unassigned> unassigned, List<Problem> issues, WeatherAdvice forecast,
                                   Map<String, String> metadata) {
        return new DraftResponse(status, request.startDate(), "Asia/Ho_Chi_Minh",
                search == null ? null : search.analysis(), search == null ? null : search.candidates(), List.copyOf(days),
                unassigned, List.copyOf(issues), forecast, Map.copyOf(metadata), context.report());
    }
}
