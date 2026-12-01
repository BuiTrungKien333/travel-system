# Trip CRUD — vertical slice đầu tiên

Tài liệu ghi lại mốc MVP ngày 02/11/2026, tập trung vào tạo chuyến đi, xem danh sách và xem chi tiết. Xem [Trip & Trip Place API](./TRIP_PLACE_API.md) để tra các endpoint bổ sung sau mốc này.

- `POST /api/v1/trips`: owner từ JWT; validate DTO/date/reference; insert Trip với unique request key và ON CONFLICT; tạo itinerary/ngày/pool trong cùng transaction. Replay cùng key/body trả200; mới trả201; khác payload trả TRIP_004/409.
- `GET /api/v1/trips`: page0,size20,max100; optional mode/q, sort whitelist, stable ID tie-break; count/page cùng read snapshot.
- `GET /api/v1/trips/{id}`: metadata + ngày. Không tồn tại/deleted/owner khác cùng TRIP_001/404.
- Status lưu PLANNING, mode theo ngày tại Asia/Ho_Chi_Minh; không cron, không provider call và không thay thuật toán planning.
- Service đặt transaction; JdbcTemplate repository dùng PostgreSQL ON CONFLICT để concurrent replay không làm transaction bị rollback-only do bắt unique exception. Read projections không load JPA graph để đếm.
- Flyway V10 thêm metadata/version/create key/hash, trip_days và backfill range hợp lệ. Trip entity tương thích schema mới; BaseEntity không đổi.
- Preferences mới ghi JSON array; legacy free-text không được tự chuyển thành [] gây mất dữ liệu. Cần audit/backfill riêng nếu DB hiện hữu có dữ liệu không theo contract.
- Date CHECK NOT VALID áp dụng write mới; chưa tuyên bố toàn bộ dữ liệu legacy đã sạch.
- Errors theo envelope hiện tại; AppException bổ sung field errors optional để cross-field validation có tên field và không phá callers cũ.
- Chưa PATCH/delete/date-change-preview/destinations; không public resource mới, không thêm dependency.

## Kiểm tra

Mở Docker Desktop rồi chạy bộ test chuyến đi từ thư mục gốc của repo:

```powershell
Push-Location ./backend
try {
    ./mvnw.cmd '-Dtest=TripCrudIntegrationTest' test
} finally {
    Pop-Location
}
```

Docker cần chạy để PostgreSQL17 Testcontainers tự tạo DB cô lập, không dùng DB dev/production. Test integration đi qua JWT/login thật; SMTP là boundary được mock. Có test concurrent create và child-write rollback, không sleep để đồng bộ race.

### Kiểm tra thủ công API tạo chuyến

Đăng nhập bằng tài khoản demo và gửi access token trong header `Authorization`. Lấy một request tạo chuyến hợp lệ từ bộ Postman rồi ghi lại `clientRequestId` trước khi gửi.

| Bước | Thao tác | Kết quả mong đợi |
| :--- | :--- | :--- |
| 1 | Gửi request với `clientRequestId` mới. | HTTP `201`, có ID chuyến đi trong phản hồi. |
| 2 | Gửi lại cùng request và cùng `clientRequestId`. | HTTP `200`, trả về chuyến đi có cùng ID. |
| 3 | Thay đổi tên chuyến và gửi lại với `clientRequestId` cũ. | HTTP `409` với mã `TRIP_004`. |
| 4 | Đọc danh sách và xem chi tiết theo ID thu được ở bước 1. | Chuyến đi xuất hiện một lần và giữ tên ở lần tạo đầu. |

Nếu kiểm tra với tài khoản thứ hai, đăng nhập lại rồi gọi endpoint chi tiết với ID đó. Kỳ vọng HTTP `404` với mã `TRIP_001`.

Mobile bật EXPO_PUBLIC_UI_PREVIEW=false và EXPO_PUBLIC_API_URL theo thiết bị; env không có secret. Web token hiện chỉ ở memory nên full reload có thể cần login lại; dữ liệu chuyến trong DB không mất.

Đặc tả và OpenAPI trong repo mobile: `docs/TRIP-CRUD-CONTRACT.md`, `docs/api/trip-crud.openapi.json`. Hướng dẫn thử: `docs/TRIP-API-INTEGRATION.md`. Runtime chỉ3 operations nêu trên, không phải toàn bộ7 operations trong hợp đồng đích.
