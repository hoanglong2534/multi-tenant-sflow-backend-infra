-- BE-78: luồng ẩn danh cũ ghi INACTIVE, trong khi guard xoá đơn vị/chức danh/vai trò
-- chỉ bỏ qua ANONYMIZED. Chuẩn hoá đúng các bản ghi đã bị ẩn danh (có dấu "deleted-<id>").
-- Không đụng tới người dùng INACTIVE/soft-delete thông thường.
UPDATE users
SET status = 'ANONYMIZED', updated_at = CURRENT_TIMESTAMP
WHERE status = 'INACTIVE'
  AND deleted_at IS NOT NULL
  AND username LIKE 'deleted-%'
  AND email LIKE 'deleted-%@invalid';
