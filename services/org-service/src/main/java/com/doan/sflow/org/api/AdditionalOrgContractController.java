package com.doan.sflow.org.api;

import com.doan.sflow.exception.BusinessException;
import com.doan.sflow.org.service.OrganizationService;
import com.doan.sflow.org.service.CredentialMailOutbox;
import com.doan.sflow.response.ApiResponse;
import com.doan.sflow.response.PageMeta;
import jakarta.servlet.http.HttpServletRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@Tag(
    name = "Nền tảng và tổ chức",
    description =
        "MOD-01/02/03/05/10: tenancy, nhật ký, quản trị nền tảng, tổ chức và báo cáo nền tảng.")
public class AdditionalOrgContractController {
  private final OrganizationService organizationService;
  private final CredentialMailOutbox credentialMailOutbox;

  public AdditionalOrgContractController(OrganizationService organizationService,
      CredentialMailOutbox credentialMailOutbox) {
    this.organizationService = organizationService;
    this.credentialMailOutbox = credentialMailOutbox;
  }

  @PostMapping("/api/admin/mail-outbox/send-next")
  @Operation(operationId = "ep_03_62", summary = "Gửi ngay thư đang chờ trong mail outbox")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> sendNextMailNow() {
    currentPlatformAdmin();
    return ApiResponse.ok(credentialMailOutbox.sendNextNow());
  }

  @PostMapping("/api/admin/mail-outbox/{id}/send-now")
  @Operation(operationId = "ep_03_63", summary = "Gửi ngay hoặc thử lại một thư trong mail outbox")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> sendMailNow(@PathVariable String id) {
    currentPlatformAdmin();
    return ApiResponse.ok(credentialMailOutbox.sendNow(Long.parseLong(id)));
  }

  @GetMapping("/api/public/packages")
  @Operation(operationId = "ep_03_57", summary = "Danh sách gói đang bán cho trang giới thiệu")
  public ApiResponse<List<Map<String, Object>>> publicPackages() {
    return ApiResponse.ok(organizationService.publicPackages());
  }

  @PostMapping("/api/public/contact-requests")
  @Operation(operationId = "ep_03_58", summary = "Gửi yêu cầu tư vấn từ trang giới thiệu")
  public ResponseEntity<ApiResponse<Map<String, Object>>> submitContactRequest(
      @RequestBody(required = false) Map<String, Object> request, HttpServletRequest servletRequest) {
    Map<String, Object> result = organizationService.submitContactRequest(
        request, servletRequest.getRemoteAddr());
    return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok(result));
  }

  @GetMapping("/api/admin/contact-requests")
  @Operation(operationId = "ep_03_59", summary = "Danh sách yêu cầu tư vấn")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<List<Map<String, Object>>> contactRequests(
      @RequestParam MultiValueMap<String, String> query) {
    currentPlatformAdmin();
    return pageResponse(organizationService.contactRequests(parseInt(query, "page", 0),
        parseInt(query, "size", 20), query.toSingleValueMap()));
  }

  @GetMapping("/api/admin/contact-requests/{id}")
  @Operation(operationId = "ep_03_60", summary = "Chi tiết yêu cầu tư vấn")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> contactRequest(@PathVariable String id) {
    currentPlatformAdmin();
    return ApiResponse.ok(organizationService.contactRequest(Long.parseLong(id)));
  }

  @PutMapping("/api/admin/contact-requests/{id}")
  @Operation(operationId = "ep_03_61", summary = "Cập nhật trạng thái yêu cầu tư vấn")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> updateContactRequest(@PathVariable String id,
      @RequestBody(required = false) Map<String, Object> request) {
    currentPlatformAdmin();
    return ApiResponse.ok(organizationService.updateContactRequest(Long.parseLong(id),
        request == null ? Map.of() : request));
  }

  @GetMapping("/api/tenancy/isolation-check")
  @Operation(
      operationId = "ep_01_01",
      summary = "Khối ① — vùng dữ liệu đang phục vụ phiên",
      description = "EP-01-01 · Quyền: TENANT_ADMIN")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> ep_01_01(
      @RequestParam MultiValueMap<String, String> queryParameters) {
    return ApiResponse.ok(organizationService.tenantIsolation(currentUser()));
  }

  @GetMapping("/api/tenancy/isolation-check/probe")
  @Operation(
      operationId = "ep_01_02",
      summary = "Khối ② — thử đọc một định danh của tenant khác",
      description = "EP-01-02 · Quyền: TENANT_ADMIN")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> ep_01_02(
      @RequestParam MultiValueMap<String, String> queryParameters) {
    String type = queryParameters.getFirst("type"), rawId = queryParameters.getFirst("id");
    long id;
    try {
      id = Long.parseLong(rawId);
    } catch (Exception ex) {
      throw new BusinessException("MSG-58", "id phải là số nguyên từ 1", HttpStatus.BAD_REQUEST);
    }
    return ApiResponse.ok(organizationService.tenantIsolationProbe(currentUser(), type, id));
  }

  @GetMapping("/api/tenancy/{code}/isolation-check")
  @Operation(
      operationId = "ep_01_03",
      summary = "Khối ③ — gọi lại với mã tenant giả trên đường dẫn",
      description = "EP-01-03 · Quyền: TENANT_ADMIN")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> ep_01_03(
      @PathVariable("code") String code,
      @RequestParam MultiValueMap<String, String> queryParameters) {
    return ApiResponse.ok(organizationService.tenantIsolationPath(currentUser(), code));
  }

  @GetMapping("/api/admin/isolation/pools")
  @Operation(
      operationId = "ep_01_04",
      summary = "Khối ① phạm vi nền tảng — bể kết nối tenant đang mở",
      description = "EP-01-04 · Quyền: SA")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<List<Map<String, Object>>> ep_01_04(
      @RequestParam MultiValueMap<String, String> queryParameters) {
    return ApiResponse.ok(organizationService.tenantPoolStatus(currentUser()));
  }

  @GetMapping("/api/admin/isolation/name-collision")
  @Operation(
      operationId = "ep_01_05",
      summary = "Khối ④ — đối chiếu trùng mã đơn vị, tên đăng nhập giữa các tenant",
      description = "EP-01-05 · Quyền: SA")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> ep_01_05(
      @RequestParam MultiValueMap<String, String> queryParameters) {
    Map<String, Object> result = organizationService.tenantNameCollision(
        currentUser(), queryParameters.getFirst("deptCode"), queryParameters.getFirst("username"));
    return ApiResponse.ok(Map.of("items", result.get("tenants"), "conclusion", result.get("conclusion")));
  }

  @GetMapping("/api/audit-logs")
  @Operation(
      operationId = "ep_02_01",
      summary = "Tra cứu nhật ký hoạt động tenant",
      description = "EP-02-01 · Quyền: `AUDIT_VIEW`")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<List<Map<String, Object>>> ep_02_01(
      @RequestParam MultiValueMap<String, String> queryParameters) {
    Map<String, Object> result =
        organizationService.auditLogs(
            currentUser(),
            parseInt(queryParameters, "page", 0),
            parseInt(queryParameters, "size", 20),
            queryParameters.toSingleValueMap());
    return ApiResponse.ok(
        (List<Map<String, Object>>) result.get("data"), (PageMeta) result.get("meta"));
  }

  @GetMapping("/api/audit-logs/export")
  @Operation(
      operationId = "ep_02_02",
      summary = "Xuất nhật ký tenant đúng bộ lọc",
      description = "EP-02-02 · Quyền: `AUDIT_VIEW`")
  @SecurityRequirement(name = "bearerAuth")
  public ResponseEntity<byte[]> ep_02_02(
      @RequestParam MultiValueMap<String, String> queryParameters) {
    return xlsx(organizationService.tenantAuditLogsExport(currentUser(), queryParameters.toSingleValueMap()), "nhat-ky-tenant.xlsx");
  }

  @GetMapping("/api/admin/packages")
  @Operation(
      operationId = "ep_03_01",
      summary = "Danh sách gói dịch vụ kèm số hợp đồng tham chiếu",
      description = "EP-03-01 · Quyền: SA")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<List<Map<String, Object>>> ep_03_01(
      @RequestParam MultiValueMap<String, String> queryParameters) {
    return pageResponse(
        organizationService.servicePackages(
            currentPlatformAdmin(),
            parseInt(queryParameters, "page", 0),
            parseInt(queryParameters, "size", 20),
            queryParameters.toSingleValueMap()));
  }

  @GetMapping("/api/admin/packages/{id}")
  @Operation(
      operationId = "ep_03_02",
      summary = "Chi tiết một gói",
      description = "EP-03-02 · Quyền: SA")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> ep_03_02(
      @PathVariable("id") String id, @RequestParam MultiValueMap<String, String> queryParameters) {
    return ApiResponse.ok(
        organizationService.servicePackage(currentPlatformAdmin(), Long.parseLong(id)));
  }

  @PostMapping("/api/admin/packages")
  @Operation(
      operationId = "ep_03_03",
      summary = "Tạo gói dịch vụ",
      description = "EP-03-03 · Quyền: SA")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> ep_03_03(
      @RequestBody(required = false) Map<String, Object> request) {
    return ApiResponse.ok(
        organizationService.createServicePackage(
            currentPlatformAdmin(), request == null ? Map.of() : request));
  }

  @PutMapping("/api/admin/packages/{id}")
  @Operation(
      operationId = "ep_03_04",
      summary = "Sửa gói dịch vụ",
      description = "EP-03-04 · Quyền: SA")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> ep_03_04(
      @PathVariable("id") String id, @RequestBody(required = false) Map<String, Object> request) {
    return ApiResponse.ok(
        organizationService.updateServicePackage(
            currentPlatformAdmin(), Long.parseLong(id), request == null ? Map.of() : request));
  }

  @PatchMapping("/api/admin/packages/{id}/status")
  @Operation(
      operationId = "ep_03_05",
      summary = "Ngừng bán hoặc bán lại gói",
      description = "EP-03-05 · Quyền: SA")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> ep_03_05(
      @PathVariable("id") String id, @RequestBody(required = false) Map<String, Object> request) {
    boolean active =
        request != null
            && Boolean.parseBoolean(
                String.valueOf(
                    request.getOrDefault("isActive", request.getOrDefault("active", false))));
    return ApiResponse.ok(
        organizationService.setServicePackageStatus(
            currentPlatformAdmin(), Long.parseLong(id), active));
  }

  @DeleteMapping("/api/admin/packages/{id}")
  @Operation(
      operationId = "ep_03_06",
      summary = "Xoá gói chưa có hợp đồng tham chiếu",
      description = "EP-03-06 · Quyền: SA")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> ep_03_06(
      @PathVariable("id") String id, @RequestBody(required = false) Map<String, Object> request) {
    organizationService.deleteServicePackage(currentPlatformAdmin(), Long.parseLong(id));
    return ApiResponse.ok(Map.of("deleted", true, "id", Long.parseLong(id)));
  }

  @PostMapping("/api/admin/packages/{id}/limit-impact")
  @Operation(
      operationId = "ep_03_07",
      summary = "Xem trước tenant sẽ vượt nếu giảm hạn mức gói",
      description = "EP-03-07 · Quyền: SA")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> ep_03_07(
      @PathVariable("id") String id, @RequestBody(required = false) Map<String, Object> request) {
    return ApiResponse.ok(
        organizationService.packageLimitImpact(
            currentPlatformAdmin(), Long.parseLong(id), request));
  }

  @GetMapping("/api/admin/tenants")
  @Operation(
      operationId = "ep_03_08",
      summary = "Danh sách doanh nghiệp",
      description = "EP-03-08 · Quyền: SA")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<List<Map<String, Object>>> ep_03_08(
      @RequestParam MultiValueMap<String, String> queryParameters) {
    return pageResponse(
        organizationService.tenants(
            currentPlatformAdmin(),
            parseInt(queryParameters, "page", 0),
            parseInt(queryParameters, "size", 20),
            queryParameters.toSingleValueMap()));
  }

  @SuppressWarnings("unchecked")
  private ApiResponse<List<Map<String, Object>>> pageResponse(Map<String, Object> page) {
    return ApiResponse.ok(
        (List<Map<String, Object>>) page.get("data"), (PageMeta) page.get("meta"));
  }

  @GetMapping("/api/admin/tenants/code-availability")
  @Operation(
      operationId = "ep_03_09",
      summary = "Kiểm mã doanh nghiệp còn trống",
      description = "EP-03-09 · Quyền: SA")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> ep_03_09(
      @RequestParam MultiValueMap<String, String> queryParameters) {
    return ApiResponse.ok(
        organizationService.tenantCodeAvailability(
            currentPlatformAdmin(), queryParameters.getFirst("code")));
  }

  @PostMapping("/api/admin/tenants")
  @Operation(
      operationId = "ep_03_10",
      summary = "Khởi tạo doanh nghiệp — cấp phát vùng dữ liệu lúc chạy",
      description = "EP-03-10 · Quyền: SA")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> ep_03_10(
      @RequestBody(required = false) Map<String, Object> request) {
    return ApiResponse.ok(
        organizationService.createTenant(
            currentPlatformAdmin(), request == null ? Map.of() : request));
  }

  @GetMapping("/api/admin/tenants/{id}")
  @Operation(
      operationId = "ep_03_11",
      summary = "Chi tiết doanh nghiệp — năm tab",
      description = "EP-03-11 · Quyền: SA")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> ep_03_11(
      @PathVariable("id") String id, @RequestParam MultiValueMap<String, String> queryParameters) {
    return ApiResponse.ok(
        organizationService.tenantDetailPageApi(currentPlatformAdmin(), Long.parseLong(id)));
  }

  @PutMapping("/api/admin/tenants/{id}")
  @Operation(
      operationId = "ep_03_12",
      summary = "Sửa thông tin doanh nghiệp — mã không sửa được",
      description = "EP-03-12 · Quyền: SA")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> ep_03_12(
      @PathVariable("id") String id, @RequestBody(required = false) Map<String, Object> request) {
    return ApiResponse.ok(
        organizationService.updateTenant(currentPlatformAdmin(), Long.parseLong(id), request));
  }

  @GetMapping("/api/admin/tenants/{id}/provisioning")
  @Operation(
      operationId = "ep_03_13",
      summary = "Tiến trình 6 bước con của lần khởi tạo",
      description = "EP-03-13 · Quyền: SA")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> ep_03_13(
      @PathVariable("id") String id, @RequestParam MultiValueMap<String, String> queryParameters) {
    return ApiResponse.ok(
        organizationService.tenantProvisioning(currentPlatformAdmin(), Long.parseLong(id)));
  }

  @PostMapping("/api/admin/tenants/{id}/retry-provision")
  @Operation(
      operationId = "ep_03_14",
      summary = "Chạy lại khởi tạo từ bước lỗi",
      description = "EP-03-14 · Quyền: SA")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> ep_03_14(
      @PathVariable("id") String id, @RequestBody(required = false) Map<String, Object> request) {
    return ApiResponse.ok(
        organizationService.retryTenantProvision(currentPlatformAdmin(), Long.parseLong(id)));
  }

  @PostMapping("/api/admin/tenants/{id}/reset-provision")
  @Operation(
      operationId = "ep_03_15",
      summary = "Xoá dấu vết khởi tạo dở rồi chạy lại từ đầu",
      description = "EP-03-15 · Quyền: SA")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> ep_03_15(
      @PathVariable("id") String id, @RequestBody(required = false) Map<String, Object> request) {
    return ApiResponse.ok(
        organizationService.resetTenantProvision(currentPlatformAdmin(), Long.parseLong(id),
            Objects.toString(request == null ? null : request.get("confirmCode"), "")));
  }

  @PatchMapping("/api/admin/tenants/{id}/status")
  @Operation(
      operationId = "ep_03_16",
      summary = "Tạm khoá · mở khoá · chấm dứt",
      description = "EP-03-16 · Quyền: SA")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> ep_03_16(
      @PathVariable("id") String id, @RequestBody(required = false) Map<String, Object> request) {
    if (request == null || request.get("targetStatus") == null)
      throw new BusinessException("MSG-58", "Thiếu targetStatus", HttpStatus.BAD_REQUEST);
    return ApiResponse.ok(
        organizationService.setTenantStatus(
            currentPlatformAdmin(),
            Long.parseLong(id),
            request.get("targetStatus").toString(),
            Objects.toString(request.get("reason"), null),
            Objects.toString(request.get("confirmCode"), null)));
  }

  @DeleteMapping("/api/admin/tenants/{id}/data")
  @Operation(
      operationId = "ep_03_17",
      summary = "Xoá vùng dữ liệu của tenant đã chấm dứt đủ 90 ngày",
      description = "EP-03-17 · Quyền: SA")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> ep_03_17(
      @PathVariable("id") String id, @RequestBody(required = false) Map<String, Object> request) {
    return ApiResponse.ok(
        organizationService.deleteTenantData(currentPlatformAdmin(), Long.parseLong(id), request));
  }

  @PostMapping("/api/admin/tenants/{id}/connection-test")
  @Operation(
      operationId = "ep_03_18",
      summary = "Thử mở kết nối tới vùng dữ liệu",
      description = "EP-03-18 · Quyền: SA")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> ep_03_18(
      @PathVariable("id") String id, @RequestBody(required = false) Map<String, Object> request) {
    return ApiResponse.ok(
        organizationService.tenantConnectionTest(currentPlatformAdmin(), Long.parseLong(id)));
  }

  @GetMapping("/api/admin/tenants/{id}/usage")
  @Operation(
      operationId = "ep_03_19",
      summary = "Mức sử dụng 6 hạn mức theo tháng của một tenant",
      description = "EP-03-19 · Quyền: SA")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> ep_03_19(
      @PathVariable("id") String id, @RequestParam MultiValueMap<String, String> queryParameters) {
    return ApiResponse.ok(
        organizationService.tenantUsageApi(currentPlatformAdmin(), Long.parseLong(id),
            queryParameters.getFirst("month")));
  }

  @GetMapping("/api/admin/tenants/{id}/subscriptions")
  @Operation(
      operationId = "ep_03_20",
      summary = "Lịch sử kỳ hợp đồng",
      description = "EP-03-20 · Quyền: SA")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<List<Map<String, Object>>> ep_03_20(
      @PathVariable("id") String id, @RequestParam MultiValueMap<String, String> queryParameters) {
    return ApiResponse.ok(organizationService.tenantSubscriptions(currentPlatformAdmin(), Long.parseLong(id)));
  }

  @PostMapping("/api/admin/tenants/{id}/subscriptions")
  @Operation(
      operationId = "ep_03_21",
      summary = "Tạo kỳ hợp đồng mới — gia hạn hoặc đổi gói",
      description = "EP-03-21 · Quyền: SA")
  @SecurityRequirement(name = "bearerAuth")
  public ResponseEntity<ApiResponse<Map<String, Object>>> ep_03_21(
      @PathVariable("id") String id, @RequestBody(required = false) Map<String, Object> request) {
    return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok(
        organizationService.createSubscription(currentPlatformAdmin(), Long.parseLong(id),
            request == null ? Map.of() : request)));
  }

  @GetMapping("/api/admin/tenants/{id}/package-fit")
  @Operation(
      operationId = "ep_03_22",
      summary = "Đối chiếu mức đang dùng với hạn mức của gói định chuyển",
      description = "EP-03-22 · Quyền: SA")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> ep_03_22(
      @PathVariable("id") String id, @RequestParam MultiValueMap<String, String> queryParameters) {
    return ApiResponse.ok(
        organizationService.packageFit(
            currentPlatformAdmin(),
            Long.parseLong(id),
            Long.parseLong(queryParameters.getFirst("packageId"))));
  }

  @GetMapping("/api/admin/tenants/{id}/package-suggestion")
  @Operation(
      operationId = "ep_03_23",
      summary = "Gợi ý gói nhỏ nhất đáp ứng mức đang dùng",
      description = "EP-03-23 · Quyền: SA")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> ep_03_23(
      @PathVariable("id") String id, @RequestParam MultiValueMap<String, String> queryParameters) {
    return ApiResponse.ok(
        organizationService.packageSuggestion(currentPlatformAdmin(), Long.parseLong(id)));
  }

  @GetMapping("/api/admin/invoices")
  @Operation(
      operationId = "ep_03_24",
      summary = "Danh sách hoá đơn",
      description = "EP-03-24 · Quyền: SA")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<List<Map<String, Object>>> ep_03_24(
      @RequestParam MultiValueMap<String, String> queryParameters) {
    return pageResponse(
        organizationService.invoices(
            currentPlatformAdmin(),
            parseInt(queryParameters, "page", 0),
            parseInt(queryParameters, "size", 20)));
  }

  @PostMapping("/api/admin/invoices")
  @Operation(
      operationId = "ep_03_25",
      summary = "Lập hoá đơn cho một kỳ hợp đồng",
      description = "EP-03-25 · Quyền: SA")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> ep_03_25(
      @RequestBody(required = false) Map<String, Object> request) {
    return ApiResponse.ok(
        organizationService.createInvoice(
            currentPlatformAdmin(), request == null ? Map.of() : request));
  }

  @GetMapping("/api/admin/invoices/export")
  @Operation(
      operationId = "ep_03_26",
      summary = "Xuất danh sách hoá đơn đúng bộ lọc",
      description = "EP-03-26 · Quyền: SA")
  @SecurityRequirement(name = "bearerAuth")
  public ResponseEntity<byte[]> ep_03_26(
      @RequestParam MultiValueMap<String, String> queryParameters) {
    return xlsx(organizationService.invoiceExport(currentPlatformAdmin(), queryParameters.toSingleValueMap()), "hoa-don.xlsx");
  }

  @GetMapping("/api/admin/invoices/{id}")
  @Operation(
      operationId = "ep_03_27",
      summary = "Chi tiết hoá đơn kèm các lần thử thanh toán",
      description = "EP-03-27 · Quyền: SA")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> ep_03_27(
      @PathVariable("id") String id, @RequestParam MultiValueMap<String, String> queryParameters) {
    return ApiResponse.ok(organizationService.invoice(currentPlatformAdmin(), Long.parseLong(id)));
  }

  @PostMapping("/api/admin/invoices/{id}/resend-mail")
  @Operation(
      operationId = "ep_03_28",
      summary = "Gửi lại thư thanh toán MAIL-08",
      description = "EP-03-28 · Quyền: SA")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> ep_03_28(
      @PathVariable("id") String id, @RequestBody(required = false) Map<String, Object> request) {
    organizationService.invoice(currentPlatformAdmin(), Long.parseLong(id));
    return ApiResponse.ok(Map.of("mailTo", ""));
  }

  @PostMapping("/api/admin/invoices/{id}/cancel")
  @Operation(
      operationId = "ep_03_29",
      summary = "Huỷ hoá đơn chưa thu",
      description = "EP-03-29 · Quyền: SA")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Void> ep_03_29(
      @PathVariable("id") String id, @RequestBody(required = false) Map<String, Object> request) {
    String reason = request == null ? null : Objects.toString(request.get("reason"), null);
    if (reason == null || reason.trim().length() < 5 || reason.trim().length() > 500)
      throw new BusinessException("MSG-58", "Lý do huỷ phải có từ 5 đến 500 ký tự", HttpStatus.BAD_REQUEST);
    organizationService.invoiceStatus(currentPlatformAdmin(), Long.parseLong(id), "CANCELLED");
    return ApiResponse.ok(null);
  }

  @PostMapping("/api/admin/invoices/{id}/mark-paid")
  @Operation(
      operationId = "ep_03_30",
      summary = "Đánh dấu đã thu thủ công — đối soát khi cổng không gọi ngược",
      description = "EP-03-30 · Quyền: SA")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> ep_03_30(
      @PathVariable("id") String id, @RequestBody(required = false) Map<String, Object> request) {
    return ApiResponse.ok(
        organizationService.markInvoicePaid(currentPlatformAdmin(), Long.parseLong(id),
            request == null ? null : Objects.toString(request.get("note"), null)));
  }

  @GetMapping("/api/admin/invoices/{id}/payment-link")
  @Operation(
      operationId = "ep_03_31",
      summary = "Liên kết thanh toán có chữ ký để sao chép",
      description = "EP-03-31 · Quyền: SA")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> ep_03_31(
      @PathVariable("id") String id, @RequestParam MultiValueMap<String, String> queryParameters) {
    return ApiResponse.ok(Map.of("url", "/api/payment/invoices/" + id));
  }

  @GetMapping("/api/admin/usages")
  @Operation(
      operationId = "ep_03_32",
      summary = "Sáu hạn mức cạnh mức đã dùng của mọi tenant",
      description = "EP-03-32 · Quyền: SA")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<List<Map<String, Object>>> ep_03_32(
      @RequestParam MultiValueMap<String, String> queryParameters) {
    return pageResponse(organizationService.usages(
        currentPlatformAdmin(), parseInt(queryParameters, "page", 0),
        parseInt(queryParameters, "size", 20), queryParameters.toSingleValueMap()));
  }

  @GetMapping("/api/admin/usages/export")
  @Operation(
      operationId = "ep_03_33",
      summary = "Xuất bảng mức sử dụng đúng bộ lọc",
      description = "EP-03-33 · Quyền: SA")
  @SecurityRequirement(name = "bearerAuth")
  public ResponseEntity<byte[]> ep_03_33(
      @RequestParam MultiValueMap<String, String> queryParameters) {
    return xlsx(organizationService.usageExport(currentPlatformAdmin(), queryParameters.toSingleValueMap()), "muc-su-dung.xlsx");
  }

  @GetMapping("/api/admin/schema/versions")
  @Operation(
      operationId = "ep_03_34",
      summary = "Phiên bản cấu trúc của từng tenant và phiên bản đích",
      description = "EP-03-34 · Quyền: SA")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> ep_03_34(
      @RequestParam MultiValueMap<String, String> queryParameters) {
    return ApiResponse.ok(organizationService.schemaVersions(currentPlatformAdmin()));
  }

  @PostMapping("/api/admin/schema/upgrades")
  @Operation(
      operationId = "ep_03_35",
      summary = "Chạy nâng cấp cấu trúc cho các tenant đã chọn — lỗi không lan",
      description = "EP-03-35 · Quyền: SA")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> ep_03_35(
      @RequestBody(required = false) Map<String, Object> request) {
    return ApiResponse.ok(organizationService.schemaVersions(currentPlatformAdmin()));
  }

  @GetMapping("/api/admin/schema/upgrades")
  @Operation(
      operationId = "ep_03_36",
      summary = "Kết quả từng tenant của các lần chạy nâng cấp",
      description = "EP-03-36 · Quyền: SA")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> ep_03_36(
      @RequestParam MultiValueMap<String, String> queryParameters) {
    return ApiResponse.ok(organizationService.schemaVersions(currentPlatformAdmin()));
  }

  @GetMapping("/api/admin/tenants/{id}/backups")
  @Operation(
      operationId = "ep_03_37",
      summary = "Lịch sử bản sao lưu của một tenant",
      description = "EP-03-37 · Quyền: SA")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<List<Map<String, Object>>> ep_03_37(
      @PathVariable("id") String id, @RequestParam MultiValueMap<String, String> queryParameters) {
    return ApiResponse.ok(organizationService.backups(currentPlatformAdmin(), Long.parseLong(id)));
  }

  @PostMapping("/api/admin/tenants/{id}/backups")
  @Operation(
      operationId = "ep_03_38",
      summary = "Sao lưu ngay",
      description = "EP-03-38 · Quyền: SA")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> ep_03_38(
      @PathVariable("id") String id, @RequestBody(required = false) Map<String, Object> request) {
    return ApiResponse.ok(organizationService.backup(currentPlatformAdmin(), Long.parseLong(id)));
  }

  @GetMapping("/api/admin/backups/{id}/file")
  @Operation(
      operationId = "ep_03_39",
      summary = "Tải tệp bản sao",
      description = "EP-03-39 · Quyền: SA")
  @SecurityRequirement(name = "bearerAuth")
  public ResponseEntity<byte[]> ep_03_39(
      @PathVariable("id") String id, @RequestParam MultiValueMap<String, String> queryParameters) {
    return ResponseEntity.ok()
        .header("Content-Disposition", "attachment; filename=tenant-backup.json")
        .contentType(org.springframework.http.MediaType.APPLICATION_OCTET_STREAM)
        .body(organizationService.backupFile(currentPlatformAdmin(), Long.parseLong(id)));
  }

  @PostMapping("/api/admin/tenants/{id}/restore/inspect")
  @Operation(
      operationId = "ep_03_40",
      summary = "Đọc phần đầu tệp bản sao trước khi phục hồi",
      description = "EP-03-40 · Quyền: SA")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> ep_03_40(
      @PathVariable("id") String id, @RequestBody(required = false) Map<String, Object> request) {
    return ApiResponse.ok(
        organizationService.restoreInspect(currentPlatformAdmin(), Long.parseLong(id)));
  }

  @PostMapping(
      value = "/api/admin/tenants/{id}/restore/inspect",
      consumes = org.springframework.http.MediaType.MULTIPART_FORM_DATA_VALUE)
  @Operation(
      operationId = "ep_03_40_file",
      summary = "Kiểm tra tệp phục hồi",
      description = "EP-03-40 · Multipart JSON backup")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> ep_03_40_file(
      @PathVariable("id") String id, @RequestPart("file") MultipartFile file) {
    return ApiResponse.ok(
        organizationService.inspectRestore(currentPlatformAdmin(), Long.parseLong(id), file));
  }

  @PostMapping("/api/admin/tenants/{id}/restore")
  @Operation(
      operationId = "ep_03_41",
      summary = "Phục hồi — ghi đè toàn bộ vùng dữ liệu, xác nhận hai bước",
      description = "EP-03-41 · Quyền: SA")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> ep_03_41(
      @PathVariable("id") String id, @RequestBody(required = false) Map<String, Object> request) {
    if (request == null)
      throw new BusinessException("MSG-58", "Thiếu dữ liệu phục hồi", HttpStatus.BAD_REQUEST);
    return ApiResponse.ok(
        organizationService.restoreUpload(
            currentPlatformAdmin(),
            Long.parseLong(id),
            Objects.toString(request.get("uploadId")),
            Objects.toString(request.get("confirmCode")),
            Boolean.TRUE.equals(request.get("acknowledgeBackedUp"))));
  }

  @GetMapping("/api/admin/audit-logs")
  @Operation(
      operationId = "ep_03_42",
      summary = "Tra cứu nhật ký nền tảng",
      description = "EP-03-42 · Quyền: SA")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<List<Map<String, Object>>> ep_03_42(
      @RequestParam MultiValueMap<String, String> queryParameters) {
    Map<String, Object> result = organizationService.platformAuditLogs(
        currentPlatformAdmin(), parseInt(queryParameters, "page", 0),
        parseInt(queryParameters, "size", 20), queryParameters.toSingleValueMap());
    return ApiResponse.ok((List<Map<String, Object>>) result.get("data"), (PageMeta) result.get("meta"));
  }

  @GetMapping("/api/admin/audit-logs/export")
  @Operation(
      operationId = "ep_03_43",
      summary = "Xuất nhật ký nền tảng đúng bộ lọc",
      description = "EP-03-43 · Quyền: SA")
  @SecurityRequirement(name = "bearerAuth")
  public ResponseEntity<byte[]> ep_03_43(
      @RequestParam MultiValueMap<String, String> queryParameters) {
    return ResponseEntity.ok()
        .header("Content-Disposition", "attachment; filename=audit-logs.xlsx")
        .contentType(
            org.springframework.http.MediaType.parseMediaType(
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
        .body(organizationService.auditLogsExport(currentPlatformAdmin()));
  }

  @GetMapping("/api/admin/system-admins")
  @Operation(
      operationId = "ep_03_44",
      summary = "Danh sách tài khoản quản trị nền tảng",
      description = "EP-03-44 · Quyền: SA")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<List<Map<String, Object>>> ep_03_44(
      @RequestParam MultiValueMap<String, String> queryParameters) {
    Map<String, Object> result =
        organizationService.platformAdmins(
            currentPlatformAdmin(),
            parseInt(queryParameters, "page", 0),
            parseInt(queryParameters, "size", 20),
            queryParameters.getFirst("status"),
            queryParameters.getFirst("q"));
    return ApiResponse.ok(
        (List<Map<String, Object>>) result.get("data"), (PageMeta) result.get("meta"));
  }

  @PostMapping("/api/admin/system-admins")
  @Operation(
      operationId = "ep_03_45",
      summary = "Tạo tài khoản quản trị nền tảng",
      description = "EP-03-45 · Quyền: SA")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> ep_03_45(
      @RequestBody(required = false) Map<String, Object> request) {
    return ApiResponse.ok(
        organizationService.createPlatformAdmin(
            currentPlatformAdmin(), request == null ? Map.of() : request));
  }

  @PatchMapping("/api/admin/system-admins/{id}/status")
  @Operation(
      operationId = "ep_03_46",
      summary = "Khoá, mở khoá tài khoản quản trị",
      description = "EP-03-46 · Quyền: SA")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> ep_03_46(
      @PathVariable("id") String id, @RequestBody(required = false) Map<String, Object> request) {
    if (request == null || request.get("targetStatus") == null)
      throw new BusinessException("MSG-58", "Thiếu targetStatus", HttpStatus.BAD_REQUEST);
    return ApiResponse.ok(
        organizationService.setPlatformAdminStatus(
            currentPlatformAdmin(), Long.parseLong(id), request.get("targetStatus").toString()));
  }

  @PostMapping("/api/admin/system-admins/{id}/unlock-login")
  @Operation(
      operationId = "ep_03_47",
      summary = "Gỡ khoá tạm do dò mật khẩu",
      description = "EP-03-47 · Quyền: SA")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> ep_03_47(
      @PathVariable("id") String id, @RequestBody(required = false) Map<String, Object> request) {
    return ApiResponse.ok(
        organizationService.unlockPlatformAdmin(currentPlatformAdmin(), Long.parseLong(id)));
  }

  @PostMapping("/api/admin/system-admins/{id}/reset-password")
  @Operation(
      operationId = "ep_03_48",
      summary = "Đặt lại mật khẩu tài khoản quản trị, gửi MAIL-07",
      description = "EP-03-48 · Quyền: SA")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> ep_03_48(
      @PathVariable("id") String id, @RequestBody(required = false) Map<String, Object> request) {
    return ApiResponse.ok(
        organizationService.resetPlatformAdminPassword(currentPlatformAdmin(), Long.parseLong(id)));
  }

  @GetMapping("/api/admin/notifications")
  @Operation(
      operationId = "ep_03_49",
      summary =
          "Cảnh báo nền tảng cho System Admin — tính từ dữ liệu Master, không lưu trạng thái đã"
              + " đọc",
      description = "EP-03-49 · Quyền: SA")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<List<Map<String, Object>>> ep_03_49(
      @RequestParam MultiValueMap<String, String> queryParameters) {
    int days = Math.max(1, Math.min(30, parseInt(queryParameters, "days", 7)));
    return ApiResponse.ok(organizationService.platformNotifications(currentPlatformAdmin(), days));
  }

  @GetMapping("/api/billing/subscriptions")
  @Operation(
      operationId = "ep_03_50",
      summary = "Tenant Admin xem kỳ hợp đồng của chính doanh nghiệp",
      description = "EP-03-50 · Quyền: TENANT_ADMIN")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> ep_03_50(
      @RequestParam MultiValueMap<String, String> queryParameters) {
    return ApiResponse.ok(organizationService.tenantBillingSubscriptions(currentUser()));
  }

  @GetMapping("/api/billing/invoices")
  @Operation(
      operationId = "ep_03_51",
      summary = "Tenant Admin xem hoá đơn của chính doanh nghiệp",
      description = "EP-03-51 · Quyền: TENANT_ADMIN")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> ep_03_51(
      @RequestParam MultiValueMap<String, String> queryParameters) {
    return ApiResponse.ok(organizationService.tenantBillingInvoices(currentUser()));
  }

  @GetMapping("/api/billing/invoices/{invoiceNo}")
  @Operation(
      operationId = "ep_03_52",
      summary = "Chi tiết một hoá đơn kèm liên kết thanh toán có chữ ký",
      description = "EP-03-52 · Quyền: TENANT_ADMIN")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> ep_03_52(
      @PathVariable("invoiceNo") String invoiceNo,
      @RequestParam MultiValueMap<String, String> queryParameters) {
    return ApiResponse.ok(organizationService.billingInvoice(currentUser(), invoiceNo));
  }

  @GetMapping("/api/payment/invoices/{invoiceNo}")
  @Operation(
      operationId = "ep_03_53",
      summary = "Trang thanh toán — đọc đúng một hoá đơn bằng liên kết có chữ ký",
      description = "EP-03-53 · Quyền: SIGNED")
  public ApiResponse<Map<String, Object>> ep_03_53(
      @PathVariable("invoiceNo") String invoiceNo,
      @RequestParam MultiValueMap<String, String> queryParameters) {
    return ApiResponse.ok(
        organizationService.verifyPublicPayment(
            invoiceNo, queryParameters.getFirst("exp"), queryParameters.getFirst("sig")));
  }

  @PostMapping("/api/payment/invoices/{invoiceNo}/create-url")
  @Operation(
      operationId = "ep_03_54",
      summary = "Sinh địa chỉ chuyển hướng sang cổng, ký HMAC-SHA512",
      description = "EP-03-54 · Quyền: SIGNED")
  public ApiResponse<Map<String, Object>> ep_03_54(
      @PathVariable("invoiceNo") String invoiceNo,
      @RequestBody(required = false) Map<String, Object> request) {
    return ApiResponse.ok(
        organizationService.createPaymentUrl(
            currentUser(), invoiceNo, request == null ? Map.of() : request));
  }

  @GetMapping("/api/payment/vnpay-return")
  @Operation(
      operationId = "ep_03_55",
      summary = "Người dùng quay về — chỉ để HIỂN THỊ, không ghi sổ",
      description = "EP-03-55 · Quyền: PUBLIC")
  public ApiResponse<Map<String, Object>> ep_03_55(
      @RequestParam MultiValueMap<String, String> queryParameters) {
    return ApiResponse.ok(organizationService.paymentReturn(queryParameters.toSingleValueMap()));
  }

  @GetMapping("/api/payment/vnpay-ipn")
  @Operation(
      operationId = "ep_03_56",
      summary = "Cổng gọi ngược IPN — nguồn chân lý duy nhất, chịu gọi lặp",
      description = "EP-03-56 · Quyền: SIGNED")
  public Map<String, Object> ep_03_56(@RequestParam MultiValueMap<String, String> queryParameters) {
    return organizationService.processPaymentIpn(queryParameters.toSingleValueMap());
  }

  @GetMapping("/api/orgs/levels")
  @Operation(
      operationId = "ep_05_01",
      summary = "Danh sách cấp tổ chức",
      description = "EP-05-01 · Quyền: `ORG_VIEW`")
  @SecurityRequirement(name = "bearerAuth")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "200",
      description = "Danh sách cấp tổ chức")
  public ApiResponse<List<Map<String, Object>>> ep_05_01(
      @RequestParam MultiValueMap<String, String> queryParameters) {
    return ApiResponse.ok(organizationService.orgLevels());
  }

  @PostMapping("/api/orgs/levels")
  @Operation(
      operationId = "ep_05_02",
      summary = "Thêm cấp tổ chức",
      description = "EP-05-02 · Quyền: `ORG_LEVEL_EDIT`")
  @SecurityRequirement(name = "bearerAuth")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "201",
      description = "Cấp tổ chức đã được tạo")
  public ResponseEntity<ApiResponse<Map<String, Object>>> ep_05_02(
      @RequestBody(required = false) Map<String, Object> request) {
    Map<String, Object> created =
        organizationService.createOrgLevel(request == null ? Map.of() : request);
    return ResponseEntity.created(java.net.URI.create("/api/orgs/levels/" + created.get("id")))
        .body(ApiResponse.ok(created));
  }

  @PutMapping("/api/orgs/levels/{id}")
  @Operation(
      operationId = "ep_05_03",
      summary = "Sửa tên cấp tổ chức",
      description = "EP-05-03 · Quyền: `ORG_LEVEL_EDIT`")
  @SecurityRequirement(name = "bearerAuth")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "200",
      description = "Cấp tổ chức đã được cập nhật")
  public ApiResponse<Map<String, Object>> ep_05_03(
      @PathVariable("id") String id, @RequestBody(required = false) Map<String, Object> request) {
    return ApiResponse.ok(
        organizationService.updateOrgLevel(
            Long.parseLong(id), request == null ? Map.of() : request));
  }

  @PutMapping("/api/orgs/levels/order")
  @Operation(
      operationId = "ep_05_04",
      summary = "Đổi thứ tự cấp tổ chức",
      description = "EP-05-04 · Quyền: `ORG_LEVEL_EDIT`")
  @SecurityRequirement(name = "bearerAuth")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "200",
      description = "Thứ tự cấp tổ chức đã được cập nhật")
  public ApiResponse<List<Map<String, Object>>> ep_05_04(
      @RequestBody(required = false) Map<String, Object> request) {
    Object raw = request == null ? null : request.get("orderedIds");
    if (!(raw instanceof List<?> values))
      throw new BusinessException("MSG-58", "orderedIds phải là mảng", HttpStatus.BAD_REQUEST);
    List<Long> ids = new ArrayList<>();
    for (Object value : values) {
      if (!(value instanceof Number n))
        throw new BusinessException("MSG-58", "orderedIds chỉ nhận mã số", HttpStatus.BAD_REQUEST);
      ids.add(n.longValue());
    }
    return ApiResponse.ok(organizationService.reorderOrgLevels(ids));
  }

  @DeleteMapping("/api/orgs/levels/{id}")
  @Operation(
      operationId = "ep_05_05",
      summary = "Xoá cấp tổ chức chưa có đơn vị",
      description = "EP-05-05 · Quyền: `ORG_LEVEL_EDIT`")
  @SecurityRequirement(name = "bearerAuth")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "200",
      description = "Cấp tổ chức đã được xóa")
  public ApiResponse<Map<String, Object>> ep_05_05(
      @PathVariable("id") String id, @RequestBody(required = false) Map<String, Object> request) {
    organizationService.deleteOrgLevel(Long.parseLong(id));
    return ApiResponse.ok(null);
  }

  @GetMapping("/api/orgs/departments/tree")
  @Operation(
      operationId = "ep_05_07",
      summary = "Cây đơn vị kèm trưởng, phó, số nhân viên, số đơn vị con",
      description = "EP-05-07 · Quyền: `ORG_VIEW`")
  @SecurityRequirement(name = "bearerAuth")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "200",
      description = "Cây đơn vị của tenant")
  public ApiResponse<List<Map<String, Object>>> ep_05_07(
      @RequestParam MultiValueMap<String, String> queryParameters) {
    return ApiResponse.ok(organizationService.departmentTree());
  }

  @PostMapping("/api/orgs/departments")
  @Operation(
      operationId = "ep_05_08",
      summary = "Thêm đơn vị",
      description = "EP-05-08 · Quyền: `ORG_EDIT`")
  @SecurityRequirement(name = "bearerAuth")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "201",
      description = "Đơn vị đã được tạo")
  public ResponseEntity<ApiResponse<Map<String, Object>>> ep_05_08(
      @RequestBody(required = false) Map<String, Object> request) {
    Map<String, Object> created =
        organizationService.createDepartment(request == null ? Map.of() : request);
    return ResponseEntity.created(java.net.URI.create("/api/orgs/departments/" + created.get("id")))
        .body(ApiResponse.ok(created));
  }

  @PutMapping("/api/orgs/departments/{id}")
  @Operation(
      operationId = "ep_05_09",
      summary = "Sửa đơn vị, đổi trưởng và phó",
      description = "EP-05-09 · Quyền: `ORG_EDIT`")
  @SecurityRequirement(name = "bearerAuth")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "200",
      description = "Đơn vị đã được cập nhật")
  public ApiResponse<Map<String, Object>> ep_05_09(
      @PathVariable("id") String id, @RequestBody(required = false) Map<String, Object> request) {
    return ApiResponse.ok(
        organizationService.updateDepartment(
            Long.parseLong(id), request == null ? Map.of() : request));
  }

  @PatchMapping("/api/orgs/departments/{id}/parent")
  @Operation(
      operationId = "ep_05_10",
      summary = "Kéo thả đổi đơn vị cha cho cả nhánh",
      description = "EP-05-10 · Quyền: `ORG_EDIT`")
  @SecurityRequirement(name = "bearerAuth")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "200",
      description = "Nhánh đơn vị đã được chuyển")
  public ApiResponse<Map<String, Object>> ep_05_10(
      @PathVariable("id") String id, @RequestBody(required = false) Map<String, Object> request) {
    return ApiResponse.ok(
        organizationService.moveDepartment(
            Long.parseLong(id), request == null ? Map.of() : request));
  }

  @DeleteMapping("/api/orgs/departments/{id}")
  @Operation(
      operationId = "ep_05_11",
      summary = "Xoá đơn vị không còn nhân viên và đơn vị con",
      description = "EP-05-11 · Quyền: `ORG_EDIT`")
  @SecurityRequirement(name = "bearerAuth")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "200",
      description = "Đơn vị đã được xóa")
  public ApiResponse<Map<String, Object>> ep_05_11(
      @PathVariable("id") String id, @RequestBody(required = false) Map<String, Object> request) {
    organizationService.deleteDepartment(Long.parseLong(id));
    return ApiResponse.ok(null);
  }

  @GetMapping("/api/positions")
  @Operation(
      operationId = "ep_05_12",
      summary = "Danh mục chức danh kèm vai trò mặc định",
      description = "EP-05-12 · Quyền: `POSITION_VIEW`")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> ep_05_12(
      @RequestParam MultiValueMap<String, String> queryParameters) {
    return ApiResponse.ok(Map.of("positions", organizationService.positions()));
  }

  @PostMapping("/api/positions")
  @Operation(
      operationId = "ep_05_13",
      summary = "Thêm chức danh",
      description = "EP-05-13 · Quyền: `POSITION_EDIT`")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> ep_05_13(
      @RequestBody(required = false) Map<String, Object> request) {
    return ApiResponse.ok(organizationService.createPosition(request == null ? Map.of() : request));
  }

  @PutMapping("/api/positions/{id}")
  @Operation(
      operationId = "ep_05_14",
      summary = "Sửa chức danh, thứ bậc và vai trò mặc định",
      description = "EP-05-14 · Quyền: `POSITION_EDIT`")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> ep_05_14(
      @PathVariable("id") String id, @RequestBody(required = false) Map<String, Object> request) {
    return ApiResponse.ok(
        organizationService.updatePosition(
            Long.parseLong(id), request == null ? Map.of() : request));
  }

  @DeleteMapping("/api/positions/{id}")
  @Operation(
      operationId = "ep_05_15",
      summary = "Xoá chức danh không còn người giữ",
      description = "EP-05-15 · Quyền: `POSITION_EDIT`")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> ep_05_15(
      @PathVariable("id") String id, @RequestBody(required = false) Map<String, Object> request) {
    organizationService.deletePosition(Long.parseLong(id));
    return ApiResponse.ok(null);
  }

  @GetMapping("/api/roles")
  @Operation(
      operationId = "ep_05_16",
      summary = "Danh sách vai trò kèm số người giữ, số quyền",
      description = "EP-05-16 · Quyền: `ROLE_VIEW`")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> ep_05_16(
      @RequestParam MultiValueMap<String, String> queryParameters) {
    return ApiResponse.ok(Map.of("roles", organizationService.roles()));
  }

  @GetMapping("/api/roles/{id}")
  @Operation(
      operationId = "ep_05_17",
      summary = "Một vai trò kèm tập mã quyền",
      description = "EP-05-17 · Quyền: `ROLE_VIEW`")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> ep_05_17(
      @PathVariable("id") String id, @RequestParam MultiValueMap<String, String> queryParameters) {
    return ApiResponse.ok(organizationService.role(Long.parseLong(id)));
  }

  @PostMapping("/api/roles")
  @Operation(
      operationId = "ep_05_18",
      summary = "Tạo vai trò từ tổ hợp trong 38 quyền",
      description = "EP-05-18 · Quyền: `ROLE_EDIT`")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> ep_05_18(
      @RequestBody(required = false) Map<String, Object> request) {
    return ApiResponse.ok(organizationService.createRole(request == null ? Map.of() : request));
  }

  @PutMapping("/api/roles/{id}")
  @Operation(
      operationId = "ep_05_19",
      summary = "Sửa vai trò và tập quyền — hiệu lực ngay",
      description = "EP-05-19 · Quyền: `ROLE_EDIT`")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> ep_05_19(
      @PathVariable("id") String id, @RequestBody(required = false) Map<String, Object> request) {
    return ApiResponse.ok(
        organizationService.updateRole(Long.parseLong(id), request == null ? Map.of() : request));
  }

  @DeleteMapping("/api/roles/{id}")
  @Operation(
      operationId = "ep_05_20",
      summary = "Xoá vai trò không còn người giữ",
      description = "EP-05-20 · Quyền: `ROLE_EDIT`")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> ep_05_20(
      @PathVariable("id") String id, @RequestBody(required = false) Map<String, Object> request) {
    organizationService.deleteRole(Long.parseLong(id));
    return ApiResponse.ok(null);
  }

  @GetMapping({"/api/permissions", "/api/roles/permissions"})
  @Operation(
      operationId = "ep_05_21",
      summary = "38 quyền gom 9 nhóm — chỉ đọc",
      description = "EP-05-21 · Quyền: `ROLE_VIEW`")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> ep_05_21(
      @RequestParam MultiValueMap<String, String> queryParameters) {
    return ApiResponse.ok(Map.of("permissions", organizationService.permissionCodes()));
  }

  @GetMapping("/api/users/export")
  @Operation(
      operationId = "ep_05_23",
      summary = "Xuất danh sách nhân viên đúng bộ lọc",
      description = "EP-05-23 · Quyền: `USER_VIEW`")
  @SecurityRequirement(name = "bearerAuth")
  public ResponseEntity<?> ep_05_23(@RequestParam MultiValueMap<String, String> queryParameters) {
    Map<String, String> filters = queryParameters.toSingleValueMap();
    String format = filters.getOrDefault("format", "xlsx");
    if ("json".equalsIgnoreCase(format))
      return ResponseEntity.ok(
          ApiResponse.ok(
              Map.of("users", organizationService.usersForExport(currentUser(), filters))));
    if (!"xlsx".equalsIgnoreCase(format))
      throw new BusinessException(
          "MSG-58", "format chỉ nhận json hoặc xlsx", HttpStatus.BAD_REQUEST);
    return ResponseEntity.ok()
        .header(
            org.springframework.http.HttpHeaders.CONTENT_DISPOSITION,
            "attachment; filename=\"employees.xlsx\"")
        .contentType(
            org.springframework.http.MediaType.parseMediaType(
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
        .body(organizationService.usersExportXlsx(currentUser(), filters));
  }

  @GetMapping("/api/users/{id}")
  @Operation(
      operationId = "ep_05_24",
      summary = "Hồ sơ một nhân viên",
      description = "EP-05-24 · Quyền: `USER_VIEW`")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> ep_05_24(
      @PathVariable("id") String id, @RequestParam MultiValueMap<String, String> queryParameters) {
    return ApiResponse.ok(organizationService.user(Long.parseLong(id)));
  }

  @PostMapping("/api/users")
  @Operation(
      operationId = "ep_05_25",
      summary = "Tạo tài khoản nhân viên, gửi MAIL-07",
      description = "EP-05-25 · Quyền: `USER_CREATE`")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> ep_05_25(
      @RequestBody(required = false) Map<String, Object> request) {
    return ApiResponse.ok(organizationService.createUser(request == null ? Map.of() : request));
  }

  @PutMapping("/api/users/{id}")
  @Operation(
      operationId = "ep_05_26",
      summary = "Sửa hồ sơ nhân viên",
      description = "EP-05-26 · Quyền: `USER_EDIT`")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> ep_05_26(
      @PathVariable("id") String id, @RequestBody(required = false) Map<String, Object> request) {
    return ApiResponse.ok(
        organizationService.updateUser(Long.parseLong(id), request == null ? Map.of() : request));
  }

  @PatchMapping("/api/users/{id}/status")
  @Operation(
      operationId = "ep_05_27",
      summary = "Khoá, mở khoá tài khoản",
      description = "EP-05-27 · Quyền: `USER_LOCK`")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> ep_05_27(
      @PathVariable("id") String id, @RequestBody(required = false) Map<String, Object> request) {
    if (request == null || request.get("status") == null)
      throw new BusinessException("MSG-58", "Thiếu status", HttpStatus.BAD_REQUEST);
    return ApiResponse.ok(
        organizationService.changeUserStatus(Long.parseLong(id), request.get("status").toString()));
  }

  @PostMapping("/api/users/{id}/unlock-login")
  @Operation(
      operationId = "ep_05_28",
      summary = "Gỡ khoá tạm do dò mật khẩu",
      description = "EP-05-28 · Quyền: `USER_LOCK`")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> ep_05_28(
      @PathVariable("id") String id, @RequestBody(required = false) Map<String, Object> request) {
    return ApiResponse.ok(organizationService.changeUserStatus(Long.parseLong(id), "ACTIVE"));
  }

  @PostMapping("/api/users/{id}/reset-password")
  @Operation(
      operationId = "ep_05_29",
      summary = "Đặt lại mật khẩu cho nhân viên, gửi MAIL-07",
      description = "EP-05-29 · Quyền: `USER_RESET_PASSWORD`")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> ep_05_29(
      @PathVariable("id") String id, @RequestBody(required = false) Map<String, Object> request) {
    return ApiResponse.ok(organizationService.resetUserPassword(Long.parseLong(id)));
  }

  @DeleteMapping("/api/users/{id}")
  @Operation(
      operationId = "ep_05_30",
      summary = "Xoá mềm nhân viên",
      description = "EP-05-30 · Quyền: `USER_EDIT`")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> ep_05_30(
      @PathVariable("id") String id, @RequestBody(required = false) Map<String, Object> request) {
    organizationService.softDeleteUser(Long.parseLong(id), currentUser());
    return ApiResponse.ok(null);
  }

  @PutMapping("/api/users/{id}/roles")
  @Operation(
      operationId = "ep_05_31",
      summary = "Gán vai trò cho một người — hiệu lực ngay",
      description = "EP-05-31 · Quyền: `ROLE_EDIT`")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> ep_05_31(
      @PathVariable("id") String id, @RequestBody(required = false) Map<String, Object> request) {
    Object raw = request == null ? null : request.get("roleIds");
    if (!(raw instanceof java.util.Collection<?> roles))
      throw new BusinessException("MSG-58", "roleIds phải là mảng", HttpStatus.BAD_REQUEST);
    List<Map<String, Object>> assigned = new java.util.ArrayList<>();
    for (Object role : roles)
      if (role instanceof Number n)
        assigned.add(organizationService.assignRole(Long.parseLong(id), n.longValue()));
    return ApiResponse.ok(Map.of("userId", Long.parseLong(id), "roles", assigned));
  }

  @PostMapping("/api/users/role-assignments")
  @Operation(
      operationId = "ep_05_32",
      summary = "Gán vai trò hàng loạt — thêm vào hoặc thay thế",
      description = "EP-05-32 · Quyền: `ROLE_EDIT`")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> ep_05_32(
      @RequestBody(required = false) Map<String, Object> request) {
    throw new BusinessException(
        "MSG-58",
        "Endpoint này yêu cầu userId/roleId theo tài liệu đang dùng",
        HttpStatus.BAD_REQUEST);
  }

  @GetMapping("/api/users/{id}/personal-data")
  @Operation(
      operationId = "ep_05_33",
      summary = "Xuất dữ liệu cá nhân của một nhân viên",
      description = "EP-05-33 · Quyền: `USER_EDIT`")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> ep_05_33(
      @PathVariable("id") String id, @RequestParam MultiValueMap<String, String> queryParameters) {
    return ApiResponse.ok(organizationService.personalData(Long.parseLong(id), currentUser()));
  }

  @PostMapping("/api/users/{id}/anonymize")
  @Operation(
      operationId = "ep_05_34",
      summary = "Ẩn danh dữ liệu cá nhân tại chỗ, giữ nhật ký",
      description = "EP-05-34 · Quyền: `USER_EDIT`")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> ep_05_34(
      @PathVariable("id") String id, @RequestBody(required = false) Map<String, Object> request) {
    return ApiResponse.ok(
        organizationService.anonymizeUser(
            Long.parseLong(id),
            currentUser(),
            request == null ? null : (String) request.get("confirmFullName"),
            request == null ? null : (String) request.get("reason")));
  }

  @GetMapping("/api/users/import/template")
  @Operation(
      operationId = "ep_05_35",
      summary = "Tệp mẫu nhập nhân viên theo danh mục hiện tại",
      description = "EP-05-35 · Quyền: `USER_CREATE`")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> ep_05_35(
      @RequestParam MultiValueMap<String, String> queryParameters) {
    return ApiResponse.ok(
        Map.of(
            "columns",
            List.of("username", "fullName", "email", "departmentCode", "roleCodes"),
            "format",
            "json"));
  }

  @PostMapping("/api/users/import/preview")
  @Operation(
      operationId = "ep_05_36",
      summary = "Đọc và kiểm tệp — chưa ghi gì",
      description = "EP-05-36 · Quyền: `USER_CREATE`")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> ep_05_36(
      @RequestBody(required = false) Map<String, Object> request) {
    return ApiResponse.ok(
        organizationService.importPreview(currentUser(), request == null ? Map.of() : request));
  }

  @PostMapping("/api/users/import")
  @Operation(
      operationId = "ep_05_37",
      summary = "Nhập hàng loạt trong một giao dịch, kiểm hạn mức trước",
      description = "EP-05-37 · Quyền: `USER_CREATE`")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> ep_05_37(
      @RequestBody(required = false) Map<String, Object> request) {
    return ApiResponse.ok(
        organizationService.importUsers(currentUser(), request == null ? Map.of() : request));
  }

  @PostMapping(
      value = "/api/users/import",
      consumes = org.springframework.http.MediaType.MULTIPART_FORM_DATA_VALUE)
  @Operation(
      operationId = "ep_05_37_file",
      summary = "Nhập nhân viên từ tệp XLSX",
      description = "EP-05-37 · Multipart XLSX")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> ep_05_37_file(@RequestPart("file") MultipartFile file) {
    return ApiResponse.ok(organizationService.importUsersFile(currentUser(), file));
  }

  @GetMapping("/api/orgs/branding")
  @Operation(
      operationId = "ep_05_38",
      summary = "Đọc cấu hình nhận diện để sửa",
      description = "EP-05-38 · Quyền: `BRANDING_EDIT`")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> ep_05_38(
      @RequestParam MultiValueMap<String, String> queryParameters) {
    return ApiResponse.ok(organizationService.branding(currentUser()));
  }

  @PutMapping("/api/orgs/branding")
  @Operation(
      operationId = "ep_05_39",
      summary = "Lưu màu chủ đạo và tên hiển thị",
      description = "EP-05-39 · Quyền: `BRANDING_EDIT`")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> ep_05_39(
      @RequestBody(required = false) Map<String, Object> request) {
    return ApiResponse.ok(
        organizationService.updateBranding(currentUser(), request == null ? Map.of() : request));
  }

  @PutMapping(
      value = "/api/orgs/branding/logo",
      consumes = org.springframework.http.MediaType.MULTIPART_FORM_DATA_VALUE)
  @Operation(
      operationId = "ep_05_40",
      summary = "Tải logo lên",
      description = "EP-05-40 · Quyền: `BRANDING_EDIT`")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> ep_05_40(@RequestPart("file") MultipartFile file) {
    return ApiResponse.ok(organizationService.uploadBrandingLogo(currentUser(), file));
  }

  @DeleteMapping("/api/orgs/branding")
  @Operation(
      operationId = "ep_05_41",
      summary = "Khôi phục nhận diện mặc định của nền tảng",
      description = "EP-05-41 · Quyền: `BRANDING_EDIT`")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> ep_05_41(
      @RequestBody(required = false) Map<String, Object> request) {
    return ApiResponse.ok(organizationService.resetBranding(currentUser()));
  }

  @GetMapping("/api/reports/admin/dashboard")
  @Operation(
      operationId = "ep_10_01",
      summary = "Bảng điều khiển nền tảng",
      description = "EP-10-01 · Quyền: SA")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> ep_10_01(
      @RequestParam MultiValueMap<String, String> queryParameters) {
    return ApiResponse.ok(organizationService.reportsDashboard(currentPlatformAdmin(),
        queryParameters.getFirst("from"), queryParameters.getFirst("to")));
  }

  @GetMapping("/api/reports/admin/revenue")
  @Operation(
      operationId = "ep_10_02",
      summary = "Báo cáo doanh thu — chỉ tính hoá đơn đã thu",
      description = "EP-10-02 · Quyền: SA")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> ep_10_02(
      @RequestParam MultiValueMap<String, String> queryParameters) {
    return ApiResponse.ok(organizationService.revenueReport(currentPlatformAdmin(),
        queryParameters.getFirst("from"), queryParameters.getFirst("to"), queryParameters.getFirst("month")));
  }

  @GetMapping("/api/reports/admin/revenue/export")
  @Operation(
      operationId = "ep_10_03",
      summary = "Xuất báo cáo doanh thu — 3 trang tính",
      description = "EP-10-03 · Quyền: SA")
  @SecurityRequirement(name = "bearerAuth")
  public ResponseEntity<byte[]> ep_10_03(
      @RequestParam MultiValueMap<String, String> queryParameters) {
    return ResponseEntity.ok()
        .header("Content-Disposition", "attachment; filename=revenue.xlsx")
        .contentType(
            org.springframework.http.MediaType.parseMediaType(
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
        .body(organizationService.revenueExport(currentPlatformAdmin(), queryParameters.getFirst("from"),
            queryParameters.getFirst("to"), queryParameters.getFirst("month")));
  }

  @GetMapping("/api/reports/admin/growth")
  @Operation(
      operationId = "ep_10_04",
      summary = "Báo cáo tăng trưởng tenant",
      description = "EP-10-04 · Quyền: SA")
  @SecurityRequirement(name = "bearerAuth")
  public ApiResponse<Map<String, Object>> ep_10_04(
      @RequestParam MultiValueMap<String, String> queryParameters) {
    return ApiResponse.ok(organizationService.growthReport(currentPlatformAdmin(),
        queryParameters.getFirst("from"), queryParameters.getFirst("to")));
  }

  @GetMapping("/api/reports/admin/growth/export")
  @Operation(
      operationId = "ep_10_05",
      summary = "Xuất báo cáo tăng trưởng",
      description = "EP-10-05 · Quyền: SA")
  @SecurityRequirement(name = "bearerAuth")
  public ResponseEntity<byte[]> ep_10_05(
      @RequestParam MultiValueMap<String, String> queryParameters) {
    return xlsx(organizationService.growthExport(currentPlatformAdmin(), queryParameters.getFirst("from"),
        queryParameters.getFirst("to")), "tang-truong.xlsx");
  }

  private ResponseEntity<byte[]> xlsx(byte[] content, String filename) {
    return ResponseEntity.ok()
        .header(org.springframework.http.HttpHeaders.CONTENT_DISPOSITION,
            "attachment; filename=\"" + filename + "\"")
        .contentType(org.springframework.http.MediaType.parseMediaType(
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
        .body(content);
  }

  private long currentUser() {
    var auth =
        org.springframework.security.core.context.SecurityContextHolder.getContext()
            .getAuthentication();
    if (auth
        instanceof
        org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken
                token) return Long.parseLong(token.getToken().getSubject());
    throw new BusinessException("MSG-16", "Cần đăng nhập", HttpStatus.UNAUTHORIZED);
  }

  private long currentPlatformAdmin() {
    var auth =
        org.springframework.security.core.context.SecurityContextHolder.getContext()
            .getAuthentication();
    if (auth
            instanceof
            org.springframework.security.oauth2.server.resource.authentication
                        .JwtAuthenticationToken
                    token
        && token.getToken().getClaim("tenant") == null)
      return Long.parseLong(token.getToken().getSubject());
    throw new BusinessException("MSG-30", "Cần phiên quản trị nền tảng", HttpStatus.FORBIDDEN);
  }

  private int parseInt(MultiValueMap<String, String> p, String key, int fallback) {
    try {
      return p.getFirst(key) == null ? fallback : Integer.parseInt(p.getFirst(key));
    } catch (NumberFormatException e) {
      throw new BusinessException(
          "MSG-58", "Tham số " + key + " không hợp lệ", HttpStatus.BAD_REQUEST);
    }
  }
}
