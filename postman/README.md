# Chạy bộ test WeGo trong Postman

1. Chạy backend dev tại `http://localhost:18081`. Trên database dev, có thể dùng `./scripts/Prepare-WeGo-Demo.ps1` để chuẩn bị tài khoản và chuyến đi mẫu sau khi Flyway chạy xong. Script mặc định nhắm tới container `travel-postgres`, database `travel_db`. Backend cần kết nối đúng database đã seed.
2. Trong Postman Desktop, mở **WeGo — Test tất cả API (Local)**. Nếu chưa thấy, import `WeGo.Run-All.postman_collection.json` ngay trong thư mục này.
3. Chọn **No Environment**. Trong **Settings → General**, đặt **Working directory** là thư mục `postman` của repo để request upload đọc được `fixtures/journal-sample.png`. Nếu Postman vẫn báo thiếu file, chọn file này trong **Body** của request **Upload ảnh PNG lên Cloudinary**.
4. Chọn **Run collection → Run manually → Run WeGo**. Giữ **1 iteration** và thứ tự mặc định. Test của từng request nằm trong **Scripts → Post-response**. Runner hiển thị kết quả pass/fail.

Mỗi request hiển thị URL đầy đủ với `http://localhost:18081` và JSON mẫu trong **Body**. Nếu backend trả `401` ở bước đăng nhập, kiểm tra lại database đã seed hoặc sửa email và mật khẩu trực tiếp trong các request đăng nhập. Khi chạy theo thứ tự, **Scripts → Pre-request** gắn token, ID, version và ngày thực tế từ các bước trước vào request. Giá trị mẫu giúp đọc cấu trúc request. Với các bước phụ thuộc dữ liệu vừa tạo, hãy chạy từ đầu nhóm. Dùng **00 — Smoke test** để kiểm tra backend ngay cả khi chưa có tài khoản.

Bộ test có cả luồng thành công, dữ liệu không hợp lệ và quyền truy cập. Kịch bản chỉ kiểm tra phân quyền với Guest chưa xác nhận được luồng thành công của endpoint tương ứng.

- Nhóm bản đồ, GPS, upload ảnh và AI telemetry cần các tích hợp backend tương ứng. Nhóm upload/telemetry cần Cloudinary, MongoDB và `AI_TELEMETRY_PUBLISH_ENABLED=true`.
- Bật `runLiveRag=true` trong **Variables** để chạy nhóm Gemini live. Xem [RAG-Live.md](RAG-Live.md) để cấu hình provider và dữ liệu catalog.
- Bật `g03RunProviderChecks=true` để chạy health check chủ động và cập nhật index. Hai thao tác này mặc định được bỏ qua.
- Chạy trên database dev. Một số kịch bản tạo bản ghi và dọn ở cuối nhóm. Nếu dừng giữa chừng, dữ liệu test có thể vẫn còn.

Có thể chạy riêng smoke test từ thư mục gốc của repo bằng Postman CLI:

```powershell
postman collection run postman/WeGo.Run-All.postman_collection.json -i '00 — Smoke test' --working-dir postman --no-report-events
```
