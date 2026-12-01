<div align="center">

# 🧭 WeGo

### Nền tảng Lập kế hoạch Du lịch, Tối ưu Lộ trình & Quản lý Hành trình tích hợp AI

**Lên kế hoạch du lịch thông minh tại Việt Nam với tối ưu lộ trình Held–Karp, RAG kết hợp trên catalog đã duyệt, dự báo thời tiết theo giờ, dẫn đường GPS trực tiếp và nhật ký hành trình bền vững.**

[![Java](https://img.shields.io/badge/Java-21-ED8B00?style=flat-square&logo=openjdk&logoColor=white)](https://openjdk.org/)
[![Spring Boot](https://img.shields.io/badge/Spring%20Boot-4.1.0-6DB33F?style=flat-square&logo=springboot&logoColor=white)](https://spring.io/projects/spring-boot)
[![PostgreSQL](https://img.shields.io/badge/PostgreSQL-17%20%2B%20pgvector-336791?style=flat-square&logo=postgresql&logoColor=white)](https://www.postgresql.org/)
[![Next.js](https://img.shields.io/badge/WeGo%20Admin-Next.js-000000?style=flat-square&logo=nextdotjs&logoColor=white)](https://nextjs.org/)
[![Expo](https://img.shields.io/badge/Mobile-Expo%20SDK%2057-000020?style=flat-square&logo=expo&logoColor=white)](https://github.com/BuiTrungKien333/travel-mobile-ui)
[![Backend Tests](https://img.shields.io/badge/Backend%20Tests-629%20Passing-21B5C3?style=flat-square&logo=junit5&logoColor=white)](#-kiểm-thử--chất-lượng)

[English](./README.md) · **Tiếng Việt**

[Chạy nhanh](#-chạy-nhanh) · [Hình ảnh sản phẩm](#-hình-ảnh-sản-phẩm) · [Điểm nhấn kỹ thuật](#-điểm-nhấn-kỹ-thuật) · [Kiến trúc hệ thống](#-kiến-trúc-hệ-thống) · [Bộ Postman](./postman) · [Repo Mobile](https://github.com/BuiTrungKien333/travel-mobile-ui)

</div>

---

## 🚀 Chạy nhanh

### Yêu cầu môi trường
- **Windows:** Git, **Java 21**, **PowerShell 7** và **Docker Desktop** đang chạy.
- **Node.js** (chỉ cần khi khởi chạy giao diện Expo Web / Mobile hoặc Next.js Admin).

### 1. Clone repo, sinh khóa bí mật local và chạy Backend
Chạy trong PowerShell tại thư mục làm việc:

```powershell
git clone https://github.com/BuiTrungKien333/travel-system.git
cd travel-system

.\scripts\Start-Dev.ps1 -WithoutAi
```

> **Mẹo:** Để bật đầy đủ AI RAG & Copilot với Gemini thật, cấu hình `GEMINI_API_KEY` trong `.env` và chạy không có cờ `-WithoutAi`. Xem thêm hướng dẫn chạy RAG thực tế tại [postman/RAG-Live.md](./postman/RAG-Live.md).

Script tự tạo `.env` và sinh khóa JWT ở lần chạy đầu. PostgreSQL dùng cấu hình local mặc định. MongoDB telemetry có thể bật khi cần. [Cấu hình tùy chọn](./.env.example)

### 2. Nạp dữ liệu demo
Khi [Health Check](http://localhost:18081/actuator/health) trả về `UP`, giữ terminal backend mở và chạy lệnh sau ở terminal thứ hai tại thư mục gốc của repo:

```powershell
.\scripts\Prepare-WeGo-Demo.ps1
```

### 3. Khám phá API & các ứng dụng giao diện
- **Swagger UI:** Mở [http://localhost:18081/swagger-ui/index.html](http://localhost:18081/swagger-ui/index.html) và đăng nhập qua `POST /api/v1/auth/login` bằng **`wego@travel.com`** / **`12345678`** (xem [docs/DEMO_DATA.md](./docs/DEMO_DATA.md)). Dán `data.accessToken` vào **Authorize**, rồi gọi `GET /api/v1/trips`. Xem thêm [OpenAPI JSON](http://localhost:18081/v3/api-docs).
- **Bộ Postman / Bruno:** Import trực tiếp từ thư mục [`./postman`](./postman):
  - `WeGo.postman_collection.json` — API quản lý chuyến đi, lịch trình & nhật ký
  - `WeGo.TSP.postman_collection.json` — Luồng tối ưu lộ trình Held–Karp
  - `WeGo.RAG-live.postman_collection.json` — Luồng lập chỉ mục & truy xuất AI RAG trực tiếp
- **WeGo Admin Console:** Mở [trang đăng nhập](http://localhost:3001/admin/login) sau khi chạy [ứng dụng Admin](./frontend-web/admin/README.md). Tài khoản demo local là `admin@travel.com` / `12345678`.
- **Ứng dụng Mobile / Expo Web:** Chạy tại [http://localhost:8082](http://localhost:8082) bằng `npm run web` trong [BuiTrungKien333/travel-mobile-ui](https://github.com/BuiTrungKien333/travel-mobile-ui).

---

## 📸 Hình ảnh sản phẩm

### Ứng dụng Mobile (Expo / React Native)

|                               Nhập yêu cầu AI Lập lịch                               |                   Xem trước bản nháp AI & Lộ trình Mapbox                   |                           Dẫn đường GPS trực tiếp                            |
|:------------------------------------------------------------------------------------:|:---------------------------------------------------------------------------:|:----------------------------------------------------------------------------:|
| <img src="./screenshot/nhapyeucau.png" alt="Nhập yêu cầu AI Lập lịch" width="240" /> | <img src="./screenshot/goiy.jpg" alt="Xem trước bản nháp AI" width="240" /> | <img src="./screenshot/gps.jpg" alt="Dẫn đường GPS trực tiếp" width="240" /> |

### Cổng quản trị WeGo Admin (Next.js)

|                          Dashboard Tổng quan vận hành                           | Kho tri thức AI RAG, Telemetry & Trạng thái tích hợp |
|:-------------------------------------------------------------------------------:| :---: |
| <img src="./screenshot/dashboard.png" alt="Dashboard WeGo Admin" width="420" /> | <img src="./screenshot/dashboard2.png" alt="Kho tri thức AI RAG và Telemetry" width="420" /> |

---

## ⚡ Điểm nhấn kỹ thuật

WeGo vượt xa mô hình CRUD thông thường nhờ triển khai các thuật toán tối ưu, cơ chế truy xuất AI chịu lỗi và các mẫu thiết kế đảm bảo tính nhất quán dữ liệu:

| Lĩnh vực | Hiện thực kỹ thuật |
| :--- | :--- |
| **🗺️ Tối ưu lộ trình chính xác (`Held–Karp DP`)** | Giải bài toán thứ tự ghé trong ngày với độ phức tạp $O(n^2 \cdot 2^n)$ (tối đa 16 điểm) trên ma trận thời gian đường bộ thực tế từ **Mapbox Matrix API**. Cố định chuỗi điểm đã check-in và chỉ đề xuất thứ tự mới khi cả thời gian lẫn quãng đường không tăng. |
| **🤖 RAG kết hợp trên catalog đã duyệt** | Kết hợp PostgreSQL 17 Full-Text Search (`unaccent` + `websearch_to_tsquery`) với `pgvector` cosine (`768` chiều từ Gemini Embeddings), hợp nhất bằng **Reciprocal Rank Fusion ($k=60$)**. Kiểm tra mã băm `SHA-256` `content_hash` để loại bỏ embedding lỗi thời và tự động hạ cấp về tìm kiếm từ khóa khi Gemini gặp sự cố. |
| **🛡️ Bộ quy tắc kiểm tra lịch & AI Copilot** | Đánh giá lịch trình một ngày và nhiều ngày theo giờ mở cửa, thời tiết nguy hiểm (**Open-Meteo**), thời gian chuyển chặng và khoảng nghỉ 6 giờ giữa hai ngày, kèm gợi ý điều chỉnh theo ngữ cảnh (có phương án dự phòng theo quy tắc). |
| **🔒 Đồng thời & Độ tin cậy dữ liệu** | Áp dụng **Optimistic Locking** (`version` + mốc thời gian lịch trình) khi cập nhật chuyến đi, **Transactional Outbox** đồng bộ AI telemetry sang MongoDB, hoàn thành chuyến đi lũy đẳng (idempotent), chống trùng ảnh bằng `upload_hash` và biên lai xóa Cloudinary bền vững (`media_deletions`) có retry. |
| **🧪 Kiểm thử tự động toàn diện** | Đạt **629/629** ca Backend (JUnit + Spring Boot Test + Testcontainers PostgreSQL/pgvector), **590+** ca Mobile, **17/17** ca Admin unit test cùng kiểm thử trình duyệt Playwright E2E. |

---

## 🏗️ Kiến trúc hệ thống

WeGo được thiết kế theo mô hình **modular layered monolith** trên Spring Boot 4.1 (Java 21), cung cấp REST API cho hai ứng dụng giao diện độc lập: **Expo Mobile/Web** dành cho du khách và cổng quản trị **Next.js WeGo Admin** (kiến trúc BFF). **PostgreSQL 17 + `pgvector`** là nguồn dữ liệu giao dịch duy nhất (chuyến đi, lịch trình, danh mục địa điểm đã duyệt, vector 768 chiều, sự kiện outbox), trong khi **MongoDB** lưu bản sao nhật ký vận hành AI được đồng bộ bất đồng bộ qua **Transactional Outbox**.

![Kiến trúc tổng thể hệ thống WeGo](./diagram/kientruchethong-wego.png)

### Các quyết định kiến trúc cốt lõi

| Quyết định kiến trúc | Lý do & Giá trị kỹ thuật |
| :--- | :--- |
| **Lưu trữ hợp nhất trên PostgreSQL 17 + `pgvector`** | Giữ trạng thái kiểm duyệt danh mục (`approved`, `archived_at`), Full-Text Search và tìm kiếm vector trong cùng một CSDL ACID — loại bỏ hoàn toàn độ lệch dữ liệu khi địa điểm thay đổi. |
| **Transactional Outbox → MongoDB** | Tách việc ghi nhật ký AI telemetry khỏi giao dịch lập lịch chính, đảm bảo độ trễ hoặc sự cố MongoDB không bao giờ làm gián đoạn luồng người dùng. |
| **Mô hình BFF cho WeGo Admin** | Next.js Route Handlers lưu JWT trong cookie `HttpOnly` (`SameSite=Strict`), kiểm tra CSRF `Origin` và refresh single-flight, không lộ token ra JavaScript trình duyệt. |
| **Tách lời gọi dịch vụ ngoài khỏi khóa CSDL** | Toàn bộ lời gọi Mapbox, Open-Meteo, Gemini và Cloudinary thực hiện trước giao dịch ghi; thao tác ghi kiểm tra lại `version` thực thể bên trong transaction. |

### Luồng truy xuất AI RAG (Ý định người dùng → Tập địa điểm ứng viên)

Mọi bản nháp lịch trình AI đều được neo chặt vào danh mục địa điểm nội bộ đã duyệt (`approved = true`, `source = 'INTERNAL'`, `archived_at IS NULL`) qua 4 giai đoạn: **Phát hiện xung đột ý định** (`TravelIntentService`) → **Chuẩn hóa từ khóa & mã tỉnh** (`QUERY_WORDS`, `canonicalProvinceName`) → **Tìm kiếm lai song song** (PostgreSQL `unaccent` FTS + `pgvector` cosine 768 chiều kèm kiểm tra `SHA-256` `content_hash` chống embedding cũ) → **Hợp nhất RRF ($k=60$)**, lọc nhãn loại trừ và tự động hạ cấp về Lexical khi cần.

![Luồng AI RAG hệ thống WeGo](./diagram/wego-rag-flow.png)

> 📂 Các sơ đồ chi tiết về phân mô-đun Backend, luồng dữ liệu bất đồng bộ và triển khai Docker được lưu tại [`./diagram`](./diagram).

---

## 🛠️ Công nghệ sử dụng

| Tầng hệ thống | Công nghệ cốt lõi | Vai trò |
| :--- | :--- | :--- |
| **Backend Core** | Java 21, Spring Boot 4.1.0, Spring Security (JWT), Maven, SpringDoc OpenAPI | REST API theo mô-đun, phân quyền RBAC + chủ sở hữu, optimistic locking, tác vụ nền |
| **AI & Tối ưu hóa** | Gemini API (`embedContent` 768d + LLM), Bộ giải Held–Karp DP, Rule Engine | RAG kết hợp trên catalog đã duyệt, phân bổ lịch trình, tối ưu TSP theo ngày, AI Copilot |
| **Dữ liệu & Lưu trữ** | PostgreSQL 17, `pgvector`, Flyway, MongoDB | Dữ liệu nghiệp vụ ACID, tìm kiếm vector, quản lý migration, nhật ký AI telemetry |
| **Cổng quản trị** | Next.js (App Router), TypeScript, Playwright | Web BFF quản trị người dùng, kiểm duyệt địa điểm, lập chỉ mục RAG & theo dõi tích hợp |
| **Ứng dụng Mobile / Web** | React Native 0.86, Expo SDK 57, React 19.2, Expo Router, TanStack Query, Zustand | Ứng dụng đa nền tảng cho du khách ([travel-mobile-ui](https://github.com/BuiTrungKien333/travel-mobile-ui)) |
| **Dịch vụ bên ngoài** | Mapbox Directions & Matrix, Geoapify Navigation, Open-Meteo, Cloudinary | Ma trận thời gian đường bộ, dẫn đường GPS, thời tiết theo giờ, lưu trữ ảnh bền vững |
| **DevOps & Kiểm thử** | Docker Compose, JUnit, Spring Boot Test, Testcontainers, Postman / Bruno | Hạ tầng chạy local đồng nhất, kiểm thử tích hợp PostgreSQL/`pgvector`, bộ sưu tập API |

---

## 🔍 Chi tiết kỹ thuật chuyên sâu

<details>
<summary><b>1. Ma trận Tìm kiếm Lai AI RAG & Cơ chế dự phòng (Graceful Degradation)</b></summary>

| Chế độ (`PlaceSearchResponse.retrievalMode`) | Điều kiện kích hoạt | `fallbackReason` | Hành vi hệ thống |
| :--- | :--- | :--- | :--- |
| `HYBRID` | Cả nhánh Lexical FTS và Semantic `pgvector` đều có kết quả hợp lệ | `null` | Hợp nhất top 40 + 40 ứng viên bằng RRF `1 / (60 + i + 1)` |
| `LEXICAL_ONLY_NO_CURRENT_EMBEDDINGS` | `semantic.isEmpty()` (thiếu vector hoặc lệch `content_hash`) | `NO_CURRENT_EMBEDDINGS` | Trả về kết quả xếp hạng từ PostgreSQL Full-Text Search |
| `LEXICAL_FALLBACK_EMBEDDING_UNAVAILABLE` | `GeminiEmbeddingClient` ném `AppException` / `AiCallFailure` | `failure.reason()` hoặc `EMBEDDING_UNAVAILABLE` | Hạ cấp an toàn về Lexical, duy trì luồng lập lịch liên tục |

</details>

<details>
<summary><b>2. Danh mục cảnh báo của Rule Engine & AI Copilot</b></summary>

| Nhóm quy tắc | Mã cảnh báo | Điều kiện phát hiện |
| :--- | :--- | :--- |
| **Giờ hoạt động** | `CLOSING_TIME_CONFLICT`, `UNVERIFIED_HOURS` | Điểm đến đóng cửa, ngoài khung giờ mở cửa hoặc chưa xác minh lịch |
| **Thời tiết ngoài trời** | `HAZARDOUS_WEATHER`, `ADVERSE_WEATHER` | Dự báo Open-Meteo có thời tiết bất lợi/nguy hiểm tại giờ ghé |
| **Di chuyển & Mật độ** | `TIGHT_TRANSIT_TIME`, `OVERLOADED_SCHEDULE` | Khoảng đệm chuyển chặng quá ngắn hoặc mật độ điểm dừng vượt ngưỡng |
| **Lịch nhiều ngày** | `SCHEDULE_COLLISION`, `INSUFFICIENT_REST_TIME` | Chồng lấn thời gian giữa hai ngày hoặc khoảng nghỉ dưới 6 giờ |

</details>

<details>
<summary><b>3. Hồ sơ cấu hình (Spring Profiles)</b></summary>

| Profile | Mục đích sử dụng |
| :--- | :--- |
| `dev` | Chạy phát triển local với PostgreSQL 17, tích hợp ngoài và đầy đủ API lập lịch AI |
| `planning-ai` | Kích hoạt luồng tạo bản nháp lịch trình AI & Copilot trên môi trường không dùng `dev` |
| `rag-demo` | Môi trường trình diễn lập chỉ mục và truy xuất AI RAG tách biệt (`.\scripts\Start-RagDemo.ps1`) |

</details>

---

## 📁 Cấu trúc thư mục

```text
travel-system/
├── backend/                # Backend Java 21 / Spring Boot 4.1 (modular monolith) + Flyway migrations
├── frontend-web/admin/     # Cổng quản trị Next.js WeGo Admin (BFF: Dashboard, Users, Catalog, RAG)
├── docker/                 # Cấu hình Docker Compose cho PostgreSQL 17 (pgvector) & MongoDB
├── postman/                # Bộ sưu tập Postman & Bruno (Core, TSP, Live AI RAG)
├── diagram/                # Sơ đồ kiến trúc tổng thể, Backend, Outbox bất đồng bộ & luồng AI RAG
├── docs/                   # Tài liệu dữ liệu demo local & vận hành MongoDB AI telemetry
├── scripts/                # Script PowerShell tự động hóa (Start-Dev, Start-RagDemo, Prepare-WeGo-Demo)
└── screenshot/             # Ảnh chụp màn hình thực tế của Mobile & WeGo Admin
```

### Cấu trúc thư mục backend

```text
backend/
├── pom.xml
├── src/main/
│   ├── java/com/travel/               # Các package nghiệp vụ
│   │   ├── auth/ and security/        # Xác thực, JWT và phân quyền
│   │   ├── trip/ and itinerary/       # Chuyến đi, điểm ghé và lịch trình đã lưu
│   │   ├── planning/                  # Lập lịch trình bằng AI và tối ưu lộ trình
│   │   │   ├── retrieval/             # Catalog RAG, embedding và tìm kiếm kết hợp
│   │   │   ├── draft/ and trip/       # Tạo bản nháp và áp dụng vào chuyến đi
│   │   │   └── algorithm/ and rule/   # Held–Karp và kiểm tra lịch trình
│   │   ├── place/                     # Tỉnh thành và catalog địa điểm
│   │   ├── maps/ and weather/         # Định tuyến, GPS và dự báo thời tiết
│   │   ├── memory/ and media/         # Nhật ký du lịch và lưu trữ ảnh
│   │   └── admin/ and telemetry/      # Dashboard Admin và bản ghi chạy AI trên MongoDB
│   └── resources/
│       ├── application*.yaml          # Cấu hình và profile Spring
│       └── db/
│           ├── migration/             # Migration Flyway theo phiên bản
│           ├── rag/                   # Catalog tham chiếu cho RAG
│           └── demo/                  # Script nạp dữ liệu demo local
└── src/test/                          # Kiểm thử JUnit và Testcontainers
```

---

## 🧪 Kiểm thử & Chất lượng

Các luồng nghiệp vụ trọng yếu, xử lý đồng thời, tối ưu lộ trình và truy xuất AI RAG được bảo vệ bằng bộ kiểm thử tự động chạy trên container PostgreSQL + `pgvector` thật (Testcontainers) và kiểm thử trình duyệt Playwright.

### Lệnh chạy kiểm thử

```powershell
# Backend (JUnit + Spring Boot Test + Testcontainers PostgreSQL/pgvector)
.\backend\mvnw.cmd -f backend/pom.xml -B -ntp test

# WeGo Admin Unit & Browser E2E
npm --prefix frontend-web/admin test
npm --prefix frontend-web/admin run test:e2e
```

### Kết quả kiểm thử mới nhất (`01/12/2026`)

| Bộ kiểm thử | Phạm vi kiểm chứng | Kết quả |
| :--- | :--- | :--- |
| **Backend (`mvn -B -ntp test`)** | Auth/RBAC, optimistic locking, idempotency, tối ưu Held–Karp, Hybrid RAG & `pgvector`, vòng đời Cloudinary | **629 / 629** đạt |
| **WeGo Admin Unit (`npm test`)** | Cookie `HttpOnly` BFF, CSRF `Origin`, refresh single-flight, xung đột phiên bản, telemetry proxy | **17 / 17** đạt |
| **WeGo Admin E2E (`test:e2e`)** | Kịch bản quản trị đầu-cuối trên Microsoft Edge (loopback fixture) | **10 / 12** đạt *(2 ca fixture/reload đã ghi nhận)* |
| **Mobile (`travel-mobile-ui`)** | Logic nghiệp vụ client, hợp đồng API, phiên đăng nhập & luồng UI | **590 / 595** đạt *(5 ca mới cần mock cú pháp Flow của RN trên Node)* |

---

## 🗺️ Lộ trình phát triển & Giới hạn hiện tại

- **Ngắn hạn:** Khắc phục 2 ca Playwright E2E (mock health check & reload refresh) và tách/mock phụ thuộc RN cho 5 ca kiểm thử tối ưu trên Node; hoàn tất kiểm thử thiết bị thật (GPS, camera, chuyển mạng) với khóa Gemini thật.
- **Trung hạn:** Xác minh tọa độ và giờ mở cửa cho thêm địa điểm ở nhiều tỉnh thành. Bản nháp AI hiện hỗ trợ chuyến đi 1–3 ngày.
- **Dài hạn:** Bổ sung giám sát độ trễ/lỗi cho các dịch vụ ngoài (Mapbox, Open-Meteo, Gemini, Cloudinary) và thực hiện kiểm thử chịu tải.

---

## 📌 Lịch sử phiên bản (Version History)

**v1.0.0 (Latest - 12/2026)**

---

## 📬 Tác giả và liên hệ

- **Tác giả:** Bùi Trung Kiên — [GitHub (@BuiTrungKien333)](https://github.com/BuiTrungKien333)
- **Email:** [buitrungkien2005qng@gmail.com](mailto:buitrungkien2005qng@gmail.com)
- **Zalo / Phone:** 0363 392 352
- **Trường:** Đại học Công nghiệp TP.HCM (IUH)
- **Repository liên quan:** [Ứng dụng Mobile & Expo Web WeGo](https://github.com/BuiTrungKien333/travel-mobile-ui)
