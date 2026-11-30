# WeGo — Hệ thống lập kế hoạch và quản lý hành trình du lịch

WeGo hỗ trợ lập lịch du lịch cá nhân, quản lý địa điểm, tối ưu thứ tự tham quan, xem bản đồ và thời tiết, đánh dấu đã ghé, lưu ảnh và nhật ký. AI hỗ trợ phân tích nhu cầu, tạo bản nháp và thẩm định lịch trình; người dùng xác nhận trước khi áp dụng đề xuất.

Đặc tả nghiệp vụ lấy từ [Google Docs — tab “Tài liệu hệ thống final v1”](https://docs.google.com/document/d/1tyk_VvgyHW2DCSN-znmA-c5LkQ5NK3sl8K5HjOrkFR0/edit?tab=t.5hlnh2ykwwrz). Bản tổng hợp yêu cầu, quy tắc nghiệp vụ và các điểm khác với mã nguồn nằm trong [docs/DAC_TA_HE_THONG.md](docs/DAC_TA_HE_THONG.md).

## 1. Thành phần và công nghệ

| Thành phần | Công nghệ / vai trò |
| --- | --- |
| `backend/` | Java 21, Spring Boot 4.1.0, Maven Wrapper, Spring Security/JWT, JPA, Flyway, Springdoc |
| PostgreSQL | PostgreSQL 17, pgvector 0.8.2, extension `unaccent`; lưu nghiệp vụ và vector 768 chiều |
| `frontend-web/` | Web du khách: Next.js 15, React 19, TypeScript, Tailwind CSS |
| `frontend-web/admin/` | WeGo Admin độc lập: Next.js 15.5, React 19.2; BFF và cookie HttpOnly |
| MongoDB | MongoDB 8.0 tùy chọn; nhận telemetry AI từ PostgreSQL outbox |
| Dịch vụ ngoài | Gemini, Mapbox, Geoapify, Open-Meteo, Cloudinary, SMTP |

Tài liệu nguồn mô tả thêm ứng dụng React Native/Expo. **Checkout này không có mã nguồn mobile**; hướng dẫn dưới đây chạy backend, web du khách và Admin đang có trong repository. Docker Compose hiện chỉ chạy cơ sở dữ liệu; các ứng dụng chạy bằng Maven/Node.js trên máy.

## 2. Yêu cầu môi trường

- Git, JDK **21**, Docker Engine/Docker Desktop có Docker Compose v2 và đang chạy.
- Node.js **22** và npm, theo cấu hình CI của dự án.
- PowerShell để dùng các script có sẵn trên Windows. Maven được tải qua Wrapper, không cần cài Maven riêng.
- Kết nối mạng cho lần tải dependency/image đầu tiên và khi gọi các dịch vụ ngoài.

Kiểm tra:

```powershell
java -version
node --version
npm --version
docker version
docker compose version
```

## 3. Lấy mã nguồn và cấu hình

```powershell
git clone https://github.com/BuiTrungKien333/travel-system.git
cd travel-system

# Chỉ tạo các file này khi chưa có; giữ cấu hình local nếu đã tồn tại.
if (!(Test-Path .env)) { Copy-Item .env.example .env }
if (!(Test-Path backend/.env)) { Copy-Item backend/.env.example backend/.env }
if (!(Test-Path frontend-web/.env.local)) {
    Copy-Item frontend-web/.env.example frontend-web/.env.local
}
if (!(Test-Path frontend-web/admin/.env.local)) {
    Copy-Item frontend-web/admin/.env.example frontend-web/admin/.env.local
}
```

Các bước sau dùng PostgreSQL `travel_db`, user `postgres`, cổng `5432`, backend `18081`, web `3000`, Admin `3001`. Nếu đổi tên database/user/cổng, thay đồng bộ trong cấu hình và các lệnh ví dụ.

### 3.1. `.env` ở thư mục gốc

Giữ các biến PostgreSQL từ `.env.example`. Để chạy cơ bản trước, đặt:

```dotenv
POSTGRES_USER=postgres
POSTGRES_PASSWORD=123456
POSTGRES_DB=travel_db
POSTGRES_PORT=5432
MONGODB_ENABLED=false
GEMINI_API_KEY=
```

Sinh **hai khóa khác nhau**, chạy lệnh này hai lần và điền kết quả vào `JWT_SECRET_KEY`, `JWT_REFRESH_KEY` trong `.env`:

```powershell
node -e "console.log(require('node:crypto').randomBytes(32).toString('base64'))"
```

### 3.2. `backend/.env`

Đặt `SERVER_PORT=18081`, `OPENAPI_DEV_URL=http://localhost:18081` và các biến PostgreSQL giống `.env` gốc. Thay hai khóa JWT mẫu bằng **cùng cặp khóa vừa sinh**. Để trống các giá trị Cloudinary dạng `your_*` khi chưa cấu hình dịch vụ, giữ `AUTH_EMAIL_ENABLED=false`, `GOOGLE_AUTH_ENABLED=false`.

`Start-Dev.ps1` đọc `.env` gốc trước rồi `backend/.env`; giá trị ở backend ghi đè giá trị trùng tên. Profile `dev` cũng nhập các file này. Không để khóa Gemini hoặc cấu hình DB cũ trong `backend/.env` ghi đè cấu hình mới.

### 3.3. Frontend

Trong `frontend-web/.env.local`, đặt URL khớp backend:

```dotenv
NEXT_PUBLIC_API_BASE_URL=http://localhost:18081/api/v1
NEXT_PUBLIC_MAPBOX_ACCESS_TOKEN=
```

Điền token Mapbox công khai nếu cần hiển thị bản đồ. Các biến Google Maps/Places trong file mẫu chỉ cần cho thành phần giao diện sử dụng chúng.

Trong `frontend-web/admin/.env.local`:

```dotenv
BACKEND_URL=http://127.0.0.1:18081
ADMIN_ORIGIN=http://localhost:3001
```

`BACKEND_URL` không có `/api/v1`. `ADMIN_ORIGIN` phải khớp địa chỉ mở trên trình duyệt, không gồm `/admin`. Các biến này chỉ dùng phía server.

## 4. Khởi động dự án

### 4.1. Terminal 1 — PostgreSQL và backend

Từ thư mục gốc:

```powershell
.\scripts\Start-Dev.ps1 -WebUrl http://localhost:3000
```

Script build image PostgreSQL có pgvector, chờ database sẵn sàng rồi chạy backend với profile `dev`, cổng `18081`. MongoDB chỉ được khởi động khi `MONGODB_ENABLED=true`. Tham số `-WebUrl` cấu hình CORS và các URL email cho web đang dùng.

Lần chạy đầu, **Flyway tự tạo bảng và dữ liệu được khai báo trong migration** từ `db/migration` và `db/rag`. Hibernate chỉ kiểm tra schema (`ddl-auto: validate`). Không import `schema.sql` trước bước này.

Kiểm tra ở terminal khác:

```powershell
Invoke-RestMethod http://localhost:18081/api/v1/health
```

Kết quả có `data.status = UP`. Endpoint này kiểm tra tiến trình HTTP; xem thêm log khởi động/Flyway để xác nhận database. Mở [Swagger UI](http://localhost:18081/swagger-ui.html), hoặc [OpenAPI JSON](http://localhost:18081/v3/api-docs).

Có thể tạm chạy với `-WithoutAi`, hoặc đổi cổng bằng `-Port 18082`; khi đổi cổng phải sửa URL của hai frontend.

### 4.2. Terminal 2 — web du khách

```powershell
cd frontend-web
npm ci
npm run dev
```

Mở [http://localhost:3000](http://localhost:3000). Đường dẫn đăng nhập: `/auth/login`. Khởi động lại Next.js sau khi thay `.env.local`.

### 4.3. Terminal 3 — WeGo Admin

Từ thư mục gốc dự án:

```powershell
cd frontend-web/admin
npm ci
npm run dev
```

Mở [http://localhost:3001/admin/login](http://localhost:3001/admin/login). Cần tài khoản ADMIN đã xác minh email trên backend này; xem mục tiếp theo.

### 4.4. Chạy thủ công hoặc trên Linux/macOS

Từ thư mục gốc sau khi chuẩn bị `.env`:

```sh
docker compose up -d --build --wait postgres
cd backend
./mvnw spring-boot:run -Dspring-boot.run.profiles=dev
```

Trên Windows dùng `.\mvnw.cmd` thay `./mvnw`. Profile `dev` đọc `.env` gốc và `backend/.env`. Nếu dùng email trên web cổng 3000, đặt `AUTH_VERIFY_EMAIL_URL`, `AUTH_RESET_PASSWORD_URL`, `GOOGLE_LINK_URL` tương ứng với web này trong `backend/.env`.

## 5. Tài khoản thử và dữ liệu demo

**Các tài khoản `admin@travel.com`, `user@travel.com`, `guest@travel.com` với mật khẩu mặc định trong V3 đã bị V6 vô hiệu hóa.** Không dùng chúng để đăng nhập.

Để thử local không cần SMTP, sau khi Flyway chạy xong, chủ động nạp bộ demo bằng các lệnh từ thư mục gốc:

```powershell
docker cp backend/src/main/resources/db/demo/seed_local_demo.sql travel-postgres:/tmp/seed_local_demo.sql
docker exec travel-postgres psql -X -U postgres -d travel_db --single-transaction -v ON_ERROR_STOP=1 -f /tmp/seed_local_demo.sql
```

Script cung cấp 50 tài khoản USER cùng chuyến đi/kỷ niệm minh họa. Tài khoản chính: **`demo.local@example.com` / `DemoTravel!2026`**. Dữ liệu và ảnh chỉ phục vụ trình diễn. Script không chạy tự động khi backend khởi động.

Để có tài khoản Admin trên **database local thử nghiệm**, có thể dùng tài khoản demo số 50 sau khi nạp seed, giữ tài khoản chính làm USER:

```powershell
docker exec travel-postgres psql -X -U postgres -d travel_db -v ON_ERROR_STOP=1 -c "UPDATE users SET role = 'ADMIN', session_version = session_version + 1, updated_at = now() WHERE email = 'demo.user50@example.com' AND role = 'USER' AND email_verified_at IS NOT NULL AND deleted_at IS NULL;"
```

Lệnh phải trả `UPDATE 1`. Đăng nhập Admin bằng **`demo.user50@example.com` / `DemoTravel!2026`**. Bước này chỉ chuẩn bị tài khoản demo local; tài khoản thực tế được cấp quyền qua quy trình quản trị.

Đăng ký mới, xác thực email và quên mật khẩu yêu cầu bật SMTP. Khi `AUTH_EMAIL_ENABLED=false`, đăng ký mới trả lỗi dịch vụ email; đăng nhập bằng tài khoản đã xác minh vẫn dùng được.

## 6. Cấu hình các tích hợp

| Tính năng | Cấu hình cần có trong môi trường backend |
| --- | --- |
| AI/RAG | `GEMINI_API_KEY`; kiểm tra `RAG_INTENT_MODEL`, `RAG_EMBEDDING_MODEL`, `GEMINI_MODEL` phù hợp quyền truy cập của khóa |
| Tuyến lịch trình / tối ưu dùng Mapbox | `MAPBOX_ACCESS_TOKEN`; `MAPBOX_GEOCODING_ENABLED=true` nếu dùng geocoding Mapbox |
| Geocoding / dẫn đường Geoapify | `GEOAPIFY_API_KEY`; dẫn đường còn cần `NAVIGATION_ENABLED=true`, `NAVIGATION_FREE_PLAN_CONFIRMED=true` theo cấu hình module |
| Thời tiết | Mặc định `WEATHER_PROVIDER=open-meteo`, không cần khóa |
| Upload ảnh | `CLOUDINARY_CLOUD_NAME`, `CLOUDINARY_API_KEY`, `CLOUDINARY_API_SECRET` |
| Email | `AUTH_EMAIL_ENABLED=true`, `AUTH_EMAIL_FROM`, `MAIL_HOST`, `MAIL_PORT`, `MAIL_USERNAME`, `MAIL_PASSWORD` và tùy chọn TLS phù hợp |
| Google Sign-In | `GOOGLE_AUTH_ENABLED=true`, `GOOGLE_WEB_CLIENT_ID` và cấu hình client tương ứng |

Khóa backend không được đưa vào biến `NEXT_PUBLIC_*`. `.env` và `.env.local` không được commit. Các giá trị mặc định trong ví dụ chỉ dành cho local.

RAG cần địa điểm đã duyệt và embedding hợp lệ. Sau khi cấu hình Gemini, dùng Admin để lập chỉ mục hoặc gọi `POST /api/v1/admin/planning/retrieval/index` với quyền Admin phù hợp. Thao tác này gọi dịch vụ embedding và có thể phát sinh phí. Thiếu khóa/dữ liệu chỉ mục có thể làm luồng AI bị giới hạn, dùng dự phòng hoặc báo chưa khả dụng tùy API.

Để chạy demo AI tách biệt, xem [RAG_DEMO_RUNBOOK.md](docs/RAG_DEMO_RUNBOOK.md), [RAG_DEV_RUNBOOK.md](docs/RAG_DEV_RUNBOOK.md). Không dùng profile `rag-demo` thay cấu hình `dev` mà chưa chuẩn bị môi trường riêng.

### MongoDB telemetry (tùy chọn)

Trong `.env` gốc, đặt `MONGODB_ENABLED=true`; thay mật khẩu mẫu của `MONGO_ROOT_PASSWORD`, `MONGO_APP_PASSWORD`, cập nhật `MONGODB_URI` theo user ứng dụng, database và `authSource`. Nếu mật khẩu có ký tự đặc biệt, URI phải mã hóa phần credential. Kiểm tra `backend/.env` không ghi đè các biến này.

```powershell
docker compose up -d --wait mongodb
```

Khởi động lại backend. Cổng host mặc định là `27018`, database `wego_telemetry`. `ai_execution_outbox` vẫn nằm trong PostgreSQL; tác vụ nền chuyển sự kiện sang MongoDB khi bật telemetry. Chi tiết retention và xử lý tồn đọng: [MONGODB_AI_TELEMETRY.md](docs/MONGODB_AI_TELEMETRY.md).

## 7. Cơ sở dữ liệu và `schema.sql`

| Nguồn | Cách dùng |
| --- | --- |
| `backend/src/main/resources/db/migration/` | Migration chính thức V1–V27; Flyway quản lý thứ tự, checksum và lịch sử |
| `backend/src/main/resources/db/rag/` | Migration lặp lại cho `vector`, `unaccent`, `place_embeddings` và danh mục RAG demo trong profile `dev` |
| [schema.sql](schema.sql) | Snapshot DDL sau migration, gồm **27 bảng nghiệp vụ**, sequence, constraint, index, function và trigger outbox |
| `backend/src/main/resources/db/demo/` | Seed demo chạy chủ động trên database local |

`schema.sql` được xuất từ PostgreSQL 17 + pgvector 0.8.2 sau khi Flyway chạy trên database rỗng. File không chứa dữ liệu, tài khoản, role-permission seed hay `flyway_schema_history`; không tạo database và không nâng cấp database cũ.

**Khi chạy dự án, dùng Flyway trên database rỗng.** Không import snapshot vào database mà backend sắp migrate: Flyway sẽ thấy schema có bảng nhưng thiếu lịch sử. Không dùng `baseline`/`repair` để bỏ qua lỗi khi chưa đối chiếu schema và lịch sử.

Để đọc ERD hoặc thử import DDL, tạo một database riêng chưa tồn tại, khác `travel_db`:

```powershell
docker exec travel-postgres psql -X -U postgres -d postgres -v ON_ERROR_STOP=1 -c "CREATE DATABASE travel_schema_review;"
docker cp schema.sql travel-postgres:/tmp/travel-schema.sql
docker exec travel-postgres psql -X -U postgres -d travel_schema_review --single-transaction -v ON_ERROR_STOP=1 -f /tmp/travel-schema.sql
```

Database này chỉ phục vụ kiểm tra cấu trúc, chưa có dữ liệu để chạy ứng dụng. MongoDB được cấu hình riêng, không thuộc `schema.sql`.

Khi bổ sung migration, tạo lại snapshot từ **database kiểm chứng rỗng** đã migrate đầy đủ; dùng `pg_dump --schema-only --no-owner --no-privileges --exclude-table=public.flyway_schema_history`, rồi giữ phần chú thích về nguồn/phạm vi của file. Không xuất schema từ database có thay đổi thủ công chưa được quản lý bằng migration.

## 8. Build và kiểm tra

Backend, từ thư mục `backend/`:

```powershell
.\mvnw.cmd -B -ntp verify
.\mvnw.cmd package -DskipTests
java -jar target/travel-backend-0.0.1-SNAPSHOT.jar --spring.profiles.active=dev
```

`verify` chạy kiểm thử, gồm các ca Testcontainers cần Docker. `-DskipTests` chỉ đóng gói nhanh. Có thể chạy JAR đã build từ thư mục gốc bằng `.\scripts\Start-Dev.ps1 -UsePackagedJar -WebUrl http://localhost:3000`.

Web du khách, từ `frontend-web/`:

```powershell
npm run type-check
npm run test:auth
npm run test:api
npm run build
npm start
```

Admin, từ `frontend-web/admin/`:

```powershell
npm run type-check
npm run lint
npm test
npm run build
npm start
```

Các lệnh trên là hướng dẫn chạy kiểm tra, không phải tuyên bố toàn bộ kiểm thử đã đạt trên mọi máy. Bản build local vẫn kết nối backend đã cấu hình. Profile `prod` sử dụng `DATABASE_URL` (JDBC URL), `DATABASE_USERNAME`, `DATABASE_PASSWORD`; xem `application-prod.yaml`. Nếu cần các thành phần lập kế hoạch AI ngoài `dev`, đối chiếu thêm profile `planning-ai`.

## 9. Dừng dịch vụ và xử lý lỗi thường gặp

Dùng `Ctrl+C` trong từng terminal ứng dụng. Dừng hạ tầng từ thư mục gốc:

```powershell
docker compose down
```

Lệnh giữ volume database. Không thêm `-v` nếu muốn giữ dữ liệu local.

| Hiện tượng | Kiểm tra / cách xử lý |
| --- | --- |
| Không kết nối Docker | Mở Docker Desktop, chờ Engine sẵn sàng rồi chạy lại |
| Cổng `5432` hoặc `18081` đã dùng | Đổi `POSTGRES_PORT` đồng bộ ở hai `.env`; dùng `Start-Dev.ps1 -Port ...` và sửa URL frontend |
| `extension vector is not available` | Chạy PostgreSQL từ image build bằng `docker/postgres/Dockerfile`; image PostgreSQL thường chưa có pgvector |
| Sai mật khẩu database sau khi sửa `.env` | Biến khởi tạo PostgreSQL chỉ áp dụng lúc volume rỗng; đối chiếu credential hiện có, không xóa volume để thử |
| Thiếu/không hợp lệ khóa JWT | Điền hai khóa đủ 256 bit; kiểm tra `backend/.env` có ghi đè `.env` gốc không |
| Web gọi nhầm backend 8080 / lỗi CORS | Sửa `NEXT_PUBLIC_API_BASE_URL`, restart Next.js; chạy backend với `-WebUrl` đúng origin |
| Admin không đăng nhập / lỗi Origin | Kiểm tra `BACKEND_URL`, `ADMIN_ORIGIN`, vai trò ADMIN, email đã xác minh và trạng thái khóa tài khoản |
| Đăng ký báo dịch vụ email chưa sẵn sàng | Bật/cấu hình SMTP, hoặc dùng seed local để thử các chức năng khác |
| AI, bản đồ hoặc upload ảnh lỗi | Kiểm tra khóa nhà cung cấp, model, dữ liệu chỉ mục và log backend; các tích hợp có cấu hình riêng |
| Flyway báo checksum hoặc schema không rỗng | Đối chiếu lịch sử migration; không sửa migration đã chạy, không bật `ddl-auto: update` để né lỗi |

Log backend mặc định: `backend/logs/travel-backend.log` khi chạy từ thư mục `backend/`. Xem trạng thái database bằng `docker compose ps`, log PostgreSQL bằng `docker compose logs postgres`.

## 10. Tài liệu liên quan

- [Đặc tả hệ thống và đối chiếu mã nguồn](docs/DAC_TA_HE_THONG.md).
- [Phân quyền](docs/AUTHORIZATION.md), [API lịch trình](docs/ITINERARY_API.md), [API địa điểm chuyến đi](docs/TRIP_PLACE_API.md).
- [Bản đồ và thời tiết](docs/MAPS_WEATHER_INTEGRATION.md), [tích hợp AI cho chuyến đi](docs/TRIP_AI_PLANNING_INTEGRATION.md).
- [Hướng dẫn web du khách](frontend-web/README.md), [hướng dẫn Admin](frontend-web/admin/README.md).
