# WeGo — RAG Live với Gemini

Collection này gọi API thực của backend WeGo để trình bày chuỗi **catalog → embedding và index → tìm kiếm hybrid → phân tích nhu cầu → bản nháp → lưu lịch trình**. Các assertion kiểm tra nguồn dữ liệu và báo lỗi khi backend chuyển sang fallback.

## Chuẩn bị backend

1. Dùng database thử nghiệm có PostgreSQL và pgvector. Khởi động backend với profile `dev` hoặc `rag-demo` để có API catalog, intent và preview. Với `dev`, có thể chạy `./scripts/Start-Dev.ps1` từ thư mục gốc. Với `rag-demo`, dùng `./scripts/Start-RagDemo.ps1` và trỏ `baseUrl` tới cổng đã chọn.
2. Cấu hình `GEMINI_API_KEY` và `MAPBOX_ACCESS_TOKEN` ở backend. Dùng `WEATHER_PROVIDER=open-meteo` và `RAG_EMBEDDING_MODEL=gemini-embedding-001`. Nếu model sinh nội dung hiện tại bị timeout, có thể thử `RAG_INTENT_MODEL=gemini-2.5-flash-lite` trên backend thử nghiệm và khởi động lại trước khi chạy. Cấu hình provider nằm ở môi trường máy chạy backend. Xem [Gemini Embeddings](https://ai.google.dev/gemini-api/docs/embeddings).
3. Chuẩn bị tài khoản USER và ADMIN đã xác minh. Catalog cần có tỉnh Đà Nẵng mã `48`, hồ sơ **Bảo tàng Điêu khắc Chăm** đã duyệt cùng một số địa điểm phù hợp. Profile `rag-demo` có các hồ sơ mẫu để thử trên database riêng.

API index có thể gọi Gemini embedding cho toàn bộ hồ sơ đã duyệt còn thiếu hoặc cần cập nhật. Chạy trên database thử nghiệm nhỏ để kiểm soát hạn mức. Khi index đã hiện hành, request trả `skipped` cho các hồ sơ có thể dùng lại.

## Import và chạy

- **Postman** — Import [collection](WeGo.RAG-live.postman_collection.json) và [environment Postman](WeGo.RAG-live.postman_environment.json).
- **Bruno** — Chọn **Import Collection → Postman Collection** cho cùng file collection, rồi chọn **Import Environment** cho [environment Bruno](WeGo.RAG-live.bruno_environment.json).

Chọn **WeGo RAG Live**, chỉnh `baseUrl`, rồi điền `adminEmail`, `adminPassword`, `userEmail` và `userPassword` trong environment local. Chạy từ **01** đến **05**. Khi trình bày, có thể để **05** đến cuối buổi để giữ chuyến thử. Đặt timeout request từ 75 giây cho bản nháp và cao hơn nếu catalog cần lập index cho nhiều hồ sơ.

Ví dụ có sẵn trong nhóm **03** và **04** đưa nhu cầu đi Đà Nẵng hai ngày, ưu tiên lịch sử và nghệ thuật, tránh biển. Các bước tạo nháp tự lấy ngày gần thời điểm chạy. Nếu dự báo chậm trên backend thử nghiệm, có thể đặt `RAG_WEATHER_WAIT_MILLIS=5000` trước khi khởi động lại.

| Nhóm | Nội dung trình diễn |
|---|---|
| 01 Phiên và catalog | Health, đăng nhập, hồ sơ catalog có tag và nguồn tham khảo, USER bị từ chối index |
| 02 Index và hybrid | Số lượng `updated`, `skipped`, `failed`, trạng thái `CURRENT`, kiểm tra alias index, tìm theo từ khóa qua API công khai và API admin, lọc tag `BEACH` |
| 03 Phân tích nhu cầu | Gemini đọc câu tiếng Việt, trả tỉnh `48`, hai ngày và điều muốn tránh. Tìm địa điểm từ câu tự nhiên rồi kiểm tra validation khi input rỗng |
| 04 Tạo và lưu nháp | Preview từ câu tự nhiên, tạo draft bằng biểu mẫu trên chuyến test, đọc lại draft, áp dụng và đối chiếu thứ tự điểm dừng |
| 05 Dọn dữ liệu | So khớp tên và version, xóa mềm chuyến test do collection tạo và kiểm tra đọc lại trả `404` |

## Bằng chứng khi báo cáo

- `retrievalMode=HYBRID` và `semanticMatch=true` xác nhận kết quả có điểm từ truy xuất vector. `indexStatus=CURRENT` xác nhận embedding khớp model và nội dung hiện tại.
- Trong preview từ câu tự nhiên, mở `executionReport.stages` và xem `INTENT`, `RETRIEVAL`, `ALLOCATION`. Với draft điền biểu mẫu, `INTENT=USER_PROVIDED` là đúng vì intent đã có cấu trúc. Gemini vẫn được kiểm tra ở retrieval và phân bổ. Phần tối ưu thứ tự chạy bằng thuật toán của backend.
- `metadata.routeSource=MAPBOX_DRIVING` xác nhận ma trận di chuyển lấy từ Mapbox. `weather.provider=open-meteo` là dự báo tại tọa độ điểm xuất phát. Ngày mẫu nằm trong vài ngày tới để phù hợp cửa sổ dự báo.
- Nếu assertion về provider thất bại, xem `fallbackReason`, `routeFallbackReason`, `issues` và lý do trong `executionReport.stages`. HTTP `200` chỉ cho biết API đã trả response hợp lệ. Kết quả vẫn có thể là fallback hoặc yêu cầu bổ sung thông tin.
