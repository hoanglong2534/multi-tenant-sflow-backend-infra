# SFLOW · Backend và hạ tầng

SFLOW hỗ trợ nhiều doanh nghiệp quản lý nhân sự, thiết kế biểu mẫu và xử lý phiếu theo quy trình phê duyệt. Repository này chứa các dịch vụ Spring Boot, thư viện dùng chung và cấu hình triển khai K3s. Giao diện React và dịch vụ tri thức Python nằm trong repository `SaaS-Multi-tenant-SFLOW`.

## Các dịch vụ

| Module | Cổng mặc định | Chức năng |
| --- | --- | --- |
| [auth-service](services/auth-service/) | 8081 | Đăng nhập, xác thực và quản lý phiên |
| [org-service](services/org-service/) | 8082 | Khởi tạo doanh nghiệp, quản lý người dùng, phòng ban và quyền |
| [form-service](services/form-service/) | 8083 | Quản lý danh mục và mẫu phiếu |
| [workflow-service](services/workflow-service/) | 8084 | Cấu hình quy trình và các bước phê duyệt |
| [ticket-service](services/ticket-service/) | 8085 | Tạo phiếu, xử lý yêu cầu và theo dõi trạng thái |
| [mail-service](process/mail-service/) | 8087 | Nhận sự kiện qua Kafka và gửi email |

Traefik định tuyến yêu cầu từ giao diện đến từng dịch vụ theo [cấu hình ingress](infra/apps/backend-ingress-route.yaml). Các đường dẫn kho tri thức và trợ lý AI được chuyển đến `rag-service` trên cổng 8086.

## Tổ chức dữ liệu

Cơ sở dữ liệu trung tâm `sflow` lưu danh sách doanh nghiệp, gói dịch vụ, thanh toán và trạng thái khởi tạo. Mỗi doanh nghiệp có một cơ sở dữ liệu PostgreSQL riêng.

Với yêu cầu đã xác thực, `TenantFilter` lấy mã doanh nghiệp từ JWT và đặt vào `TenantContext`. Khi bật `SFLOW_DATABASE_PER_TENANT=true`, tầng truy cập dữ liệu chọn nhóm kết nối tương ứng. Bộ lọc xóa ngữ cảnh khi yêu cầu kết thúc.

[libs/common](libs/common/) chứa các thành phần dùng chung và [migration Flyway cho từng doanh nghiệp](libs/common/src/main/resources/db/tenant/). Migration của cơ sở dữ liệu trung tâm nằm trong `src/main/resources/db/migration/` của các dịch vụ tương ứng.

## Kiểm thử và đóng gói

Cần JDK 21 và Maven 3.9. Chạy từ thư mục chứa [pom.xml](pom.xml) ở gốc repository. Các bài kiểm thử dùng H2 có thể chạy độc lập với cụm K3s.

```bash
mvn test
mvn package
```

Maven tạo file JAR trong thư mục `target/` của từng module. Để kiểm tra riêng một dịch vụ cùng các thư viện phụ thuộc, chạy ví dụ sau.

```bash
mvn -pl services/auth-service -am test
```

## Chạy dịch vụ với hạ tầng thật

1. Chuẩn bị PostgreSQL, Redis và Redpanda cho các dịch vụ sử dụng Kafka. Cấu hình SMTP nếu cần gửi email.
2. Dùng [mẫu biến môi trường](.env.example) và `application.yaml` của module để cấu hình kết nối, tài khoản cơ sở dữ liệu và khóa JWT. Xuất biến vào shell trước khi chạy vì Spring Boot không tự đọc file `.env`.
3. Sau khi đóng gói, chạy từng dịch vụ trong terminal riêng. Ví dụ khởi động dịch vụ xác thực bằng lệnh sau.

```bash
java -jar services/auth-service/target/auth-service-0.0.1-SNAPSHOT.jar
```

## Docker và K3s

[Dockerfile](Dockerfile) dùng chung cho các API và tiến trình gửi thư. Chạy từ gốc repository để Docker có thể đọc cả `libs/common` và các module Maven.

```bash
docker build --build-arg SERVICE_MODULE=auth-service -t sflow-auth-service:local .
docker build --build-arg PROCESS_MODULE=mail-service -t sflow-mail-service:local .
```

Thư mục [infra](infra/) chứa cấu hình cơ sở dữ liệu, Redis, Redpanda, giám sát và [triển khai ứng dụng](infra/apps/). Cung cấp thông tin nhạy cảm qua Kubernetes Secrets. Trước khi khởi tạo doanh nghiệp, áp dụng [phân quyền cho org-service](infra/apps/org-service-tenant-cluster-rbac.yaml) để API có thể tạo cụm PostgreSQL và cấp quyền truy cập cho tenant.
