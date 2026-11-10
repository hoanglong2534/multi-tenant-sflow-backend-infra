-- BE-13: dữ liệu mẫu có hoá đơn thanh toán trước ngày lập (mốc paid_at < created_at)
-- làm báo cáo doanh thu tính khoản vào sai tháng. Chuyển mốc thanh toán về sau ngày lập.
UPDATE public.invoices
SET paid_at = GREATEST(paid_at, created_at + interval '1 hour'),
    updated_at = now()
WHERE paid_at IS NOT NULL
  AND paid_at < created_at;
