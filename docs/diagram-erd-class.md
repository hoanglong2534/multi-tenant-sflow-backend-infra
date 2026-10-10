# TÀI LIỆU SƠ ĐỒ THỰC THỂ VÀ SƠ ĐỒ LỚP

**SFLOW — Nền tảng SaaS Multi-tenant tích hợp RAG cho số hóa quy trình nghiệp vụ doanh nghiệp**

| | |
|---|---|
| **Tên tài liệu** | Tài liệu Sơ đồ thực thể và Sơ đồ lớp (Entity–Relationship and Class Diagrams) — DIA-MTA-01 |
| **Phiên bản** | v1.0 |
| **Ngày** | 07/10/2026 |
| **Trạng thái** | Approved |

> **Phạm vi.** Hình vẽ của mô hình dữ liệu **41 bảng** — Master DB 10, Tenant DB 31 — ở dạng sơ đồ thực thể (ERD) và sơ đồ lớp, cùng sơ đồ lớp của cơ chế đa người thuê. Đặc tả từng cột, kiểu, ràng buộc và hành vi khi xoá của **74 khoá ngoại** ở `06-database-design.md` §3, §4; tài liệu này không lặp lại.
>
> **Nguồn hình.** Mọi ERD và sơ đồ lớp thực thể (§2, §3.1 → §3.9) sinh tự động từ cùng tệp đặc tả với `06` (`docs/tools/db06/dbspec.py`) bằng `docs/tools/diagrams/build_diagrams.py`, nên **khớp 100%** với DDL đã chạy. Ảnh SVG và PNG để in nằm ở `docs/diagrams/`.

## MỤC LỤC

1. [Quy ước](#1-quy-ước)
2. [Sơ đồ thực thể (ERD)](#2-sơ-đồ-thực-thể-erd)
3. [Sơ đồ lớp](#3-sơ-đồ-lớp)
4. [Kiểm chứng](#4-kiểm-chứng)

---

# 1. QUY ƯỚC

| Nội dung | Quy ước |
|---|---|
| Cách chia hình | Mỗi nhóm bảng một hình — 2 nhóm Master DB và 7 nhóm Tenant DB, chia sao cho hình in vừa khổ A4. Bảng thuộc nhóm khác mà có khoá ngoại trỏ tới hiện dạng hộp chỉ có tên. Thêm một hình tổng thể theo nhóm (§2.10) |
| Đặt tên | Bảng `snake_case` **số nhiều** (`ticket_steps`); khoá ngoại `<số ít>_id`; lớp `PascalCase` **số ít** (`TicketStep`); thuộc tính `camelCase` |
| Khoá trên ERD | `PK` khoá chính · `FK` khoá ngoại · `UK` duy nhất một cột. UNIQUE nhiều cột ở `06` §3 |
| Bản số trên ERD | Ký pháp chân chim: `\|\|` đúng một · `\|o` không hoặc một · `o{` không hoặc nhiều. Nhãn trên đường là tên cột khoá ngoại |
| Bản số trên sơ đồ lớp | `1` · `0..1` · `0..*`. Đầu bảng cha là `0..1` khi cột khoá ngoại cho phép rỗng; đầu bảng con là `0..1` khi cột khoá ngoại có ràng buộc duy nhất |
| Kiểu trên sơ đồ lớp | `BIGINT` → `Long` · `INT`, `TINYINT` → `Integer` · `VARCHAR`, `CHAR`, `TEXT` → `String` · `BOOLEAN` → `Boolean` · `DECIMAL` → `BigDecimal` · `DATE` → `LocalDate` · `DATETIME` → `Instant` *(mốc UTC, `03` §3.10)* · cột có `CHECK … IN (…)` → kiểu liệt kê cùng tên ở `02` §9.1 |
| Khoá ngoại trên sơ đồ lớp | Không liệt kê thành thuộc tính; vẽ thành liên kết, tên vai trò là tên cột bỏ hậu tố `_id` |

---

# 2. SƠ ĐỒ THỰC THỂ (ERD)

## 2.1. Master DB — Gói dịch vụ, hợp đồng, hoá đơn (6 bảng)

`service_packages` · `tenants` · `tenant_subscriptions` · `invoices` · `payment_transactions` · `tenant_usages`

```mermaid
erDiagram
    service_packages {
        bigint id PK
        varchar package_code UK
        varchar package_name
        varchar description
        int max_users
        int max_departments
        int storage_limit_gb
        int max_form_templates
        int max_tickets_per_month
        int max_ai_calls_per_month
        varchar features_json
        int cpu_limit_cores
        int ram_limit_mb
        decimal price
        int duration_months
        boolean is_active
        datetime created_at
        datetime updated_at
    }
    tenants {
        bigint id PK
        bigint package_id FK
        varchar tenant_code UK
        varchar tenant_name
        varchar tax_code
        varchar admin_email
        varchar phone
        varchar address
        varchar db_host
        int db_port
        varchar db_name UK
        varchar db_user
        varchar db_password_encrypted
        varchar schema_version
        varchar default_language
        varchar status
        varchar provision_error
        date effective_date
        date expire_date
        datetime terminated_at
        datetime created_at
        datetime updated_at
    }
    tenant_subscriptions {
        bigint id PK
        bigint tenant_id FK
        bigint package_id FK
        date start_date
        date end_date
        decimal price
        varchar status
        varchar note
        datetime created_at
        datetime updated_at
    }
    invoices {
        bigint id PK
        bigint subscription_id FK
        bigint tenant_id FK
        varchar invoice_no UK
        decimal amount
        date issue_date
        date due_date
        varchar status
        datetime paid_at
        datetime created_at
        datetime updated_at
    }
    payment_transactions {
        bigint id PK
        bigint invoice_id FK
        varchar txn_ref UK
        varchar gateway_txn_no
        decimal amount
        varchar bank_code
        varchar response_code
        varchar status
        text raw_response
        datetime pay_date
        datetime created_at
        datetime updated_at
    }
    tenant_usages {
        bigint id PK
        bigint tenant_id FK
        char period_month
        int user_count
        int department_count
        bigint storage_used_mb
        int form_template_count
        int ticket_count
        int ai_call_count
        datetime created_at
        datetime updated_at
    }
    service_packages ||--o{ tenants : "package_id"
    tenants ||--o{ tenant_subscriptions : "tenant_id"
    service_packages ||--o{ tenant_subscriptions : "package_id"
    tenant_subscriptions ||--o{ invoices : "subscription_id"
    tenants ||--o{ invoices : "tenant_id"
    invoices ||--o{ payment_transactions : "invoice_id"
    tenants ||--o{ tenant_usages : "tenant_id"
```

- `tenants` **không có** cột logo, màu chủ đạo hay khoá dịch vụ mô hình ngôn ngữ — các cấu hình đó ở `tenant_settings` trong Tenant DB (CH-15).
- `invoices` trỏ cả `tenant_subscriptions` (kỳ hợp đồng của hoá đơn) lẫn `tenants` (truy vấn nhanh theo doanh nghiệp).

## 2.2. Master DB — Quản trị và vận hành nền tảng (4 bảng)

`system_admins` · `system_audit_logs` · `tenant_schema_upgrades` · `tenant_backups`

```mermaid
erDiagram
    direction LR
    system_admins {
        bigint id PK
        varchar username UK
        varchar password_hash
        varchar full_name
        varchar email UK
        varchar status
        char reset_token_hash
        datetime reset_token_expiry
        int failed_login_attempts
        datetime locked_until
        datetime last_login_at
        boolean must_change_password
        datetime created_at
        datetime updated_at
    }
    system_audit_logs {
        bigint id PK
        bigint actor_admin_id FK
        bigint tenant_id FK
        varchar action
        varchar target_type
        varchar target_id
        text detail
        varchar ip_address
        datetime created_at
    }
    tenant_schema_upgrades {
        bigint id PK
        char run_code
        bigint tenant_id FK
        varchar from_version
        varchar target_version
        varchar to_version
        varchar status
        varchar failed_script
        varchar error_message
        datetime started_at
        datetime finished_at
        int duration_ms
        bigint triggered_by_admin_id FK
        datetime created_at
        datetime updated_at
    }
    tenant_backups {
        bigint id PK
        bigint tenant_id FK
        varchar backup_type
        varchar status
        varchar file_name
        varchar file_path
        bigint file_size_bytes
        char checksum_sha256
        varchar schema_version
        datetime offsite_uploaded_at
        varchar error_message
        datetime started_at
        datetime finished_at
        datetime purged_at
        bigint created_by_admin_id FK
        datetime created_at
        datetime updated_at
    }
    system_admins |o--o{ system_audit_logs : "actor_admin_id"
    tenants |o--o{ system_audit_logs : "tenant_id"
    tenants ||--o{ tenant_schema_upgrades : "tenant_id"
    system_admins |o--o{ tenant_schema_upgrades : "triggered_by_admin_id"
    tenants ||--o{ tenant_backups : "tenant_id"
    system_admins |o--o{ tenant_backups : "created_by_admin_id"
```

- `tenant_schema_upgrades` và `tenant_backups` nằm ở **Master DB**: lịch sử thao tác vòng đời của nhà vận hành nền tảng, không phải dữ liệu tenant. `created_by_admin_id` rỗng nghĩa là bộ định thời sao lưu hằng ngày.

## 2.3. Tenant DB — Cơ cấu tổ chức (5 bảng)

`org_levels` · `departments` · `positions` · `users` · `tenant_settings`

```mermaid
erDiagram
    org_levels {
        bigint id PK
        varchar level_name
        tinyint level_order UK
        varchar description
        datetime created_at
        datetime updated_at
    }
    departments {
        bigint id PK
        varchar dept_code UK
        varchar dept_name
        varchar description
        bigint level_id FK
        bigint parent_id FK
        bigint manager_id FK
        bigint deputy_manager_id FK
        datetime created_at
        datetime updated_at
    }
    positions {
        bigint id PK
        varchar position_code UK
        varchar position_name
        int rank_level
        bigint department_id FK
        varchar description
        datetime created_at
        datetime updated_at
    }
    users {
        bigint id PK
        varchar username UK
        varchar password_hash
        varchar full_name
        varchar email UK
        varchar phone
        varchar gender
        date dob
        varchar avatar_url
        bigint department_id FK
        bigint position_id FK
        varchar status
        varchar language
        boolean must_change_password
        char reset_token_hash
        datetime reset_token_expiry
        int failed_login_attempts
        datetime locked_until
        datetime last_login_at
        datetime privacy_notice_ack_at
        datetime deleted_at
        datetime created_at
        datetime updated_at
    }
    tenant_settings {
        bigint id PK
        tinyint singleton_key UK
        varchar logo_url
        char primary_color
        varchar display_name
        varchar llm_api_key_encrypted
        varchar default_language
        datetime created_at
        datetime updated_at
    }
    org_levels ||--o{ departments : "level_id"
    departments |o--o{ departments : "parent_id"
    users |o--o{ departments : "manager_id"
    users |o--o{ departments : "deputy_manager_id"
    departments |o--o{ positions : "department_id"
    departments |o--o{ users : "department_id"
    positions |o--o{ users : "position_id"
```

- `departments` có đường **tự tham chiếu** `parent_id` — cây tổ chức, tối đa 5 cấp tính cả cấp gốc.
- `users` → `departments` có **hai đường** (`manager_id` trưởng đơn vị, `deputy_manager_id` cấp phó) và `departments` → `users` có **một đường ngược lại** (`department_id` nhân viên thuộc đơn vị). Ba đường khác nghĩa.
- `tenant_settings` **không có khoá ngoại nào**, đúng một dòng cho mỗi Tenant DB, ép bằng cột `singleton_key` (CH-15).

## 2.4. Tenant DB — Phân quyền (5 bảng)

`roles` · `permissions` · `role_permissions` · `user_roles` · `position_roles`

```mermaid
erDiagram
    direction LR
    roles {
        bigint id PK
        varchar role_code UK
        varchar role_name
        varchar description
        boolean is_system
        datetime created_at
        datetime updated_at
    }
    permissions {
        bigint id PK
        varchar perm_code UK
        varchar perm_name
        varchar module
        datetime created_at
    }
    role_permissions {
        bigint id PK
        bigint role_id FK
        bigint permission_id FK
        datetime created_at
    }
    user_roles {
        bigint id PK
        bigint user_id FK
        bigint role_id FK
        datetime assigned_at
    }
    position_roles {
        bigint id PK
        bigint position_id FK
        bigint role_id FK
        datetime created_at
    }
    roles ||--o{ role_permissions : "role_id"
    permissions ||--o{ role_permissions : "permission_id"
    users ||--o{ user_roles : "user_id"
    roles ||--o{ user_roles : "role_id"
    positions ||--o{ position_roles : "position_id"
    roles ||--o{ position_roles : "role_id"
```

- `users` **không có cột vai trò** — vai trò gán qua `user_roles`, quyền của vai trò qua `role_permissions`; `position_roles` gán vai trò mặc định theo chức danh.

## 2.5. Tenant DB — Mẫu đơn (4 bảng)

`form_categories` · `form_templates` · `form_fields` · `validation_rules`

```mermaid
erDiagram
    form_categories {
        bigint id PK
        varchar category_code UK
        varchar category_name
        varchar description
        varchar icon
        int order_index
        datetime created_at
        datetime updated_at
    }
    form_templates {
        bigint id PK
        varchar form_code
        varchar form_name
        varchar description
        bigint category_id FK
        varchar form_type
        int version
        bigint workflow_id FK
        varchar status
        datetime archived_at
        varchar archive_reason
        varchar published_form_code
        bigint created_by FK
        datetime created_at
        datetime updated_at
    }
    form_fields {
        bigint id PK
        bigint form_id FK
        varchar field_key
        varchar field_label
        varchar field_type
        int order_index
        varchar options
        varchar default_value
        varchar placeholder
        varchar help_text
        datetime created_at
        datetime updated_at
    }
    validation_rules {
        bigint id PK
        bigint field_id FK, UK
        boolean is_required
        int min_length
        int max_length
        decimal min_value
        decimal max_value
        varchar custom_pattern
        varchar allowed_extensions
        int max_size_mb
        varchar error_message
        datetime created_at
        datetime updated_at
    }
    form_categories |o--o{ form_templates : "category_id"
    workflows |o--o{ form_templates : "workflow_id"
    users ||--o{ form_templates : "created_by"
    form_templates ||--o{ form_fields : "form_id"
    form_fields ||--o| validation_rules : "field_id"
```

- `form_templates` **có** đánh phiên bản: mỗi phiên bản là một dòng, mỗi mã mẫu đơn tối đa một phiên bản `PUBLISHED` (UNIQUE trên cột sinh `published_form_code`).
- `form_fields` — `validation_rules` là quan hệ **một–một** (`field_id` duy nhất).

## 2.6. Tenant DB — Quy trình (3 bảng)

`workflows` · `workflow_steps` · `workflow_step_conditions`

```mermaid
erDiagram
    workflows {
        bigint id PK
        varchar workflow_code UK
        varchar workflow_name
        varchar description
        varchar status
        bigint created_by FK
        datetime created_at
        datetime updated_at
    }
    workflow_steps {
        bigint id PK
        bigint workflow_id FK
        int step_order
        varchar step_code
        varchar step_name
        varchar step_type
        varchar approver_type
        bigint approver_user_id FK
        bigint approver_role_id FK
        int approver_rank_level
        bigint handling_department_id FK
        varchar assignment_rule_type
        bigint last_assigned_user_id FK
        bigint fallback_user_id FK
        int sla_hours
        datetime created_at
        datetime updated_at
    }
    workflow_step_conditions {
        bigint id PK
        bigint step_id FK
        varchar field_key
        varchar operator
        varchar value
        varchar logic_operator
        int order_index
        datetime created_at
        datetime updated_at
    }
    users ||--o{ workflows : "created_by"
    workflows ||--o{ workflow_steps : "workflow_id"
    users |o--o{ workflow_steps : "approver_user_id"
    roles |o--o{ workflow_steps : "approver_role_id"
    departments |o--o{ workflow_steps : "handling_department_id"
    users |o--o{ workflow_steps : "last_assigned_user_id"
    users |o--o{ workflow_steps : "fallback_user_id"
    workflow_steps ||--o{ workflow_step_conditions : "step_id"
```

- `workflows` **không** đánh phiên bản. Các bước nối tiếp theo `step_order`; rẽ nhánh thể hiện bằng `workflow_step_conditions` (điều kiện áp dụng bước), **không có bảng cạnh**, không có nhánh song song.
- `workflow_steps` **không có cột** *bước cuối* — đơn kết thúc khi không còn `ticket_steps` chưa xử lý (`BR-87`).
- Luật chọn và con trỏ xoay vòng là cột của chính `workflow_steps` (`assignment_rule_type`, `last_assigned_user_id`); cập nhật con trỏ phải khoá dòng (`BR-45`). Không có bảng luật phân công cấp đơn vị.

## 2.7. Tenant DB — Đơn và bước xử lý (4 bảng)

`tickets` · `ticket_steps` · `ticket_field_values` · `ticket_attachments`

```mermaid
erDiagram
    direction LR
    tickets {
        bigint id PK
        varchar ticket_code UK
        bigint form_id FK
        bigint workflow_id FK
        bigint current_step_id FK
        bigint creator_user_id FK
        varchar status
        varchar priority
        int submission_round
        tinyint revision_count
        datetime due_date
        int version
        datetime submitted_at
        datetime completed_at
        datetime created_at
        datetime updated_at
    }
    ticket_steps {
        bigint id PK
        bigint ticket_id FK
        int step_no
        bigint workflow_step_id FK
        varchar step_name
        varchar step_type
        bigint assignee_user_id FK
        bigint delegated_from_user_id FK
        varchar assigned_by_rule
        varchar created_from
        bigint created_by_user_id FK
        varchar status
        datetime due_date
        datetime started_at
        datetime completed_at
        datetime created_at
        datetime updated_at
    }
    ticket_field_values {
        bigint id PK
        bigint ticket_id FK
        bigint field_id FK
        text field_value
        datetime created_at
        datetime updated_at
    }
    ticket_attachments {
        bigint id PK
        bigint ticket_id FK
        bigint field_id FK
        varchar file_name
        varchar file_path
        varchar file_type
        bigint file_size
        bigint uploaded_by FK
        datetime uploaded_at
    }
    form_templates ||--o{ tickets : "form_id"
    workflows |o--o{ tickets : "workflow_id"
    ticket_steps |o--o{ tickets : "current_step_id"
    users ||--o{ tickets : "creator_user_id"
    tickets ||--o{ ticket_steps : "ticket_id"
    workflow_steps |o--o{ ticket_steps : "workflow_step_id"
    users |o--o{ ticket_steps : "assignee_user_id"
    users |o--o{ ticket_steps : "delegated_from_user_id"
    users |o--o{ ticket_steps : "created_by_user_id"
    tickets ||--o{ ticket_field_values : "ticket_id"
    form_fields ||--o{ ticket_field_values : "field_id"
    tickets ||--o{ ticket_attachments : "ticket_id"
    form_fields |o--o{ ticket_attachments : "field_id"
    users ||--o{ ticket_attachments : "uploaded_by"
```

- `tickets` ↔ `ticket_steps` là quan hệ **hai chiều**: đơn chứa nhiều bước (`ticket_steps.ticket_id`) và trỏ ngược tới bước hiện tại (`tickets.current_step_id`).
- `tickets.form_id` trỏ thẳng vào **bản ghi phiên bản** của mẫu đơn — **không có cột** `form_version`.
- `ticket_steps.workflow_step_id` rỗng khi bước do chuyển tiếp thủ công sinh ra.

## 2.8. Tenant DB — Nhật ký phê duyệt, đề nghị, uỷ quyền, thông báo (7 bảng)

`ticket_approval_logs` · `ticket_transfer_requests` · `ticket_cancel_requests` · `approval_delegations` · `notifications` · `tenant_audit_logs` · `code_sequences`

```mermaid
erDiagram
    direction LR
    ticket_approval_logs {
        bigint id PK
        bigint ticket_id FK
        bigint ticket_step_id FK
        int submission_round
        bigint actor_user_id FK
        bigint on_behalf_of_user_id FK
        varchar action
        text comment
        datetime action_date
    }
    ticket_transfer_requests {
        bigint id PK
        bigint ticket_step_id FK
        bigint requester_user_id FK
        bigint proposed_user_id FK
        varchar reason
        varchar status
        bigint decided_by_user_id FK
        bigint assigned_user_id FK
        varchar decision_note
        datetime decided_at
        bigint pending_step_id
        datetime created_at
        datetime updated_at
    }
    ticket_cancel_requests {
        bigint id PK
        bigint ticket_id FK
        bigint requester_user_id FK
        varchar reason
        varchar status
        bigint decided_by_user_id FK
        varchar decision_note
        datetime decided_at
        bigint pending_ticket_id
        datetime created_at
        datetime updated_at
    }
    approval_delegations {
        bigint id PK
        bigint from_user_id FK
        bigint to_user_id FK
        date from_date
        date to_date
        varchar reason
        boolean is_active
        datetime created_at
        datetime updated_at
    }
    notifications {
        bigint id PK
        bigint user_id FK
        varchar type
        varchar ref_code
        varchar title
        varchar content
        varchar link
        boolean is_read
        boolean email_sent
        datetime created_at
        datetime updated_at
    }
    tenant_audit_logs {
        bigint id PK
        bigint actor_user_id FK
        varchar action
        varchar target_type
        varchar target_id
        text detail
        varchar ip_address
        datetime created_at
    }
    code_sequences {
        bigint id PK
        varchar seq_key UK
        int last_number
        datetime created_at
        datetime updated_at
    }
    tickets ||--o{ ticket_approval_logs : "ticket_id"
    ticket_steps |o--o{ ticket_approval_logs : "ticket_step_id"
    users ||--o{ ticket_approval_logs : "actor_user_id"
    users |o--o{ ticket_approval_logs : "on_behalf_of_user_id"
    ticket_steps ||--o{ ticket_transfer_requests : "ticket_step_id"
    users ||--o{ ticket_transfer_requests : "requester_user_id"
    users |o--o{ ticket_transfer_requests : "proposed_user_id"
    users |o--o{ ticket_transfer_requests : "decided_by_user_id"
    users |o--o{ ticket_transfer_requests : "assigned_user_id"
    tickets ||--o{ ticket_cancel_requests : "ticket_id"
    users ||--o{ ticket_cancel_requests : "requester_user_id"
    users |o--o{ ticket_cancel_requests : "decided_by_user_id"
    users ||--o{ approval_delegations : "from_user_id"
    users ||--o{ approval_delegations : "to_user_id"
    users ||--o{ notifications : "user_id"
    users |o--o{ tenant_audit_logs : "actor_user_id"
```

- Tối đa **một** đề nghị chuyển việc đang chờ mỗi bước và **một** đề nghị huỷ đang chờ mỗi đơn — ép bằng UNIQUE trên cột sinh (`06` §3).
- `ticket_approval_logs` ghi mọi hành động trên đơn; `on_behalf_of_user_id` có giá trị khi người thực hiện xử lý thay theo uỷ quyền. Bảng chỉ ghi thêm, không sửa (`BR-52`).
- `code_sequences` **không có khoá ngoại nào**: khoá là chuỗi `<FORM_CODE>-<yyyyMM>`, không trỏ vào `form_templates`.

## 2.9. Tenant DB — Trợ lý ảo (3 bảng)

`knowledge_documents` · `chat_sessions` · `chat_messages`

```mermaid
erDiagram
    knowledge_documents {
        bigint id PK
        varchar doc_name
        varchar description
        varchar file_url
        varchar file_type
        bigint file_size
        varchar scope_type
        bigint scope_dept_id FK
        bigint scope_role_id FK
        varchar status
        int chunk_count
        varchar vector_collection
        datetime indexed_at
        varchar error_message
        bigint uploaded_by FK
        datetime created_at
        datetime updated_at
    }
    chat_sessions {
        bigint id PK
        bigint user_id FK
        varchar title
        datetime created_at
        datetime updated_at
    }
    chat_messages {
        bigint id PK
        bigint session_id FK
        varchar sender_type
        text content
        text sources
        varchar function_called
        varchar rating
        datetime created_at
        datetime updated_at
    }
    departments |o--o{ knowledge_documents : "scope_dept_id"
    roles |o--o{ knowledge_documents : "scope_role_id"
    users ||--o{ knowledge_documents : "uploaded_by"
    users ||--o{ chat_sessions : "user_id"
    chat_sessions ||--o{ chat_messages : "session_id"
```

- **Không có quan hệ** giữa `knowledge_documents` và `chat_sessions`: nguồn trích dẫn của câu trả lời ghi dạng JSON ở `chat_messages.sources` (BR-79).

## 2.10. Sơ đồ tổng thể — hai vùng không nối nhau

Mỗi nhóm bảng ở §2.1 → §2.9 là một khối; số trên đường là số khoá ngoại giữa hai nhóm (13 cặp nhóm có quan hệ). Hình minh hoạ nguyên tắc cô lập: **không có đường nào nối Master DB với Tenant DB**, và **không bảng nào trong Tenant DB có cột `tenant_id`** — ranh giới cô lập là bản thân cơ sở dữ liệu. Liên kết sang vùng dữ liệu khác lưu bằng mã dạng chuỗi.

```mermaid
flowchart LR
    subgraph MASTER["MASTER DB — 10 bảng, một bản cho nền tảng"]
        direction TB
        G2_1["<b>§2.1 Gói dịch vụ, hợp đồng, hoá đơn</b><br/>service_packages<br/>tenants<br/>tenant_subscriptions<br/>invoices<br/>payment_transactions<br/>tenant_usages"]
        G2_2["<b>§2.2 Quản trị và vận hành nền tảng</b><br/>system_admins<br/>system_audit_logs<br/>tenant_schema_upgrades<br/>tenant_backups"]
    end
    subgraph TENANT["TENANT DB — 31 bảng, một bản cho mỗi tenant"]
        direction TB
        G2_3["<b>§2.3 Cơ cấu tổ chức</b><br/>org_levels<br/>departments<br/>positions<br/>users<br/>tenant_settings"]
        G2_4["<b>§2.4 Phân quyền</b><br/>roles<br/>permissions<br/>role_permissions<br/>user_roles<br/>position_roles"]
        G2_5["<b>§2.5 Mẫu đơn</b><br/>form_categories<br/>form_templates<br/>form_fields<br/>validation_rules"]
        G2_6["<b>§2.6 Quy trình</b><br/>workflows<br/>workflow_steps<br/>workflow_step_conditions"]
        G2_7["<b>§2.7 Đơn và bước xử lý</b><br/>tickets<br/>ticket_steps<br/>ticket_field_values<br/>ticket_attachments"]
        G2_8["<b>§2.8 Nhật ký phê duyệt, đề nghị, uỷ quyền, thông báo</b><br/>ticket_approval_logs<br/>ticket_transfer_requests<br/>ticket_cancel_requests<br/>approval_delegations<br/>notifications<br/>tenant_audit_logs<br/>code_sequences"]
        G2_9["<b>§2.9 Trợ lý ảo</b><br/>knowledge_documents<br/>chat_sessions<br/>chat_messages"]
    end
    G2_1 ---|3| G2_2
    G2_3 ---|2| G2_4
    G2_3 ---|1| G2_5
    G2_3 ---|5| G2_6
    G2_3 ---|5| G2_7
    G2_3 ---|12| G2_8
    G2_3 ---|3| G2_9
    G2_4 ---|1| G2_6
    G2_4 ---|1| G2_9
    G2_5 ---|3| G2_7
    G2_6 ---|1| G2_5
    G2_6 ---|2| G2_7
    G2_7 ---|4| G2_8
```

---

# 3. SƠ ĐỒ LỚP

Lớp thực thể ánh xạ một–một với bảng; mỗi mục §3.1 → §3.9 ứng với nhóm bảng cùng số ở §2. Tên lớp, thuộc tính và kiểu theo quy ước ở §1.

## 3.1. Master DB — Gói dịch vụ, hợp đồng, hoá đơn

`ServicePackage` · `Tenant` · `TenantSubscription` · `Invoice` · `PaymentTransaction` · `TenantUsage`

```mermaid
classDiagram
    direction TB
    class ServicePackage {
        +Long id
        +String packageCode
        +String packageName
        +String description
        +Integer maxUsers
        +Integer maxDepartments
        +Integer storageLimitGb
        +Integer maxFormTemplates
        +Integer maxTicketsPerMonth
        +Integer maxAiCallsPerMonth
        +String featuresJson
        +Integer cpuLimitCores
        +Integer ramLimitMb
        +BigDecimal price
        +Integer durationMonths
        +Boolean isActive
        +Instant createdAt
        +Instant updatedAt
    }
    class Tenant {
        +Long id
        +String tenantCode
        +String tenantName
        +String taxCode
        +String adminEmail
        +String phone
        +String address
        +String dbHost
        +Integer dbPort
        +String dbName
        +String dbUser
        +String dbPasswordEncrypted
        +String schemaVersion
        +String defaultLanguage
        +TenantStatus status
        +String provisionError
        +LocalDate effectiveDate
        +LocalDate expireDate
        +Instant terminatedAt
        +Instant createdAt
        +Instant updatedAt
    }
    class TenantSubscription {
        +Long id
        +LocalDate startDate
        +LocalDate endDate
        +BigDecimal price
        +SubscriptionStatus status
        +String note
        +Instant createdAt
        +Instant updatedAt
    }
    class Invoice {
        +Long id
        +String invoiceNo
        +BigDecimal amount
        +LocalDate issueDate
        +LocalDate dueDate
        +InvoiceStatus status
        +Instant paidAt
        +Instant createdAt
        +Instant updatedAt
    }
    class PaymentTransaction {
        +Long id
        +String txnRef
        +String gatewayTxnNo
        +BigDecimal amount
        +String bankCode
        +String responseCode
        +PaymentStatus status
        +String rawResponse
        +Instant payDate
        +Instant createdAt
        +Instant updatedAt
    }
    class TenantUsage {
        +Long id
        +String periodMonth
        +Integer userCount
        +Integer departmentCount
        +Long storageUsedMb
        +Integer formTemplateCount
        +Integer ticketCount
        +Integer aiCallCount
        +Instant createdAt
        +Instant updatedAt
    }
    Tenant "0..*" --> "1" ServicePackage : package
    TenantSubscription "0..*" --> "1" Tenant : tenant
    TenantSubscription "0..*" --> "1" ServicePackage : package
    Invoice "0..*" --> "1" TenantSubscription : subscription
    Invoice "0..*" --> "1" Tenant : tenant
    PaymentTransaction "0..*" --> "1" Invoice : invoice
    TenantUsage "0..*" --> "1" Tenant : tenant
```

## 3.2. Master DB — Quản trị và vận hành nền tảng

`SystemAdmin` · `SystemAuditLog` · `TenantSchemaUpgrade` · `TenantBackup`

```mermaid
classDiagram
    direction LR
    class SystemAdmin {
        +Long id
        +String username
        +String passwordHash
        +String fullName
        +String email
        +AdminStatus status
        +String resetTokenHash
        +Instant resetTokenExpiry
        +Integer failedLoginAttempts
        +Instant lockedUntil
        +Instant lastLoginAt
        +Boolean mustChangePassword
        +Instant createdAt
        +Instant updatedAt
    }
    class SystemAuditLog {
        +Long id
        +String action
        +String targetType
        +String targetId
        +String detail
        +String ipAddress
        +Instant createdAt
    }
    class TenantSchemaUpgrade {
        +Long id
        +String runCode
        +String fromVersion
        +String targetVersion
        +String toVersion
        +UpgradeStatus status
        +String failedScript
        +String errorMessage
        +Instant startedAt
        +Instant finishedAt
        +Integer durationMs
        +Instant createdAt
        +Instant updatedAt
    }
    class TenantBackup {
        +Long id
        +BackupType backupType
        +BackupStatus status
        +String fileName
        +String filePath
        +Long fileSizeBytes
        +String checksumSha256
        +String schemaVersion
        +Instant offsiteUploadedAt
        +String errorMessage
        +Instant startedAt
        +Instant finishedAt
        +Instant purgedAt
        +Instant createdAt
        +Instant updatedAt
    }
    class Tenant
    SystemAuditLog "0..*" --> "0..1" SystemAdmin : actorAdmin
    SystemAuditLog "0..*" --> "0..1" Tenant : tenant
    TenantSchemaUpgrade "0..*" --> "1" Tenant : tenant
    TenantSchemaUpgrade "0..*" --> "0..1" SystemAdmin : triggeredByAdmin
    TenantBackup "0..*" --> "1" Tenant : tenant
    TenantBackup "0..*" --> "0..1" SystemAdmin : createdByAdmin
```

## 3.3. Tenant DB — Cơ cấu tổ chức

`OrgLevel` · `Department` · `Position` · `User` · `TenantSetting`

```mermaid
classDiagram
    direction TB
    class OrgLevel {
        +Long id
        +String levelName
        +Integer levelOrder
        +String description
        +Instant createdAt
        +Instant updatedAt
    }
    class Department {
        +Long id
        +String deptCode
        +String deptName
        +String description
        +Instant createdAt
        +Instant updatedAt
    }
    class Position {
        +Long id
        +String positionCode
        +String positionName
        +Integer rankLevel
        +String description
        +Instant createdAt
        +Instant updatedAt
    }
    class User {
        +Long id
        +String username
        +String passwordHash
        +String fullName
        +String email
        +String phone
        +Gender gender
        +LocalDate dob
        +String avatarUrl
        +UserStatus status
        +String language
        +Boolean mustChangePassword
        +String resetTokenHash
        +Instant resetTokenExpiry
        +Integer failedLoginAttempts
        +Instant lockedUntil
        +Instant lastLoginAt
        +Instant privacyNoticeAckAt
        +Instant deletedAt
        +Instant createdAt
        +Instant updatedAt
    }
    class TenantSetting {
        +Long id
        +Integer singletonKey
        +String logoUrl
        +String primaryColor
        +String displayName
        +String llmApiKeyEncrypted
        +String defaultLanguage
        +Instant createdAt
        +Instant updatedAt
    }
    Department "0..*" --> "1" OrgLevel : level
    Department "0..*" --> "0..1" Department : parent
    Department "0..*" --> "0..1" User : manager
    Department "0..*" --> "0..1" User : deputyManager
    Position "0..*" --> "0..1" Department : department
    User "0..*" --> "0..1" Department : department
    User "0..*" --> "0..1" Position : position
```

## 3.4. Tenant DB — Phân quyền

`Role` · `Permission` · `RolePermission` · `UserRole` · `PositionRole`

```mermaid
classDiagram
    direction LR
    class Role {
        +Long id
        +String roleCode
        +String roleName
        +String description
        +Boolean isSystem
        +Instant createdAt
        +Instant updatedAt
    }
    class Permission {
        +Long id
        +String permCode
        +String permName
        +String module
        +Instant createdAt
    }
    class RolePermission {
        +Long id
        +Instant createdAt
    }
    class UserRole {
        +Long id
        +Instant assignedAt
    }
    class PositionRole {
        +Long id
        +Instant createdAt
    }
    class Position
    class User
    RolePermission "0..*" --> "1" Role : role
    RolePermission "0..*" --> "1" Permission : permission
    UserRole "0..*" --> "1" User : user
    UserRole "0..*" --> "1" Role : role
    PositionRole "0..*" --> "1" Position : position
    PositionRole "0..*" --> "1" Role : role
```

## 3.5. Tenant DB — Mẫu đơn

`FormCategory` · `FormTemplate` · `FormField` · `ValidationRule`

```mermaid
classDiagram
    direction TB
    class FormCategory {
        +Long id
        +String categoryCode
        +String categoryName
        +String description
        +String icon
        +Integer orderIndex
        +Instant createdAt
        +Instant updatedAt
    }
    class FormTemplate {
        +Long id
        +String formCode
        +String formName
        +String description
        +FormType formType
        +Integer version
        +FormStatus status
        +Instant archivedAt
        +ArchiveReason archiveReason
        +String publishedFormCode
        +Instant createdAt
        +Instant updatedAt
    }
    class FormField {
        +Long id
        +String fieldKey
        +String fieldLabel
        +FieldType fieldType
        +Integer orderIndex
        +String options
        +String defaultValue
        +String placeholder
        +String helpText
        +Instant createdAt
        +Instant updatedAt
    }
    class ValidationRule {
        +Long id
        +Boolean isRequired
        +Integer minLength
        +Integer maxLength
        +BigDecimal minValue
        +BigDecimal maxValue
        +String customPattern
        +String allowedExtensions
        +Integer maxSizeMb
        +String errorMessage
        +Instant createdAt
        +Instant updatedAt
    }
    class User
    class Workflow
    FormTemplate "0..*" --> "0..1" FormCategory : category
    FormTemplate "0..*" --> "0..1" Workflow : workflow
    FormTemplate "0..*" --> "1" User : createdBy
    FormField "0..*" --> "1" FormTemplate : form
    ValidationRule "0..1" --> "1" FormField : field
```

## 3.6. Tenant DB — Quy trình

`Workflow` · `WorkflowStep` · `WorkflowStepCondition`

```mermaid
classDiagram
    direction TB
    class Workflow {
        +Long id
        +String workflowCode
        +String workflowName
        +String description
        +WorkflowStatus status
        +Instant createdAt
        +Instant updatedAt
    }
    class WorkflowStep {
        +Long id
        +Integer stepOrder
        +String stepCode
        +String stepName
        +StepType stepType
        +ApproverType approverType
        +Integer approverRankLevel
        +AssignmentRuleType assignmentRuleType
        +Integer slaHours
        +Instant createdAt
        +Instant updatedAt
    }
    class WorkflowStepCondition {
        +Long id
        +String fieldKey
        +ConditionOperator operator
        +String value
        +LogicOperator logicOperator
        +Integer orderIndex
        +Instant createdAt
        +Instant updatedAt
    }
    class Department
    class Role
    class User
    Workflow "0..*" --> "1" User : createdBy
    WorkflowStep "0..*" --> "1" Workflow : workflow
    WorkflowStep "0..*" --> "0..1" User : approverUser
    WorkflowStep "0..*" --> "0..1" Role : approverRole
    WorkflowStep "0..*" --> "0..1" Department : handlingDepartment
    WorkflowStep "0..*" --> "0..1" User : lastAssignedUser
    WorkflowStep "0..*" --> "0..1" User : fallbackUser
    WorkflowStepCondition "0..*" --> "1" WorkflowStep : step
```

## 3.7. Tenant DB — Đơn và bước xử lý

`Ticket` · `TicketStep` · `TicketFieldValue` · `TicketAttachment`

```mermaid
classDiagram
    direction TB
    class Ticket {
        +Long id
        +String ticketCode
        +TicketStatus status
        +Priority priority
        +Integer submissionRound
        +Integer revisionCount
        +Instant dueDate
        +Integer version
        +Instant submittedAt
        +Instant completedAt
        +Instant createdAt
        +Instant updatedAt
    }
    class TicketStep {
        +Long id
        +Integer stepNo
        +String stepName
        +StepType stepType
        +AssignmentRuleType assignedByRule
        +StepCreatedFrom createdFrom
        +TicketStepStatus status
        +Instant dueDate
        +Instant startedAt
        +Instant completedAt
        +Instant createdAt
        +Instant updatedAt
    }
    class TicketFieldValue {
        +Long id
        +String fieldValue
        +Instant createdAt
        +Instant updatedAt
    }
    class TicketAttachment {
        +Long id
        +String fileName
        +String filePath
        +String fileType
        +Long fileSize
        +Instant uploadedAt
    }
    class FormField
    class FormTemplate
    class User
    class WorkflowStep
    class Workflow
    Ticket "0..*" --> "1" FormTemplate : form
    Ticket "0..*" --> "0..1" Workflow : workflow
    Ticket "0..*" --> "0..1" TicketStep : currentStep
    Ticket "0..*" --> "1" User : creatorUser
    TicketStep "0..*" --> "1" Ticket : ticket
    TicketStep "0..*" --> "0..1" WorkflowStep : workflowStep
    TicketStep "0..*" --> "0..1" User : assigneeUser
    TicketStep "0..*" --> "0..1" User : delegatedFromUser
    TicketStep "0..*" --> "0..1" User : createdByUser
    TicketFieldValue "0..*" --> "1" Ticket : ticket
    TicketFieldValue "0..*" --> "1" FormField : field
    TicketAttachment "0..*" --> "1" Ticket : ticket
    TicketAttachment "0..*" --> "0..1" FormField : field
    TicketAttachment "0..*" --> "1" User : uploadedBy
```

## 3.8. Tenant DB — Nhật ký phê duyệt, đề nghị, uỷ quyền, thông báo

`TicketApprovalLog` · `TicketTransferRequest` · `TicketCancelRequest` · `ApprovalDelegation` · `Notification` · `TenantAuditLog` · `CodeSequence`

```mermaid
classDiagram
    direction LR
    class TicketApprovalLog {
        +Long id
        +Integer submissionRound
        +ApprovalAction action
        +String comment
        +Instant actionDate
    }
    class TicketTransferRequest {
        +Long id
        +String reason
        +RequestStatus status
        +String decisionNote
        +Instant decidedAt
        +Long pendingStepId
        +Instant createdAt
        +Instant updatedAt
    }
    class TicketCancelRequest {
        +Long id
        +String reason
        +RequestStatus status
        +String decisionNote
        +Instant decidedAt
        +Long pendingTicketId
        +Instant createdAt
        +Instant updatedAt
    }
    class ApprovalDelegation {
        +Long id
        +LocalDate fromDate
        +LocalDate toDate
        +String reason
        +Boolean isActive
        +Instant createdAt
        +Instant updatedAt
    }
    class Notification {
        +Long id
        +NotificationType type
        +String refCode
        +String title
        +String content
        +String link
        +Boolean isRead
        +Boolean emailSent
        +Instant createdAt
        +Instant updatedAt
    }
    class TenantAuditLog {
        +Long id
        +String action
        +String targetType
        +String targetId
        +String detail
        +String ipAddress
        +Instant createdAt
    }
    class CodeSequence {
        +Long id
        +String seqKey
        +Integer lastNumber
        +Instant createdAt
        +Instant updatedAt
    }
    class TicketStep
    class Ticket
    class User
    TicketApprovalLog "0..*" --> "1" Ticket : ticket
    TicketApprovalLog "0..*" --> "0..1" TicketStep : ticketStep
    TicketApprovalLog "0..*" --> "1" User : actorUser
    TicketApprovalLog "0..*" --> "0..1" User : onBehalfOfUser
    TicketTransferRequest "0..*" --> "1" TicketStep : ticketStep
    TicketTransferRequest "0..*" --> "1" User : requesterUser
    TicketTransferRequest "0..*" --> "0..1" User : proposedUser
    TicketTransferRequest "0..*" --> "0..1" User : decidedByUser
    TicketTransferRequest "0..*" --> "0..1" User : assignedUser
    TicketCancelRequest "0..*" --> "1" Ticket : ticket
    TicketCancelRequest "0..*" --> "1" User : requesterUser
    TicketCancelRequest "0..*" --> "0..1" User : decidedByUser
    ApprovalDelegation "0..*" --> "1" User : fromUser
    ApprovalDelegation "0..*" --> "1" User : toUser
    Notification "0..*" --> "1" User : user
    TenantAuditLog "0..*" --> "0..1" User : actorUser
```

## 3.9. Tenant DB — Trợ lý ảo

`KnowledgeDocument` · `ChatSession` · `ChatMessage`

```mermaid
classDiagram
    direction TB
    class KnowledgeDocument {
        +Long id
        +String docName
        +String description
        +String fileUrl
        +String fileType
        +Long fileSize
        +DocScopeType scopeType
        +DocStatus status
        +Integer chunkCount
        +String vectorCollection
        +Instant indexedAt
        +String errorMessage
        +Instant createdAt
        +Instant updatedAt
    }
    class ChatSession {
        +Long id
        +String title
        +Instant createdAt
        +Instant updatedAt
    }
    class ChatMessage {
        +Long id
        +SenderType senderType
        +String content
        +String sources
        +String functionCalled
        +MessageRating rating
        +Instant createdAt
        +Instant updatedAt
    }
    class Department
    class Role
    class User
    KnowledgeDocument "0..*" --> "0..1" Department : scopeDept
    KnowledgeDocument "0..*" --> "0..1" Role : scopeRole
    KnowledgeDocument "0..*" --> "1" User : uploadedBy
    ChatSession "0..*" --> "1" User : user
    ChatMessage "0..*" --> "1" ChatSession : session
```

## 3.10. Cơ chế đa người thuê — định tuyến mỗi yêu cầu

Không phải lớp thực thể, mà là các lớp làm nên cơ chế đa người thuê của MOD-01 Tenancy (`05` §2 MOD-01, `04` §4.4) — hình trung tâm của trọng tâm học thuật: một tiến trình phục vụ nhiều doanh nghiệp trên những cơ sở dữ liệu tách rời. Số trên đường là thứ tự `TenantFilter` gọi.

```mermaid
classDiagram
    direction TB
    class TenantFilter {
        +doFilter(request, response, chain)
    }
    class TenantResolver {
        +resolve(HttpServletRequest) String
    }
    class TenantContext {
        <<ThreadLocal>>
        +current() String
        +set(String tenantCode)
        +clear()
    }
    class TenantContextEstablished {
        <<sự kiện>>
        +String tenantCode
    }
    class AbstractRoutingDataSource {
        <<Spring>>
        #determineCurrentLookupKey() Object
    }
    class TenantRoutingDataSource {
        #determineCurrentLookupKey() Object
    }
    class TenantDataSourceRegistry {
        -ConcurrentMap~String, HikariDataSource~ pools
        +evict(String tenantCode)
    }
    class HikariDataSource {
        <<HikariCP>>
        maximumPoolSize = 3
        minimumIdle = 0
    }
    class TenantRegistryPort {
        <<interface>>
    }
    TenantFilter ..> TenantResolver : 1. xác định
    TenantFilter ..> TenantContext : 2. nạp, xoá ở finally
    TenantFilter ..> TenantContextEstablished : 3. phát
    AbstractRoutingDataSource <|-- TenantRoutingDataSource
    TenantRoutingDataSource ..> TenantContext : đọc mã
    TenantRoutingDataSource --> TenantDataSourceRegistry : lấy bể
    TenantDataSourceRegistry "1" o-- "0..*" HikariDataSource : dựng lười
    TenantDataSourceRegistry ..> TenantRegistryPort : thông số kết nối
```

## 3.11. Cơ chế đa người thuê — vòng đời vùng dữ liệu và kiểm chứng

```mermaid
classDiagram
    direction TB
    class ProvisioningService {
        +provisionDataArea(tenantCode, connectionInfo)
        +dropDataArea(tenantCode)
        +restoreDataArea(tenantCode, backupFile)
    }
    class SchemaMigrationService {
        +migrate(String tenantCode)
        +currentVersion(String tenantCode) String
    }
    class TenantDataSourceRegistry {
        +evict(String tenantCode)
    }
    class TenantPoolHealthIndicator {
        +health() Health
    }
    class IsolationProbeService {
        +describeCurrentDataArea()
    }
    class TenantContext {
        <<ThreadLocal>>
        +current() String
    }
    ProvisioningService ..> SchemaMigrationService : chạy nhánh tenant/
    TenantPoolHealthIndicator ..> TenantDataSourceRegistry : liệt kê bể
    IsolationProbeService ..> TenantContext : vùng đang phục vụ
```

- `TenantContext` **bắt buộc** xoá trong khối `finally` của `TenantFilter` — quên là rò dữ liệu sang yêu cầu kế tiếp (`RR-01`).
- `TenantRegistryPort` khai ở MOD-01, MOD-03 hiện thực — cổng đảo phụ thuộc (`05` §3.3). MOD-01 không đọc thẳng bảng `tenants`.
- `ProvisioningService` và `SchemaMigrationService.migrate` là **bốn** thao tác vòng đời duy nhất được ghi từ phạm vi nền tảng vào Tenant DB (`BR-88`): khởi tạo `FR-02`, xoá dữ liệu sau 90 ngày `FR-03`, nâng cấp cấu trúc `FR-08`, phục hồi `FR-09`. Sau phục hồi, MOD-03 gọi `TenantDataSourceRegistry.evict`.
- `TenantContextEstablished` chạy đồng bộ trên cùng luồng yêu cầu; MOD-03 nghe sự kiện để chạy việc *tenant tự kéo* (`02` §5.8).

---

# 4. KIỂM CHỨNG

`docs/tools/diagrams/check_diagrams.py` kiểm các tính chất dưới đây trên chính dữ liệu sinh hình:

| # | Phép kiểm | Kỳ vọng | Thực tế | Kết quả |
|---:|---|---:|---:|:---:|
| 1 | Bảng có mặt trong đúng một nhóm | 41 | 41 | ✅ |
| 2 | Bảng trong nhóm khớp `dbspec.py` | khớp | khớp | ✅ |
| 3 | Nhóm không trộn Master DB với Tenant DB | 0 | 0 | ✅ |
| 4 | Khoá ngoại vẽ trên ERD nhóm (mỗi khoá đúng một lần) | 74 | 74 | ✅ |
| 5 | Lớp thực thể trên sơ đồ lớp | 41 | 41 | ✅ |
| 6 | Liên kết trên sơ đồ lớp | 74 | 74 | ✅ |
| 7 | Đường nối giữa Master DB và Tenant DB | 0 | 0 | ✅ |
| 8 | Bảng Tenant DB có cột `tenant_id` | 0 | 0 | ✅ |
| 9 | Bảng đã loại khỏi phạm vi (`workflow_edge`, `skill`, `user_skill`, bảng luật phân công cấp đơn vị) | 0 | 0 | ✅ |
| 10 | Cột `tickets.form_version`, `is_final_step` | 0 | 0 | ✅ |
| 11 | `users` có cột vai trò | 0 | 0 | ✅ |
| 12 | `form_fields` — `validation_rules` một–một | có | có | ✅ |
| 13 | `departments` tự tham chiếu | 1 | 1 | ✅ |
| 14 | `tickets` ↔ `ticket_steps` hai chiều | có | có | ✅ |
| 15 | `knowledge_documents` nối với phiên trò chuyện | 0 | 0 | ✅ |

Cỡ chữ khi in: đo bằng `docs/tools/mermaid/check_mermaid.py` — thu hình vừa bề ngang A4 *(170 mm dọc, 257 mm ngang)*, ngưỡng đọc được 7pt.

| Mục | Rộng × cao (px) | A4 dọc | A4 ngang | Kết luận |
|---|---:|---:|---:|---|
| §2.1 | 852 × 3797 | 9.0pt | 12.0pt | in dọc được |
| §2.2 | 892 × 2177 | 8.6pt | 12.0pt | in dọc được |
| §2.3 | 959 × 2627 | 8.0pt | 12.0pt | in dọc được |
| §2.4 | 683 × 1290 | 11.3pt | 12.0pt | in dọc được |
| §2.5 | 777 × 2542 | 9.9pt | 12.0pt | in dọc được |
| §2.6 | 1267 × 1984 | 6.1pt | 9.2pt | cần khổ ngang |
| §2.7 | 1158 × 1864 | 6.7pt | 10.1pt | cần khổ ngang |
| §2.8 | 792 × 3580 | 9.7pt | 12.0pt | in dọc được |
| §2.9 | 834 × 1499 | 9.2pt | 12.0pt | in dọc được |
| §2.10 | 810 × 2250 | 9.5pt | 12.0pt | in dọc được |
| §3.1 | 709 × 2448 | 10.9pt | 12.0pt | in dọc được |
| §3.2 | 759 × 1328 | 10.2pt | 12.0pt | in dọc được |
| §3.3 | 801 × 1340 | 9.6pt | 12.0pt | in dọc được |
| §3.4 | 554 × 874 | 12.0pt | 12.0pt | in dọc được |
| §3.5 | 509 × 1654 | 12.0pt | 12.0pt | in dọc được |
| §3.6 | 896 × 1234 | 8.6pt | 12.0pt | in dọc được |
| §3.7 | 1043 × 1330 | 7.4pt | 11.2pt | in dọc được |
| §3.8 | 559 × 2278 | 12.0pt | 12.0pt | in dọc được |
| §3.9 | 583 × 968 | 12.0pt | 12.0pt | in dọc được |
| §3.10 | 1495 × 856 | 5.2pt | 7.8pt | cần khổ ngang |
| §3.11 | 1138 × 414 | 6.8pt | 10.2pt | cần khổ ngang |


---

**Lịch sử phiên bản:** v1.0 — 07/10/2026 — Phiên bản chốt.

*Hết tài liệu DIA-MTA-01 v1.0.*
