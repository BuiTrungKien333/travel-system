# Đặc tả hệ thống WeGo

## 1. Nguồn và cách sử dụng

Tổng hợp từ [Google Docs “Yêu cầu hệ thống” — tab “Tài liệu hệ thống final v1”](https://docs.google.com/document/d/1tyk_VvgyHW2DCSN-znmA-c5LkQ5NK3sl8K5HjOrkFR0/edit?tab=t.5hlnh2ykwwrz), đối chiếu checkout hiện tại ngày **30/11/2026**. Trọng tâm nguồn: chương 1, mục 3.1–3.3, 4.1–4.5 và chương 5–7.

Đây là bản tổng hợp đặc tả, không phải bản sao toàn bộ báo cáo. Các yêu cầu dưới đây mô tả phạm vi nghiệp vụ theo tài liệu nguồn; không khẳng định mọi luồng đã được nghiệm thu. Khi cài đặt, dùng [README](../README.md). Khi cần tên cột, khóa và kiểu dữ liệu thực tế, dùng [schema.sql](../schema.sql) cùng migration. Khi gọi API, dùng OpenAPI của backend đang chạy.

## 2. Mục tiêu và phạm vi

WeGo hỗ trợ du khách tự túc quản lý hành trình trước, trong và sau chuyến đi: khám phá địa điểm, lập lịch theo ngày, tham khảo lộ trình/thời tiết, ghi nhận tiến độ, lưu ảnh và kỷ niệm. Phạm vi dữ liệu tập trung vào Việt Nam.

Trong phạm vi:

- Tài khoản, hồ sơ, xác thực JWT, Google Sign-In và email nghiệp vụ theo cấu hình.
- Chuyến đi, danh sách địa điểm dự kiến, lịch trình đa ngày, tối ưu thứ tự ghé.
- AI phân tích ý định, truy xuất địa điểm RAG, sinh bản nháp và AI Copilot.
- Bản đồ, tuyến đường, dự báo thời tiết, đánh dấu đã ghé và hoàn thành chuyến đi.
- Kỷ niệm, quản lý ảnh, thống kê dấu chân khám phá.
- Quản trị tài khoản, danh mục, chỉ mục RAG, trạng thái tích hợp và telemetry.

Ngoài phạm vi: đặt/thanh toán vé hoặc khách sạn, kinh doanh tour, chia chi phí nhóm, cộng tác thời gian thực, mạng xã hội/nhắn tin, GPS chạy nền liên tục, chế độ offline toàn phần, tự huấn luyện LLM và vận hành thương mại quy mô lớn.

## 3. Tác nhân

| Mã | Tác nhân | Vai trò |
| --- | --- | --- |
| ACT-01 | Guest | Đăng ký, đăng nhập, xác thực email, khôi phục mật khẩu |
| ACT-02 | User | Quản lý hồ sơ, chuyến đi, lịch trình, tiến độ và kỷ niệm |
| ACT-03 | Admin | Quản lý tài khoản, danh mục, chỉ mục, thống kê và vận hành |
| ACT-04 | Mapbox / Geoapify | Tìm địa chỉ, định tuyến và ma trận chi phí theo từng luồng |
| ACT-05 | Open-Meteo | Thời tiết hiện tại và dự báo theo tọa độ/ngày |
| ACT-06 | Google Gemini | Phân tích ý định, sinh đề xuất, Copilot và embedding |
| ACT-07 | Cloudinary / SMTP | Lưu ảnh và gửi email xác thực/khôi phục |

## 4. Yêu cầu chức năng

Giữ mã nhóm của tài liệu nguồn để truy vết. Nội dung mỗi hàng tổng hợp các yêu cầu chi tiết thuộc khoảng mã tương ứng.

| Mã yêu cầu nguồn | Chức năng và điều kiện chính |
| --- | --- |
| FR-AUTH-01–07 | Đăng ký bằng tên/email/mật khẩu; email chuẩn hóa và duy nhất; mật khẩu BCrypt. Xác thực email mặc định 24 giờ, chờ gửi lại 60 giây. Access JWT 30 phút, refresh 7 ngày lưu dạng băm và xoay vòng. Khôi phục mật khẩu bằng token 30 phút. Google Sign-In/challenge/liên kết khi được bật. Chặn tài khoản khóa/xóa và phiên không hợp lệ. |
| FR-PROFILE-01–03 | Xem/cập nhật tên và URL avatar của chính mình. Sở thích và phương tiện phục vụ lập kế hoạch thuộc chuyến đi/đầu vào lập lịch. Lấy userId từ JWT. |
| FR-PLACE-01–04 | Tìm/khám phá địa điểm từ danh mục hoặc nhà cung cấp; xem tọa độ, loại hình, ảnh và giờ mở cửa tuần. Truy xuất ngữ nghĩa địa điểm đã duyệt; thêm địa điểm vào danh sách dự kiến của chuyến đi. |
| FR-TRIP-01–04 | Tạo chuyến với điểm đến, khoảng ngày, phương tiện, sở thích và ghi chú; xem danh sách phân trang và chi tiết; cập nhật có kiểm tra phiên bản; hoàn thành hoặc xóa mềm theo quyền sở hữu. |
| FR-ITIN-01–05 | Khởi tạo lịch đa ngày, giờ khởi hành và điểm xuất phát; thêm/sửa/xóa/sắp xếp/chuyển điểm dừng; tính timeline và chặng; đánh giá giờ mở cửa, thời tiết, di chuyển, mật độ lịch, chồng lấn và nghỉ giữa ngày. Đề xuất chờ người dùng áp dụng. |
| FR-OPT-01–05 | Lập ma trận chi phí, giải Held–Karp, hỗ trợ điểm đầu/cuối/khứ hồi theo API. Tối đa 16 nút ở bộ giải độc lập; luồng ma trận Mapbox theo ngày nhận 2–12 nút kể cả điểm neo/quay về. Giữ thứ tự điểm đã ghé, tối ưu phần còn lại; trả so sánh trước/sau và xác nhận lưu. |
| FR-CONTEXT-01–04 | Hiển thị bản đồ, tuyến và chặng theo ngày; lấy thời tiết Open-Meteo. Báo rõ ngoài cửa sổ dự báo hoặc nhà cung cấp chưa khả dụng; lỗi tích hợp không chặn chỉnh sửa thông tin lịch trình cơ bản. |
| FR-AI-01–05 | Phân tích ngôn ngữ tự nhiên; truy xuất ứng viên; tạo bản nháp gắn chuyến đi đang lập kế hoạch, lịch còn trống, dài 1–3 ngày và thuộc điểm đến được hỗ trợ. Đọc lại/áp dụng draft; Copilot thẩm định một/nhiều ngày. Kiểm tra JSON, grounding, xử lý lỗi và dự phòng theo luồng. |
| FR-JOURNEY-01–05 | Hiển thị lịch hôm nay/chế độ LIVE; xin vị trí foreground khi cần lấy điểm xuất phát. Người dùng đánh dấu/bỏ đánh dấu đã ghé, xem tiến độ, chủ động hoàn thành chuyến đang LIVE. Ghé đủ điểm không tự kết thúc chuyến. |
| FR-MEMORY-01–03 | Tạo/xem/sửa/xóa kỷ niệm theo quyền sở hữu. Mobile tạo metadata trước rồi upload từng ảnh; backend còn có tải theo lô tối đa 10 ảnh, mỗi ảnh tối đa 10 MiB, trả kết quả từng tệp. Theo dõi công việc xóa Cloudinary bền vững. |
| FR-EXPLORE-01–02 | Tổng quan, nhật ký và recap; đếm địa điểm/tỉnh thành phân biệt từ kỷ niệm hợp lệ có liên kết, trong phạm vi dữ liệu được phép xem. |
| FR-ADMIN-01–05 | Tổng quan vận hành, quản lý tài khoản/phiên, danh mục/chỉ mục RAG, kiểm tra sức khỏe tích hợp và tra cứu telemetry AI khi bật MongoDB/xuất bản outbox. |

## 5. Quy tắc nghiệp vụ

| Mã | Quy tắc |
| --- | --- |
| BR-01 | Tài khoản có ID duy nhất; email sau chuẩn hóa không trùng. |
| BR-02 | Tài nguyên riêng tư phải kiểm tra chủ sở hữu; thao tác quản trị kiểm tra quyền chức năng. |
| BR-03 | Ngày kết thúc không trước ngày bắt đầu; lịch ngày nằm trong phạm vi chuyến đi. |
| BR-04 | Trạng thái lưu: `PLANNING`, `READY`, `ACTIVE`, `COMPLETED`, `CANCELLED`. Chế độ hiển thị tính theo trạng thái và ngày: `PLANNING`, `LIVE`, `RECAP`, `CANCELLED`. |
| BR-05 | Held–Karp nhận tối đa 16 nút; giới hạn nhà cung cấp còn áp dụng cho từng luồng. |
| BR-06 | Khi tối ưu phần chưa ghé, giữ thứ tự các điểm đã ghé, lấy điểm đã ghé cuối làm mốc. |
| BR-07 | Nhà cung cấp bản đồ trả tuyến thực tế; thuật toán chọn thứ tự theo ma trận. Ước tính tọa độ chỉ dùng ở luồng có hỗ trợ và phải phân biệt nguồn. |
| BR-08 | Tính đề xuất không đồng nghĩa lưu; chỉ ghi sau xác nhận và kiểm tra trạng thái hiện tại. |
| BR-09 | Danh mục và dịch vụ tích hợp cung cấp dữ liệu nghiệp vụ; AI hỗ trợ diễn giải/đề xuất trên ngữ cảnh được cung cấp. |
| BR-10 | Chỉ hiển thị dự báo trong phạm vi hỗ trợ; ngoài phạm vi phải báo chưa khả dụng. |
| BR-11 | Đã ghé là xác nhận chủ động; thao tác này không bắt buộc tọa độ GPS. |
| BR-12 | Dấu chân khám phá đếm các định danh địa điểm/tỉnh thành phân biệt từ kỷ niệm hợp lệ. |
| BR-13 | Thời điểm theo hợp đồng có múi giờ/Instant; xác định ngày chuyến đi theo `Asia/Ho_Chi_Minh`. |

## 6. Yêu cầu phi chức năng

Các con số hiệu năng/khôi phục dưới đây là **mục tiêu cần đo**, không phải kết quả đã đạt.

| Nhóm / mã nguồn | Yêu cầu và cách kiểm chứng |
| --- | --- |
| NFR-PERF-01–04 | Mục tiêu 95% CRUD chuyến đi/lịch trình trong 2 giây với 50 người dùng đồng thời; phân trang/giới hạn danh sách; đo Held–Karp đến 16 nút, mục tiêu 5 giây sau khi có ma trận; kiểm tra giới hạn và phản hồi upload ảnh. |
| NFR-REL-01–03 | Kiểm tra version conflict và idempotency; xóa media có retry/biên lai bền vững; kiểm tra mất mạng. Mục tiêu RPO ≤24 giờ, RTO ≤8 giờ cần diễn tập khôi phục. |
| NFR-SEC | API public dùng HTTPS/TLS 1.2 trở lên khi triển khai; bí mật theo môi trường; BCrypt, JWT/refresh an toàn; RBAC và kiểm thử truy cập chéo chủ sở hữu. |
| NFR-PRIV | Chỉ xin quyền vị trí foreground khi cần, từ chối quyền vẫn đánh dấu đã ghé được; bảo vệ dữ liệu cá nhân theo quyền truy cập. |
| NFR-USE / NFR-COMP | Giao diện có trạng thái tải, rỗng và lỗi; kiểm chứng luồng chính, khả năng sử dụng và các thiết bị/kích thước thuộc ma trận hỗ trợ. |
| NFR-DATA-01–02 | Khóa ngoại/ràng buộc và múi giờ đúng; nhiều kỷ niệm cùng địa điểm/tỉnh thành không làm tăng đếm trùng. |
| NFR-EXT-01–02 | Timeout theo từng nhà cung cấp, chuẩn hóa lỗi; hiển thị trạng thái tuyến/dự báo chưa khả dụng khi thiếu dữ liệu. |
| NFR-AI-01–02 | Kiểm tra JSON và tham chiếu địa điểm; xử lý AI lỗi/dự phòng; draft không tự ghi lịch và chỉ áp dụng sau xác nhận hợp lệ. |
| NFR-MAINT / NFR-OBS / NFR-DEPLOY | Kiểm thử đơn vị/tích hợp PostgreSQL bằng Testcontainers; Flyway quản lý schema; log, health, telemetry theo quyền; cấu hình/profile và đóng gói có thể tái lập. |

## 7. Các ca sử dụng trọng tâm

| Mã | Tiền điều kiện | Luồng chính và kết quả |
| --- | --- | --- |
| UC01 — Đăng nhập/quản lý phiên | Tài khoản hợp lệ, đã xác minh, không bị khóa/xóa | Xác thực → cấp token → refresh xoay vòng hoặc logout thu hồi refresh. Thay đổi phiên/quyền phải được backend kiểm tra. |
| UC02 — Tạo/áp dụng bản nháp AI | Chủ sở hữu; chuyến đủ điều kiện, lịch trống | Gửi yêu cầu → phân tích/truy xuất/sinh draft → lưu bản nháp → người dùng xem và áp dụng. Kiểm tra hết hạn, phiên bản và thay đổi lịch trước khi ghi. |
| UC03 — Xem/áp dụng thứ tự đề xuất | Có lịch ngày và dữ liệu định tuyến phù hợp | Tạo ma trận → tối ưu phần được phép → trả trước/sau → người dùng xác nhận → kiểm tra revision/đã ghé rồi lưu. |
| UC04 — Thẩm định bằng Copilot | Dữ liệu lịch trình đầu vào hợp lệ | Tối ưu, dựng timeline, đánh giá quy tắc và sinh thẻ gợi ý → trả lịch đề xuất/cảnh báo. Chỉ áp dụng sau xác nhận; xử lý thiếu AI theo luồng dự phòng. |
| UC05 — Đã ghé/hoàn thành chuyến | Người dùng sở hữu chuyến; điều kiện ngày/trạng thái hợp lệ | Đánh dấu hoặc bỏ đánh dấu → cập nhật tiến độ → chủ động hoàn thành khi LIVE. Gửi lại yêu cầu đã hoàn thành trả trạng thái hiện có. |
| UC06 — Kỷ niệm và ảnh | Người dùng có quyền trên Memory/tài nguyên liên quan | Tạo metadata → upload/gắn ảnh → cập nhật/xem/xóa. Lỗi từng ảnh được phản hồi riêng; xóa ảnh tạo công việc dọn Cloudinary có thể tiếp tục. |

Luồng tổng quát: đăng nhập → tạo chuyến → thêm địa điểm/lập lịch hoặc tạo draft → xem tuyến/thời tiết/tối ưu → xác nhận áp dụng → theo dõi/ghi kỷ niệm → hoàn thành/xem recap.

## 8. Kiến trúc và xử lý chính

Kiến trúc client–server, backend đơn khối phân mô-đun. Controller nhận/kiểm tra request và gọi service; service xử lý nghiệp vụ/giao dịch, phối hợp repository và các adapter dịch vụ ngoài. Các client dùng chung API JSON; tải ảnh dùng multipart.

PostgreSQL giữ dữ liệu nghiệp vụ và outbox trong giao dịch. Trigger `capture_ai_execution()` chụp kết quả kết thúc của draft vào `ai_execution_outbox`; tiến trình nền xuất sang MongoDB khi bật telemetry. Luồng ghi draft không gọi trực tiếp MongoDB. MongoDB mặc định lưu nhật ký 90 ngày theo cấu hình retention.

Tối ưu: dựng ma trận → Held–Karp chọn thứ tự → dựng timeline → kiểm tra quy tắc → trả đề xuất. AI không thay thế bộ giải. Luồng RAG phân tích ý định, kết hợp truy xuất từ khóa và vector, hợp nhất/xếp hạng ứng viên, kiểm tra phạm vi danh mục rồi tạo đề xuất có thể đọc lại và áp dụng.

## 9. Mô hình dữ liệu thực tế

Snapshot hiện có **27 bảng nghiệp vụ** (không tính `flyway_schema_history`). Bảng sau gom toàn bộ theo chức năng; DDL chính xác nằm trong `schema.sql`.

| Nhóm | Bảng và quan hệ chính |
| --- | --- |
| Tài khoản và phân quyền | `users`, `permissions`, `role_permissions`; email duy nhất, vai trò/quyền, `session_version`, trạng thái xác minh và khóa/xóa |
| Xác thực | `auth_refresh_tokens`, `auth_action_tokens`, `auth_google_challenges`, `auth_google_link_tickets`; token băm, thời hạn và liên kết user khi phù hợp |
| Danh mục và RAG | `provinces`, `places`, `place_retrieval_profiles`, `place_embeddings`; địa điểm thuộc tỉnh, profile liên kết 1–1, embedding khóa `(place_id, model)`, `vector(768)` |
| Chuyến đi | `trips`, `trip_days`, `trip_places`; chủ sở hữu, ngày, phiên bản, idempotency; cặp trip–place duy nhất |
| Lịch trình | `itineraries`, `itinerary_day_settings`, `itinerary_items`; lịch theo chuyến, cấu hình từng ngày, điểm dừng có ngày/thứ tự/giờ |
| Kỷ niệm và ảnh | `memories`, `media`, `media_deletions`; liên kết user/trip/place, ảnh theo Memory, hash upload và biên lai xóa |
| AI và vận hành | `trip_planning_drafts`, `ai_execution_outbox`, `integration_health_checks`, `navigation_provider_usage`; draft có khóa yêu cầu, outbox, trạng thái tích hợp và sử dụng nhà cung cấp |
| Nhật ký quản trị | `admin_account_events`, `admin_catalog_events`, `admin_catalog_audit_events`; tác nhân quản trị và tài khoản/địa điểm bị tác động |

Các ràng buộc tiêu biểu: `ck_trip_date_range`, `ck_trip_budget`, `ck_day_origin_coordinates`, khóa ngoại, unique idempotency và partial index cho dữ liệu chưa xóa/công việc chờ xử lý. Snapshot giữ cả thuộc tính `NOT VALID` của constraint lịch sử để khớp migration.

## 10. Quy ước API

Tiền tố `/api/v1`; các tài nguyên được bảo vệ dùng `Authorization: Bearer <accessToken>`. Thành công thường trả `ApiResponse<T>` với `success`, `message`, `data`; lỗi trả mã nghiệp vụ/thông báo và chi tiết theo hợp đồng backend. HTTP 204 không có body.

Các đường dẫn dưới đây đã đối chiếu controller ở checkout; tài liệu nguồn có một số đường dẫn rút gọn, nên Swagger vẫn là nguồn gọi API cụ thể.

| Nhóm | Đường dẫn chính |
| --- | --- |
| Tài khoản | `/api/v1/auth/**`, `/api/v1/users/me`, `/api/v1/home/dashboard` |
| Chuyến và địa điểm | `/api/v1/trips/**`, `/api/v1/places/**` |
| Lịch và tuyến ngày | `/api/v1/trips/{tripId}/itinerary`, `.../days/{date}/schedule`, `.../days/{date}/route` |
| Draft theo chuyến | `/api/v1/trips/{tripId}/planning/drafts`, `.../{draftId}`, `.../{draftId}/apply` |
| Planning/RAG | `/api/v1/planning/**`; các endpoint `/api/v1/public/planning/**` phụ thuộc profile |
| Dẫn đường | `POST /api/v1/navigation/routes` |
| Kỷ niệm và ảnh | `/api/v1/journal/memories/**`, `/api/v1/media/**` |
| Admin | `/api/v1/admin/users`, `/api/v1/admin/session`, `/api/v1/admin/catalog`, `/api/v1/admin/overview` |
| Chỉ mục/sức khỏe/telemetry | `/api/v1/admin/planning/retrieval/**`, `/api/v1/admin/integrations/health`, `/api/v1/admin/ai/executions` |

HTTP thường gặp: 400 dữ liệu không hợp lệ; 401 thiếu/sai/hết hạn xác thực; 403 sai quyền/chủ sở hữu; 409 xung đột trạng thái/phiên bản; 429/503/504 cho các tình huống giới hạn hoặc dịch vụ ngoài tùy contract. Khi 409, tải lại dữ liệu trước khi xác nhận; không ghi đè hay retry thao tác ghi một cách mù quáng.

## 11. Khác biệt và giới hạn cần giữ rõ

| Nội dung | Tài liệu nguồn | Checkout / cách xử lý trong tài liệu cài đặt |
| --- | --- | --- |
| Client du khách | React Native/Expo, có bản web từ mobile | Chỉ có web Next.js ở `frontend-web/` và Admin độc lập; không đưa lệnh Expo vào README |
| Migration / số bảng | Có đoạn ghi V1–V26 và 23 bảng | Thực tế V1–V27 + migration RAG, 27 bảng nghiệp vụ; schema xuất từ kết quả migration hiện có |
| Embedding | Bảng chi tiết có dòng `place_retrieval_profiles.embedding` | Vector thực tế ở `place_embeddings.embedding`, liên kết profile theo `place_id` |
| Refresh token | Bảng mô tả có `revoked_at` | Bảng thực tế không có cột này; việc tiêu thụ/thu hồi theo implementation repository, không thêm cột vào schema |
| VisitStatus | Mô tả enum tại `itinerary_items.visit_status` | DDL hiện tại không có cột đó; tiến độ đã ghé dùng `trip_places.visited`; không tự bổ sung enum/cột từ mô tả |
| Đăng ký khi tắt email | Mô tả email theo cấu hình | Backend hiện từ chối đăng ký nếu email tắt; dùng seed local hoặc cấu hình SMTP để thử |
| Phạm vi AI | Phần chức năng ghi 1–3 ngày, đoạn hướng phát triển còn nhắc Đà Nẵng 1–2 ngày | Giữ yêu cầu tổng quát, đối chiếu điều kiện từ API/danh mục đang triển khai; không hứa mọi tỉnh đã hỗ trợ |
| Kết quả kiểm thử | Báo cáo ghi demo dự phòng, còn QA-01 Dashboard và các phạm vi chưa nghiệm thu | Không coi số liệu kiểm thử trong báo cáo là kết quả chạy mới ở checkout này |

Tài liệu nguồn chưa chứng minh hoàn tất kiểm thử tải, diễn tập khôi phục, nghiệm thu người dùng, các kịch bản trên thiết bị thật hoặc toàn bộ luồng Gemini với khóa thật. Các mục tiêu này cần bằng chứng riêng khi nghiệm thu.
