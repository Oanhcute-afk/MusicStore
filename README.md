# MUSICSTORE — WEBSITE GIỚI THIỆU VÀ BÁN NHẠC CỤ TRỰC TUYẾN

Đồ án WWW Java, Nhóm 08 — Bám theo bản Word `Nhom8_2(3).docx` và **MusicStoreDB MariaDB tinh gọn 26 bảng**.

**Gói thực hành tham khảo**, gồm Backend Spring Boot REST API, Frontend ReactJS, SQL seed, lớp phân tầng và hướng dẫn chạy. Không thể xác nhận 100% hoạt động trên mọi máy nếu chưa chạy với DB/runtime của bạn. Thanh toán online là mô phỏng, không thực hiện giao dịch thật.

## 1. Chuẩn bị môi trường

- JDK 17 hoặc 21 (khuyến nghị 21); IntelliJ IDEA (Community cũng được).
- Maven 3.6.3+ (IntelliJ có thể dùng Maven tích hợp).
- Node.js **20.19+** hoặc **22.12+**, npm.
- MariaDB 10.6+ và HeidiSQL.
- Browser Chrome/Edge, Postman nếu muốn test API.

## 2. Hướng dẫn tạo project từ đầu

**Cách A: Mở source đã có trong file ZIP (nhanh và chính xác nhất)**

1. Giải nén folder `MusicStoreFullStack` vào thư mục không có ký tự đặc biệt trong đường dẫn (ví dụ `D:\Projects\MusicStoreFullStack`).
2. HeidiSQL > mở tab Query > mở `database/musicstoredb_v2.sql` > F9 chạy một lần. SQL tự tạo DB **musicstoredb_v2**. Database `shoppingdb` cũ không bị xóa.
3. IntelliJ > File > Open > chọn thư mục `backend` (hoặc `backend/pom.xml` và **Open as Project**). Chọn JDK 17/21, Maven Reload để tải thư viện lần đầu.
4. Đặt biến môi trường `DB_PASSWORD`, `JWT_SECRET` trong Run Configuration trước khi chạy `MusicStoreApplication.java`. Nếu MariaDB không dùng user root, đặt `DB_USER`. Không nên ghi mật khẩu trực tiếp vào source.
5. Run `MusicStoreApplication` → API: `http://localhost:8085`.
6. Mở terminal trong `frontend`, chạy `npm install` rồi `npm run dev` → website: `http://localhost:5173`.
7. Frontend đã cấu hình proxy `/api` → port `8085` trong `vite.config.js`.

**Cách B: Tạo từ Spring Initializr rồi copy code**

1. Vào https://start.spring.io → Project: Maven, Language Java, Spring Boot **3.5.16**, Group `vn.edu.iuh`, Artifact `musicstore-backend`, Package `vn.edu.iuh.musicstore`, Java 17.
2. Chọn dependencies: Spring Web, Spring Data JPA, Spring Security, Validation, MariaDB Driver, Java Mail Sender. Tải ZIP, giải nén, mở IntelliJ.
3. Thay `pom.xml` theo tệp `backend/pom.xml` để có JJWT, copy toàn bộ `backend/src/main/java` và `backend/src/main/resources` từ gói này. Nhớ Maven Reload.
4. Tạo frontend mới: `npm create vite@latest musicstore-frontend -- --template react`, sau đó copy toàn bộ code `frontend/` (bao gồm `package.json`) từ ZIP này. `npm install`, `npm run dev`.

**Khuyến nghị:** Vì gói đã có đúng cây source và POM, bạn không cần tạo lại thủ công bằng Initializr nếu sử dụng cách A.

## 3. Environment / cấu hình

Backend `application.properties`:

```properties
spring.datasource.url=${DB_URL:jdbc:mariadb://localhost:3306/musicstoredb_v2}
spring.datasource.username=${DB_USER:root}
spring.datasource.password=${DB_PASSWORD:}
spring.jpa.hibernate.ddl-auto=validate
app.jwt.secret=${JWT_SECRET:}
```

Ví dụ biến môi trường trong **IntelliJ > Run > Edit Configurations > Environment variables**:

`DB_PASSWORD=MAT_KHAU_MARIADB_CUA_BAN;JWT_SECRET=CHUOI_BI_MAT_NGAU_NHIEN_TOI_THIEU_32_BYTE`

Để tạo chuỗi JWT an toàn trong Windows PowerShell (JavaScript frontend không nên biết secret):

```powershell
[Convert]::ToBase64String([Security.Cryptography.RandomNumberGenerator]::GetBytes(48))
```

Thay kết quả vào `JWT_SECRET`. Không commit lên GitHub. Trong dự án React SPA, **không có Thymeleaf** hoặc session cart; React gọi API bằng Axios, JWT lưu localStorage chỉ phù hợp cho demo/học tập (production nên xem xét access token ngắn hạn và HttpOnly refresh cookie).

**Email:** mặc định `MAIL_ENABLED=false` để chạy được ở local, đăng ký sẽ auto-verify (đây là rút gọn, **không** tương đương UC001 gửi email). Muốn gửi thật, đặt `MAIL_ENABLED=true`, `SMTP_HOST`, `SMTP_PORT`, `SMTP_USER`, `SMTP_PASSWORD` cùng cấu hình SMTP/TLS theo nhà cung cấp. Khi `DEV_VERIFICATION_LOG=true`, liên kết email xác nhận chỉ được ghi vào log cho debug local, không bật production.

## 4. Tài khoản mẫu sau khi chạy SQL

| username | password | role |
|---|---|---|
| `admin` | `123456` | ADMIN |
| `leader1` | `123456` | STAFF_LEADER |
| `staff1` | `123456` | STAFF |
| `customer1` | `123456` | CUSTOMER |
| `customer2` | `123456` | CUSTOMER |

Mã băm BCrypt được seed trong SQL. **Chỉ dùng mật khẩu mẫu trong môi trường local.**

## 5. Cây thư mục

```text
MusicStoreFullStack/
├── database/
│   └── musicstoredb_v2.sql                  # 26 bảng + seed + 4 views
├── backend/
│   ├── pom.xml
│   ├── API_TEST.http                         # gọi API trong IntelliJ HTTP Client
│   └── src/main/
│       ├── java/vn/edu/iuh/musicstore/
│       │   ├── MusicStoreApplication.java
│       │   ├── dto/                        # Request DTO cho auth/checkout/review/stock
│       │   ├── model/                      # 26 JPA Entity
│       │   ├── repository/                 # 26 JpaRepository
│       │   ├── service/                    # xử lý giao dịch & nghiệp vụ
│       │   ├── controller/                 # REST API, JWT, role check
│       │   └── security/                   # filter / BCrypt / SecurityFilterChain
│       └── resources/application.properties
├── frontend/
│   ├── package.json
│   ├── vite.config.js                       # proxy /api → 8085
│   └── src/
│       ├── App.jsx, main.jsx, api.js, style.css
│       ├── context/                         # Auth & Cart Context
│       ├── components/                      # Header/Footer/ProductCard
│       └── pages/                           # Public/Account/Admin/Staff UI
└── README.md
```

## 6. REST API chính

| Endpoint | Method | Vai trò | Công dụng |
|---|---|---|---|
| `/api/auth/register` | POST | Guest | Đăng ký |
| `/api/auth/login` | POST | Guest | Login → JWT |
| `/api/auth/verify?email=...&token=...` | GET | Guest | Xác thực email nếu SMTP bật |
| `/api/auth/me`, `/api/auth/addresses` | GET/PUT/POST/DELETE | Auth | Thông tin, địa chỉ |
| `/api/catalog/products` | GET | Public | Tìm kiếm, phân trang, lọc |
| `/api/catalog/products/{id}` | GET | Public | Chi tiết, SKU, ảnh, thuộc tính |
| `/api/catalog/categories`, `/api/catalog/brands`, `/api/catalog/promotions` | GET | Public | Danh mục và thương hiệu |
| `/api/cart` | GET/POST | Guest/Customer | Xem/thêm giỏ hàng |
| `/api/cart/{id}` | PUT/DELETE | Guest/Customer | Sửa số lượng/xóa |
| `/api/cart/merge` | POST | Customer | Hợp nhất giỏ Guest sau login |
| `/api/orders/preview` | GET | Customer | Tạm tính phí và coupon |
| `/api/orders/checkout` | POST | Customer | Đặt hàng, khóa tồn kho và tạo payment |
| `/api/orders`, `/api/orders/{id}` | GET | Customer | Lịch sử và theo dõi đơn |
| `/api/orders/{id}/cancel` | POST | Customer | Hủy đơn PENDING |
| `/api/orders/{id}/buy-again` | POST | Customer | Mua lại |
| `/api/reviews/product/{id}` | GET | Public | Xem đánh giá |
| `/api/reviews` | POST | Customer | Đánh giá sau DELIVERED |
| `/api/comments/product/{id}` | GET | Public | Xem bình luận |
| `/api/comments` | POST | Customer/Staff/Admin | Bình luận & phản hồi |
| `/api/wishlist` | GET | Customer | Sản phẩm yêu thích |
| `/api/wishlist/{id}` | POST/DELETE | Customer | Thêm/xóa yêu thích |
| `/api/articles`, `/api/articles/{id}` | GET | Public | Bài viết đã xuất bản |
| `/api/chat` | GET/POST | Customer/Staff | Tin nhắn tư vấn (polling) |
| `/api/staff/orders` | GET | Staff+ | Danh sách đơn |
| `/api/staff/orders/{id}/status` | PUT | Staff+ | Xử lý trạng thái, lưu lịch sử |
| `/api/staff/shipments` | GET/POST | Staff+ | Xem / tạo đơn giao (tạo chỉ Admin/Leader) |
| `/api/staff/shipments/{id}/status` | PUT | Staff+ | Cập nhật giao hàng có kiểm tra quyền |
| `/api/leader/stock` | GET/POST | Leader/Admin | Phiếu nhập kho |
| `/api/leader/stock/{id}/complete` | POST | Leader/Admin | Cộng tồn kho chính xác một lần |
| `/api/admin/manage/{resource}` | GET/POST/PUT/DELETE | Admin | CRUD sản phẩm, biến thể, danh mục, thương hiệu, bài viết, KM |
| `/api/admin/users` | GET/POST | Admin | Quản lý tài khoản và nhân viên |
| `/api/admin/users/{id}` | PUT | Admin | Phân quyền, khóa/mở |
| `/api/admin/reports?kind=revenue` | GET | Admin | Doanh thu, top sản phẩm, tồn kho, đơn |
| `/api/admin/payments/{orderId}/confirm-demo` | POST | Admin | **Xác nhận thanh toán giả lập** |

## 7. 17 Use Case đối chiếu thực hiện

| UC | Chức năng | API + giao diện trong gói |
|---|---|---|
| UC001 | Đăng ký tài khoản | Có, email gửi thật cần SMTP |
| UC002 | Đăng nhập | Có (BCrypt, JWT, phân quyền) |
| UC003 | Giỏ hàng Guest/Customer | Có (X-Guest-Token, merge khi login) |
| UC004 | Đặt hàng/thanh toán | Có COD; online chỉ mô phỏng chờ xác nhận |
| UC005 | Xử lý đơn hàng (Staff) | Có |
| UC006 | Tìm kiếm/lọc sản phẩm | Có (LIKE + bộ lọc, chưa Full-text Search) |
| UC007 | Quản lý bài viết | Có |
| UC008 | Theo dõi đơn | Có timeline |
| UC009 | Lịch sử mua | Có, mua lại |
| UC010 | Đánh giá | Có, chỉ đơn DELIVERED |
| UC011 | Thống kê/báo cáo | Có 4 views, CSV mở bằng Excel, trình duyệt In/Lưu PDF; chưa xuất XLSX/PDF server-side |
| UC012 | Quản lý đơn hàng Admin | Có |
| UC013 | Quản lý khách hàng | Có, điểm tích lũy đơn giản |
| UC014 | Quản lý nhân viên | Có, không có Shipper |
| UC015 | Trạng thái giao hàng | Có, Staff/Staff Leader xử lý |
| UC016 | Trạng thái đơn | Có, chuyển hợp lệ và lịch sử |
| UC017 | Quản lý sản phẩm | Có, CRUD/ẩn sản phẩm |

Phần mở rộng trong Word như coupon, wishlist, nhập kho, chat cũng có API và giao diện. Các phần cần làm thêm trước khi đưa lên môi trường thật gồm: tích hợp payment gateway + chữ ký callback và idempotency, SMTP/2FA, upload media Cloudinary/S3, Redis/CDN, kiểm thử tải, kiểm soát chống brute-force/rate-limit, cơ chế token lưu cookie phù hợp production, migration Flyway, UI nhập đầy đủ thông số liên kết nhanh, trang xuất báo cáo XLSX/PDF bằng thư viện riêng.

## 8. Luồng thử nghiệm nhanh

1. Đăng nhập `customer1 / 123456`.
2. Trang Sản phẩm → chọn Guitar Yamaha F310 → Chọn phiên bản → Thêm vào giỏ.
3. Giỏ hàng → Checkout → COD → nhập địa chỉ → Đặt hàng.
4. Đăng xuất, vào `staff1 / 123456` → khu vực Nhân viên → Xác nhận `CONFIRMED`, rồi `PREPARING`, rồi `READY_TO_SHIP`.
5. Đăng xuất, vào `leader1 / 123456` → tab Giao hàng → tạo đơn vận chuyển từ ID của đơn READY_TO_SHIP, phân công `staff1` (ID 3).
6. Staff tiếp tục cập nhật vận chuyển `SHIPPING`, `DELIVERED` từ tab Giao hàng, cần đúng thứ tự. Thanh toán COD tự chuyển `PAID`.
7. Customer xem timeline và gửi đánh giá trong trang chi tiết đơn hàng.
8. Admin vào `/admin` để xem, chỉnh sửa sản phẩm, coupon, bài viết, user, xuất CSV (Excel) và In/Lưu PDF.

## 9. Khi gặp lỗi

- `Communications link failure`: MariaDB chưa chạy, sai port/user/password, hoặc SQL chưa import.
- `Access denied for user 'root'`: kiểm tra `DB_PASSWORD` trong IntelliJ > Run Configuration.
- `JWT_SECRET must have at least 32`: chưa cấu hình hoặc secret ngắn.
- `Schema-validation`: Entity/JPA khác cấu trúc database; phải dùng đúng file `database/musicstoredb_v2.sql` trên database **mới**; tránh sửa tay/để Hibernate `update` tự thay schema.
- `401` API: cần header `Authorization: Bearer <token>`.
- `403` API: vai trò không có quyền hoặc email chưa xác thực.
- Vite `ECONNREFUSED 127.0.0.1:8085`: Backend chưa khởi động.
- Thiếu hình ảnh: SQL dùng placeholder `placehold.co`, cần Internet hoặc thay ảnh thực.
- Nếu đã có database `musicstoredb_v2` chạy dở, hãy tạo một schema sạch khác, chỉnh tên DB ở đầu SQL và chỉnh `DB_URL`; **không** chạy lại toàn bộ INSERT seed đè lên dữ liệu đang có.

## 10. Kiểm thử / giới hạn xác nhận

- Kiểm tra cấu trúc tĩnh: 26 Entity/Repository khớp tên bảng, Java có REST API và React có UI các trang.
- JSX được kiểm tra cú pháp bằng parser TypeScript có hỗ trợ JSX.
- Bộ mã chưa được Maven/Vite build thực tế trong môi trường tạo file vì không có Maven và registry Node bị chặn DNS. **Chưa thể cam kết project chạy 100% không lỗi** mà không có bước build/kiểm thử integration trên máy có dependencies.

