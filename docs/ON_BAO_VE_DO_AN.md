# Ôn bảo vệ đồ án Travel System / Tripzy

Ngày đối chiếu source: **30/11/2026**. Repository: `D:/WWW_JAVA/travel-system`.

Tài liệu phục vụ ba phần: giải thích mã nguồn, trả lời câu hỏi thiết kế và sửa mã tại chỗ trong 15–20 phút. Các đáp án mô tả source tại thời điểm đọc, bao gồm thay đổi chưa commit trong checkout. Những yêu cầu ở phần bài tập là **tình huống giả định để luyện**, chưa được áp dụng vào chương trình.

Phạm vi đã đối chiếu: backend Trip CRUD, TripPlace, DTO, JPA/JDBC, transaction, Security/JWT, Auth, exception handler, migration và cấu trúc một số test. Tài liệu không thay thế việc đọc sâu module AI/RAG, Held–Karp, media, maps/weather và frontend. Không suy đoán lịch sử đoạn mã nào do AI viết.

## Mục lục

1. [Bản đồ source và cách giải thích một method](#1-bản-đồ-source-và-cách-giải-thích-một-method)
2. [Câu hỏi giải thích luồng xử lý](#2-câu-hỏi-giải-thích-luồng-xử-lý)
3. [Câu hỏi thiết kế và kiến thức nền](#3-câu-hỏi-thiết-kế-và-kiến-thức-nền)
4. [Chuẩn bị môi trường thực hành](#4-chuẩn-bị-môi-trường-thực-hành)
5. [Bài sửa mã tại chỗ](#5-bài-sửa-mã-tại-chỗ)
6. [Đề bảo vệ thử](#6-đề-bảo-vệ-thử)
7. [Kế hoạch ôn và bảng tự đánh giá](#7-kế-hoạch-ôn-và-bảng-tự-đánh-giá)
8. [Giới hạn kiểm chứng tài liệu](#8-giới-hạn-kiểm-chứng-tài-liệu)

## 1. Bản đồ source và cách giải thích một method

### 1.1. Các file cần mở được ngay trong IDE

Các liên kết tương đối bên dưới tính từ thư mục `docs`.

| Thành phần | Source | Cần nắm |
|---|---|---|
| HTTP Trip | [TripController](../backend/src/main/java/com/travel/trip/controller/TripController.java) | Routing, validation, status, response |
| Nghiệp vụ CRUD Trip | [TripCrudService](../backend/src/main/java/com/travel/trip/service/TripCrudService.java) | create/update/list/delete/complete/previewDates |
| SQL CRUD Trip | [TripCrudRepository](../backend/src/main/java/com/travel/trip/repository/TripCrudRepository.java) | Ownership, projection, khóa dòng, create key, LIMIT/OFFSET |
| Request tạo | [CreateTripRequest](../backend/src/main/java/com/travel/trip/dto/CreateTripRequest.java) | Validation, mặc định, chuẩn hóa |
| Request sửa | [UpdateTripRequest](../backend/src/main/java/com/travel/trip/dto/UpdateTripRequest.java) | Presence và explicit null |
| Response | [TripResponses](../backend/src/main/java/com/travel/trip/dto/TripResponses.java) | Summary, Detail, Read, Page, Context |
| Lịch nghiệp vụ | [TripCalendar](../backend/src/main/java/com/travel/trip/service/TripCalendar.java) | Ngày, múi giờ, mode |
| Trip entity | [Trip](../backend/src/main/java/com/travel/trip/entity/Trip.java) | user, version, metadata |
| Liên kết trip–place | [TripPlace](../backend/src/main/java/com/travel/trip/entity/TripPlace.java) | LAZY, unique, thuộc tính quan hệ |
| Nghiệp vụ địa điểm | [TripServiceImpl](../backend/src/main/java/com/travel/trip/service/impl/TripServiceImpl.java) | addPlace/addPlaces/listPlaces/updatePlace/removePlace |
| Repository JPA | [TripRepository](../backend/src/main/java/com/travel/trip/repository/TripRepository.java), [TripPlaceRepository](../backend/src/main/java/com/travel/trip/repository/TripPlaceRepository.java), [PlaceRepository](../backend/src/main/java/com/travel/place/repository/PlaceRepository.java) | Derived query, JPQL, EntityGraph, lock |
| Phân quyền | [SecurityConfig](../backend/src/main/java/com/travel/security/config/SecurityConfig.java) | Public API, role, permission, denyAll |
| Xác thực request | [JwtAuthenticationFilter](../backend/src/main/java/com/travel/security/filter/JwtAuthenticationFilter.java) | Bearer, trạng thái tài khoản, SecurityContext |
| JWT | [JwtUtils](../backend/src/main/java/com/travel/security/jwt/JwtUtils.java) | Chữ ký, thời hạn, loại token |
| Auth | [AuthServiceImpl](../backend/src/main/java/com/travel/auth/service/impl/AuthServiceImpl.java), [AuthTokenIssuer](../backend/src/main/java/com/travel/auth/service/AuthTokenIssuer.java) | Đăng ký, đăng nhập, refresh, logout |
| Refresh DB | [RefreshTokenRepository](../backend/src/main/java/com/travel/auth/repository/RefreshTokenRepository.java) | consume/revoke |
| Lỗi | [GlobalExceptionHandler](../backend/src/main/java/com/travel/common/exception/GlobalExceptionHandler.java), [ErrorCode](../backend/src/main/java/com/travel/common/exception/ErrorCode.java), [AppException](../backend/src/main/java/com/travel/common/exception/AppException.java) | HTTP status, mã lỗi, i18n, field errors |
| Schema Trip | [V10 migration](../backend/src/main/resources/db/migration/V10__trip_metadata_and_days.sql) | Unique create key, version, budget, trip_days |

### 1.2. Mẫu trả lời một method trong 90 giây

> “Method này thực hiện **[nghiệp vụ]**. Input là **[DTO/tham số]**, người gọi được xác định từ **[authentication]**. Method kiểm tra **[validation/quyền/trạng thái]**, sau đó **[các bước xử lý]** và truy cập **[repository/bảng]**. Kết quả là **[DTO/status]**. Các nhánh lỗi chính là **[lỗi và status]**. Em dùng **[transaction/lock/DTO]** để bảo đảm **[lý do cụ thể]**.”

Khi chỉ vào code, theo thứ tự: chữ ký method → annotation → dependency → kiểm tra → ghi/đọc dữ liệu → mapping → exception. Không chỉ diễn giải từng dòng Java; phải nói được tác dụng nghiệp vụ và điều xảy ra nếu bỏ một bước.

## 2. Câu hỏi giải thích luồng xử lý

### Câu 1. Request tạo chuyến đi đi qua những tầng nào?

**Source:** `TripController.create`, `TripCrudService.create`, `TripCrudRepository.insert/initialize`.

**Đáp án:**

1. Request `POST /api/v1/trips` đi qua filter xác thực và quy tắc phân quyền.
2. Controller bind JSON vào `CreateTripRequest`, chạy `@Valid`.
3. Service lấy owner bằng `SecurityUtils.getCurrentUserId()`; client không được tự chọn owner.
4. `validateStructure` kiểm tra số ngày 1–365 và phần tử trùng trong preferences/initialPlaceIds.
5. Title trống được thay bằng tên destination; service tạo hash từ nội dung chuẩn hóa.
6. Tra yêu cầu trước theo owner và `clientRequestId`; nếu có thì replay.
7. Với yêu cầu mới, kiểm tra ngày bắt đầu không nằm trước ngày hiện tại và kiểm tra tham chiếu.
8. Thêm trip; nếu create key đã được một request khác chèn, đọc kết quả đó để replay.
9. `initialize` thêm itinerary, trip_days và trip_places ban đầu.
10. Đọc kết quả thành DTO. Tạo mới trả 201 cùng `Location`; replay trả 200.

**Hỏi tiếp:** Vì sao kiểm tra replay trước kiểm tra ngày quá khứ? Một yêu cầu tạo hợp lệ trước đây có thể được retry sau đó; ngày đã qua không nên tự biến retry của cùng yêu cầu thành tạo mới không hợp lệ. Code vẫn kiểm tra cấu trúc trước bước replay.

### Câu 2. `clientRequestId` khác ID của trip thế nào?

**Đáp án:** ID trip định danh tài nguyên; create key định danh ý định tạo của client. Khi mất response, gửi lại cùng create key và cùng nội dung sẽ nhận trip đã tạo, tránh nhân đôi dữ liệu.

`replay` so sánh hash: khác nội dung → `TRIP_REQUEST_CONFLICT`/409; cùng nội dung nhưng trip đã xóa → 404; cùng nội dung còn hợp lệ → trả kết quả với `created=false`.

Unique constraint `(user_id, client_request_id)` trong DB và `ON CONFLICT ... DO NOTHING` xử lý cạnh tranh giữa các request. Chỉ kiểm tra tồn tại ở Java không đủ vì hai request có thể cùng đọc “chưa tồn tại”.

### Câu 3. Vì sao chuẩn hóa rồi hash request?

**Source:** `TripCrudService.hash`.

**Đáp án:** Hash dùng để phát hiện một key bị dùng lại với nội dung khác. Service đưa các trường vào một `LinkedHashMap`, chuẩn hóa title và sắp xếp preferences/initialPlaceIds trước khi SHA-256. Thứ tự của hai danh sách này không làm thay đổi nội dung theo cách hash hiện tại đánh giá.

Đây không phải mã hóa request, không dùng thay validation hay authorization. Nếu thêm trường ảnh hưởng kết quả tạo, phải xem có cần bổ sung trường đó vào hash hay không.

### Câu 4. Bỏ `@Transactional` khỏi create có vấn đề gì?

**Đáp án:** Tạo trip là một nghiệp vụ nhiều lần ghi: trips, itineraries, trip_days, trip_places. Nếu không có transaction bao trùm, một bước sau có thể lỗi sau khi bước trước đã commit, để lại dữ liệu dở dang. `AppException` là runtime exception nên mặc định gây rollback khi đi ra khỏi transaction.

**Bằng chứng kiểm tra:** `TripCrudIntegrationTest.childWriteFailureRollsBackTripAndItinerary` là test hiện có dành cho tình huống lỗi khi ghi dữ liệu con. Tên test là bằng chứng có kịch bản trong source, không phải tuyên bố test vừa chạy thành công.

### Câu 5. Em giải thích cập nhật chuyến đi và chống lost update.

**Source:** `TripCrudService.update`, `ownedLocked`, `requireVersion`; repository `lockOwned/update`.

**Đáp án:** Khóa trip thuộc người gọi → kiểm tra trạng thái → so version → kiểm tra nội dung PATCH → dựng metadata trước/sau → kiểm tra khoảng ngày → xử lý tác động thay đổi ngày → UPDATE có điều kiện version → đọc response.

Ví dụ hai tab đọc version 3: tab A sửa thành version 4; tab B vẫn gửi version 3 thì nhận 409. Không tự lấy version mới để gửi lại mà bỏ qua việc đối chiếu thay đổi của người dùng.

Ở JDBC, SQL tự dùng `WHERE ... version=?` và `version=version+1`. Annotation `@Version` trên entity không tự sửa các câu SQL `JdbcTemplate`.

### Câu 6. Vì sao đồng thời có khóa dòng và version?

**Đáp án:** `FOR UPDATE OF t` tuần tự hóa các giao dịch cùng sửa một aggregate. Version phát hiện request của client đang dựa trên dữ liệu cũ. Khóa được nhả khi transaction kết thúc; version vẫn cho biết sự thay đổi giữa lần client đọc và lần client ghi.

Luồng JPA cũng có `TripRepository.lockOwnedTrip` với `PESSIMISTIC_WRITE`. Không nói cả project chỉ dùng optimistic locking.

### Câu 7. PATCH bỏ trường và gửi null khác nhau thế nào?

**Source:** `UpdateTripRequest.fields`, các setter và `TripCrudService.update`.

**Đáp án:** DTO lưu tên trường thật sự xuất hiện. Không có `notes` → giữ ghi chú cũ; `"notes": null` → xóa ghi chú; `"notes": "abc"` → cập nhật. Một số trường như title/startDate/endDate không nhận explicit null do `@JsonSetter(nulls = Nulls.FAIL)`.

Nếu chỉ dùng một DTO có field nullable mà không theo dõi presence, service không phân biệt được “không sửa” với “xóa giá trị”. Request không có thay đổi hoặc chỉ đưa một trong startDate/endDate bị từ chối.

### Câu 8. Đổi ngày chuyến đi tác động lịch trình thế nào?

**Source:** `previewDates`, `impact`, `TripCrudRepository.changeDates`.

**Đáp án:** Preview cho biết ngày bị loại, ngày thêm và số địa điểm phải chuyển ra khỏi lịch. Nếu có tác động cần xác nhận mà request chưa `acknowledgeDateImpact`, cập nhật trả 409.

Khi thay đổi được chấp nhận, repository giữ membership địa điểm cần thiết trong trip_places, đánh dấu `removed_at` cho itinerary_items nằm ngoài khoảng mới, xóa trip_days ngoài khoảng và thêm ngày còn thiếu. Không mô tả chức năng này là xóa vĩnh viễn toàn bộ lịch sử địa điểm.

### Câu 9. Phân biệt status và mode.

**Source:** `TripCalendar.mode`, `TripCrudService.summary/complete`.

**Đáp án:** Status là dữ liệu lưu; mode là ngữ cảnh tính từ status, ngày bắt đầu/kết thúc và ngày đang đánh giá. CANCELLED được ưu tiên; COMPLETED cho RECAP; thiếu ngày hợp lệ hoặc chưa đến ngày bắt đầu cho PLANNING; trong khoảng ngày là LIVE; sau ngày kết thúc là RECAP.

`complete` chỉ hoàn tất rõ ràng khi đang LIVE, kiểm tra version và tăng version. Gọi lại khi đã COMPLETED trả kết quả trước bước kiểm tra version để hỗ trợ retry. Đánh dấu đã ghé hết địa điểm không tự gọi complete.

### Câu 10. Vì sao truyền `Clock` và trả `Context`?

**Đáp án:** `Clock` cho phép test cố định thời gian. `TripCalendar` dùng `Asia/Ho_Chi_Minh` thay vì phụ thuộc timezone máy chạy. `Context` chứa serverTime và evaluatedDate giúp các phần của response dùng cùng mốc đánh giá, hạn chế lệch mode quanh nửa đêm.

`TripCrudIntegrationTest.FixedTime` là ví dụ dùng `Clock.fixed`. Đừng sao chép ngày cố định của test vào request demo chạy thật mà quên quy tắc không tạo trong quá khứ.

### Câu 11. Tìm kiếm, phân trang và sort hiện được viết thế nào?

**Source:** `TripCrudService.list`, repository `filter/count/list`.

**Đáp án:** page từ 0, size 1–100, từ khóa sau trim tối đa 120 ký tự; mode chỉ nhận tập giá trị cho phép. Sort gồm tên trường và hướng. Service ánh xạ tên API sang cột SQL, chỉ nhận asc/desc. Repository lọc owner và deleted_at, đếm tổng, rồi dùng LIMIT/OFFSET.

Ví dụ: `GET /api/v1/trips?page=0&size=10&q=Da&sort=startDate,asc`.

`t.id` làm tiêu chí phụ để thứ tự xác định khi giá trị chính trùng nhau. Giá trị tìm kiếm dùng tham số; `%`, `_`, dấu gạch chéo ngược được escape để tìm literal. Escape LIKE phục vụ nghĩa tìm kiếm; parameter binding phục vụ tách dữ liệu khỏi SQL.

### Câu 12. Xóa trip có xóa bản ghi thật không?

**Source:** `TripCrudService.delete`, `TripCrudRepository.softDelete`, `BaseEntity`.

**Đáp án:** Luồng này dùng xóa mềm: đặt deleted_at/updated_at và tăng version. Đồng thời đánh dấu xóa các memories thuộc owner của trip. Query thông thường của CRUD lọc deleted_at IS NULL.

Xóa không đồng nghĩa xóa mọi bảng con hoặc xóa ngay ảnh trên dịch vụ ngoài. Việc entity kế thừa BaseEntity cũng không tự làm mọi repository lọc xóa mềm; phải xem query cụ thể.

### Câu 13. Vì sao có entity `TripPlace`?

**Đáp án:** Quan hệ trip–place có thuộc tính riêng: priority, estimatedDuration, notes, plannedOrder, visited. Cùng một Place xuất hiện trong hai trip có thể có ghi chú và trạng thái ghé khác nhau. Entity liên kết thể hiện được dữ liệu này, thay vì chỉ dùng ManyToMany không có thuộc tính bổ sung.

Unique `(trip_id, place_id)` bảo đảm mỗi place chỉ có một membership trong một trip. Xóa membership không phải xóa Place dùng chung.

### Câu 14. Thêm địa điểm có sẵn và địa điểm tự nhập khác nhau thế nào?

**Source:** `AddTripPlaceRequest.isPlaceProvided`, `TripServiceImpl.addPlace`, `PlaceRepository.findVisible`.

**Đáp án:** Có placeId → tìm place mà người gọi được thấy: source INTERNAL hoặc ownerId khớp. Không có placeId → request phải có name không trắng và tọa độ hợp lệ; service tạo Place với source USER và ownerId hiện tại. Sau đó tạo TripPlace và điều chỉnh thứ tự.

Trip phải thuộc người gọi và chưa CANCELLED. Với địa điểm đã liên kết, addPlace trả lỗi trùng. Batch addPlaces lại giữ các liên kết đã có khi retry; không khẳng định hai API xử lý trùng giống hệt nhau.

### Câu 15. Vì sao batch add không giữ transaction trong lúc chuẩn bị route?

**Source:** `TripServiceImpl.addPlaces/addPlacesAtomically`.

**Đáp án:** Method ngoài dùng NOT_SUPPORTED để chuẩn bị lịch, bao gồm I/O route trước. Sau đó TransactionTemplate bao phần thêm địa điểm và lịch đến trong một giao dịch. Sau khi khóa trip, code so lại expectedTripVersion và expectedUpdatedAt để phát hiện dữ liệu đã thay đổi trong lúc chuẩn bị.

Mục đích là giảm thời gian giữ transaction/khóa trong khi chờ dịch vụ ngoài, nhưng vẫn tái kiểm tra trước khi ghi. Không nói mọi thao tác trong method ngoài đều đã nằm trong cùng transaction.

### Câu 16. Filter JWT xác thực một request thế nào?

**Source:** `JwtAuthenticationFilter.doFilterInternal`, `JwtUtils.extractAllClaims`.

**Đáp án:** Không có Bearer → đi tiếp chưa xác thực. Có Bearer → xác minh chữ ký, hạn và tokenType bằng nhánh ACCESS_TOKEN. Đọc subject/userId/sessionVersion, lấy trạng thái tài khoản từ DB, kiểm tra chưa xóa/chưa khóa/đã xác minh email, đối chiếu email và version. Lấy role và permission hiện tại, dựng CustomUserDetails và đặt authentication vào SecurityContext.

Token sai không luôn tạo response ngay trong filter này: code đi tiếp chưa xác thực; truy cập endpoint được bảo vệ sẽ được Security từ chối. Endpoint public vẫn có thể được truy cập khi không có authentication hợp lệ.

### Câu 17. Quyền trong JWT thay đổi thì server có dùng quyền cũ không?

**Đáp án:** Dù access token có claim authorities, filter hiện lấy role và permission từ dữ liệu hiện tại trong DB để dựng authentication. Vì vậy không nên giải thích rằng quyền truy cập request chỉ dựa trên claim authorities cũ.

Đổi lại, xác thực có chi phí truy vấn DB. SessionCreationPolicy.STATELESS nói về HTTP session, không có nghĩa hệ thống không có trạng thái lưu ở DB.

### Câu 18. Đăng ký đã kiểm tra email tồn tại, sao còn bắt lỗi unique?

**Source:** `AuthServiceImpl.register`.

**Đáp án:** `existsByEmail` giúp phản hồi sớm nhưng không loại bỏ race condition. Hai request có thể cùng thấy email chưa tồn tại. Unique constraint DB là chốt bảo vệ. Code dùng saveAndFlush và chỉ chuyển lỗi constraint `uk_users_email` thành USER_ALREADY_EXISTS/409; lỗi DB khác được ném tiếp.

Không gom mọi DataIntegrityViolationException thành “email đã tồn tại”.

### Câu 19. Đăng nhập dùng BCrypt và dummy hash vì sao?

**Source:** `AuthServiceImpl.login`, `SecurityConfig.passwordEncoder`.

**Đáp án:** BCrypt tạo password hash một chiều để lưu, đăng nhập dùng matches; không giải mã hash. Code vẫn chạy kiểm tra với dummy hash khi không tìm được tài khoản hoặc tài khoản không có password hash nhằm hạn chế phân biệt tài khoản qua thời gian phản hồi. Sau kiểm tra mật khẩu còn kiểm tra bị khóa/xóa và email đã xác minh.

Đây là biện pháp giảm tín hiệu thời gian, không phải chứng minh hệ thống miễn nhiễm mọi hình thức dò tài khoản.

### Câu 20. Refresh token có được dùng nhiều lần không? Logout có vô hiệu access token ngay không?

**Source:** `AuthServiceImpl.refreshToken/logout`, `AuthTokenIssuer`, `RefreshTokenRepository.consume`.

**Đáp án:** Refresh xác minh loại token, userId, subject, sessionVersion và trạng thái tài khoản. Repository DELETE có điều kiện hash/userId/chưa hết hạn phải ảnh hưởng đúng một dòng, rồi mới cấp cặp token mới. Hash refresh token được lưu thay vì raw token. Transaction bao việc consume và cấp/lưu token mới.

Logout hiện revoke refresh token theo hash. Method logout không tăng sessionVersion và không blacklist access token, nên access token vẫn có thể dùng đến hết hạn nếu trạng thái tài khoản và sessionVersion vẫn hợp lệ. Không được nói logout hiện thu hồi ngay toàn bộ token.

## 3. Câu hỏi thiết kế và kiến thức nền

### Câu 21. Controller, service và repository phân chia trách nhiệm thế nào?

Controller xử lý HTTP, binding, validation và status. Service điều phối nghiệp vụ, kiểm tra quyền sở hữu/trạng thái và xác định transaction. Repository truy cập dữ liệu. Ví dụ controller không tự viết SQL tạo trip; service không tự dựng ResponseEntity cho mọi nhánh.

Project tổ chức theo feature như trip/auth/memory, rồi chia tầng bên trong. Không nhất thiết toàn project có một thư mục service chung.

### Câu 22. Vì sao có cả JPA và JDBC? Rủi ro gì?

TripCrudRepository dùng JdbcTemplate cho projection/tổng hợp, SQL create key và cập nhật có điều kiện rõ ràng. TripServiceImpl quản lý TripPlace bằng JPA. Đây là quan sát từ implementation; lý do thiết kế có thể trình bày là mức kiểm soát từng use case.

Khi phối hợp phải nhớ JDBC không tự áp dụng auditing, dirty checking, @Version, cascade hay filter entity. SQL của CRUD tự đặt timestamp/version. Nếu một transaction đồng thời giữ entity JPA đã load và cập nhật cùng bản ghi bằng JDBC, phải xét persistence context có bị cũ hay không.

### Câu 23. LAZY/EAGER, N+1 và EntityGraph?

Trip.user và TripPlace.trip/place khai báo LAZY: trì hoãn tải quan hệ đến khi cần. N+1 là một truy vấn lấy N bản ghi rồi phát sinh thêm nhiều truy vấn khi lần lượt truy cập quan hệ.

TripPlaceRepository dùng `@EntityGraph(attributePaths = { "place", "place.province" })` ở query lấy danh sách có thứ tự. Mapper placeResponse đọc cả place lẫn province nên việc chỉ định fetch có lý do trực tiếp. PlaceRepository.findVisibleByIds cũng có EntityGraph province.

Không đổi toàn bộ sang EAGER để chữa N+1. Muốn kết luận một luồng thực sự có N+1 phải quan sát SQL/thống kê trong tình huống đó; EntityGraph hiện có không chứng minh toàn project đã hết N+1.

### Câu 24. Tại sao không trả entity trực tiếp? open-in-view=false có ý nghĩa gì?

DTO kiểm soát trường công khai, hình dạng API và sự khác nhau giữa danh sách/chi tiết; tránh vô tình lộ passwordHash hoặc serialize đồ thị quan hệ. Dùng DTO vẫn phải viết query/mapping phù hợp để không phát sinh N+1.

Các profile dev/test/prod đã đọc đặt open-in-view=false. Không nên chờ serializer ngoài service tự tải quan hệ LAZY; hãy lấy đủ dữ liệu và map trong transaction thích hợp. Cần phân biệt việc lấy ID proxy với việc đọc nội dung quan hệ cần tải.

### Câu 25. Transaction rollback và proxy có những bẫy gì?

Mặc định RuntimeException/Error gây rollback; checked exception cần cấu hình nếu muốn rollback tương ứng. Bắt và nuốt exception có thể khiến luồng đi đến commit. readOnly=true biểu đạt giao dịch đọc, không thay thế authorization và không phải cam kết tuyệt đối DB cấm ghi trong mọi cấu hình.

Annotation qua Spring proxy: lời gọi method nội bộ cùng object không tự mở một transaction mới theo annotation của method bị gọi. Ví dụ get gọi getAt nội bộ thì transaction của get vẫn là ranh giới hiện hành. REPEATABLE_READ ở get/list giúp các lần đọc liên quan dùng snapshot nhất quán trong giao dịch đó.

### Câu 26. Khi nào dùng 400/401/403/404/409?

| Status | Ý nghĩa trong phạm vi project | Ví dụ |
|---|---|---|
| 400 | Đầu vào/quy tắc dữ liệu không hợp lệ | Sai ngày, size, tham chiếu |
| 401 | Chưa có xác thực hợp lệ | Thiếu token ở API được bảo vệ |
| 403 | Đã xác thực nhưng không đủ quyền; một số nhánh auth từ chối trạng thái tài khoản | Thiếu trip:delete |
| 404 | Không thấy tài nguyên trong phạm vi truy cập | Trip không tồn tại hoặc không thuộc owner |
| 409 | Xung đột trạng thái/yêu cầu | Version cũ, create key khác nội dung |
| 500 | Lỗi nội bộ chưa xử lý phù hợp hơn | Exception không dự kiến |

Cùng là “không đọc được trip” nhưng thiếu token và trip của người khác không phải cùng nguyên nhân. HTTP status và mã lỗi trong body có vai trò khác nhau.

### Câu 27. Role, permission và ownership khác nhau thế nào?

Role là nhóm USER/ADMIN; permission là quyền thao tác như trip:read, trip:delete. Helper member yêu cầu role USER hoặc ADMIN **và** authority tương ứng; helper admin yêu cầu ADMIN **và** permission. Ownership kiểm tra bản ghi cụ thể có thuộc người gọi không.

Đạt quyền API không tự vượt ownership. Cả ADMIN gọi endpoint trip cá nhân vẫn chịu điều kiện owner của service hiện tại. Ẩn nút trên frontend hoặc dùng UUID khó đoán không thay thế kiểm tra này.

### Câu 28. Thứ tự matcher và denyAll quan trọng thế nào?

Trong authorizeHttpRequests, quy tắc khớp đầu tiên quyết định. Vì vậy đặt matcher cụ thể trước matcher rộng. Ví dụ các nhánh planning/itinerary được cấu hình trước GET trips/**. Phần cuối anyRequest().denyAll() ngăn API mới tự được mở khi quên cấu hình.

Chỉ đổi tên role trong JWT mà filter không công nhận, hoặc chỉ thêm annotation Swagger, không phải cách sửa phân quyền thực sự. @SecurityRequirement mô tả tài liệu API, không thi hành quyền.

### Câu 29. JWT khác session? Có JWT là không cần DB và không cần nghĩ đến CSRF?

JWT mang claims được ký; server kiểm tra chữ ký và hạn. Session thường dùng một ID tham chiếu trạng thái phiên ở server. JWT không mặc nhiên được mã hóa: không đặt bí mật vào payload chỉ vì nó có chữ ký.

Project tắt form login/httpBasic, dùng STATELESS và Bearer token. Tuy nhiên vẫn giữ refresh token và trạng thái tài khoản trong DB. CSRF phụ thuộc cách browser tự gửi thông tin xác thực, đặc biệt cookie; không thể kết luận “có JWT thì mọi cách triển khai đều an toàn khi tắt CSRF”. CORS điều khiển quyền truy cập cross-origin của browser, không thay thế xác thực/phân quyền.

### Câu 30. Bean Validation khác business validation? @NotNull/@NotBlank/@Size khác nhau?

@NotNull loại null; @NotBlank loại null và chuỗi chỉ có khoảng trắng; @Size kiểm tra độ dài/số phần tử nhưng không tự thay @NotNull. @Email kiểm tra định dạng theo validator, không xác minh hộp thư tồn tại. @Valid ở trường object lồng nhau kích hoạt kiểm tra bên trong.

CreateTripRequest.destination có cả @NotNull và @Valid; Destination.name có @NotBlank/@Size. Title tạo mới chỉ @Size và mặc định rỗng vì service cho phép lấy tên destination làm title. Gắn @NotBlank lên title sẽ thay đổi nghiệp vụ này.

Khoảng ngày, tham chiếu, version và phần tử trùng được kiểm tra ở service. Constraint DB là lớp bảo vệ cuối cho dữ liệu, nhất là khi có nhiều request cùng ghi.

### Câu 31. Exception chuyển thành response thế nào?

MethodArgumentNotValidException được chuyển thành VALIDATION_ERROR với map errors theo field. AppException chứa ErrorCode và fieldErrors tùy chọn. buildErrorResponse chọn HTTP status từ enum và dịch messageKey bằng Translator.

ApiResponse thành công có success/message/data; ErrorResponse có success/code/message/errors/timestamp, trong đó trường null có thể bị bỏ. Không nói hai wrapper có cùng tất cả trường.

Security filter chain có JwtAuthenticationEntryPoint và ApiAccessDeniedHandler riêng: không phải mọi lỗi trước controller đều do @RestControllerAdvice bắt. Handler Exception chung không được dùng để biến mọi lỗi thành 400. Hiện handler IllegalStateException trả INVALID_ARGUMENT/400; khi phản biện nên phân biệt quan sát này với nguyên tắc rằng lỗi lập trình nội bộ thường cần 500.

### Câu 32. Cascade, orphanRemoval và mappedBy trong Itinerary?

**Source:** [Itinerary](../backend/src/main/java/com/travel/itinerary/entity/Itinerary.java).

items có OneToMany(mappedBy="itinerary", cascade=ALL, orphanRemoval=true). mappedBy chỉ phía ItineraryItem giữ quan hệ. replaceItems xóa collection hiện tại, đặt lại item.itinerary=this rồi thêm item mới để đồng bộ hai phía.

Cascade truyền thao tác persistence tương ứng từ cha xuống con; orphanRemoval loại entity con khỏi persistence khi quan hệ bị gỡ theo cơ chế JPA. @SQLRestriction("removed_at IS NULL") lọc item đã đánh dấu removed trong collection. Không suy ra clear() luôn là xóa mềm; muốn biết hard/soft delete phải xem thao tác và SQL thực tế.

### Câu 33. Flyway, entity và ddl-auto:validate phối hợp thế nào?

Migration có phiên bản tạo/sửa schema; entity ánh xạ cấu trúc Java; validate kiểm tra sự phù hợp thay vì tự thêm cột. V10 minh họa thêm version/create key/budget/trip_days. Sửa entity đơn lẻ không hoàn thành thay đổi DB trong cấu hình này.

Một số hướng dẫn cũ trong backend/AGENTS.md còn nhắc ddl-auto:update ở development; các profile và thư mục migration đang đọc cho thấy project hiện dùng Flyway với validate. Khi bảo vệ implementation hiện tại, chỉ đúng cấu hình đang chạy; không mô tả hướng dẫn cũ như hành vi runtime.

### Câu 34. Chỉ ra đoạn AI viết mà nhóm đã sửa.

Đây là câu về lịch sử thật, không thể suy ra tác giả AI từ source. Chuẩn bị commit/diff, tình huống tái hiện và kết quả kiểm tra của nhóm.

Mẫu trả lời: “Bản đầu xử lý … nhưng khi … thì … Nhóm sửa tại … bằng … để … Kiểm tra bằng … cho thấy …”. Có thể chọn ownership, retry, version hoặc fetch nếu nhóm thật sự đã sửa các vấn đề đó. Không dùng một ví dụ giả làm lịch sử của nhóm.

### Câu 35. Em chứng minh một chức năng hoạt động bằng loại test nào?

Validation và response → MockMvc; nhánh nghiệp vụ → unit test service; JPQL/constraint/transaction → integration với PostgreSQL thật; Security → request qua filter chain thật; thời gian → Clock.fixed. Test mock repository không chứng minh query SQL đúng hoặc constraint DB hoạt động.

Testcontainers cần Docker. Test chỉ kiểm tra status 200 chưa đủ cho ownership: phải có người dùng khác và xác minh không đọc/sửa được bản ghi. Không báo test pass khi chưa chạy.

## 4. Chuẩn bị môi trường thực hành

### 4.1. Trước buổi luyện

1. Mở repository và backend trong IDE, kiểm tra Java 21.
2. Chuẩn bị app và PostgreSQL theo cấu hình local đang dùng; không thay profile hoặc secret tùy tiện để làm bài.
3. Chuẩn bị hai tài khoản USER đã xác minh email, một ADMIN đủ permission và một trip của từng người.
4. Chuẩn bị Bearer access token, tripId, placeId và version hiện tại. Đọc lại version sau mỗi lần sửa trip.
5. Có Postman request hoặc HTTP client sẵn; chỉ dùng dữ liệu luyện tập.
6. Đọc `git diff` trước khi luyện để phân biệt thay đổi có sẵn với bài đang làm. Không dùng reset/clean để xóa công việc khác.

Các bài độc lập nên luyện trên nhánh hoặc bản sao phù hợp; không bắt buộc ghép mọi thay đổi giả định vào ứng dụng chính.

### 4.2. Request tạo trip tối thiểu

Dùng các biến Postman `baseUrl`, `accessToken`, `clientRequestId`, `startDate`, `endDate`. Chọn ngày hợp lệ tại lúc thực hành; khi đổi nội dung tạo phải dùng create key mới, trừ lúc cố tình thử conflict.

```http
POST {{baseUrl}}/api/v1/trips
Authorization: Bearer {{accessToken}}
Content-Type: application/json
```

```json
{
  "clientRequestId": "{{clientRequestId}}",
  "destination": { "name": "Đà Nẵng" },
  "startDate": "{{startDate}}",
  "endDate": "{{endDate}}",
  "preferences": ["nature"],
  "notes": "Chuyến đi luyện bảo vệ"
}
```

clientRequestId là UUID hợp lệ; ngày theo yyyy-MM-dd, bắt đầu không trước ngày hiện tại, khoảng ngày tối đa 365 ngày. Với response tạo, lấy tripId/version từ `data.trip.id` và `data.trip.version`.

### 4.3. Lệnh compile/test để dùng sau khi sửa

Chạy trong PowerShell tại thư mục backend:

```powershell
Set-Location D:/WWW_JAVA/travel-system/backend
.\mvnw.cmd -DskipTests compile
.\mvnw.cmd '-Dtest=TripCrudIntegrationTest' test
.\mvnw.cmd '-Dtest=TripIntegrationTest,TripMutationIntegrationTest' test
.\mvnw.cmd '-Dtest=AuthorizationIntegrationTest' test
.\mvnw.cmd '-Dtest=GlobalExceptionHandlerTest' test
```

Chọn test liên quan tới bài, không cần chạy lần lượt mọi lệnh sau một sửa đổi nhỏ. Compile không chứng minh query chạy đúng; integration test cần Docker hoặc cấu hình DB test mà project hỗ trợ. Các lệnh trong tài liệu là hướng dẫn để chạy, không phải kết quả chạy đã được xác nhận.

Nếu thay nghiệp vụ, cập nhật expectation liên quan nhưng không xóa test thất bại chỉ để có kết quả xanh. Với query mới, thêm ca dữ liệu thật đủ phân biệt đúng/sai.

## 5. Bài sửa mã tại chỗ

### Bài 1 — Giới hạn notes của trip còn 500 ký tự

**Thời gian:** 10–15 phút. **Đề giả định:** áp dụng nhất quán cho cả tạo và PATCH, trả lỗi 400 rõ theo field.

**Bước 1.** Mở CreateTripRequest và UpdateTripRequest, tìm field notes đang có @Size(max=1000).

**Bước 2.** Đổi annotation ở cả hai nơi:

```java
@Size(max = 500, message = "Ghi chú không được vượt quá 500 ký tự")
private String notes;
```

**Bước 3.** Giữ @Valid ở controller và cơ chế null hiện có. Không thêm @NotBlank vì notes đang tùy chọn. Với đề yêu cầu song ngữ, dùng message key và bổ sung bundle theo cấu hình validation; literal trên là phương án đơn giản cho yêu cầu tiếng Việt.

**Bước 4.** Không cần thu nhỏ cột DB chỉ để siết input mới: cột hiện chứa tối đa 1000. Nếu giảng viên yêu cầu cả constraint DB, đó là thêm migration và phải xét dữ liệu cũ dài hơn 500.

**Bước 5.** Compile; gửi request qua HTTP để chắc chắn Bean Validation được kích hoạt.

| Ca kiểm tra | Kết quả |
|---|---|
| notes 500 ký tự | Tạo/sửa hợp lệ nếu các dữ liệu khác đúng |
| notes 501 ký tự | 400, success=false, code COMMON_003, errors.notes có thông điệp |
| Không có notes khi tạo | Vẫn hợp lệ |
| PATCH có version và notes:null | Xóa ghi chú theo contract hiện tại |

**Lỗi thường gặp:** chỉ sửa entity; chỉ sửa DTO tạo; bỏ @Valid; dùng lại create key với nội dung khác rồi nhầm lỗi 409 là lỗi validation.

**Câu giải thích:** “Em kiểm tra ở request boundary và áp dụng cho cả hai đường ghi; handler hiện có đã chuyển vi phạm thành 400 nên không cần viết lại handler.”

### Bài 2 — Thêm sort theo tên chuyến đi

**Thời gian:** 10–15 phút. **Đề:** `sort=title,asc` và `sort=title,desc` hoạt động, vẫn chặn sort lạ.

**Bước 1.** Mở TripCrudService.list, tìm map columns.

**Bước 2.** Thêm cặp ánh xạ vào Map.of hiện có:

```java
"title", "t.name"
```

Field JSON là title, nhưng cột DB là name; không viết t.title.

**Bước 3.** Giữ nguyên whitelist hướng asc/desc, NULLS LAST và tiêu chí phụ t.id. Không đưa nguyên chuỗi sort của client xuống SQL.

**Bước 4.** Tạo ba trip tên A/B/C, gọi GET /api/v1/trips?sort=title,asc và desc. Dùng page=0&size=2 để kiểm tra cả phân trang; tạo hai trip trùng tên để quan sát thứ tự phụ.

**Bước 5.** Gửi sort=unknown,asc và title,wrong; phải trả 400. Kiểm tra người khác vẫn không thấy các trip này.

**Bước 6.** Cập nhật mô tả sort trong tài liệu API nếu có; chạy compile và test TripCrudIntegrationTest sau khi thêm assertion phù hợp.

**Câu giải thích:** “Em ánh xạ tên công khai sang tên cột thật, giữ whitelist và thứ tự ổn định; repository phân trang hiện tại đã dùng order này nên không cần thêm endpoint.”

### Bài 3 — Lọc địa điểm trong trip theo visited bằng derived query

**Thời gian:** 15–20 phút. **Đề:** GET /api/v1/trips/{tripId}/places?visited=true/false; bỏ query param thì hành vi cũ giữ nguyên.

**Bước 1.** Trong TripPlaceRepository, thêm method có fetch graph giống query danh sách hiện tại:

```java
@EntityGraph(attributePaths = { "place", "place.province" })
List<TripPlace> findByTripIdAndVisitedOrderByPlannedOrderAscCreatedAtAscIdAsc(
    UUID tripId, boolean visited
);
```

TripId được Spring Data phân giải qua quan hệ trip.id; Visited là thuộc tính boolean trên TripPlace. Giữ order để kết quả không nhảy thứ tự.

**Bước 2.** Đổi chữ ký listPlaces ở TripService và TripServiceImpl để nhận thêm Boolean visited. Dùng Boolean vì null biểu diễn “không lọc”.

```java
List<TripPlaceResponse> listPlaces(UUID userId, UUID tripId, Boolean visited);
```

**Bước 3.** Trong implementation, giữ nguyên kiểm tra owner rồi chọn query:

```java
Trip trip = trips.findByIdAndUserIdAndDeletedAtIsNull(tripId, userId)
    .orElseThrow(() -> new AppException(ErrorCode.TRIP_NOT_FOUND));
var links = visited == null
    ? orderedPlaces(trip.getId())
    : tripPlaces.findByTripIdAndVisitedOrderByPlannedOrderAscCreatedAtAscIdAsc(
        trip.getId(), visited
    );
return links.stream().map(this::placeResponse).toList();
```

Class hiện có @Transactional(readOnly=true), giúp mapping quan hệ thực hiện trong ngữ cảnh thích hợp.

**Bước 4.** Controller nhận query param và truyền xuống:

```java
@GetMapping("/{tripId}/places")
public ApiResponse<List<TripPlaceResponse>> listPlaces(
    @PathVariable UUID tripId,
    @RequestParam(required = false) Boolean visited
) {
    return ApiResponse.success(tripPlacesService.listPlaces(
        SecurityUtils.getCurrentUserId(), tripId, visited
    ));
}
```

**Bước 5.** Tìm tất cả caller listPlaces, cập nhật chữ ký trong code/test bằng IDE Find Usages hoặc rg. Không chỉ sửa controller rồi để interface lệch implementation.

**Bước 6.** Chuẩn bị hai địa điểm có visited khác nhau; dùng endpoint updatePlace hiện có để đổi trạng thái.

| Request | Kết quả |
|---|---|
| Không có visited | Danh sách cũ |
| visited=true | Chỉ đã ghé |
| visited=false | Chỉ chưa ghé |
| visited=abc | 400 do sai kiểu |
| Trip của người khác | 404, không trả danh sách |

**Lỗi thường gặp:** primitive boolean mặc định false làm mất nghĩa “không lọc”; bỏ ownership; thiếu EntityGraph khiến mapper có thể phát sinh query phụ.

### Bài 4 — Viết @Query đếm địa điểm đã ghé và trả qua API

**Thời gian:** 15–20 phút. **Đề:** thêm GET /api/v1/trips/{tripId}/places/visited-count.

**Bước 1.** Thêm vào TripPlaceRepository; import Query và Param từ Spring Data:

```java
@Query("select count(tp) from TripPlace tp where tp.trip.id = :tripId and tp.visited = true")
long countVisited(@Param("tripId") UUID tripId);
```

Đây là JPQL: TripPlace là tên entity, trip.id/visited là thuộc tính Java. Nếu viết tên bảng trip_places trong JPQL sẽ sai.

**Bước 2.** Thêm vào TripService:

```java
long countVisited(UUID userId, UUID tripId);
```

**Bước 3.** Implement ở TripServiceImpl, kiểm tra owner trước khi count:

```java
@Override
public long countVisited(UUID userId, UUID tripId) {
    Trip trip = trips.findByIdAndUserIdAndDeletedAtIsNull(tripId, userId)
        .orElseThrow(() -> new AppException(ErrorCode.TRIP_NOT_FOUND));
    return tripPlaces.countVisited(trip.getId());
}
```

**Bước 4.** Thêm method controller:

```java
@GetMapping("/{tripId}/places/visited-count")
public ApiResponse<Long> countVisited(@PathVariable UUID tripId) {
    return ApiResponse.success(tripPlacesService.countVisited(
        SecurityUtils.getCurrentUserId(), tripId
    ));
}
```

**Bước 5.** Đối chiếu SecurityConfig: GET trips/** hiện yêu cầu trip:read, nên endpoint này được kiểm soát theo matcher đó. Không thêm permitAll.

**Bước 6.** Kiểm tra trip rỗng → data=0; hai đã ghé/một chưa ghé → data=2; trip khác có dữ liệu không ảnh hưởng kết quả; owner khác → 404; không token → 401. Chạy integration để xác minh JPQL và dữ liệu thật.

**Câu hỏi nối tiếp:** Vì sao không findAll rồi stream count? Query đếm tránh tải các entity/quan hệ không cần thiết; DB trả một số.

### Bài 5 — Chỉ ADMIN có trip:delete được xóa trip của chính mình

**Thời gian:** 10–15 phút. Đây là chính sách giả định để luyện; không phải quyền hiện tại của USER.

**Bước 1.** Tìm matcher chính xác trong SecurityConfig:

```java
.requestMatchers(HttpMethod.DELETE, "/api/v1/trips/*")
.access(member("trip:delete"))
```

**Bước 2.** Đổi member thành admin:

```java
.requestMatchers(HttpMethod.DELETE, "/api/v1/trips/*")
.access(admin("trip:delete"))
```

Helper admin đã yêu cầu cả role ADMIN lẫn authority. Không đổi matcher DELETE /trips/*/places/* vì đề này chỉ nói xóa trip.

**Bước 3.** Giữ thứ tự matcher phù hợp; không đặt một rule rộng cho phép truy cập phía trước làm rule mới mất tác dụng.

**Bước 4.** Chuẩn bị ADMIN có trip:delete, trip thuộc ADMIN đó và version mới nhất. Nếu role ADMIN hiện không có permission thì request vẫn 403; phải kiểm tra dữ liệu quyền, không kết luận matcher sai.

**Bước 5.** Gọi DELETE /api/v1/trips/{tripId}?version={version}:

| Tài khoản/dữ liệu | Kết quả |
|---|---|
| Không token | 401 |
| USER có trip:delete, trip của mình | 403 theo đề mới |
| ADMIN thiếu trip:delete | 403 |
| ADMIN đủ quyền, trip của mình, đúng version | 204 |
| ADMIN đủ quyền, trip người khác | 404 do ownership hiện tại |
| ADMIN đủ quyền, trip của mình, version cũ | 409 |

**Bước 6.** Cập nhật assertion liên quan trong AuthorizationIntegrationTest và các test đang giả định USER xóa được. Test phân quyền phải dùng filter chain thật; gọi trực tiếp service không chứng minh matcher hoạt động.

**Bẫy:** “ADMIN xóa mọi trip” là đề khác. Khi đó cần thiết kế thêm phạm vi truy cập service/repository; không bỏ ownership của các luồng cá nhân một cách hàng loạt.

### Bài 6 — Thêm lỗi nghiệp vụ khi budget vượt 50 triệu VND

**Thời gian:** 15–20 phút. **Đề giả định:** cả tạo và PATCH không được ghi budget lớn hơn 50.000.000 VND. Source hiện nhận tối đa 1.000.000.000.000 theo DTO/DB.

**Bước 1.** Trong ErrorCode, thêm enum với mã chưa sử dụng sau khi tìm toàn file. Ví dụ tại snapshot này:

```java
TRIP_BUDGET_LIMIT("TRIP_010", "error.trip.budget-limit", HttpStatus.BAD_REQUEST),
```

Không sao chép mã cũ: enum hiện có một số mã chuỗi TRIP bị trùng giữa các nhóm, nên phải chọn mã mới phân biệt rõ.

**Bước 2.** Bổ sung ở hai bundle hiện có:

```properties
# messages_vi.properties
error.trip.budget-limit=Ngân sách không được vượt quá 50.000.000 VND
```

```properties
# messages.properties
error.trip.budget-limit=Budget must not exceed VND 50,000,000
```

**Bước 3.** Thêm helper vào TripCrudService:

```java
private void requireBudgetLimit(Long amount) {
    if (amount != null && amount > 50_000_000L) {
        throw new AppException(ErrorCode.TRIP_BUDGET_LIMIT,
            Map.of("budget.amount", "Must not exceed 50000000 VND"));
    }
}
```

Message chung được dịch qua ErrorCode; field message trên là literal tiếng Anh. Nếu đề yêu cầu bản địa hóa cả field message, dùng Translator theo pattern dự án thay vì giả định Map tự được dịch.

**Bước 4.** Trong create, gọi helper sau khi đã xử lý existing replay và trước insert:

```java
requireBudgetLimit(request.budget() == null
    ? null : request.budget().amount().longValueExact());
```

Lựa chọn này giữ việc retry yêu cầu đã tạo trước khi đổi chính sách. Nếu đề yêu cầu chính sách mới áp lên cả replay thì cần nói rõ và đổi vị trí kiểm tra; đây là quyết định nghiệp vụ, không phải sửa tùy tiện.

**Bước 5.** Trong update, sau khi dựng next và trước các lần ghi, kiểm tra khi request có budget:

```java
if (request.has("budget")) {
    requireBudgetLimit(next.budget());
}
```

Như vậy sửa title của dữ liệu cũ có budget lớn không tự bị chặn. Nếu đề bắt mọi bản ghi sau cập nhật đều phải dưới mức mới, gọi helper vô điều kiện và chuẩn bị phương án dữ liệu cũ.

**Bước 6.** Không thêm handler mới cho AppException: GlobalExceptionHandler.handleAppException đã xử lý. Đây là bài thêm lỗi nghiệp vụ theo cơ chế đang có.

**Bước 7.** Kiểm tra 0/50 triệu thành công, 50 triệu +1 trả 400/TRIP_010; null vẫn được; PATCH không budget giữ giá trị; lỗi không làm thay đổi version/dữ liệu. Test replay với key cũ và tạo mới bằng key mới riêng biệt.

### Bài 7 — Thêm exception riêng và xử lý bằng @RestControllerAdvice

**Thời gian:** 15–20 phút. **Đề giả định:** chuyến đi mới hoặc khoảng ngày mới không được dài quá 30 ngày; dùng exception riêng và thông điệp rõ. Bài độc lập với chính sách 365 ngày hiện tại.

**Bước 1.** Tạo class trong com.travel.trip.exception:

```java
package com.travel.trip.exception;

public class TripDurationExceededException extends RuntimeException {
    public TripDurationExceededException() {
        super("Trip exceeds the allowed duration");
    }
}
```

**Bước 2.** Thêm ErrorCode với mã mới chưa dùng, ví dụ TRIP_DURATION_LIMIT("TRIP_011", "error.trip.duration-limit", HttpStatus.BAD_REQUEST). Thêm message key vào cả hai bundle, nội dung tiếng Việt “Chuyến đi không được dài quá 30 ngày”.

**Bước 3.** Trong validateStructure, sau khi đã loại khoảng ngày không hợp lệ theo logic hiện có, thêm:

```java
if (days > 30) {
    throw new TripDurationExceededException();
}
```

**Bước 4.** Trong validateRange, sau khối kiểm tra start/end null và khoảng không hợp lệ, thêm kiểm tra tương tự bằng ChronoUnit.DAYS.between(start,end)+1. Cách này áp lên PATCH và preview dùng helper đó. Import exception vào service.

**Bước 5.** Thêm handler trong GlobalExceptionHandler, import exception:

```java
@ExceptionHandler(TripDurationExceededException.class)
public ResponseEntity<ErrorResponse> handleTripDurationExceeded(
    TripDurationExceededException exception
) {
    return buildErrorResponse(ErrorCode.TRIP_DURATION_LIMIT,
        Map.of("endDate", "Trip must not exceed 30 days"));
}
```

Handler cụ thể được chọn theo loại exception, không cần đặt nó trước Exception.class để “thắng theo thứ tự dòng”. Dùng buildErrorResponse hiện có để giữ response thống nhất.

**Bước 6.** Kiểm tra đúng 30 ngày được nhận, 31 ngày trả 400/TRIP_011/errors.endDate; endDate trước startDate vẫn nhận lỗi validation cũ; PATCH/preview với khoảng 31 ngày cũng bị chặn. Một trip 1 ngày phải được tính là 1, không phải 0.

**Bước 7.** Thêm assertion handler và integration tương ứng. Nếu test cũ cố tạo 365 ngày thì expectation không còn đúng theo đề mới; giải thích thay đổi thay vì bỏ test. DB vẫn có constraint tối đa 365, ứng dụng siết chặt hơn; nếu cần đồng bộ constraint thì phải có migration và xét dữ liệu cũ.

**Câu hỏi phản biện:** Vì sao không dùng AppException? Thực tế AppException phù hợp và ít code hơn. Exception riêng ở đây nhằm đáp ứng đề luyện viết handler; không cần nhân rộng class exception cho mọi lỗi nếu enum hiện có giải quyết đủ.

### Bài 8 — Thêm trường meetingPoint cho TripPlace kèm validation và lưu DB

**Thời gian:** 20 phút khi đã quen luồng; lần đầu nên dành 30–40 phút. **Đề giả định:** điểm hẹn tùy chọn, tối đa 200 ký tự, có trong thêm/sửa/đọc địa điểm của trip. Giá trị này thuộc chuyến đi nên không đặt trên Place dùng chung.

**Bước 1 — Migration.** Xem version migration đang có và chọn version tiếp theo chưa dùng; tại snapshot đã thấy V28. Ví dụ nếu V29 còn trống, tạo V29__trip_place_meeting_point.sql:

```sql
ALTER TABLE trip_places ADD COLUMN meeting_point VARCHAR(200);
```

Không sửa migration đã áp dụng. Cột nullable giữ dữ liệu cũ hợp lệ. Giữ ddl-auto=validate và để Flyway áp dụng migration khi khởi động.

**Bước 2 — Entity.** Thêm vào TripPlace, import jakarta.validation.constraints.Size:

```java
@Size(max = 200)
@Column(name = "meeting_point", length = 200)
private String meetingPoint;
```

Entity constraint bổ sung kiểm tra ở persistence; request constraint mới giúp trả lỗi HTTP sớm và rõ.

**Bước 3 — Request.** Thêm component cuối vào cả record AddTripPlaceRequest và UpdateTripPlaceRequest:

```java
@Size(max = 200, message = "Điểm hẹn không được vượt quá 200 ký tự")
String meetingPoint
```

Sửa dấu phẩy cho đúng record. Giữ controller @Valid. Thay đổi constructor record yêu cầu cập nhật mọi chỗ new record trong test/source; dùng Find Usages.

**Bước 4 — Ghi dữ liệu.** Trong builder của TripServiceImpl.addPlace thêm:

```java
.meetingPoint(trim(request.meetingPoint()))
```

Trong updatePlace thêm:

```java
if (request.meetingPoint() != null) {
    link.setMeetingPoint(trim(request.meetingPoint()));
}
```

Theo contract updatePlace hiện tại: bỏ trường hoặc null giữ nguyên; chuỗi trắng sẽ được trim helper thành null để xóa. Đây khác cơ chế presence của UpdateTripRequest; không nhầm hai DTO. Batch add chỉ nhận các placeIds và không có điểm hẹn riêng, nên các liên kết tạo từ batch mặc định null.

**Bước 5 — Response.** Thêm String meetingPoint ở cuối record TripPlaceResponse. Trong placeResponse(link), thêm link.getMeetingPoint() ở cuối constructor theo cùng thứ tự. Không thêm vào PlaceResponse lồng bên trong vì điểm hẹn là dữ liệu của liên kết.

**Bước 6 — Callers và hợp đồng.** Tìm mọi constructor AddTripPlaceRequest/UpdateTripPlaceRequest/TripPlaceResponse và cập nhật. Kiểm tra client nếu dùng schema chặt; cập nhật mô tả field trong API. Phần Trip CRUD JDBC không lưu TripPlace.meetingPoint từ các DTO này nên không cần sửa Row metadata của TripCrudRepository cho bài này.

**Bước 7 — Chạy và kiểm tra.** Compile, khởi động để migration chạy; add place với meetingPoint, GET danh sách, update rồi GET lại. Có thể đọc DB bằng SELECT meeting_point FROM trip_places WHERE trip_id=? AND place_id=? qua công cụ DB với tham số thật.

| Ca | Kết quả cần thấy |
|---|---|
| 200 ký tự | Lưu và trả đúng |
| 201 ký tự | 400, errors.meetingPoint |
| Tạo không có field | Hợp lệ, giá trị null |
| Cập nhật không có field/null | Giữ giá trị cũ theo contract updatePlace |
| Cập nhật chuỗi trắng | Xóa giá trị theo trim helper |
| Trip người khác | 404; DB không thay đổi |
| Hai trip dùng cùng Place | Điểm hẹn độc lập |

**Lỗi thường gặp:** chỉ sửa entity khiến schema validate lỗi; thêm DTO nhưng quên builder; thêm field response nhưng lệch thứ tự constructor; viết lên Place làm thay đổi dữ liệu dùng chung; quên GET để kiểm chứng lưu thật.

### Bài 9 — Biến thể nâng cao: endpoint tìm kiếm địa điểm trong trip có Page

**Thời gian:** 20 phút nếu đã quen Spring Data Page. Luyện sau bài 3/4; bài này đáp ứng dạng đề “thêm endpoint tìm kiếm có phân trang và sắp xếp”.

**Đề:** GET /api/v1/trips/{tripId}/places/search?q=...&page=0&size=10&sort=plannedOrder,asc. Có thể trả Page<TripPlaceResponse> trong ApiResponse cho bài luyện, nhưng phải mô tả hợp đồng rõ; nếu project yêu cầu envelope metadata ổn định thì map Page sang DTO page riêng.

1. Trong TripPlaceRepository thêm query JPQL trả Page<TripPlace>, nhận Pageable. Import Page/Pageable/Query/Param. EntityGraph chỉ tải các quan hệ to-one cần cho mapper:

```java
@EntityGraph(attributePaths = { "place", "place.province" })
@Query("""
    select tp from TripPlace tp
    where tp.trip.id = :tripId
      and lower(tp.place.name) like lower(concat('%', :q, '%'))
    """)
Page<TripPlace> searchInTrip(
    @Param("tripId") UUID tripId,
    @Param("q") String q,
    Pageable pageable
);
```

2. Thêm method service và interface nhận userId/tripId/q/page/size/sort, trả Page<TripPlaceResponse>. Giữ kiểm tra ownership như bài 3.
3. Validate page>=0, size 1–100, q sau trim tối đa 120; kiểm tra null trước trim. Sai thì ném AppException VALIDATION_ERROR với field thích hợp.
4. Chỉ nhận sort thuộc plannedOrder/createdAt và hướng asc/desc; không nhận tùy ý property path từ client. Tạo PageRequest.of(page,size,Sort.by(direction,field).and(Sort.by(direction,"id"))). Direction chọn bằng whitelist; import PageRequest và Sort.
5. Query trả Page; map bằng result.map(this::placeResponse), trong service transaction đọc.
6. Controller thêm mapping /{tripId}/places/search; default q="", page=0, size=10, sort="plannedOrder,asc" và chỉ gọi service. GET trips/** hiện bao quyền trip:read.
7. Test q khớp/không khớp, totalElements/totalPages, trang rỗng, size=0/101, sort lạ, owner khác. Dùng dữ liệu của hai trip để phát hiện thiếu WHERE tripId.
8. Quyết định rõ nghĩa wildcard: query mẫu coi %/_ là wildcard LIKE. Nếu đề yêu cầu tìm literal như TripCrudRepository.filter hiện tại, cần escape chúng và khai báo ESCAPE phù hợp, kiểm chứng trên PostgreSQL. Không tuyên bố mẫu này có cùng semantics tìm kiếm literal khi chưa bổ sung.

**Phản biện:** Tránh fetch join collection to-many khi phân trang vì có thể nhân dòng và làm sai/đắt trang. Query mẫu chỉ tải các quan hệ to-one. Đây là bài thêm luồng JPA có phân trang, khác luồng Trip CRUD vốn dùng JDBC LIMIT/OFFSET.

## 6. Đề bảo vệ thử

### Đề A — Tạo chuyến đi và validation

- Giải thích TripCrudService.create trong 3 phút.
- Hỏi: Vì sao phải vừa kiểm tra key trước insert vừa có unique DB?
- Sửa: Bài 1, 15 phút.
- Đạt khi: mô tả đúng replay/201/200, cả create và PATCH bị chặn notes quá dài, response có field error.

### Đề B — Security và dữ liệu cá nhân

- Giải thích từ Bearer token đến authentication trong filter.
- Hỏi: ADMIN có mặc nhiên đọc trip của USER không?
- Sửa: Bài 5, 15 phút.
- Đạt khi: phân biệt role/permission/ownership; kiểm tra được 401/403/404/204 bằng các dữ liệu phù hợp.

### Đề C — Entity và query

- Giải thích TripPlace, LAZY và unique constraint.
- Hỏi: @EntityGraph ở query danh sách phục vụ đoạn mapping nào?
- Sửa: Bài 4, 20 phút.
- Đạt khi: query dùng tên entity/thuộc tính, count theo đúng trip, owner khác bị chặn.

### Đề D — Đồng thời và transaction

- Giải thích update, version và lockOwned.
- Hỏi: Bỏ @Version có làm SQL JDBC tự bỏ điều kiện version không? Đáp án: không; phải nhìn SQL cụ thể.
- Sửa: Bài 6 hoặc 7, 20 phút.
- Đạt khi: phân biệt xung đột version và lỗi đầu vào, lỗi không làm ghi dở dữ liệu.

### Đề E — Thay đổi mô hình dữ liệu

- Giải thích entity khác schema migration thế nào.
- Hỏi: Chỉ thêm field trên TripPlace vì sao chưa đủ?
- Sửa: Bài 8, 20 phút sau khi đã luyện.
- Đạt khi: đủ migration/entity/request/service/response/callers; đọc lại đúng dữ liệu sau sửa.

### Thang tự chấm mỗi lượt

| Tiêu chí | Điểm tối đa |
|---|---:|
| Giải thích được mục đích và toàn luồng | 2 |
| Chỉ đúng source chứng minh câu trả lời | 2 |
| Nêu được một tình huống lỗi và lý do thiết kế | 2 |
| Sửa đủ các tầng, compile được | 2 |
| Kiểm tra ca đúng, ca sai, quyền truy cập khi liên quan | 2 |

Mục tiêu tối thiểu 8/10 trong hai lượt liên tiếp mà không nhìn lời giải. Không tự cho điểm hoàn thành chỉ vì code hết gạch đỏ.

## 7. Kế hoạch ôn và bảng tự đánh giá

### Lịch ôn gợi ý trong 5 buổi

| Buổi | Nội dung | Thực hành |
|---|---|---|
| 1 | Câu 1–12, lần theo TripController đến SQL | Bài 1–2 |
| 2 | TripPlace, entity, DTO, LAZY, query | Bài 3–4 |
| 3 | JWT, Auth, role/permission/ownership | Bài 5 |
| 4 | Transaction, exception, version, migration | Bài 6–8 |
| 5 | Bốc đề ngẫu nhiên, tự nói thành tiếng, không AI | Hai đề A–E; bài 9 nếu còn thời gian |

Mỗi lượt sửa: 0–3 phút định vị source, 3–12 phút sửa, 12–17 phút compile/kiểm tra, 17–20 phút đọc diff và giải thích. Với bài có migration, chuẩn bị DB chạy trước khi bấm giờ.

### Checklist trước buổi bảo vệ

- [ ] Tôi mở được đúng controller/service/repository mà không tìm mù.
- [ ] Tôi giải thích được create key và version bằng ví dụ hai request/hai tab.
- [ ] Tôi biết luồng nào dùng JDBC, luồng nào dùng JPA.
- [ ] Tôi phân biệt status/mode và ngày nghiệp vụ với thời gian máy.
- [ ] Tôi biết chỗ kiểm tra ownership ngoài SecurityConfig.
- [ ] Tôi không nói JWT hiện không truy vấn DB hoặc logout thu hồi ngay access token.
- [ ] Tôi biết chỗ @EntityGraph gắn với mapper và không khẳng định toàn hệ thống hết N+1.
- [ ] Tôi phân biệt validation DTO, service và constraint DB.
- [ ] Tôi thêm được derived query/@Query và kiểm tra với dữ liệu thật.
- [ ] Tôi thêm được field qua đủ các tầng, không chỉ entity.
- [ ] Tôi đọc được ErrorCode, fieldErrors và message key.
- [ ] Tôi có một ví dụ lịch sử AI thật, kèm diff và cách xác minh.
- [ ] Tôi hoàn thành ít nhất hai đề thử không dùng AI.

## 8. Giới hạn kiểm chứng tài liệu

Tài liệu được đối chiếu với source và chữ ký method hiện có. Các liên kết source trỏ tới file repository để tiện mở trong IDE; khi source thay đổi cần đọc lại đoạn liên quan.

Các snippet bài tập là phương án hướng dẫn chưa được áp dụng hoặc compile/test trên một nhánh thực hành. Cần bổ sung import, cập nhật mọi caller và chạy kiểm tra được nêu. Không có tuyên bố ứng dụng, DB migration, query mới hoặc toàn bộ test suite đã chạy thành công khi soạn tài liệu này.

Chưa đo SQL runtime/N+1, chưa xác minh nguồn gốc AI qua commit lịch sử và chưa phân tích sâu các module ngoài phạm vi ở đầu tài liệu. Đây là tài liệu ôn bảo vệ, không phải báo cáo kiểm toán toàn codebase.
