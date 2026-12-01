package com.doan.sflow.org.repository;

import com.doan.sflow.domain.master.TenantUsage;
import com.doan.sflow.master.repository.MasterQueryRepository;
import com.doan.sflow.util.QueryResultSupport;
import jakarta.persistence.LockModeType;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.stereotype.Repository;

/** Truy vấn master có kiểu rõ ràng cho OrganizationService, không để JDBC lọt ra service. */
@Repository
public class OrgMasterRepository {

  private final MasterQueryRepository query;

  public OrgMasterRepository(MasterQueryRepository query) {
    this.query = query;
  }

  /**
   * BE-121: mốc được bắt đầu lần thanh toán mới khi hoá đơn đang xử lý = lần thử gần nhất + 900
   * giây; {@code null} khi hoá đơn chưa có lần thử nào. Dùng chung cho danh sách/chi tiết hoá đơn.
   */
  public OffsetDateTime retryAt(long invoiceId) {
    OffsetDateTime lastAttempt =
        query.scalar(
            "select max(p.createdAt) from PaymentTransaction p where p.invoiceId=?1",
            OffsetDateTime.class,
            invoiceId);
    return lastAttempt == null ? null : lastAttempt.plusSeconds(900);
  }

  /** BE-116: dùng chung cho trang thanh toán công khai và luồng huỷ/đối soát của admin. */
  public boolean processingTimedOut(long invoiceId) {
    OffsetDateTime retryAt = retryAt(invoiceId);
    return retryAt == null || !OffsetDateTime.now().isBefore(retryAt);
  }

  public LocalDate latestSubscriptionEnd(long tenantId) {
    return query.scalar(
        "select max(s.endDate) from TenantSubscription s where s.tenantId=?1",
        LocalDate.class,
        tenantId);
  }

  /** Kết quả giữ chỗ một lượt gọi AI: granted + giá trị bộ đếm trả về cho caller. */
  public record AiReservation(boolean granted, long used) {}

  /**
   * Giữ chỗ một lượt gọi AI trong tháng. Khoá hàng bi quan + tăng bộ đếm trong MỘT transaction
   * master giữ ngữ nghĩa atomic của update-returning cũ kèm kiểm tra hạn mức (limit null = không
   * giới hạn). Từ chối khi đã chạm hạn mức và trả bộ đếm hiện tại, như nhánh Q_331 cũ.
   */
  public AiReservation reserveAiCall(long tenantId, LocalDate monthStart, Integer limit) {
    query.execute(MasterJpaQueryText.Q_327, tenantId, monthStart);
    return query.inWriteTransaction(
        em -> {
          TenantUsage usage =
              em.find(
                  TenantUsage.class,
                  new TenantUsage.Key(tenantId, monthStart),
                  LockModeType.PESSIMISTIC_WRITE);
          long current = usage.getAiCallCount();
          if (limit != null && current >= limit) return new AiReservation(false, current);
          usage.setAiCallCount(current + 1);
          usage.setUpdatedAt(OffsetDateTime.now());
          em.flush();
          return new AiReservation(true, current + 1);
        });
  }

  /** Nhả một lượt gọi AI (sàn 0), trả bộ đếm sau khi nhả; luôn cập nhật updated_at như SQL cũ. */
  public long releaseAiCall(long tenantId, LocalDate monthStart) {
    query.execute(MasterJpaQueryText.Q_342, tenantId, monthStart);
    return query.inWriteTransaction(
        em -> {
          TenantUsage usage =
              em.find(
                  TenantUsage.class,
                  new TenantUsage.Key(tenantId, monthStart),
                  LockModeType.PESSIMISTIC_WRITE);
          long next = Math.max(0L, usage.getAiCallCount() - 1);
          usage.setAiCallCount(next);
          usage.setUpdatedAt(OffsetDateTime.now());
          em.flush();
          return next;
        });
  }

  public boolean tenantExists(long tenantId) {
    return query.scalar("select t.id from Tenant t where t.id=?1", Long.class, tenantId) != null;
  }

  /** Thông số kết nối CSDL riêng của tenant dùng bởi bộ định tuyến datasource. */
  public Optional<Map<String, Object>> datasource(String code) {
    return Optional.ofNullable(
        QueryResultSupport.firstRow(
            query.rows(
                "select t.dbHost as db_host,t.dbPort as db_port,t.dbName as db_name,"
                    + "t.dbUser as db_user,t.dbPasswordEncrypted as db_password_encrypted"
                    + " from Tenant t where t.code=?1",
                code)));
  }

  public String systemAdminFullName(long adminId) {
    return query.scalar(
        "select a.fullName from SystemAdmin a where a.id=?1", String.class, adminId);
  }

  public byte[] backupFile(long backupId) {
    return query.scalar(
        "select b.fileContent from TenantBackup b where b.id=?1 and b.status='SUCCESS'",
        byte[].class,
        backupId);
  }

  public String invoiceNumber(long invoiceId) {
    return query.scalar(
        "select i.invoiceNumber from Invoice i where i.id=?1", String.class, invoiceId);
  }

  public Map<String, Object> publicInvoice(String number) {
    List<Map<String, Object>> rows =
        query.rows(
            "select i.id as id,i.invoiceNumber as invoiceNo,i.amount as amount,"
                + "i.currency as currency,i.status as status,i.dueDate as dueDate,"
                + "i.paidAt as paidAt,t.code as tenantCode from Invoice i"
                + " join Tenant t on t.id=i.tenantId where i.invoiceNumber=?1",
            number);
    return QueryResultSupport.firstRow(rows);
  }

  /** Hóa đơn ở dạng phẳng cho trang thanh toán công khai, kèm trạng thái quá hạn xử lý. */
  public Map<String, Object> publicInvoiceApi(String number) {
    List<Map<String, Object>> rows =
        query.rows(
            "select i.id as id,i.invoiceNumber as invoiceNo,t.displayName as tenantName,"
                + "p.packageName as packageName,p.durationMonths as durationMonths,"
                + "s.startDate as startDate,s.endDate as endDate,i.createdAt as createdAt,"
                + "i.dueDate as dueDate,i.amount as amount,i.status as status,"
                + "i.paidAt as paidAt from Invoice i join Tenant t on t.id=i.tenantId"
                + " left join TenantSubscription s on s.id=i.subscriptionId"
                + " left join ServicePackage p on p.id=s.packageId"
                + " where i.invoiceNumber=?1",
            number);
    Map<String, Object> row = QueryResultSupport.firstRow(rows);
    if (row == null) return null;
    long invoiceId = ((Number) row.get("id")).longValue();
    OffsetDateTime retryAt = retryAt(invoiceId);
    boolean timedOut = retryAt == null || !OffsetDateTime.now().isBefore(retryAt);
    String status = String.valueOf(row.get("status"));
    boolean payable =
        "PENDING".equals(status)
            || "FAILED".equals(status)
            || ("PROCESSING".equals(status) && timedOut);
    Map<String, Object> result = new java.util.LinkedHashMap<>();
    result.put("invoiceNo", row.get("invoiceNo"));
    result.put("tenantName", row.get("tenantName"));
    result.put("packageName", row.get("packageName") == null ? "" : row.get("packageName"));
    result.put("durationMonths", row.get("durationMonths") == null ? 0 : row.get("durationMonths"));
    result.put("periodStart", row.get("startDate"));
    result.put("periodEnd", row.get("endDate"));
    result.put("issueDate", row.get("createdAt"));
    result.put("dueDate", row.get("dueDate"));
    result.put("amount", row.get("amount"));
    result.put("status", status);
    result.put("payable", payable);
    // BE-121: chỉ hoá đơn đang xử lý mới có mốc thanh toán lại.
    result.put("retryAt", "PROCESSING".equals(status) ? retryAt : null);
    result.put("paidAt", row.get("paidAt"));
    return result;
  }
}
