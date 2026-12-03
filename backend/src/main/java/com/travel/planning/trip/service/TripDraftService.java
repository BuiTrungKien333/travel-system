package com.travel.planning.trip.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.travel.common.exception.AppException;
import com.travel.common.exception.ErrorCode;
import com.travel.itinerary.dto.DaySettings;
import com.travel.itinerary.dto.request.ItineraryDayRequest;
import com.travel.itinerary.dto.request.ItineraryStopRequest;
import com.travel.itinerary.dto.request.SaveItineraryRequest;
import com.travel.itinerary.dto.response.ItineraryResponse;
import com.travel.itinerary.entity.ItineraryDaySettings;
import com.travel.itinerary.repository.ItineraryRepository;
import com.travel.itinerary.service.ItineraryService;
import com.travel.place.repository.PlaceRepository;
import com.travel.planning.draft.dto.request.GenerateDraftRequest;
import com.travel.planning.draft.dto.response.DraftResponse;
import com.travel.planning.draft.model.DraftLimits;
import com.travel.planning.draft.service.DraftService;
import com.travel.planning.retrieval.model.PlaceCandidate;
import com.travel.planning.retrieval.service.PlaceRetrievalService;
import com.travel.planning.trip.dto.CreateTripDraftRequest;
import com.travel.planning.trip.dto.TripDraftResponse;
import com.travel.planning.trip.repository.TripDraftRepository;
import com.travel.trip.entity.Trip;
import com.travel.trip.entity.TripPlace;
import com.travel.trip.repository.TripPlaceRepository;
import com.travel.trip.repository.TripRepository;
import com.travel.trip.service.TripCalendar;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;

@Service
@Profile({"dev", "rag-demo", "planning-ai"})
public class TripDraftService {

    private final TripRepository trips;
    private final TripPlaceRepository links;
    private final ItineraryRepository itineraries;
    private final PlaceRepository places;
    private final ItineraryService itineraryService;
    private final DraftService generator;
    private final PlaceRetrievalService retrieval;
    private final TripDraftRepository drafts;
    private final ObjectMapper mapper;
    private final Clock clock;
    private final TransactionTemplate tx;

    public TripDraftService(TripRepository trips, TripPlaceRepository links, ItineraryRepository itineraries,
                            PlaceRepository places, ItineraryService itineraryService, DraftService generator,
                            PlaceRetrievalService retrieval, TripDraftRepository drafts, ObjectMapper mapper, Clock clock,
                            PlatformTransactionManager manager) {
        this.trips = trips;
        this.links = links;
        this.itineraries = itineraries;
        this.places = places;
        this.itineraryService = itineraryService;
        this.generator = generator;
        this.retrieval = retrieval;
        this.drafts = drafts;
        this.mapper = mapper;
        this.clock = clock;
        this.tx = new TransactionTemplate(manager);
    }

    /**
     * Tạo bản nháp lịch trình cho chuyến đi theo mô hình 2 Transaction ngắn (tránh giữ lock DB khi gọi AI/Mapbox):
     * - Transaction 1: khóa theo owner, kiểm tra idempotency (clientRequestId), version chuyến đi, rate-limit (<= 3 lần/phút)
     * rồi tạo bản ghi draft ở trạng thái chờ (PENDING).
     * - Ngoài transaction: gọi DraftService.generate() để chạy AI RAG, phân bổ ngày, Mapbox và Held-Karp.
     * - Transaction 2: kiểm tra lại chuyến đi chưa bị thay đổi trong lúc chờ AI, xác minh lại placeId hợp lệ từ DB,
     * rồi lưu response_json (COMPLETE) — trigger DB sẽ tự đẩy bản ghi sang ai_execution_outbox để ghi Telemetry.
     * - Nếu lỗi ở bước ngoài transaction hoặc Transaction 2: đánh dấu bản ghi draft là FAILED kèm mã lỗi.
     */
    public TripDraftResponse create(UUID owner, UUID tripId, CreateTripDraftRequest request) {
        String json = write(request);
        boolean[] created = {false};

        // Transaction 1: đăng ký yêu cầu tạo draft và kiểm tra các điều kiện tiên quyết.
        var row = Objects.requireNonNull(
                tx.execute(s -> {
                    // Khóa mức owner để tuần tự hóa kiểm tra rate-limit và tránh race condition khi user bấm gửi liên tiếp.
                    drafts.lockOwner(owner);
                    var trip = owned(owner, tripId);

                    // Idempotency: nếu clientRequestId đã tồn tại với cùng payload thì trả lại kết quả cũ; khác payload thì báo xung đột.
                    var previous = drafts.find(tripId, owner, request.clientRequestId(), true);
                    if (previous.isPresent()) {
                        if (!previous.get().requestJson().equals(json))
                            throw new AppException(ErrorCode.TRIP_REQUEST_CONFLICT);

                        return previous.get();
                    }

                    // Kiểm tra chuyến đi còn hợp lệ để lập kế hoạch và khớp optimistic version từ client.
                    eligible(trip);
                    if (trip.getVersion() != request.expectedTripVersion())
                        throw new AppException(ErrorCode.ITINERARY_CHANGED);

                    validateInput(trip, request.input());
                    // Giới hạn tối đa 3 lượt tạo draft trong 60 giây gần nhất cho mỗi owner.
                    if (drafts.recentRequests(owner, clock.instant().minusSeconds(60)) >= 3)
                        throw new AppException(ErrorCode.AI_RATE_LIMIT_EXCEEDED);

                    UUID id = UUID.randomUUID();
                    drafts.insert(id, tripId, owner, request.clientRequestId(), json, trip.getVersion(),
                            drafts.revision(tripId), clock.instant());
                    created[0] = true;

                    return drafts.find(tripId, owner, id, false).orElseThrow();
                })
        );
        // Nếu là request trùng lặp (đã có từ trước), trả về luôn mà không chạy lại AI.
        if (!created[0])
            return response(row);

        // Chạy ngoài transaction để không giữ kết nối/khóa DB trong suốt thời gian gọi Gemini, Weather và Mapbox.
        try {
            DraftResponse proposal = generator.generate(request.input());

            // Transaction 2: xác thực lại trạng thái chuyến đi + danh sách địa điểm trước khi chốt bản nháp.
            return Objects.requireNonNull(
                    tx.execute(s -> {
                        var trip = owned(owner, tripId);
                        // Đảm bảo chuyến đi không bị sửa bởi request khác trong lúc AI đang xử lý.
                        unchanged(trip, row);
                        eligible(trip);
                        String provinceCode = tripProvinceCode(trip);

                        Set<UUID> proposedIds = proposal.days().stream().flatMap(day -> day.stops().stream())
                                .map(stop -> stop.place().placeId()).collect(Collectors.toSet());

                        // Kiểm tra lại với DB xem tất cả địa điểm AI đề xuất vẫn thuộc tỉnh và còn trạng thái hợp lệ.
                        Set<UUID> allowedIds = retrieval.candidates(proposedIds, provinceCode).stream()
                                .map(PlaceCandidate::placeId).collect(Collectors.toSet());

                        validateProposal(trip, proposal, provinceCode, allowedIds);
                        // Lưu response_json hoàn chỉnh (kèm executionReport để trigger PostgreSQL bắn sang outbox).
                        drafts.complete(row.id(), write(proposal));

                        return response(drafts.find(tripId, owner, row.id(), false).orElseThrow());
                    })
            );
        } catch (RuntimeException failure) {
            // Ghi nhận trạng thái FAILED vào DB (trong transaction riêng) để phục vụ trace và telemetry, sau đó ném lại lỗi.
            try {
                tx.executeWithoutResult(s ->
                        drafts.failed(row.id(), failure instanceof AppException app ? app.getErrorCode().name() : ErrorCode.INTERNAL_SERVER_ERROR.name())
                );
            } catch (RuntimeException persistenceFailure) {
                failure.addSuppressed(persistenceFailure);
            }

            throw failure;
        }
    }

    public TripDraftResponse get(UUID owner, UUID tripId, UUID id) {
        return tx.execute(s -> {
            owned(owner, tripId);
            return response(find(owner, tripId, id));
        });
    }

    public TripDraftResponse latest(UUID owner, UUID tripId) {
        return tx.execute(s -> {
            owned(owner, tripId);
            return drafts.latest(tripId, owner, clock.instant()).map(id -> response(find(owner, tripId, id)))
                    .orElse(null);
        });
    }

    /**
     * Áp dụng bản nháp vào lịch trình thật trong 1 transaction:
     * idempotent nếu đã apply, đối chiếu version/revision và kiểm tra lại toàn bộ địa điểm còn hợp lệ.
     */
    public ItineraryResponse apply(UUID owner, UUID tripId, UUID id, boolean replaceExisting) {
        return tx.execute(s -> {
            var trip = owned(owner, tripId);
            var row = find(owner, tripId, id);
            if (row.appliedAt() != null)
                return itineraryService.get(owner, tripId);

            var draft = response(row);
            unchanged(trip, row);
            eligible(trip);
            if (!draft.canApply())
                throw new AppException(ErrorCode.AI_VALIDATION_FAILED);

            if (
                    !replaceExisting && itineraries.findFirstByTripIdOrderByUpdatedAtDescIdAsc(tripId)
                            .map(itinerary -> !itinerary.getItems().isEmpty()).orElse(false)
            ) {
                throw new AppException(ErrorCode.PLANNING_DRAFT_REPLACEMENT_REQUIRED);
            }

            var proposal = draft.proposal();
            String provinceCode = tripProvinceCode(trip);

            var stops = proposal.days().stream().flatMap(d -> d.stops().stream()).toList();
            var ids = stops.stream().map(stop -> stop.place().placeId()).collect(Collectors.toSet());

            // Kiểm tra snapshot: toàn bộ địa điểm trong bản nháp phải còn tồn tại và thông số chưa bị sửa so với lúc tạo draft.
            Map<UUID, PlaceCandidate> current = retrieval.candidates(ids, provinceCode).stream()
                    .collect(Collectors.toMap(PlaceCandidate::placeId, p -> p));

            for (var stop : stops) {
                if (!stop.place().equals(current.get(stop.place().placeId())))
                    throw new AppException(ErrorCode.ITINERARY_CHANGED);
            }

            validateProposal(trip, proposal, provinceCode, current.keySet());
            var entities = places.findAllByIdIn(ids).stream().collect(Collectors.toMap(p -> p.getId(), p -> p));
            if (entities.size() != ids.size())
                throw new AppException(ErrorCode.ITINERARY_CHANGED);

            // Tự động liên kết các địa điểm mới vào bảng trip_places trước khi lưu lịch trình chính thức.
            Set<UUID> existing = links.findByTripId(tripId).stream().map(p -> p.getPlace().getId())
                    .collect(Collectors.toSet());
            links.saveAll(
                    ids.stream().filter(placeId -> !existing.contains(placeId))
                            .map(placeId -> TripPlace.builder().trip(trip).place(entities.get(placeId)).build()).toList()
            );
            links.flush();
            List<ItineraryDayRequest> days = new ArrayList<>();

            for (var day : proposal.days()) {
                List<ItineraryStopRequest> savedStops = new ArrayList<>();
                for (var stop : day.stops())
                    savedStops.add(
                            new ItineraryStopRequest(stop.place().placeId(), savedStops.size(), stop.visitStart(),
                                    (int) Duration.between(stop.visitStart(), stop.departure()).toMinutes(), null)
                    );
                days.add(new ItineraryDayRequest(day.date(), savedStops));
            }

            // Lưu các điểm dừng vào itinerary chính thức và đồng bộ cài đặt từng ngày (daySettings).
            itineraryService.save(owner, tripId, new SaveItineraryRequest(days));

            var itinerary = itineraries.findFirstByTripIdOrderByUpdatedAtDescIdAsc(tripId).orElseThrow();

            Set<LocalDate> plannedDates = proposal.days().stream().map(DraftResponse.Day::date).collect(Collectors.toSet());

            itinerary.getDaySettings().removeIf(settings -> !plannedDates.contains(settings.getDate()));

            for (var day : proposal.days()) {
                var settings = itinerary.getDaySettings().stream().filter(d -> d.getDate().equals(day.date()))
                        .findFirst().orElseGet(() -> {
                            var added = new ItineraryDaySettings(itinerary, day.date());
                            itinerary.getDaySettings().add(added);
                            return added;
                        });

                var origin = draft.input().origin();
                settings.update(
                        new DaySettings(new DaySettings.Origin(origin.name(), null, origin.latitude(), origin.longitude()),
                                day.start().toLocalTime(), Boolean.TRUE.equals(draft.input().roundTrip()),
                                DaySettings.TravelMode.DRIVE)
                );

                for (var item : itinerary.getItems())
                    if (item.getDate().equals(day.date())) {
                        var stop = day.stops().stream().filter(p -> p.place().placeId().equals(item.getPlace().getId()))
                                .findFirst().orElseThrow();

                        item.setDistanceFromPrevious(stop.distanceKm());
                        item.setTravelTimeFromPrevious(stop.transitMinutes());
                    }
            }

            itineraries.saveAndFlush(itinerary);
            drafts.applied(id, clock.instant());
            return itineraryService.get(owner, tripId);
        });
    }

    private Trip owned(UUID owner, UUID tripId) {
        return trips.lockOwnedTrip(tripId, owner).orElseThrow(() -> new AppException(ErrorCode.TRIP_NOT_FOUND));
    }

    private TripDraftRepository.Row find(UUID owner, UUID tripId, UUID id) {
        return drafts.find(tripId, owner, id, false).orElseThrow(() -> new AppException(ErrorCode.PLANNING_DRAFT_NOT_FOUND));
    }

    private void unchanged(Trip trip, TripDraftRepository.Row row) {
        if (trip.getVersion() != row.tripVersion() || !drafts.revision(trip.getId()).equals(row.revision()))
            throw new AppException(
                    ErrorCode.ITINERARY_CHANGED
            );
    }

    private void eligible(Trip trip) {
        if (
                trip.getStatus() == com.travel.trip.enums.TripStatus.ACTIVE || !"PLANNING".equals(
                        TripCalendar.mode(trip.getStatus().name(), trip.getStartDate(), trip.getEndDate(), TripCalendar.today(clock))
                )
        ) throw new AppException(ErrorCode.TRIP_READ_ONLY);
        if (
                tripProvinceCode(trip) == null || trip.getStartDate() == null || trip.getEndDate() == null ||
                        numberOfDays(trip) < 1 || numberOfDays(trip) > DraftLimits.MAX_DAYS
        ) throw new AppException(ErrorCode.PLANNING_UNSUPPORTED_TRIP);
    }

    private long numberOfDays(Trip trip) {
        return ChronoUnit.DAYS.between(trip.getStartDate(), trip.getEndDate()) + 1;
    }

    private String tripProvinceCode(Trip trip) {
        String provinceCode = retrieval.provinceCode(trip.getDestinationProvinceId());
        return provinceCode != null ? provinceCode : retrieval.resolveProvinceCode(trip.getDestination());
    }

    private void validateInput(Trip trip, GenerateDraftRequest input) {
        if (
                !trip.getStartDate().equals(input.startDate()) ||
                        (input.preferences() != null && input.preferences().numberOfDays() != numberOfDays(trip))
        ) throw new AppException(ErrorCode.INVALID_ITINERARY);
        if (
                input.preferences() != null &&
                        !Objects.equals(tripProvinceCode(trip), retrieval.resolveProvinceCode(input.preferences().destination()))
        ) throw new AppException(ErrorCode.INVALID_ITINERARY);
    }

    private void validateProposal(Trip trip, DraftResponse proposal, String expectedProvince, Set<UUID> allowedPlaceIds) {
        // Intent extraction can fail before there is any itinerary or province to validate.
        if (
                proposal.analysis() == null && proposal.days().isEmpty() &&
                        ("NEEDS_INPUT".equals(proposal.status()) || "NEEDS_STRUCTURED_INPUT".equals(proposal.status()))
        ) return;
        if (
                expectedProvince == null || proposal.analysis() == null ||
                        !Objects.equals(expectedProvince, proposal.analysis().provinceCode())
        ) throw new AppException(ErrorCode.INVALID_ITINERARY);
        if (
                proposal.analysis() != null && proposal.analysis().intent() != null &&
                        proposal.analysis().intent().numberOfDays() != null &&
                        proposal.analysis().intent().numberOfDays() != numberOfDays(trip)
        ) throw new AppException(ErrorCode.INVALID_ITINERARY);

        Set<LocalDate> dates = new HashSet<>();
        Set<UUID> ids = new HashSet<>();

        for (var day : proposal.days()) {
            if (
                    day.date().isBefore(trip.getStartDate()) || day.date().isAfter(trip.getEndDate()) || !dates.add(day.date())
            ) throw new AppException(ErrorCode.INVALID_ITINERARY);
            for (var stop : day.stops())
                if (
                        !allowedPlaceIds.contains(stop.place().placeId()) || !ids.add(stop.place().placeId()) ||
                                (!day.blocked() && !stop.visitStart().toLocalDate().equals(day.date())) ||
                                !stop.departure().isAfter(stop.visitStart())
                ) throw new AppException(ErrorCode.INVALID_ITINERARY);
        }
    }

    private TripDraftResponse response(TripDraftRepository.Row row) {
        if (row.appliedAt() == null && !row.expiresAt().isAfter(clock.instant())) throw new AppException(
                ErrorCode.PLANNING_DRAFT_EXPIRED
        );
        if (
                row.failureCode() != null || (row.responseJson() == null && !row.createdAt().plusSeconds(120).isAfter(clock.instant()))
        ) throw new AppException(ErrorCode.PLANNING_DRAFT_FAILED);

        if (row.responseJson() == null)
            throw new AppException(ErrorCode.PLANNING_DRAFT_PENDING);

        var proposal = read(row.responseJson(), DraftResponse.class);
        boolean canApply = row.appliedAt() == null && "READY_WITH_WARNINGS".equals(proposal.status()) &&
                proposal.issues().stream().noneMatch(DraftResponse.Problem::blocking) &&
                proposal.days().stream().noneMatch(DraftResponse.Day::blocked) && proposal.days().stream()
                .anyMatch(d -> !d.stops().isEmpty());

        return new TripDraftResponse(row.id(), row.tripId(), row.expiresAt(), row.appliedAt() != null, canApply,
                read(row.requestJson(), CreateTripDraftRequest.class).input(), proposal);
    }

    private String write(Object value) {
        try {
            return mapper.writeValueAsString(value);
        } catch (Exception ex) {
            throw new IllegalStateException("Cannot serialize planning draft", ex);
        }
    }

    private <T> T read(String value, Class<T> type) {
        try {
            return mapper.readValue(value, type);
        } catch (Exception ex) {
            throw new IllegalStateException("Cannot read planning draft", ex);
        }
    }
}
