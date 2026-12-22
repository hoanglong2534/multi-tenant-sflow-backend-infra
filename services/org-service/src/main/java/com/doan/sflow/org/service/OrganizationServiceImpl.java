package com.doan.sflow.org.service;

import com.doan.sflow.domain.entity.Department;
import com.doan.sflow.domain.entity.OrgLevel;
import com.doan.sflow.domain.entity.Position;
import com.doan.sflow.domain.entity.Role;
import com.doan.sflow.domain.entity.RolePermission;
import com.doan.sflow.domain.entity.TenantAuditLog;
import com.doan.sflow.domain.entity.TenantSettings;
import com.doan.sflow.domain.entity.User;
import com.doan.sflow.domain.entity.UserRole;
import com.doan.sflow.domain.master.BulkImportJob;
import com.doan.sflow.domain.master.ContactRequest;
import com.doan.sflow.domain.master.Invoice;
import com.doan.sflow.domain.master.ServicePackage;
import com.doan.sflow.domain.master.SystemAdmin;
import com.doan.sflow.domain.master.Tenant;
import com.doan.sflow.domain.master.TenantBackup;
import com.doan.sflow.domain.master.TenantSchemaUpgrade;
import com.doan.sflow.domain.master.TenantSubscription;
import com.doan.sflow.exception.BusinessException;
import com.doan.sflow.export.XlsxWorkbookWriter;
import com.doan.sflow.master.repository.MasterQueryRepository;
import com.doan.sflow.org.repository.MasterJpaQueryText;
import com.doan.sflow.org.repository.MasterQueryText;
import com.doan.sflow.org.repository.OrgInfrastructureRepository;
import com.doan.sflow.org.repository.OrgMasterRepository;
import com.doan.sflow.org.repository.OrgQueryText;
import com.doan.sflow.org.repository.TenantBootstrapRepository;
import com.doan.sflow.org.repository.TenantAuditLogRepository;
import com.doan.sflow.org.repository.TenantDepartmentRepository;
import com.doan.sflow.org.repository.TenantOrgLevelRepository;
import com.doan.sflow.org.repository.TenantPositionRepository;
import com.doan.sflow.org.repository.TenantQueryRepository;
import com.doan.sflow.org.repository.TenantRoleRepository;
import com.doan.sflow.org.repository.TenantSettingsRepository;
import com.doan.sflow.org.repository.TenantUserRepository;
import com.doan.sflow.response.PageMeta;
import com.doan.sflow.response.PageResult;
import com.doan.sflow.response.FieldErrorDetail;
import com.doan.sflow.tenancy.TenantContext;
import com.doan.sflow.tenancy.TenantSchemaMigrationRunner;
import com.doan.sflow.tenancy.TenantSecretCipher;
import com.doan.sflow.util.QueryResultSupport;
import jakarta.persistence.EntityManagerFactory;
import lombok.extern.slf4j.Slf4j;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.util.*;
import java.util.zip.GZIPInputStream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import javax.imageio.ImageIO;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.http.HttpStatus;
import org.springframework.orm.jpa.EntityManagerHolder;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.beans.factory.annotation.Qualifier;
import java.util.concurrent.Callable;
import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import tools.jackson.databind.ObjectMapper;

@Service
@Slf4j
public class OrganizationServiceImpl implements OrganizationService {
  private static final String LATEST_TENANT_SCHEMA_VERSION = "16";
  /** Đường dẫn HQL sắp xếp danh sách nhân viên — khoá là tên trường trên giao diện (EP-05-22). */
  private static final Map<String, String> USER_SORT_COLUMNS =
      Map.ofEntries(
          Map.entry("id", "u.id"),
          Map.entry("username", "u.username"),
          Map.entry("fullName", "u.fullName"),
          Map.entry("email", "u.email"),
          Map.entry("createdAt", "u.createdAt"),
          Map.entry("lastLoginAt", "u.lastLoginAt"),
          Map.entry("status", "u.status"),
          Map.entry("department", "d.name"),
          Map.entry("position", "p.name"));
  /** Các trạng thái tài khoản hợp lệ của bộ lọc (EP-05-22) — khớp ràng buộc `ck_users_status` của CSDL tenant. */
  private static final List<String> USER_STATUSES =
      List.of("ACTIVE", "LOCKED", "ANONYMIZED", "INACTIVE");

  /** Chuẩn hoá bộ lọc trạng thái: mặc định ACTIVE, bỏ giá trị rỗng và từ chối giá trị không hợp lệ. */
  static List<String> normalizeUserStatuses(List<String> statuses) {
    List<String> statusList =
        statuses == null
            ? List.of()
            : statuses.stream()
                .filter(Objects::nonNull)
                .map(String::trim)
                .filter(value -> !value.isEmpty())
                .toList();
    if (statusList.isEmpty()) return List.of("ACTIVE");
    for (String status : statusList)
      if (!USER_STATUSES.contains(status))
        throw new BusinessException("MSG-58", "status không hợp lệ", HttpStatus.BAD_REQUEST);
    return statusList;
  }

  private final MasterQueryRepository masterQuery;
  private final OrgMasterRepository orgMaster;
  private final OrgInfrastructureRepository infrastructure;
  private final TenantBootstrapRepository bootstrap;
  private final TenantQueryRepository tenantQuery;
  private final TenantUserRepository userRepository;
  private final TenantDepartmentRepository departmentRepository;
  private final TenantOrgLevelRepository orgLevelRepository;
  private final TenantRoleRepository roleRepository;
  private final TenantPositionRepository positionRepository;
  private final TenantAuditLogRepository auditLogRepository;
  private final TenantSettingsRepository tenantSettingsRepository;
  private final ObjectMapper objectMapper;
  private final ObjectProvider<TenantSchemaMigrationRunner> tenantSchemaMigrationRunnerProvider;
  private final SchemaUpgradeWorker schemaUpgradeWorker;
  private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();
  private final TransactionTemplate requiresNew;
  private final TransactionTemplate snapshotRead;
  /** BE-17: đọc tenant CSDL khác phải chạy ngoài transaction OSIV đang giữ EntityManager cũ. */
  private final TransactionTemplate noTenantTx;
  private final EntityManagerFactory entityManagerFactory;
  private final CredentialMailOutbox credentialMailOutbox;
  private final SecureRandom secureRandom = new SecureRandom();
  private final TenantSecretCipher secretCipher;
  private final RagServiceInternalClient ragServiceInternalClient;
  private final TenantClusterProvisioner tenantClusterProvisioner;
  private final com.doan.sflow.org.service.AuthServiceInternalClient authServiceInternalClient;
  private final org.springframework.data.redis.core.StringRedisTemplate ragRuntimeCache;
  private final Executor tenantProvisioningExecutor;
  private static final List<String> TENANT_ADMIN_PERMISSIONS = List.of(
      "ORG_VIEW", "ORG_EDIT", "ORG_LEVEL_EDIT", "POSITION_VIEW", "POSITION_EDIT",
      "USER_VIEW", "USER_CREATE", "USER_EDIT", "USER_LOCK", "USER_RESET_PASSWORD",
      "ROLE_VIEW", "ROLE_EDIT", "CATEGORY_EDIT", "FORM_VIEW", "FORM_CREATE", "FORM_EDIT",
      "FORM_PUBLISH", "FORM_ARCHIVE", "WORKFLOW_VIEW", "WORKFLOW_EDIT", "WORKFLOW_PUBLISH",
      "ASSIGNMENT_RULE_EDIT", "TICKET_CREATE", "TICKET_VIEW_OWN", "TICKET_VIEW_DEPT",
      "TICKET_VIEW_ALL", "TICKET_APPROVE", "TICKET_PROCESS", "TICKET_FORWARD", "TICKET_REASSIGN",
      "DELEGATION_MANAGE", "REPORT_VIEW", "REPORT_EXPORT", "KNOWLEDGE_MANAGE",
      "KNOWLEDGE_QUERY", "AUDIT_VIEW", "BRANDING_EDIT");
  private static final List<String> MANAGER_PERMISSIONS = List.of(
      "ORG_VIEW", "USER_VIEW", "FORM_VIEW", "WORKFLOW_VIEW", "TICKET_CREATE", "TICKET_VIEW_OWN",
      "TICKET_VIEW_DEPT", "TICKET_APPROVE", "TICKET_PROCESS", "TICKET_FORWARD", "TICKET_REASSIGN",
      "DELEGATION_MANAGE", "REPORT_VIEW", "REPORT_EXPORT", "KNOWLEDGE_QUERY");
  private static final List<String> STAFF_PERMISSIONS = List.of(
      "ORG_VIEW", "FORM_VIEW", "TICKET_CREATE", "TICKET_VIEW_OWN", "TICKET_PROCESS",
      "KNOWLEDGE_QUERY");

  @Value("${sflow.payment.vnpay-secret:}")
  private String vnpaySecret;

  @Value("${sflow.payment.link-secret:}")
  private String paymentLinkSecret;

  @Value("${sflow.payment.vnpay-tmn-code:}")
  private String vnpayTmnCode;

  @Value("${sflow.payment.vnpay-url:https://sandbox.vnpayment.vn/paymentv2/vpcpay.html}")
  private String vnpayUrl;

  @Value("${sflow.payment.public-base-url:https://sflow.io.vn}")
  private String publicBaseUrl;

  @Value("${SFLOW_DB_NAME:sflow}")
  private String databaseName;

  @Value("${sflow.tenancy.database-per-tenant:false}")
  private boolean databasePerTenant;

  @Value("${sflow.tenant-cluster.enabled:false}")
  private boolean tenantClusterEnabled;

  @Value("${SFLOW_DB_HOST:cluster-postgres-rw.sflow-postgres-namespace.svc.cluster.local}")
  private String defaultDbHost;

  @Value("${SFLOW_DB_PORT:5432}")
  private int defaultDbPort;

  @Value("${sflow.tenant.provisioning-step-timeout-seconds:60}")
  private long provisioningStepTimeoutSeconds;

  // BE-127: bước dựng CSDL chờ cụm CloudNativePG sẵn sàng tới 5 phút, nên hạn riêng phải dài
  // hơn (mặc định 360 giây) thay vì dùng chung hạn 60 giây của các bước khác.
  @Value("${sflow.tenant.provisioning-database-timeout-seconds:360}")
  private long provisioningDatabaseTimeoutSeconds;

  public OrganizationServiceImpl(
      MasterQueryRepository masterQuery,
      OrgMasterRepository orgMaster,
      OrgInfrastructureRepository infrastructure,
      TenantBootstrapRepository bootstrap,
      TenantQueryRepository tenantQuery,
      TenantUserRepository userRepository,
      TenantDepartmentRepository departmentRepository,
      TenantOrgLevelRepository orgLevelRepository,
      TenantRoleRepository roleRepository,
      TenantPositionRepository positionRepository,
      TenantAuditLogRepository auditLogRepository,
      TenantSettingsRepository tenantSettingsRepository,
      ObjectMapper objectMapper,
      ObjectProvider<TenantSchemaMigrationRunner> tenantSchemaMigrationRunnerProvider,
      PlatformTransactionManager transactionManager,
      @Qualifier("entityManagerFactory") EntityManagerFactory entityManagerFactory,
      CredentialMailOutbox credentialMailOutbox,
      SchemaUpgradeWorker schemaUpgradeWorker,
      RagServiceInternalClient ragServiceInternalClient,
      TenantClusterProvisioner tenantClusterProvisioner,
      com.doan.sflow.org.service.AuthServiceInternalClient authServiceInternalClient,
      org.springframework.data.redis.core.StringRedisTemplate ragRuntimeCache,
      @Qualifier("tenantProvisioningExecutor") Executor tenantProvisioningExecutor,
      @Value("${sflow.security.app-aes-key-base64:}") String appAesKeyBase64) {
    this.masterQuery = masterQuery;
    this.orgMaster = orgMaster;
    this.infrastructure = infrastructure;
    this.bootstrap = bootstrap;
    this.tenantQuery = tenantQuery;
    this.userRepository = userRepository;
    this.departmentRepository = departmentRepository;
    this.orgLevelRepository = orgLevelRepository;
    this.roleRepository = roleRepository;
    this.positionRepository = positionRepository;
    this.auditLogRepository = auditLogRepository;
    this.tenantSettingsRepository = tenantSettingsRepository;
    this.objectMapper = objectMapper;
    this.tenantSchemaMigrationRunnerProvider = tenantSchemaMigrationRunnerProvider;
    this.credentialMailOutbox = credentialMailOutbox;
    this.schemaUpgradeWorker = schemaUpgradeWorker;
    this.ragServiceInternalClient = ragServiceInternalClient;
    this.tenantClusterProvisioner = tenantClusterProvisioner;
    this.authServiceInternalClient = authServiceInternalClient;
    this.ragRuntimeCache = ragRuntimeCache;
    this.tenantProvisioningExecutor = tenantProvisioningExecutor;
    this.requiresNew = new TransactionTemplate(transactionManager);
    this.requiresNew.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    this.snapshotRead = new TransactionTemplate(transactionManager);
    this.snapshotRead.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    this.snapshotRead.setIsolationLevel(TransactionDefinition.ISOLATION_REPEATABLE_READ);
    this.snapshotRead.setReadOnly(true);
    this.noTenantTx = new TransactionTemplate(transactionManager);
    this.noTenantTx.setPropagationBehavior(TransactionDefinition.PROPAGATION_NOT_SUPPORTED);
    this.entityManagerFactory = entityManagerFactory;
    this.secretCipher = appAesKeyBase64 == null || appAesKeyBase64.isBlank() ? null : new TenantSecretCipher(appAesKeyBase64);
  }

  public Map<String, Object> internalAccessProfile(long userId) {
    List<Map<String, Object>> users = tenantQuery.rows(
        OrgQueryText.Q_1
            + "u.mustChangePassword as must_change_password,u.language as language,"
            + OrgQueryText.Q_2,
        userId);
    if (users.isEmpty()) throw error("MSG-32", "Không tìm thấy người dùng", HttpStatus.NOT_FOUND);
    Map<String, Object> user = users.getFirst();
    TreeSet<Long> roleIds = new TreeSet<>();
    roleIds.addAll(tenantQuery.scalars(
        OrgQueryText.Q_3, Long.class, userId));
    Object positionId = user.get("position_id");
    if (positionId instanceof Number position) {
      roleIds.addAll(tenantQuery.scalars(
          OrgQueryText.Q_4, Long.class,
          position.longValue()));
    }
    List<String> permissions = roleIds.isEmpty() ? List.of() : tenantQuery.scalars(
        OrgQueryText.Q_5
            + OrgQueryText.Q_6, String.class, new ArrayList<>(roleIds));
    Object departmentId = user.get("department_id");
    List<Long> departmentChain = departmentChain(departmentId instanceof Number id ? id.longValue() : null);
    List<Long> managedDepartmentIds = tenantQuery.scalars(
        OrgQueryText.Q_7, Long.class, userId);
    Map<String, Object> result = new LinkedHashMap<>();
    result.put("userId", userId);
    result.put("fullName", user.get("full_name"));
    String userStatus = Objects.toString(user.get("status"), "INACTIVE");
    result.put("status", Set.of("ACTIVE", "LOCKED").contains(userStatus) ? userStatus : "INACTIVE");
    result.put("mustChangePassword", user.get("must_change_password"));
    result.put("language", user.get("language"));
    result.put("departmentId", departmentId);
    result.put("departmentChain", departmentChain);
    result.put("roleIds", new ArrayList<>(roleIds));
    result.put("permissions", permissions);
    result.put("managedDepartmentIds", managedDepartmentIds);
    return result;
  }

  /** Đường từ đơn vị hiện hành lên tới gốc, theo đúng thứ tự depth=0 của CTE recursive cũ. */
  private List<Long> departmentChain(Long startId) {
    if (startId == null) return List.of();
    Map<Long, Department> byId = new HashMap<>();
    for (Department department : departmentRepository.findAll())
      byId.put(department.getId(), department);
    List<Long> chain = new ArrayList<>();
    Long current = startId;
    while (current != null && byId.containsKey(current)) {
      chain.add(current);
      Department department = byId.get(current);
      current = department.getParent() == null ? null : department.getParent().getId();
    }
    return chain;
  }

  public List<Map<String, Object>> internalAiEnabledTenants() {
    return masterQuery.rows(MasterJpaQueryText.Q_293);
  }

  public Map<String, Object> internalTenantRuntime(String tenantCode) {
    List<Map<String, Object>> rows = masterQuery.rows(MasterJpaQueryText.Q_297, tenantCode);
    if (rows.isEmpty()) throw error("MSG-32", "Không tìm thấy doanh nghiệp", HttpStatus.NOT_FOUND);
    Map<String, Object> row = rows.getFirst();
    LocalDate expireDate = row.get("expireDate") instanceof java.sql.Date date ? date.toLocalDate() : null;
    String status = Objects.toString(row.get("status"), "PROVISIONING");
    if ("ACTIVE".equals(status) && expireDate != null && expireDate.isBefore(LocalDate.now())) {
      masterQuery.execute(MasterJpaQueryText.Q_303, row.get("id"));
      status = "EXPIRED";
      // Tự hết hạn cũng phải làm tươi đệm của rag-service (RBE-05).
      evictRagRuntime(tenantCode);
    }
    for (String field : List.of("host", "port", "dbName", "dbUser", "dbPasswordEncrypted"))
      if (row.get(field) == null)
        throw error("MSG-51", "Tenant chưa được cấp datasource riêng", HttpStatus.SERVICE_UNAVAILABLE);
    Map<String, Object> datasource = new LinkedHashMap<>();
    for (String field : List.of("host", "port", "dbName", "dbUser", "dbPasswordEncrypted")) datasource.put(field, row.get(field));
    Map<String, Object> packageInfo = new LinkedHashMap<>();
    for (String field : List.of("packageCode", "packageName", "aiEnabled", "maxAiCallsPerMonth", "maxKnowledgeChunks", "storageLimitGb")) packageInfo.put(field, row.get(field));
    Map<String, Object> result = new LinkedHashMap<>();
    result.put("tenantCode", row.get("tenantCode")); result.put("tenantName", row.get("tenantName"));
    result.put("status", status); result.put("effectiveDate", row.get("effectiveDate"));
    result.put("expireDate", row.get("expireDate")); result.put("datasource", datasource); result.put("package", packageInfo);
    return result;
  }

  public Map<String, Object> reserveAiCall(String tenantCode) {
    long tenantId = internalTenantId(tenantCode);
    YearMonth month = YearMonth.now(ZoneId.of("Asia/Ho_Chi_Minh"));
    LocalDate monthStart = month.atDay(1);
    Integer limit = masterQuery.scalar(MasterJpaQueryText.Q_326, Integer.class, tenantId);
    OrgMasterRepository.AiReservation reservation = orgMaster.reserveAiCall(tenantId, monthStart, limit);
    Map<String, Object> result = new LinkedHashMap<>();
    result.put("granted", reservation.granted()); result.put("month", month.toString());
    result.put("used", reservation.used()); result.put("limit", limit);
    return result;
  }

  public Map<String, Object> releaseAiCall(String tenantCode, String requestedMonth) {
    long tenantId = internalTenantId(tenantCode);
    YearMonth month = parseUsageMonth(requestedMonth);
    LocalDate monthStart = month.atDay(1);
    long used = orgMaster.releaseAiCall(tenantId, monthStart);
    return Map.of("month", month.toString(), "used", used);
  }

  public Map<String, Object> updateKnowledgeChunkUsage(String tenantCode, long count) {
    if (count < 0) throw error("MSG-58", "count không hợp lệ", HttpStatus.BAD_REQUEST);
    long tenantId = internalTenantId(tenantCode);
    YearMonth month = YearMonth.now(ZoneId.of("Asia/Ho_Chi_Minh"));
    LocalDate monthStart = month.atDay(1);
    masterQuery.execute(MasterJpaQueryText.Q_352, tenantId, monthStart, count);
    return Map.of("month", month.toString(), "count", count);
  }

  public Map<String, Object> tenantAiUsage(String tenantCode, String requestedMonth) {
    long tenantId = internalTenantId(tenantCode);
    YearMonth month = requestedMonth == null || requestedMonth.isBlank()
        ? YearMonth.now(ZoneId.of("Asia/Ho_Chi_Minh")) : parseUsageMonth(requestedMonth);
    List<Map<String, Object>> rows = masterQuery.rows(MasterJpaQueryText.Q_367, tenantId, month.atDay(1));
    Map<String, Object> row = rows.isEmpty() ? Map.of("aiCallCount", 0L, "knowledgeChunkCount", 0L) : rows.getFirst();
    List<String> months = masterQuery.scalars(MasterJpaQueryText.Q_360, String.class, tenantId);
    Map<String, Object> result = new LinkedHashMap<>();
    result.put("month", month.toString()); result.put("hasData", !rows.isEmpty());
    result.putAll(row); result.put("months", months);
    return result;
  }

  private long internalTenantId(String tenantCode) {
    List<Long> ids = masterQuery.scalars(MasterJpaQueryText.Q_368, Long.class, tenantCode);
    if (ids.isEmpty()) throw error("MSG-32", "Không tìm thấy doanh nghiệp", HttpStatus.NOT_FOUND);
    return ids.getFirst();
  }

  private YearMonth parseUsageMonth(String value) {
    try { return YearMonth.parse(value); }
    catch (Exception ex) { throw error("MSG-58", "month phải có định dạng yyyy-MM", HttpStatus.BAD_REQUEST); }
  }

  public Map<String, Object> internalDirectory(List<Long> departmentIds, List<Long> roleIds, List<Long> userIds) {
    Map<String, Object> result = new LinkedHashMap<>();
    result.put("departments", internalDirectoryRows(OrgQueryText.Q_8, departmentIds));
    result.put("roles", internalDirectoryRows(OrgQueryText.Q_9, roleIds));
    result.put("users", internalDirectoryRows(OrgQueryText.Q_10, userIds));
    return result;
  }

  private List<Map<String, Object>> internalDirectoryRows(String select, List<Long> ids) {
    if (ids.isEmpty()) return List.of();
    String hql =
        switch (select) {
          case OrgQueryText.Q_8 ->
              OrgQueryText.Q_11
                  + OrgQueryText.Q_12;
          case OrgQueryText.Q_9 ->
              OrgQueryText.Q_13;
          case OrgQueryText.Q_10 ->
              OrgQueryText.Q_14;
          default -> throw new IllegalArgumentException("Unsupported directory query: " + select);
        };
    return tenantQuery.rows(hql, ids);
  }

  public Map<String, Object> internalLlmKey(String tenantCode) {
    return tenantSetting(tenantCode);
  }

  public Map<String, Object> updateInternalLlmKey(String tenantCode, String encryptedKey) {
    if (encryptedKey != null && encryptedKey.length() > 500)
      throw error("MSG-58", "encryptedKey vượt quá 500 ký tự", HttpStatus.BAD_REQUEST);
    withTenantContext(
        tenantCode,
        () -> {
          TenantSettings settings =
              tenantSettingsRepository
                  .findById((short) 1)
                  .orElseGet(
                      () -> {
                        TenantSettings created = new TenantSettings();
                        created.setId((short) 1);
                        return created;
                      });
          settings.setLlmApiKeyEncrypted(encryptedKey);
          settings.setUpdatedAt(java.time.OffsetDateTime.now());
          return tenantSettingsRepository.save(settings);
        });
    return tenantSetting(tenantCode);
  }

  public void deleteInternalLlmKey(String tenantCode) {
    withTenantContext(
        tenantCode,
        () -> {
          tenantSettingsRepository
              .findById((short) 1)
              .ifPresent(
                  settings -> {
                    settings.setLlmApiKeyEncrypted(null);
                    settings.setUpdatedAt(java.time.OffsetDateTime.now());
                    tenantSettingsRepository.save(settings);
                  });
          return null;
        });
  }

  private Map<String, Object> tenantSetting(String tenantCode) {
    TenantSettings settings =
        withTenantContext(tenantCode, () -> tenantSettingsRepository.findById((short) 1).orElse(null));
    Map<String, Object> result = new LinkedHashMap<>();
    result.put("encryptedKey", settings == null ? null : settings.getLlmApiKeyEncrypted());
    result.put("updatedAt", settings == null ? null : settings.getUpdatedAt());
    return result;
  }

  public Map<String, Object> createInternalAuditLog(String tenantCode, Map<String, Object> body) {
    String action = Objects.toString(body.get("action"), "");
    if (!Set.of("LLM_KEY_CHANGE", "LLM_KEY_INVALID").contains(action))
      throw error("MSG-58", "action không hợp lệ", HttpStatus.BAD_REQUEST);
    Object actorRaw = body.get("actorUserId");
    Long actorId = actorRaw instanceof Number n ? n.longValue() : null;
    String entityType = Objects.toString(body.getOrDefault("targetType", "TENANT_SETTINGS"));
    String targetId = Objects.toString(body.get("targetId"), "");
    Map<String, Object> detail = Map.of("detail", Objects.toString(body.get("detail"), ""));
    String detailJson;
    try { detailJson = objectMapper.writeValueAsString(detail); }
    catch (Exception ex) { throw error("MSG-58", "Không thể mã hoá chi tiết nhật ký", HttpStatus.INTERNAL_SERVER_ERROR); }
    Long id =
        withTenantContext(
            tenantCode,
            () -> {
              TenantAuditLog log = new TenantAuditLog();
              log.setActorUserId(actorId);
              log.setAction(action);
              log.setEntityType(entityType);
              log.setTargetId(targetId);
              log.setDetail(detailJson);
              log.setIpAddress(body.get("ipAddress") == null ? null : Objects.toString(body.get("ipAddress")));
              log.setCreatedAt(java.time.OffsetDateTime.now());
              return auditLogRepository.save(log).getId();
            });
    return Map.of("id", id);
  }

  private <T> T withTenantContext(String tenantCode, java.util.function.Supplier<T> action) {
    String previous = TenantContext.current();
    try {
      TenantContext.set(tenantCode);
      return action.get();
    } finally {
      if (previous == null) TenantContext.clear(); else TenantContext.set(previous);
    }
  }

  public List<Map<String, Object>> publicPackages() {
    List<Map<String, Object>> result = new ArrayList<>();
    for (Map<String, Object> row : masterQuery.rows(MasterJpaQueryText.Q_504)) {
      Map<String, Object> item = new LinkedHashMap<>();
      item.put("id", row.get("id"));
      item.put("packageCode", row.get("package_code"));
      item.put("packageName", row.get("package_name"));
      item.put("description", row.get("description"));
      item.put("features", parseFeatures(row.get("features_json")));
      item.put("price", row.get("price"));
      item.put("durationMonths", row.get("duration_months"));
      item.put("maxUsers", row.get("max_users"));
      item.put("maxDepartments", row.get("max_departments"));
      item.put("storageLimitGb", row.get("storage_limit_gb"));
      item.put("maxFormTemplates", row.get("max_form_templates"));
      item.put("maxTicketsPerMonth", row.get("max_tickets_per_month"));
      item.put("maxAiCallsPerMonth", row.get("max_ai_calls_per_month"));
      item.put("cpuLimitCores", row.get("cpu_limit_cores"));
      item.put("cpuLimitMillicores", row.get("cpu_limit_millicores"));
      item.put("ramLimitMb", row.get("ram_limit_mb"));
      item.put("maxKnowledgeChunks", row.get("max_knowledge_chunks"));
      result.add(item);
    }
    return result;
  }

  @Transactional
  public Map<String, Object> submitContactRequest(Map<String, Object> request, String ipAddress) {
    request = request == null ? Map.of() : request;
    // Honeypot submissions are acknowledged without storing or processing them.
    if (!Objects.toString(request.get("website"), "").isBlank()) return Map.of("accepted", true);
    String company = Objects.toString(request.get("companyName"), "").trim();
    String contact = Objects.toString(request.get("contactName"), "").trim();
    String email = Objects.toString(request.get("email"), "").trim().toLowerCase(Locale.ROOT);
    String phone = Objects.toString(request.get("phone"), "").trim();
    String message = Objects.toString(request.get("message"), "").trim();
    if (company.length() < 2 || company.length() > 255 || contact.length() < 2 || contact.length() > 100)
      throw error("MSG-58", "Tên doanh nghiệp hoặc người liên hệ không hợp lệ", HttpStatus.BAD_REQUEST);
    if (email.length() > 100 || !email.matches("(?i)^[A-Z0-9._%+-]{1,64}@[A-Z0-9.-]{1,255}\\.[A-Z]{2,}$"))
      throw error("MSG-58", "Thư điện tử không hợp lệ", HttpStatus.BAD_REQUEST);
    String phoneDigits = phone.replaceAll("[\\s+().-]", "");
    if (!phoneDigits.matches("[0-9]{9,15}") || phone.length() > 30)
      throw error("MSG-58", "Số điện thoại không hợp lệ", HttpStatus.BAD_REQUEST);
    if (message.length() > 1000)
      throw error("MSG-58", "Lời nhắn không được vượt quá 1000 ký tự", HttpStatus.BAD_REQUEST);
    Integer expectedUsers = null;
    try {
      if (request.get("expectedUsers") != null) expectedUsers = Integer.valueOf(request.get("expectedUsers").toString());
    } catch (NumberFormatException ex) {
      throw error("MSG-58", "Số người dùng dự kiến không hợp lệ", HttpStatus.BAD_REQUEST);
    }
    if (expectedUsers != null && (expectedUsers < 1 || expectedUsers > 100000))
      throw error("MSG-58", "Số người dùng dự kiến phải từ 1 đến 100000", HttpStatus.BAD_REQUEST);
    Long packageId = null;
    try { if (request.get("packageId") != null) packageId = Long.valueOf(request.get("packageId").toString()); }
    catch (NumberFormatException ex) { throw error("MSG-58", "Gói dịch vụ không hợp lệ", HttpStatus.BAD_REQUEST); }
    if (packageId != null && !Boolean.TRUE.equals(masterQuery.scalar(MasterJpaQueryText.Q_553, Boolean.class, packageId)))
      throw error("MSG-58", "Gói dịch vụ không còn được cung cấp", HttpStatus.BAD_REQUEST);
    infrastructure.advisoryTransactionLock(ipAddress);
    Long recent = masterQuery.scalar(MasterJpaQueryText.Q_563, Long.class, ipAddress);
    if (recent != null && recent >= 3)
      throw error("MSG-17", "Bạn đã gửi quá nhiều yêu cầu. Vui lòng thử lại sau 10 phút.", HttpStatus.TOO_MANY_REQUESTS);
    java.time.OffsetDateTime contactNow = java.time.OffsetDateTime.now();
    Long id = masterQuery.save(ContactRequest.builder()
        .companyName(company).contactName(contact).email(email).phone(phone)
        .packageId(packageId).expectedUsers(expectedUsers)
        .message(message.isBlank() ? null : message).status("NEW").ipAddress(ipAddress)
        .createdAt(contactNow).updatedAt(contactNow).build()).getId();
    return Map.of("id", id, "accepted", true);
  }

  public PageResult<Map<String, Object>> contactRequests(int page, int size, Map<String, String> filters) {
    String q = filters.get("q");
    String like = q == null || q.isBlank() ? null : "%" + q.trim() + "%";
    String status = filters.get("status");
    List<Map<String, Object>> rows = masterQuery.rows(MasterJpaQueryText.Q_584, status, status, like, like, like, like, like, size, page * size);
    Long total = masterQuery.scalar(MasterJpaQueryText.Q_575, Long.class, status, status, like, like, like, like, like);
    return PageResult.of(rows.stream().map(this::contactRequestApiItem).toList(),
        PageMeta.builder().page(page).size(size).totalElements(total == null ? 0 : total)
            .totalPages((int) Math.ceil((total == null ? 0 : total) / (double) size)).build());
  }

  public Map<String, Object> contactRequest(long id) {
    List<Map<String, Object>> rows = masterQuery.rows(MasterJpaQueryText.Q_595, id);
    if (rows.isEmpty()) throw error("MSG-32", "Không tìm thấy yêu cầu tư vấn", HttpStatus.NOT_FOUND);
    return contactRequestApiItem(rows.getFirst());
  }

  @Transactional
  public Map<String, Object> updateContactRequest(long id, Map<String, Object> request) {
    String status = Objects.toString(request.get("status"), "");
    if (!Set.of("NEW", "CONTACTED", "CONVERTED", "REJECTED").contains(status))
      throw error("MSG-58", "Trạng thái yêu cầu tư vấn không hợp lệ", HttpStatus.BAD_REQUEST);
    String note = Objects.toString(request.get("note"), "");
    if (note.length() > 1000) throw error("MSG-58", "Ghi chú không được vượt quá 1000 ký tự", HttpStatus.BAD_REQUEST);
    Long tenantId = null;
    if ("CONVERTED".equals(status)) {
      try { tenantId = Long.valueOf(Objects.toString(request.get("tenantId"), "")); }
      catch (NumberFormatException ex) { throw error("MSG-58", "Cần chọn doanh nghiệp đã tạo", HttpStatus.BAD_REQUEST); }
      if (!orgMaster.tenantExists(tenantId)) throw error("MSG-32", "Không tìm thấy doanh nghiệp", HttpStatus.NOT_FOUND);
    }
    masterQuery.execute(MasterJpaQueryText.Q_598, status, note.isBlank() ? null : note, tenantId, id);
    return contactRequest(id);
  }

  private Map<String, Object> contactRequestApiItem(Map<String, Object> row) {
    Map<String, Object> item = new LinkedHashMap<>();
    item.put("id", row.get("id")); item.put("companyName", row.get("company_name"));
    item.put("contactName", row.get("contact_name")); item.put("email", row.get("email"));
    item.put("phone", row.get("phone"));
    Object packageId = row.get("package_id");
    item.put("package", packageId == null ? null : Map.of("id", packageId, "name", row.get("package_name")));
    item.put("expectedUsers", row.get("expected_users")); item.put("message", row.get("message"));
    item.put("status", row.get("status")); item.put("note", row.get("note"));
    Object tenantId = row.get("tenant_id");
    item.put("tenant", tenantId == null ? null : Map.of("id", tenantId, "code", row.get("tenant_code"), "name", row.get("tenant_name")));
    item.put("createdAt", row.get("created_at")); item.put("updatedAt", row.get("updated_at"));
    return item;
  }

  private void requireTenantAdmin(long actor) {
    if (TenantContext.current() == null)
      throw error("MSG-16", "Yêu cầu phiên tenant", HttpStatus.UNAUTHORIZED);
    if (!hasRole(actor, "TENANT_ADMIN"))
      throw error("MSG-30", "Thiếu quyền TENANT_ADMIN", HttpStatus.FORBIDDEN);
  }

  /**
   * Kiểm quyền quản trị doanh nghiệp theo vai trò hệ thống thay vì mã quyền.
   * `TENANT_ADMIN` không còn là mã quyền trong danh mục (BE-64) — nó chỉ là
   * vai trò, nên không được lộ ra trong `GET /api/t/me`.
   */
  private boolean hasRole(long actor, String roleName) {
    List<Long> roleIds = heldRoleIds(actor);
    if (roleIds.isEmpty()) return false;
    return tenantQuery.exists(
        OrgQueryText.Q_15,
        roleName, roleName, roleIds);
  }

  /** Vai trò đang giữ: gán trực tiếp hoặc kế thừa qua chức danh. */
  private List<Long> heldRoleIds(long userId) {
    TreeSet<Long> ids = new TreeSet<>();
    ids.addAll(tenantQuery.scalars(
        OrgQueryText.Q_3, Long.class, userId));
    Long positionId = tenantQuery.scalar(
        OrgQueryText.Q_16, Long.class, userId);
    if (positionId != null)
      ids.addAll(tenantQuery.scalars(
          OrgQueryText.Q_4, Long.class, positionId));
    return new ArrayList<>(ids);
  }

  private void requireSystemAdmin(long actor) {
    Boolean allowed =
        masterQuery.scalar(MasterJpaQueryText.Q_655, Boolean.class, actor);
    if (!Boolean.TRUE.equals(allowed))
      throw error("MSG-30", "Yêu cầu tài khoản quản trị nền tảng", HttpStatus.FORBIDDEN);
  }

  public PageResult<Map<String, Object>> servicePackages(
      long actor, int page, int size, Map<String, String> filters) {
    requireSystemAdmin(actor);
    if (page < 0 || size < 1 || size > 100)
      throw error("MSG-58", "Tham số phân trang không hợp lệ", HttpStatus.BAD_REQUEST);
    String q = filters.get("q"), active = filters.get("active");
    Boolean activeFilter = active == null ? null : Boolean.valueOf(active);
    String like = q == null ? null : "%" + q.trim() + "%";
    String[] sortParts = Objects.toString(filters.get("sort"), "createdAt,desc").split(",", 2);
    String sort = sortParts[0];
    String direction =
        sortParts.length > 1 && "asc".equalsIgnoreCase(sortParts[1]) ? "asc" : "desc";
    Map<String, String> sortCols =
        Map.of("packageCode", "packageCode", "price", "price", "createdAt", "createdAt");
    String col = sortCols.get(sort);
    if (col == null) throw error("MSG-58", "Trường sắp xếp không hợp lệ", HttpStatus.BAD_REQUEST);
    List<Map<String, Object>> rows =
        masterQuery.rows(
            MasterJpaQueryText.Q_17
                + " order by p."
                + col
                + " "
                + direction
                + " limit ?6 offset ?7",
            activeFilter != null,
            activeFilter == null ? Boolean.FALSE : activeFilter,
            q != null,
            like == null ? "" : like,
            like == null ? "" : like,
            size,
            page * size);
    Long total =
        masterQuery.scalar(MasterJpaQueryText.Q_702, Long.class, activeFilter, activeFilter, q,
            like == null ? "" : like, like == null ? "" : like);
    rows.replaceAll(this::packageApiItem);
    return PageResult.of(
        rows,
        PageMeta.builder()
            .page(page)
            .size(size)
            .totalElements(total == null ? 0 : total)
            .totalPages((int) Math.ceil((total == null ? 0 : total) / (double) size))
            .sort(sort)
            .build());
  }

  public Map<String, Object> servicePackage(long actor, long id) {
    requireSystemAdmin(actor);
    return packageById(id);
  }

  public Map<String, Object> packageLimitImpact(long actor, long id, Map<String, Object> proposed) {
    requireSystemAdmin(actor);
    Map<String, Object> current = packageById(id);
    Map<String, Object> limits = new HashMap<>(current);
    if (proposed != null) limits.putAll(proposed);
    List<Map<String, Object>> affected =
        masterQuery.rows(MasterJpaQueryText.Q_752, id);
    List<Map<String, Object>> over = new ArrayList<>();
    for (Map<String, Object> tenant : affected) {
      String code = Objects.toString(tenant.get("code"));
      try {
        TenantContext.set(code);
        int users =
            (int) tenantQuery.count(OrgQueryText.Q_24);
        int departments = (int) tenantQuery.count(OrgQueryText.Q_25);
        Integer maxUsers = numberInt(limits, "maxUsers"),
            maxDepartments = numberInt(limits, "maxDepartments");
        if ((maxUsers != null && users > maxUsers)
            || (maxDepartments != null && departments > maxDepartments)) {
          Map<String, Object> row = new LinkedHashMap<>(tenant);
          row.put("users", users);
          row.put("departments", departments);
          row.put("maxUsers", maxUsers);
          row.put("maxDepartments", maxDepartments);
          over.add(row);
        }
      } finally {
        TenantContext.clear();
      }
    }
    return Map.of(
        "packageId",
        id,
        "affectedTenants",
        affected,
        "overLimitTenants",
        over,
        "overLimit",
        !over.isEmpty());
  }

  public PageResult<Map<String, Object>> tenants(long actor, int page, int size, Map<String, String> filters) {
    requireSystemAdmin(actor);
    if (page < 0 || size < 1 || size > 100)
      throw error("MSG-58", "Tham số phân trang không hợp lệ", HttpStatus.BAD_REQUEST);
    String q = filters.get("q");
    String statuses = filters.get("status"), packageIds = filters.get("packageId");
    validateTenantListFilters(statuses, packageIds, filters);
    String like = q == null ? null : "%" + q.trim() + "%";
    // DB lưu trạng thái chấm dứt là `DELETED`; hợp đồng FE là `TERMINATED`.
    if (statuses != null) statuses = statuses.replace("TERMINATED", "DELETED");
    List<String> statusList = statuses == null ? List.of() : List.of(statuses.split(","));
    List<Long> packageIdList =
        packageIds == null
            ? List.of()
            : java.util.Arrays.stream(packageIds.split(",")).map(Long::parseLong).toList();
    LocalDate expireBefore =
        filters.get("expireBefore") == null ? null : LocalDate.parse(filters.get("expireBefore"));
    LocalDate expireBeforeParam = expireBefore == null ? LocalDate.now() : expireBefore;
    String orderBy = tenantOrderBy(filters.get("sort"));
    List<Map<String, Object>> rows =
        masterQuery.rows(
            MasterJpaQueryText.Q_26 + " order by " + orderBy + " limit ?8 offset ?9",
            like,
            !statusList.isEmpty(), statusList,
            !packageIdList.isEmpty(), packageIdList,
            expireBefore != null, expireBeforeParam,
            size,
            page * size);
    rows.replaceAll(row -> {
      Map<String, Object> item = tenantApiItem(row);
      item.put("userCount", tenantUserCount(Objects.toString(row.get("code"), "")));
      return item;
    });
    Long total =
        masterQuery.scalar(
            MasterJpaQueryText.Q_802, Long.class,
            like, !statusList.isEmpty(), statusList, !packageIdList.isEmpty(), packageIdList,
            expireBefore != null, expireBeforeParam);
    return PageResult.of(
        rows,
        PageMeta.builder()
            .page(page)
            .size(size)
            .totalElements(total == null ? 0 : total)
            .totalPages((int) Math.ceil((total == null ? 0 : total) / (double) size))
            .sort(filters.getOrDefault("sort", "priority,desc"))
            .build());
  }

  private void validateTenantListFilters(String statuses, String packageIds, Map<String, String> filters) {
    try {
      if (statuses != null) for (String value : statuses.split(","))
        if (!Set.of("PENDING", "PROVISIONING", "PROVISION_FAILED", "ACTIVE", "SUSPENDED", "EXPIRED", "TERMINATED").contains(value)) throw new IllegalArgumentException();
      if (packageIds != null) for (String value : packageIds.split(",")) if (Long.parseLong(value) < 1) throw new IllegalArgumentException();
      if (filters.get("expireBefore") != null) LocalDate.parse(filters.get("expireBefore"));
    } catch (Exception ex) {
      throw error("MSG-58", "Bộ lọc doanh nghiệp không hợp lệ", HttpStatus.BAD_REQUEST);
    }
  }

  private String tenantOrderBy(String sort) {
    if (sort == null || sort.isBlank()) return MasterJpaQueryText.TENANT_ORDER_PRIORITY;
    String[] parts = sort.split(",", 2);
    String column = Map.of("tenantCode", "t.code", "tenantName", "t.displayName", "status", "t.status",
        "createdAt", "t.createdAt", "expireDate", MasterJpaQueryText.TENANT_SORT_EXPIRE_DATE,
        "packageName", MasterJpaQueryText.TENANT_SORT_PACKAGE_NAME).get(parts[0]);
    if (column == null) throw error("MSG-58", "Trường sắp xếp không hợp lệ", HttpStatus.BAD_REQUEST);
    String direction = parts.length == 2 && "asc".equalsIgnoreCase(parts[1]) ? "asc" : "desc";
    if (parts.length == 2 && !Set.of("asc", "desc").contains(parts[1].toLowerCase(Locale.ROOT)))
      throw error("MSG-58", "Chiều sắp xếp không hợp lệ", HttpStatus.BAD_REQUEST);
    return column + " " + direction + ",t.id desc";
  }

  private Long tenantUserCount(String code) {
    if (code == null || !code.matches("[a-z0-9][a-z0-9-]{0,29}")) return null;
    String previous = TenantContext.current();
    // BE-17: OSIV (spring.jpa.open-in-view=true) chỉ bind EntityManager, không mở transaction,
    // nên PROPAGATION_NOT_SUPPORTED không tự suspend được holder đó. Phải tháo holder OSIV
    // trong lúc đếm rồi bind lại để phần còn lại của request vẫn dùng chung EntityManager.
    EntityManagerHolder osiv = null;
    Object bound = TransactionSynchronizationManager.getResource(entityManagerFactory);
    if (bound instanceof EntityManagerHolder holder && !holder.isSynchronizedWithTransaction()) {
      TransactionSynchronizationManager.unbindResource(entityManagerFactory);
      osiv = holder;
    }
    try {
      // Bảng `users` nằm trong CSDL riêng của tenant — bể định tuyến chỉ tới đúng khi có ngữ cảnh.
      TenantContext.set(code);
      return noTenantTx.execute(
          status -> tenantQuery.scalar(OrgQueryText.Q_24, Long.class));
    } catch (RuntimeException ex) {
      log.warn("Could not read user count for tenant {}", code, ex);
      return null;
    } finally {
      restoreTenantContext(previous);
      if (osiv != null) TransactionSynchronizationManager.bindResource(entityManagerFactory, osiv);
    }
  }

  /** FE CodeAvailability contract: { code, available, reason } — reason null when usable (EP-03-09). */
  public Map<String, Object> tenantCodeAvailability(long actor, String code) {
    requireSystemAdmin(actor);
    String normalized = code == null ? "" : code.trim().toLowerCase(Locale.ROOT);
    if (!normalized.matches("[a-z0-9][a-z0-9-]{1,29}"))
      return Map.of("code", normalized, "available", false, "reason", "INVALID_FORMAT");
    Boolean exists =
        masterQuery.scalar(MasterJpaQueryText.Q_863, Boolean.class, normalized);
    boolean available = !Boolean.TRUE.equals(exists);
    // Hợp đồng EP-03-09 (BE-25): `reason` luôn có mặt, `null` khi dùng được.
    Map<String, Object> result = new LinkedHashMap<String, Object>();
    result.put("code", normalized);
    result.put("available", available);
    result.put("reason", available ? null : "TAKEN");
    return result;
  }

  public Map<String, Object> tenantDetail(long actor, long id) {
    requireSystemAdmin(actor);
    List<Map<String, Object>> rows =
        masterQuery.rows(MasterJpaQueryText.Q_920, id);
    if (rows.isEmpty()) throw error("MSG-32", "Không tìm thấy doanh nghiệp", HttpStatus.NOT_FOUND);
    return rows.getFirst();
  }

  public Map<String, Object> tenantDetailApi(long actor, long id) {
    Map<String, Object> row = tenantDetail(actor, id);
    Map<String, Object> result = tenantApiItem(row);
    result.put("taxCode", row.get("tax_code"));
    result.put("adminEmail", row.get("admin_email"));
    result.put("phone", row.get("phone"));
    result.put("address", row.get("address"));
    result.put("defaultLanguage", row.get("default_language"));
    result.put("createdAt", row.get("created_at"));
    result.put("effectiveDate", apiDate(row.get("start_date") == null ? row.get("effective_date") : row.get("start_date")));
    result.put("expireDate", apiDate(row.get("end_date") == null ? row.get("expire_date") : row.get("end_date")));
    result.put("terminatedAt", row.get("terminated_at"));
    result.put("provisionError", row.get("provisioning_error"));
    // BE-17: dùng chung định nghĩa với danh sách tenant, không hardcode null.
    result.put("userCount", tenantUserCount(Objects.toString(row.get("code"), "")));
    return result;
  }

  /** Full response shape consumed by the platform tenant detail page (EP-03-11). */
  public Map<String, Object> tenantDetailPageApi(long actor, long id) {
    Map<String, Object> tenant = tenantDetail(actor, id);
    String code = Objects.toString(tenant.get("code"));
    Map<String, Object> result = new LinkedHashMap<>();
    result.put("info", tenantDetailApi(actor, id));
    result.put("connection", tenantConnectionInfo(code));
    result.put("subscriptions", tenantSubscriptions(actor, id, 0, 100).getData());
    result.put("invoices", tenantInvoiceBriefs(id));
    result.put("usage", tenantUsageApi(actor, id,
        java.time.YearMonth.now(java.time.ZoneId.of("Asia/Ho_Chi_Minh")).toString()));
    result.put("dataSummary", tenantDataSummary(code));
    return result;
  }

  private Map<String, Object> tenantConnectionInfo(String tenantCode) {
    String version = tenantSchemaVersion(tenantCode);
    if (databasePerTenant) {
      List<Map<String, Object>> rows = masterQuery.rows(MasterJpaQueryText.Q_959, tenantCode);
      if (!rows.isEmpty() && rows.getFirst().get("db_name") != null) {
        Map<String, Object> row = rows.getFirst();
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("host", Objects.toString(row.get("db_host"), defaultDbHost));
        result.put("port", row.get("db_port") == null ? defaultDbPort : ((Number) row.get("db_port")).intValue());
        result.put("dbName", Objects.toString(row.get("db_name"), "tenant_" + tenantCode));
        result.put("dbUser", Objects.toString(row.get("db_user"), "tenant_" + tenantCode + "_app"));
        result.put("schemaVersion", version);
        result.put("latestSchemaVersion", LATEST_TENANT_SCHEMA_VERSION);
        return result;
      }
    }
    Map<String, Object> result =
        infrastructure.currentConnectionInfo(databaseName, defaultDbPort);
    result.put("schemaVersion", version);
    result.put("latestSchemaVersion", LATEST_TENANT_SCHEMA_VERSION);
    return result;
  }

  private String tenantSchemaVersion(String schemaOrCode) {
    String code = schemaOrCode.startsWith("tenant_") ? schemaOrCode.substring("tenant_".length()) : schemaOrCode;
    if (databasePerTenant) {
      String previous = TenantContext.current();
      try {
        TenantContext.set(code);
        // Metadata Flyway phải đọc qua EM định tuyến: masterQuery bị gắn vào DB master.
        if (!infrastructure.flywayTableExists("public")) return null;
        return infrastructure.latestFlywayVersion("public");
      } catch (Exception ex) {
        log.warn("Could not read tenant schema version for {}: {}", code, ex.getMessage());
        return null;
      } finally {
        restoreTenantContext(previous);
      }
    }
    String schema = "tenant_" + code;
    Boolean exists = masterQuery.nativeScalar(MasterQueryText.Q_963, Boolean.class, schema);
    if (!Boolean.TRUE.equals(exists)) return null;
    List<String> versions = masterQuery.nativeScalars(
        OrgQueryText.Q_34 + schema.replace("\"", "\"\"")
            + OrgQueryText.Q_35
            + OrgQueryText.Q_36, String.class);
    return versions.isEmpty() ? null : versions.getFirst();
  }

  private List<Map<String, Object>> tenantInvoiceBriefs(long tenantId) {
    List<Map<String, Object>> rows = masterQuery.rows(MasterJpaQueryText.Q_1021, tenantId);
    List<Map<String, Object>> result = new ArrayList<>();
    for (Map<String, Object> row : rows) {
      Map<String, Object> period = new LinkedHashMap<>();
      period.put("subscriptionId", row.get("subscription_id"));
      period.put("startDate", apiDate(row.get("start_date")));
      period.put("endDate", apiDate(row.get("end_date")));
      period.put("packageName", row.get("package_name"));
      Map<String, Object> invoice = new LinkedHashMap<>();
      invoice.put("id", row.get("id"));
      invoice.put("invoiceNo", row.get("invoice_number"));
      invoice.put("amount", row.get("amount"));
      invoice.put("issueDate", apiDate(row.get("created_at")));
      invoice.put("dueDate", apiDate(row.get("due_date")));
      invoice.put("status", row.get("status"));
      invoice.put("paidAt", row.get("paid_at"));
      invoice.put("retryAt", invoiceRetryAt(row.get("status"), row.get("id")));
      invoice.put("period", period);
      result.add(invoice);
    }
    return result;
  }

  private Map<String, Object> tenantDataSummary(String tenantCode) {
    return tenantDataSummary(tenantCode, false);
  }

  private Map<String, Object> tenantDataSummary(String tenantCode, boolean includeInactiveUsers) {
    Map<String, Object> result = new LinkedHashMap<>();
    result.put("userCount", 0L);
    result.put("ticketCount", 0L);
    result.put("documentCount", 0L);
    String previous = TenantContext.current();
    try {
      if (!tenantSchemaExists(tenantCode)) return result;
      TenantContext.set(tenantCode);
      // The tenant schema is migrated piecewise, and the RAG tables only exist after
      // rag-service has run its own lazy migrations, so every count is guarded.
      if (tenantTableExists("users"))
        result.put("userCount", tenantQuery.count(
            includeInactiveUsers ? OrgQueryText.Q_37 : OrgQueryText.Q_24));
      if (tenantTableExists("tickets"))
        result.put("ticketCount", tenantQuery.count(OrgQueryText.Q_38));
      if (tenantTableExists("knowledge_documents"))
        result.put(
            "documentCount",
            tenantQuery.scalar(OrgQueryText.Q_39, Long.class));
      return result;
    } finally {
      if (previous == null) TenantContext.clear(); else TenantContext.set(previous);
    }
  }

  /** Whether the table exists in the database the current TenantContext routes to. */
  private boolean tenantTableExists(String table) {
    return infrastructure.tableExists(table);
  }

  private boolean tenantSchemaExists(String tenantCode) {
    if (databasePerTenant) {
      // A tenant row can exist while provisioning is still running; only a row with a
      // provisioned database can be addressed through the tenant datasource.
      return Boolean.TRUE.equals(masterQuery.scalar(MasterJpaQueryText.Q_1031, Boolean.class, tenantCode));
    }
    return Boolean.TRUE.equals(masterQuery.nativeScalar(MasterQueryText.Q_1033, Boolean.class, "tenant_" + tenantCode));
  }

  @Transactional
  public Map<String, Object> updateTenant(long actor, long id, Map<String, Object> body) {
    requireSystemAdmin(actor);
    tenantDetail(actor, id);
    if (body == null) body = Map.of();
    masterQuery.execute(MasterJpaQueryText.Q_1038, body.getOrDefault("tenantName", body.get("displayName")), body.get("taxCode"), body.get("adminEmail"), body.get("phone"), body.get("address"), body.get("defaultLanguage"), id);
    String code = Objects.toString(tenantDetail(actor, id).get("code"));
    String previous = TenantContext.current();
    try {
      TenantContext.set(code);
      tenantQuery.execute(
          OrgQueryText.Q_40,
          body.get("adminEmail"), java.time.OffsetDateTime.now(),
          tenantDetail(actor, id).get("admin_username"));
    } finally {
      if (previous == null) TenantContext.clear(); else TenantContext.set(previous);
    }
    return tenantDetailApi(actor, id);
  }

  public Map<String, Object> tenantProvisioning(long actor, long id) {
    Map<String, Object> tenant = tenantDetail(actor, id);
    long tenantId = ((Number) tenant.get("id")).longValue();
    List<Map<String, Object>> steps = masterQuery.rows(MasterJpaQueryText.Q_1124, tenantId);
    if (steps.isEmpty()) steps = pendingProvisionSteps(tenantId);
    List<Map<String, Object>> mailRows = masterQuery.rows(MasterJpaQueryText.Q_1126, tenantId);
    Map<String, Object> result = new LinkedHashMap<>();
    result.put("status", tenant.get("status"));
    result.put("steps", steps);
    result.put("credentialEmail", mailRows.isEmpty() ? Map.of("status", "NOT_QUEUED") : mailRows.getFirst());
    result.put("error", tenant.get("provisioning_error"));
    return result;
  }

  private List<Map<String, Object>> pendingProvisionSteps(long tenantId) {
    List<Map<String, Object>> result = new ArrayList<>();
    String[] names = {"CREATE_DATABASE", "CREATE_DB_USER", "MIGRATE", "SEED_CATALOG", "CREATE_ADMIN", "ACTIVATE"};
    for (int i = 0; i < names.length; i++) {
      masterQuery.execute(MasterJpaQueryText.Q_1071, tenantId, (short) (i + 1), names[i]);
      result.add(provisionStep(i + 1, names[i], "PENDING"));
    }
    return result;
  }

  private List<Map<String, Object>> provisionStepRows(long tenantId) {
    return masterQuery.rows(MasterJpaQueryText.Q_1147, tenantId);
  }

  private Map<String, Object> provisionStep(int no, String name, String state) {
    Map<String, Object> step = new LinkedHashMap<>();
    step.put("no", no);
    step.put("name", name);
    step.put("state", state);
    step.put("durationMs", null);
    return step;
  }

  @Transactional
  public Map<String, Object> setTenantStatus(
      long actor, long id, String targetStatus, String reason, String confirmCode) {
    requireSystemAdmin(actor);
    if (!Set.of("ACTIVE", "SUSPENDED", "TERMINATED").contains(targetStatus))
      throw error("MSG-58", "Trạng thái tenant không hợp lệ", HttpStatus.BAD_REQUEST);
    Map<String, Object> tenant = tenantDetail(actor, id);
    String currentStatus = Objects.toString(tenant.get("status"), "");
    if ("DELETED".equals(currentStatus) || "TERMINATED".equals(currentStatus))
      throw error("MSG-34", "Doanh nghiệp đã chấm dứt; chỉ có thể xoá dữ liệu sau 90 ngày", HttpStatus.CONFLICT);
    if (!"ACTIVE".equals(targetStatus)
        && (reason == null || reason.trim().length() < 5 || reason.trim().length() > 500))
      throw error("MSG-58", "Lý do phải có từ 5 đến 500 ký tự", HttpStatus.BAD_REQUEST);
    if ("TERMINATED".equals(targetStatus)
        && !Objects.equals(Objects.toString(tenant.get("code")), confirmCode))
      throw error("MSG-58", "Mã tenant xác nhận không khớp", HttpStatus.BAD_REQUEST);
    String databaseStatus = "TERMINATED".equals(targetStatus) ? "DELETED" : targetStatus;
    masterQuery.execute(MasterJpaQueryText.Q_1107, databaseStatus, databaseStatus, id);
    // Đổi trạng thái có hiệu lực ngay với trợ lý: xoá đệm thông số chạy của rag-service (RBE-05).
    evictRagRuntime(Objects.toString(tenant.get("code"), null));
    platformAudit(actor, switch (targetStatus) {
      case "SUSPENDED" -> "TENANT_SUSPEND";
      case "TERMINATED" -> "TENANT_TERMINATE";
      default -> "TENANT_RESUME";
    }, id, id, Map.of("reason", Objects.toString(reason, "")));
    Map<String, Object> result = new LinkedHashMap<>();
    result.put("id", id);
    result.put("tenantCode", tenant.get("code"));
    result.put("tenantName", tenant.get("display_name"));
    result.put("status", targetStatus);
    result.put("taxCode", tenant.get("tax_code"));
    result.put("adminEmail", tenant.get("admin_email"));
    result.put("phone", tenant.get("phone"));
    result.put("address", tenant.get("address"));
    result.put("defaultLanguage", tenant.get("default_language"));
    result.put("package", Map.of(
        "id", tenant.getOrDefault("effective_package_id", tenant.get("package_id")),
        "packageName", Objects.toString(tenant.get("package_name"), "")));
    result.put("createdAt", tenant.get("created_at"));
    result.put("effectiveDate", tenant.get("start_date") == null ? tenant.get("effective_date") : tenant.get("start_date"));
    result.put("expireDate", tenant.get("end_date") == null ? tenant.get("expire_date") : tenant.get("end_date"));
    result.put("terminatedAt", "TERMINATED".equals(targetStatus) ? java.time.Instant.now() : null);
    result.put("provisionError", null);
    return result;
  }

  public Map<String, Object> tenantConnectionTest(long actor, long id) {
    Map<String, Object> tenant = tenantDetail(actor, id);
    String code = Objects.toString(tenant.get("code"));
    if (databasePerTenant) {
      String previous = TenantContext.current();
      try {
        TenantContext.set(code);
        String currentDb = infrastructure.currentDatabase();
        return Map.of(
            "tenantId", id,
            "tenantCode", code,
            "reachable", true,
            "database", currentDb == null ? "tenant_" + code : currentDb,
            "schema", "public",
            "checkedAt", java.time.Instant.now().toString());
      } catch (Exception ex) {
        return Map.of(
            "tenantId", id,
            "tenantCode", code,
            "reachable", false,
            "database", "tenant_" + code,
            "schema", "public",
            "error", Objects.toString(ex.getMessage(), "Cannot connect"),
            "checkedAt", java.time.Instant.now().toString());
      } finally {
        if (previous == null) TenantContext.clear(); else TenantContext.set(previous);
      }
    }
    Boolean schema =
        masterQuery.nativeScalar(MasterQueryText.Q_1177, Boolean.class, "tenant_" + code);
    return Map.of(
        "tenantId",
        id,
        "tenantCode",
        code,
        "reachable",
        Boolean.TRUE.equals(schema),
        "database",
        masterQuery.nativeScalar(MasterQueryText.Q_1186, String.class),
        "schema",
        "tenant_" + code,
        "checkedAt",
        java.time.Instant.now().toString());
  }

  public Map<String, Object> tenantUsage(long actor, long id) {
    Map<String, Object> tenant = tenantDetail(actor, id);
    String code = Objects.toString(tenant.get("code"));
    try {
      TenantContext.set(code);
      Map<String, Object> usage = new LinkedHashMap<>();
      // A tenant mid-provisioning may not have every table yet; report what exists.
      usage.put("users", tenantTableExists("users")
          ? tenantQuery.count(OrgQueryText.Q_24) : 0L);
      usage.put("departments", tenantTableExists("departments")
          ? tenantQuery.count(OrgQueryText.Q_25) : 0L);
      usage.put("forms", tenantTableExists("form_templates")
          ? tenantQuery.count(OrgQueryText.Q_41) : 0L);
      usage.put("tickets", tenantTableExists("tickets")
          ? tenantQuery.count(OrgQueryText.Q_38) : 0L);
      usage.put("tenantId", id);
      usage.put("tenantCode", code);
      usage.put("period",
          java.time.YearMonth.now(java.time.ZoneId.of("Asia/Ho_Chi_Minh")).toString());
      return usage;
    } finally {
      TenantContext.clear();
    }
  }

  /** Monthly quota metrics matching the FE TenantUsage contract (EP-03-19). */
  public Map<String, Object> tenantUsageApi(long actor, long id, String requestedMonth) {
    Map<String, Object> tenant = tenantDetail(actor, id);
    java.time.YearMonth month;
    try {
      month = requestedMonth == null || requestedMonth.isBlank()
          ? java.time.YearMonth.now(java.time.ZoneId.of("Asia/Ho_Chi_Minh"))
          : java.time.YearMonth.parse(requestedMonth);
    } catch (java.time.format.DateTimeParseException ex) {
      throw error("MSG-58", "Tháng thống kê không hợp lệ", HttpStatus.BAD_REQUEST);
    }
    Map<String, Object> result = new LinkedHashMap<>();
    result.put("periodMonth", month.toString());
    String code = Objects.toString(tenant.get("code"));
    if (!tenantSchemaExists(code)) {
      result.put("updatedAt", null);
      result.put("metrics", null);
      return result;
    }
    // packageById and the AI/chunk counters read the master registry, so they must run before the
    // tenant context is bound. The counters are the ones rag-service checks when it reserves AI
    // calls (public.tenant_usages), so the platform panel and the assistant agree on usage.
    Map<String, Object> packageInfo =
        packageById(
            ((Number) tenant.getOrDefault("effective_package_id", tenant.get("package_id")))
                .longValue());
    List<Map<String, Object>> platformUsage = masterQuery.rows(MasterJpaQueryText.Q_1304, id, month.atDay(1));
    long aiCallsUsed = platformUsage.isEmpty()
        ? 0L : ((Number) platformUsage.getFirst().get("ai_call_count")).longValue();
    long chunksUsed = platformUsage.isEmpty()
        ? 0L : ((Number) platformUsage.getFirst().get("knowledge_chunk_count")).longValue();

    String previous = TenantContext.current();
    try {
      TenantContext.set(code);
      java.time.ZoneId zone = java.time.ZoneId.of("Asia/Ho_Chi_Minh");
      java.time.OffsetDateTime from =
          java.time.OffsetDateTime.ofInstant(month.atDay(1).atStartOfDay(zone).toInstant(), zone);
      java.time.OffsetDateTime to =
          java.time.OffsetDateTime.ofInstant(
              month.plusMonths(1).atDay(1).atStartOfDay(zone).toInstant(), zone);
      Map<String, Number> used = new LinkedHashMap<>();
      used.put("maxUsers", tenantQuery.count(OrgQueryText.Q_24));
      used.put("maxDepartments", tenantQuery.count(OrgQueryText.Q_25));
      // RAG owns its tables and creates them lazily; a tenant without knowledge data has none.
      used.put("storageLimitGb", tenantTableExists("knowledge_files")
          ? safeDivideByGb(tenantQuery.scalar(OrgQueryText.Q_42, Number.class))
          : 0.0);
      used.put("maxFormTemplates", tenantQuery.count(OrgQueryText.Q_41));
      used.put("maxTicketsPerMonth", tenantQuery.count(
          OrgQueryText.Q_43, from, to));
      used.put("maxAiCallsPerMonth", aiCallsUsed);
      used.put("maxKnowledgeChunks", chunksUsed);

      Map<String, Object> metrics = new LinkedHashMap<>();
      for (String key : List.of("maxUsers", "maxDepartments", "storageLimitGb", "maxFormTemplates",
          "maxTicketsPerMonth", "maxAiCallsPerMonth", "maxKnowledgeChunks")) {
        Number limit = (Number) packageInfo.get(key);
        Number amount = used.get(key);
        Double percent = limit == null || limit.doubleValue() == 0
            ? null : Math.round(amount.doubleValue() * 100.0 / limit.doubleValue()) * 1.0;
        Map<String, Object> metric = new LinkedHashMap<>();
        metric.put("limit", limit);
        metric.put("used", amount);
        metric.put("percent", percent);
        metrics.put(key, metric);
      }
      result.put("updatedAt", java.time.Instant.now().toString());
      result.put("metrics", metrics);
      return result;
    } finally {
      if (previous == null) TenantContext.clear(); else TenantContext.set(previous);
    }
  }

  /**
   * BE-70: one row per contract period, current (non-cancelled) invoice only, and a per-tenant
   * sequential `no` instead of leaking the primary key.
   */
  public PageResult<Map<String, Object>> tenantSubscriptions(long actor, long id, int page, int size) {
    tenantDetail(actor, id);
    List<Map<String, Object>> rows =
        masterQuery.rows(MasterJpaQueryText.Q_44, id, size, page * (long) size);
    Long total = masterQuery.scalar(MasterJpaQueryText.Q_1315, Long.class, id);
    long count = total == null ? 0 : total;
    return PageResult.of(rows.stream().map(this::subscriptionApiItem).toList(),
        PageMeta.builder().page(page).size(size).totalElements(count)
            .totalPages((int) Math.ceil(count / (double) size)).build());
  }

  private Map<String, Object> subscriptionApiItem(Map<String, Object> row) {
    Map<String, Object> item = new LinkedHashMap<>();
    item.put("id", row.get("id"));
    item.put("no", row.get("period_no"));
    item.put("package", Map.of("id", row.get("package_id"), "packageName", row.get("package_name")));
    item.put("startDate", apiDate(row.get("start_date")));
    item.put("endDate", apiDate(row.get("end_date")));
    item.put("price", row.get("price"));
    item.put("status", row.get("status"));
    item.put("note", row.get("note"));
    Object invoiceId = row.get("invoice_id");
    item.put("invoice", invoiceId == null ? null : Map.of("id", invoiceId,
        "invoiceNo", row.get("invoice_number"), "status", row.get("invoice_status")));
    return item;
  }

  @Transactional("masterTransactionManager")
  public Map<String, Object> createSubscription(
      long actor, long tenantId, Map<String, Object> body) {
    requireSystemAdmin(actor);
    orgMaster.lockTenant(tenantId);
    Map<String, Object> tenant = tenantDetail(actor, tenantId);
    String tenantStatus = Objects.toString(tenant.get("status"), "");
    if (Set.of("TERMINATED", "DELETED").contains(tenantStatus))
      throw error("MSG-34", "Doanh nghiệp đã chấm dứt", HttpStatus.CONFLICT);
    String kind = Objects.toString(body.getOrDefault("kind", "RENEW"));
    if (!Set.of("RENEW", "CHANGE_PACKAGE").contains(kind))
      throw error("MSG-58", "Loại kỳ hợp đồng không hợp lệ", HttpStatus.BAD_REQUEST);
    boolean changePackage = "CHANGE_PACKAGE".equals(kind);
    LocalDate today = LocalDate.now();
    TenantSubscription current = orgMaster.currentSubscription(tenantId, today);
    long currentPackageId = current == null
        ? ((Number) tenant.get("package_id")).longValue() : current.getPackageId();
    long packageId;
    int cycles;
    try {
      packageId = body.get("packageId") == null
          ? currentPackageId : Long.parseLong(body.get("packageId").toString());
      cycles = Integer.parseInt(Objects.toString(body.getOrDefault("cycles", 1)));
    } catch (NumberFormatException ex) {
      throw error("MSG-58", "Gói dịch vụ hoặc số chu kỳ không hợp lệ", HttpStatus.BAD_REQUEST);
    }
    if (cycles < 1 || cycles > 120)
      throw error("MSG-58", "Số chu kỳ phải từ 1 đến 120", HttpStatus.BAD_REQUEST);
    Map<String, Object> pkg = packageById(packageId);
    if (changePackage && (body.get("packageId") == null || packageId == currentPackageId
        || !Boolean.TRUE.equals(pkg.get("isActive"))))
      throw error("MSG-58", "Cần chọn gói đang bán khác gói hiện tại", HttpStatus.BAD_REQUEST);
    java.math.BigDecimal packagePrice = new java.math.BigDecimal(pkg.get("price").toString());
    java.math.BigDecimal currentPrice = changePackage && current != null
        ? new java.math.BigDecimal(packageById(currentPackageId).get("price").toString()) : packagePrice;
    boolean upgrade = changePackage && current != null && current.getEndDate() != null
        && packagePrice.compareTo(currentPrice) > 0;
    Long replacedId = upgrade ? current.getId() : null;
    LocalDate start;
    LocalDate end;
    java.math.BigDecimal defaultPrice;
    if (upgrade) {
      start = today;
      end = current.getEndDate();
      long remainingDays = java.time.temporal.ChronoUnit.DAYS.between(today, end) + 1;
      long totalDays = java.time.temporal.ChronoUnit.DAYS.between(current.getStartDate(), end) + 1;
      defaultPrice = packagePrice.subtract(currentPrice)
          .multiply(java.math.BigDecimal.valueOf(remainingDays))
          .divide(java.math.BigDecimal.valueOf(totalDays), 0, java.math.RoundingMode.HALF_UP);
    } else {
      LocalDate latestEnd = orgMaster.latestSubscriptionEnd(tenantId);
      start = latestEnd != null && !latestEnd.isBefore(today) ? latestEnd.plusDays(1) : today;
      if (!changePackage && body.get("startDate") != null) {
        try {
          start = LocalDate.parse(body.get("startDate").toString());
        } catch (java.time.DateTimeException ex) {
          throw error("MSG-58", "Ngày bắt đầu không hợp lệ", HttpStatus.BAD_REQUEST);
        }
      }
      int periodCycles = changePackage ? 1 : cycles;
      end = start.plusMonths((long) ((Number) pkg.get("durationMonths")).intValue() * periodCycles).minusDays(1);
      defaultPrice = packagePrice.multiply(java.math.BigDecimal.valueOf(periodCycles));
    }
    if (orgMaster.subscriptionOverlaps(tenantId, start, end, replacedId))
      throw error("MSG-66", "Khoảng ngày chồng lấn với kỳ hợp đồng đã có", HttpStatus.BAD_REQUEST);
    java.math.BigDecimal price;
    try {
      price = new java.math.BigDecimal(Objects.toString(body.getOrDefault("price", defaultPrice)));
    } catch (NumberFormatException ex) {
      throw error("MSG-58", "Giá kỳ hợp đồng không hợp lệ", HttpStatus.BAD_REQUEST);
    }
    if (price.signum() < 0)
      throw error("MSG-58", "Giá kỳ hợp đồng không được âm", HttpStatus.BAD_REQUEST);
    OffsetDateTime subNow = OffsetDateTime.now();
    Long id = masterQuery.save(TenantSubscription.builder()
        .tenantId(tenantId).packageId(packageId).startDate(start).endDate(end).price(price)
        .replacesSubscriptionId(replacedId)
        .status(changePackage || start.isAfter(today) ? "PENDING" : "ACTIVE")
        .note(Objects.toString(body.get("note"), null))
        .createdAt(subNow).updatedAt(subNow).build()).getId();
    platformAudit(actor, "TENANT_UPDATE", id, tenantId, Map.of(
        "kind", "subscription",
        "kindValue", Objects.toString(kind, ""),
        "packageId", packageId,
        "startDate", start.toString(),
        "endDate", end.toString(),
        "price", price.toString()));
    return subscriptionApiItem(masterQuery.row(MasterJpaQueryText.Q_1401, id));
  }

  /** FE PackageFit contract: { fits, exceeded: [{ limit, used, newLimit }] } (EP-03-22). */
  public Map<String, Object> packageFit(long actor, long tenantId, long packageId) {
    Map<String, Object> usage = tenantUsageQuotas(actor, tenantId), pkg = packageById(packageId);
    List<Map<String, Object>> exceeded = new ArrayList<>();
    boolean fits = true;
    for (String key : List.of("maxUsers", "maxDepartments", "storageLimitGb",
        "maxFormTemplates", "maxTicketsPerMonth", "maxAiCallsPerMonth", "maxKnowledgeChunks")) {
      Object newLimit = pkg.get(key);
      Object used = usage.get(key);
      if (newLimit == null || used == null) continue;
      boolean ok = ((Number) used).longValue() <= ((Number) newLimit).longValue();
      if (!ok) {
        fits = false;
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("limit", key);
        item.put("used", used);
        item.put("newLimit", newLimit);
        exceeded.add(item);
      }
    }
    Map<String, Object> result = new LinkedHashMap<>();
    result.put("fits", fits);
    result.put("exceeded", exceeded);
    return result;
  }

  /** Quotas { maxUsers: used, … } inside the tenant schema, for package-fit checks. */
  private Map<String, Object> tenantUsageQuotas(long actor, long tenantId) {
    Map<String, Object> tenant = tenantDetail(actor, tenantId);
    Map<String, Object> quotas = new LinkedHashMap<>();
    if (!tenantSchemaExists(Objects.toString(tenant.get("code")))) return quotas;
    String previous = TenantContext.current();
    try {
      TenantContext.set(Objects.toString(tenant.get("code")));
      quotas.put("maxUsers", tenantQuery.count(OrgQueryText.Q_24));
      quotas.put("maxDepartments", tenantQuery.count(OrgQueryText.Q_25));
      quotas.put("storageLimitGb", tenantTableExists("knowledge_files")
          ? safeDivideByGb(tenantQuery.scalar(OrgQueryText.Q_42, Number.class))
          : 0.0);
      quotas.put("maxFormTemplates", tenantQuery.count(OrgQueryText.Q_41));
      java.time.ZoneId zone = java.time.ZoneId.of("Asia/Ho_Chi_Minh");
      java.time.YearMonth currentMonth = java.time.YearMonth.now(zone);
      quotas.put("maxTicketsPerMonth", tenantQuery.count(
          OrgQueryText.Q_43,
          java.time.OffsetDateTime.ofInstant(
              currentMonth.atDay(1).atStartOfDay(zone).toInstant(), zone),
          java.time.OffsetDateTime.ofInstant(
              currentMonth.plusMonths(1).atDay(1).atStartOfDay(zone).toInstant(), zone)));
    } finally {
      if (previous == null) TenantContext.clear(); else TenantContext.set(previous);
    }
    return quotas;
  }

  public Map<String, Object> packageSuggestion(long actor, long tenantId) {
    Map<String, Object> usage = tenantUsage(actor, tenantId);
    List<Map<String, Object>> packages =
        masterQuery.rows(MasterJpaQueryText.Q_1538);
    for (Map<String, Object> pkg : packages) {
      boolean fits = true;
      for (String[] p :
          new String[][] {
            {"users", "max_users"},
            {"departments", "max_departments"},
            {"forms", "max_form_templates"},
            {"tickets", "max_tickets_per_month"}
          }) {
        Object limit = pkg.get(p[1]);
        if (limit != null
            && ((Number) usage.get(p[0])).longValue() > ((Number) limit).longValue()) {
          fits = false;
          break;
        }
      }
      if (fits) return Map.of("suggestedPackage", pkg, "usage", usage);
    }
    return Map.of("suggestedPackage", null, "usage", usage);
  }

  public PageResult<Map<String, Object>> invoices(long actor, int page, int size, Map<String, String> filters) {
    requireSystemAdmin(actor);
    if (page < 0 || size < 1 || size > 100)
      throw error("MSG-58", "Tham số phân trang không hợp lệ", HttpStatus.BAD_REQUEST);
    String statuses = filters.get("status"), tenantId = filters.get("tenantId"), q = filters.get("q");
    String from = filters.get("from"), to = filters.get("to");
    try {
      if (statuses != null) for (String status : statuses.split(","))
        if (!Set.of("PENDING", "PROCESSING", "PAID", "FAILED", "CANCELLED", "OVERDUE").contains(status)) throw new IllegalArgumentException();
      if (tenantId != null && Long.parseLong(tenantId) < 1) throw new IllegalArgumentException();
      if (from != null) LocalDate.parse(from);
      if (to != null) LocalDate.parse(to);
      if (from != null && to != null && LocalDate.parse(to).isBefore(LocalDate.parse(from))) throw new IllegalArgumentException();
    } catch (Exception ex) {
      throw error("MSG-58", "Bộ lọc hoá đơn không hợp lệ", HttpStatus.BAD_REQUEST);
    }
    String like = q == null || q.isBlank() ? null : "%" + q + "%";
    List<String> statusList = statuses == null ? List.of() : Arrays.stream(statuses.split(",")).toList();
    boolean overdueStatus = statusList.size() == 1 && "OVERDUE".equals(statusList.getFirst());
    boolean overdueOnly = filters.containsKey("overdueOnly") && Boolean.parseBoolean(filters.get("overdueOnly"));
    // Cờ boolean + list/ngày dummy thay cho `?::type is null` của SQL cũ (Hibernate/PG không resolve
    // kiểu null khi so sánh với scalar subquery). status=OVERDUE được gom vào cùng cờ quá hạn.
    Object[] args = {
        !statusList.isEmpty() && !overdueStatus,
        statusList.isEmpty() ? List.of("") : statusList,
        overdueStatus || overdueOnly,
        tenantId != null,
        tenantId == null ? 0L : Long.parseLong(tenantId),
        from != null,
        from == null ? LocalDate.of(2000, 1, 1) : LocalDate.parse(from),
        to != null,
        to == null ? LocalDate.of(2999, 12, 31) : LocalDate.parse(to),
        like != null,
        like == null ? "" : like,
        like == null ? "" : like,
        like == null ? "" : like
    };
    List<Map<String, Object>> rawRows = masterQuery.rows(MasterJpaQueryText.Q_56, append(args, size, page * size));
    List<Map<String, Object>> rows = new ArrayList<>();
    for (Map<String, Object> raw : rawRows) {
      Map<String, Object> period = new LinkedHashMap<>();
      period.put("subscriptionId", raw.get("subscription_id"));
      period.put("startDate", apiDate(raw.get("start_date")));
      period.put("endDate", apiDate(raw.get("end_date")));
      period.put("packageName", raw.get("package_name"));
      Map<String, Object> tenant = new LinkedHashMap<>();
      tenant.put("id", raw.get("tenant_id"));
      tenant.put("tenantCode", raw.get("tenant_code"));
      tenant.put("tenantName", raw.get("display_name"));
      Map<String, Object> item = new LinkedHashMap<>();
      item.put("id", raw.get("id"));
      item.put("invoiceNo", raw.get("invoice_number"));
      item.put("amount", raw.get("amount"));
      item.put("issueDate", apiDate(raw.get("created_at")));
      item.put("dueDate", apiDate(raw.get("due_date")));
      item.put("status", raw.get("status"));
      item.put("paidAt", raw.get("paid_at"));
      item.put("retryAt", invoiceRetryAt(raw.get("status"), raw.get("id")));
      item.put("period", period);
      item.put("tenant", tenant);
      rows.add(item);
    }
    Long total = masterQuery.scalar(MasterJpaQueryText.Q_61, Long.class, args);
    Map<String, Object> summary = masterQuery.row(MasterJpaQueryText.Q_62, args);
    return PageResult.of(
        rows,
        PageMeta.builder()
            .page(page)
            .size(size)
            .totalElements(total == null ? 0 : total)
            .totalPages((int) Math.ceil((total == null ? 0 : total) / (double) size))
            .summary(Map.of(
                "paidAmount", summary.get("paid_amount"),
                "unpaidAmount", summary.get("unpaid_amount"),
                "overdueCount", summary.get("overdue_count"),
                "failedCount", summary.get("failed_count")))
            .build());
  }

  @Transactional
  public Map<String, Object> createInvoice(long actor, Map<String, Object> body) {
    requireSystemAdmin(actor);
    long subscriptionId = Long.parseLong(Objects.toString(body.get("subscriptionId")));
    Map<String, Object> sub =
        masterQuery.row(MasterJpaQueryText.Q_1569, subscriptionId);
    long tenantId = ((Number) sub.get("tenant_id")).longValue();
    tenantDetail(actor, tenantId);
    java.time.LocalDate issueDate = body.get("issueDate") == null
        ? java.time.LocalDate.now() : java.time.LocalDate.parse(body.get("issueDate").toString());
    java.time.LocalDate dueDate = body.get("dueDate") == null
        ? issueDate.plusDays(15) : java.time.LocalDate.parse(body.get("dueDate").toString());
    java.math.BigDecimal amount = body.get("amount") == null
        ? new java.math.BigDecimal(sub.get("price").toString())
        : new java.math.BigDecimal(body.get("amount").toString());
    String number =
        "INV-"
            + issueDate.toString().replace("-", "")
            + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT);
    java.time.OffsetDateTime invoiceNow = java.time.OffsetDateTime.now();
    // BE-81: invoice row, audit row, signed link and the queued mail must commit together —
    // a signing/mail failure must not leave a paid-looking invoice behind.
    return masterQuery.inWriteTransaction(
        em -> {
          Invoice invoice = Invoice.builder()
              .tenantId(tenantId).subscriptionId(subscriptionId).invoiceNumber(number).amount(amount)
              .currency("VND").status("PENDING").dueDate(dueDate)
              .createdAt(issueDate.atStartOfDay(java.time.ZoneId.systemDefault()).toOffsetDateTime())
              .updatedAt(invoiceNow).build();
          em.persist(invoice);
          em.flush();
          Long id = invoice.getId();
          platformAudit(actor, "INVOICE_CREATE", id, Map.of("invoiceNo", number, "tenantId", tenantId));
          Map<String, Object> mail = sendInvoiceMail(tenantId, number, amount, dueDate.toString());
          return Map.of(
              "id", id,
              "invoiceNo", number,
              "status", "PENDING",
              "mailSent", mail.get("mailSent"),
              "mailTo", mail.get("mailTo"));
        });
  }

  /** Xếp thư hoá đơn MAIL-08 vào hàng đợi cho quản trị doanh nghiệp; trả `{mailSent, mailTo}` (BE-26). */
  private Map<String, Object> sendInvoiceMail(long tenantId, String invoiceNo, Object amount, String dueDate) {
    Map<String, Object> tenant = masterQuery.row(MasterJpaQueryText.Q_1597, tenantId);
    String mailTo = Objects.toString(tenant.get("admin_email"), "");
    String code = Objects.toString(tenant.get("code"), "");
    String paymentUrl = signedPaymentPageUrl(invoiceNo);
    boolean mailSent = credentialMailOutbox.enqueueInvoiceMail(
        mailTo,
        Objects.toString(tenant.get("display_name"), code),
        invoiceNo,
        Objects.toString(amount, ""),
        Objects.toString(dueDate, ""),
        paymentUrl);
    return Map.of("mailSent", mailSent, "mailTo", mailTo);
  }

  /** Gửi lại thư hoá đơn (EP-03-28): xếp MAIL-08 vào hàng đợi, trả địa chỉ nhận. */
  public Map<String, Object> resendInvoiceMail(long actor, long id) {
    requireSystemAdmin(actor);
    Map<String, Object> invoice = invoice(actor, id);
    long tenantId = invoiceTenantId(invoice);
    if (tenantId <= 0)
      throw error("MSG-32", "Không tìm thấy doanh nghiệp của hoá đơn", HttpStatus.NOT_FOUND);
    return sendInvoiceMail(
        tenantId,
        Objects.toString(invoice.get("invoiceNo"), ""),
        invoice.get("amount"),
        Objects.toString(invoice.get("dueDate"), ""));
  }

  /** BE-121: mốc thanh toán lại cho hoá đơn đang xử lý; null ở trạng thái khác hoặc chưa có lần thử. */
  private OffsetDateTime invoiceRetryAt(Object status, Object invoiceId) {
    if (!"PROCESSING".equals(Objects.toString(status, null)) || !(invoiceId instanceof Number n))
      return null;
    return orgMaster.retryAt(n.longValue());
  }

  private long invoiceTenantId(Map<String, Object> invoice) {
    Object tenant = invoice.get("tenant");
    if (tenant instanceof Map<?, ?> map && map.get("id") instanceof Number number) return number.longValue();
    return 0L;
  }

  public Map<String, Object> invoice(long actor, long id) {
    requireSystemAdmin(actor);
    List<Map<String, Object>> rows =
        masterQuery.rows(MasterJpaQueryText.Q_1720, id);
    if (rows.isEmpty()) throw error("MSG-32", "Không tìm thấy hoá đơn", HttpStatus.NOT_FOUND);
    Map<String, Object> raw = rows.getFirst();
    Map<String, Object> period = new LinkedHashMap<>();
    period.put("subscriptionId", raw.get("subscription_id"));
    period.put("startDate", apiDate(raw.get("start_date")));
    period.put("endDate", apiDate(raw.get("end_date")));
    period.put("packageName", raw.get("package_name"));
    Map<String, Object> tenant = new LinkedHashMap<>();
    tenant.put("id", raw.get("tenant_id"));
    tenant.put("tenantCode", raw.get("tenant_code"));
    tenant.put("tenantName", raw.get("display_name"));
    List<Map<String, Object>> transactions = new ArrayList<>();
    for (Map<String, Object> txn : masterQuery.rows(MasterJpaQueryText.Q_1733, id)) {
      Map<String, Object> item = new LinkedHashMap<>();
      item.put("txnRef", txn.get("txn_ref"));
      item.put("gatewayTxnNo", txn.get("gateway_txn_no"));
      item.put("amount", txn.get("amount"));
      item.put("bankCode", txn.get("bank_code"));
      item.put("responseCode", txn.get("response_code"));
      item.put("status", txn.get("status"));
      item.put("payDate", txn.get("pay_date"));
      item.put("createdAt", txn.get("created_at"));
      item.put("rawResponse", txn.get("raw_response"));
      transactions.add(item);
    }
    Map<String, Object> result = new LinkedHashMap<>();
    result.put("id", raw.get("id"));
    result.put("invoiceNo", raw.get("invoice_number"));
    result.put("amount", raw.get("amount"));
    result.put("issueDate", apiDate(raw.get("created_at")));
    result.put("dueDate", apiDate(raw.get("due_date")));
    result.put("status", raw.get("status"));
    result.put("paidAt", raw.get("paid_at"));
    result.put("retryAt", invoiceRetryAt(raw.get("status"), raw.get("id")));
    result.put("period", period);
    result.put("tenant", tenant);
    result.put("taxCode", null);
    result.put("transactions", transactions);
    return result;
  }

  @Transactional("masterTransactionManager")
  public Map<String, Object> invoiceStatus(long actor, long id, String status) {
    requireSystemAdmin(actor);
    if (!Set.of("PAID", "CANCELLED").contains(status))
      throw error("MSG-58", "Trạng thái hoá đơn không hợp lệ", HttpStatus.BAD_REQUEST);
    Map<String, Object> invoice =
        masterQuery.row(MasterJpaQueryText.Q_1681, id);
    Long tenantId = invoice.get("tenant_id") instanceof Number n ? n.longValue() : null;
    String currentStatus = Objects.toString(invoice.get("status"), "");
    boolean paid = "PAID".equals(status);
    // BE-116: Huỷ chỉ nhận PROCESSING khi đã quá 900 giây kể từ lần thử cuối (hoặc chưa có).
    boolean staleProcessing =
        "PROCESSING".equals(currentStatus) && orgMaster.processingTimedOut(id);
    // BE-128: Đánh dấu đã thu nhận PROCESSING bất kể mốc 900 giây — quản trị nền tảng đối soát
    // với cổng rồi ghi sổ, có ghi chú bắt buộc.
    boolean processable =
        Set.of("PENDING", "FAILED").contains(currentStatus)
            || (paid && "PROCESSING".equals(currentStatus))
            || staleProcessing;
    if (!processable)
      throw error("MSG-34", "Chỉ hoá đơn chờ thanh toán hoặc thanh toán lỗi được cập nhật", HttpStatus.CONFLICT);
    int updated = masterQuery.execute(
        MasterJpaQueryText.Q_1669, status, status, id,
        java.time.OffsetDateTime.now().minusSeconds(900), paid);
    if (updated == 0)
      throw error("MSG-34", "Hoá đơn đã được cập nhật ở nơi khác; hãy tải lại", HttpStatus.CONFLICT);
    if (paid) applyPaidSubscription(id);
    // Nhật ký nền tảng cho lập / huỷ / đánh dấu đã thu hoá đơn (BE-10).
    platformAudit(
        actor,
        "CANCELLED".equals(status) ? "INVOICE_CANCEL" : "PAYMENT_RECONCILE",
        id,
        tenantId,
        Map.of("invoiceStatus", status));
    return invoice(actor, id);
  }

  @Transactional("masterTransactionManager")
  public Map<String, Object> markInvoicePaid(long actor, long id, String note) {
    if (note == null || note.trim().length() < 5 || note.trim().length() > 500)
      throw error("MSG-58", "Ghi chú đối soát phải có từ 5 đến 500 ký tự", HttpStatus.BAD_REQUEST);
    Map<String, Object> detail = invoiceStatus(actor, id, "PAID");
    Map<?, ?> period = (Map<?, ?>) detail.get("period");
    Map<String, Object> result = new LinkedHashMap<>();
    result.put("paidAt", detail.get("paidAt"));
    LocalDate expireDate = orgMaster.tenantExpiry(invoiceTenantId(detail));
    result.put("newExpireDate", expireDate == null ? period.get("endDate") : expireDate.toString());
    result.put("gatewayCheck", "SKIPPED");
    return result;
  }

  public Map<String, Object> deleteTenantData(long actor, long id, Map<String, Object> request) {
    Map<String, Object> tenant = tenantDetail(actor, id);
    if (!"DELETED".equals(tenant.get("status")))
      throw error(
          "MSG-58", "Tenant phải ở trạng thái DELETED trước khi xoá dữ liệu", HttpStatus.CONFLICT);
    Object terminatedValue = tenant.get("terminated_at");
    java.time.Instant terminatedAt = terminatedValue instanceof java.time.OffsetDateTime value
        ? value.toInstant()
        : terminatedValue instanceof java.sql.Timestamp value ? value.toInstant() : null;
    if (terminatedAt == null || terminatedAt.isAfter(java.time.Instant.now().minus(java.time.Duration.ofDays(90))))
      throw error("MSG-65", "Chỉ được xoá dữ liệu sau 90 ngày kể từ khi chấm dứt tenant",
          HttpStatus.UNPROCESSABLE_ENTITY);
    if (!Objects.equals(Objects.toString(tenant.get("code")),
        Objects.toString(request == null ? null : request.get("confirmCode"), "")))
      throw error("MSG-58", "Mã tenant xác nhận không khớp", HttpStatus.BAD_REQUEST);
    String code = Objects.toString(tenant.get("code"));
    if (databasePerTenant) {
      if (tenantClusterEnabled) {
        tenantClusterProvisioner.delete(code);
      } else {
        dropTenantDatabase(code, Objects.toString(tenant.get("db_name"), "tenant_" + code));
      }
      masterQuery.execute(MasterJpaQueryText.Q_1716, id);
      platformAudit(actor, "DATA_DELETE", id, id, Map.of("kind", "database", "database", "tenant_" + code));
      return Map.of("tenantId", id, "database", "tenant_" + code, "deleted", true);
    }
    String schema = "tenant_" + code;
    infrastructure.dropSchema(code);
    platformAudit(actor, "DATA_DELETE", id, id, Map.of("kind", "schema", "schema", schema));
    return Map.of("tenantId", id, "schema", schema, "deleted", true);
  }

  public Map<String, Object> backup(long actor, long tenantId) {
    Map<String, Object> tenant = tenantDetail(actor, tenantId);
    String code = Objects.toString(tenant.get("code"));
    String schema = databasePerTenant ? "public" : "tenant_" + code;
    String schemaVersion = normalizeBackupVersion(tenantSchemaVersion(code));
    byte[] json;
    String previous = TenantContext.current();
    try {
      if (databasePerTenant) TenantContext.set(code);
      json = snapshotRead.execute(status ->
          snapshotJson(code, schema, schemaVersion, infrastructure.baseTables(schema, true)));
    } catch (BusinessException ex) {
      throw ex;
    } catch (RuntimeException ex) {
      throw error("MSG-51", "Không tạo được bản sao lưu", HttpStatus.SERVICE_UNAVAILABLE);
    } finally {
      restoreTenantContext(previous);
    }
    return saveBackup(actor, tenantId, schemaVersion, "MANUAL", json);
  }

  private byte[] snapshotJson(String code, String schema, String version, List<String> tables) {
    if (tables.isEmpty())
      throw error("MSG-51", "Cơ sở dữ liệu tenant chưa sẵn sàng sao lưu", HttpStatus.SERVICE_UNAVAILABLE);
    boolean postgres = infrastructure.isPostgres();
    Map<String, Object> rows = new LinkedHashMap<>();
    for (String table : tables)
      rows.put(table, postgres
          ? objectMapper.readTree(infrastructure.snapshotTableJson(schema, table))
          : infrastructure.tableRows(schema, table));
    return objectMapper.writeValueAsBytes(Map.of(
        "tenantCode", code,
        "schemaVersion", version == null ? "unknown" : version,
        "backedUpAt", Instant.now().toString(),
        "postgresSnapshot", postgres,
        "tables", rows));
  }

  private Map<String, Object> saveBackup(
      long actor, long tenantId, String schemaVersion, String backupType, byte[] json) {
    try {
      byte[] content = zipSnapshot(json);
      String filename = "tenant-" + tenantId + "-" + UUID.randomUUID() + ".zip";
      String checksum = sha256Hex(content);
      java.time.OffsetDateTime backupNow = java.time.OffsetDateTime.now();
      Long id = masterQuery.save(TenantBackup.builder()
          .tenantId(tenantId).status("SUCCESS").backupType(backupType)
          .fileKey(filename).fileName(filename).fileSizeBytes((long) content.length)
          .checksumSha256(checksum).fileContent(content).completedAt(backupNow)
          .createdByAdminId(actor).schemaVersion(schemaVersion).createdAt(backupNow).build()).getId();
      platformAudit(actor, "BACKUP", id, tenantId, Map.of("fileName", filename, "fileSizeBytes", content.length));
      // Kiểu `BackupRow` của FE (BE-06): camelCase, có startedAt và createdBy.
      Map<String, Object> result = new LinkedHashMap<>();
      result.put("id", id);
      result.put("backupType", backupType);
      result.put("status", "SUCCESS");
      result.put("fileName", filename);
      result.put("fileSizeBytes", (long) content.length);
      result.put("schemaVersion", schemaVersion);
      result.put("startedAt", java.time.Instant.now().toString());
      Map<String, Object> createdBy = new LinkedHashMap<>();
      createdBy.put("id", actor);
      createdBy.put("fullName", Objects.toString(orgMaster.systemAdminFullName(actor), "System Admin"));
      result.put("createdBy", createdBy);
      return result;
    } catch (BusinessException ex) {
      // BE-06: preserve explicit validation/authorization errors instead of masking them as 503.
      throw ex;
    } catch (Exception ex) {
      throw error("MSG-51", "Không tạo được bản sao lưu", HttpStatus.SERVICE_UNAVAILABLE);
    }
  }

  public byte[] backupFile(long actor, long backupId) {
    requireSystemAdmin(actor);
    byte[] content = orgMaster.backupFile(backupId);
    if (content == null)
      throw error("MSG-56", "Tệp sao lưu không còn tồn tại", HttpStatus.UNPROCESSABLE_ENTITY);
    return content;
  }

  public Map<String, Object> inspectRestore(long actor, long tenantId, MultipartFile file) {
    requireSystemAdmin(actor);
    Map<String, Object> tenant = tenantDetail(actor, tenantId);
    if (file == null || file.isEmpty() || file.getSize() > 2L * 1024 * 1024 * 1024)
      throw error("MSG-54", "Tệp sao lưu rỗng hoặc vượt 2 GB", HttpStatus.BAD_REQUEST);
    String source = Objects.toString(tenant.get("code"));
    byte[] bytes;
    Map<?, ?> snapshot;
    try {
      bytes = file.getBytes();
      snapshot = readBackupSnapshot(bytes, source);
    } catch (IOException | tools.jackson.core.JacksonException ex) {
      throw error("MSG-54", "Tệp sao lưu sai định dạng", HttpStatus.BAD_REQUEST);
    }
    Map<?, ?> tables = (Map<?, ?>) snapshot.get("tables");
    Map<String, Object> current = tenantDataSummary(source, true);
    String checksum = sha256Hex(bytes);
    UUID id = UUID.randomUUID();
    masterQuery.execute(MasterJpaQueryText.Q_1814, id, tenantId, bytes, source, checksum);
    Map<String, Object> result = new LinkedHashMap<>();
    result.put("uploadId", id.toString());
    result.put("tenantCodeInFile", source);
    result.put("backedUpAt", snapshot.get("backedUpAt"));
    result.put("schemaVersion", normalizeBackupVersion(snapshot.get("schemaVersion")));
    result.put("checksumSha256", checksum);
    result.put("matchesTarget", true);
    result.put("fileSummary", Map.of(
        "users", snapshotRowCount(tables, "users"),
        "tickets", snapshotRowCount(tables, "tickets"),
        "documents", snapshotRowCount(tables, "knowledge_documents")));
    result.put("currentSummary", Map.of(
        "users", current.get("userCount"),
        "tickets", current.get("ticketCount"),
        "documents", current.get("documentCount")));
    return result;
  }

  private static String normalizeBackupVersion(Object version) {
    return version == null ? null : version.toString().replaceFirst("^[vV](?=\\d)", "");
  }

  private static int snapshotRowCount(Map<?, ?> tables, String table) {
    return tables.entrySet().stream()
        .filter(entry -> table.equalsIgnoreCase(entry.getKey().toString()))
        .mapToInt(entry -> ((Collection<?>) entry.getValue()).size())
        .sum();
  }

  private Map<?, ?> readBackupSnapshot(byte[] content, String expectedCode) throws IOException {
    Map<?, ?> snapshot = objectMapper.readValue(unwrapBackup(content), Map.class);
    if (snapshot == null || !(snapshot.get("tables") instanceof Map<?, ?> tables) || tables.isEmpty())
      throw error("MSG-54", "Tệp sao lưu không chứa dữ liệu tenant hợp lệ", HttpStatus.BAD_REQUEST);
    if (!expectedCode.equals(snapshot.get("tenantCode")))
      throw error("MSG-55", "Mã tenant trong tệp không khớp", HttpStatus.UNPROCESSABLE_ENTITY);
    for (Map.Entry<?, ?> entry : tables.entrySet()) {
      if (!(entry.getKey() instanceof String) || !(entry.getValue() instanceof Collection<?> rows)
          || rows.stream().anyMatch(row -> !(row instanceof Map<?, ?>)))
        throw error("MSG-54", "Cấu trúc bảng trong bản sao lưu không hợp lệ", HttpStatus.BAD_REQUEST);
    }
    return snapshot;
  }

  public Map<String, Object> restoreUpload(
      long actor, long tenantId, String uploadId, String confirmCode, boolean acknowledged) {
    Map<String, Object> tenant = tenantDetail(actor, tenantId);
    requireRestoreConfirmation(tenant, confirmCode, acknowledged);
    UUID id;
    List<Map<String, Object>> uploads;
    try {
      id = UUID.fromString(uploadId);
      uploads = masterQuery.rows(MasterJpaQueryText.Q_1881, id, tenantId);
    } catch (IllegalArgumentException | NullPointerException ex) {
      throw error("MSG-55", "Tệp phục hồi không tồn tại hoặc đã hết hạn", HttpStatus.UNPROCESSABLE_ENTITY);
    }
    if (uploads.isEmpty())
      throw error("MSG-55", "Tệp phục hồi không tồn tại hoặc đã hết hạn", HttpStatus.UNPROCESSABLE_ENTITY);
    Map<String, Object> upload = uploads.getFirst();
    restoreSnapshot(actor, tenantId, confirmCode, upload);
    masterQuery.execute(MasterJpaQueryText.Q_1859, id);
    platformAudit(actor, "RESTORE", tenantId, tenantId, Map.of("source", "UPLOAD"));
    return Map.of("tenantId", tenantId, "status", "RESTORED");
  }

  public Map<String, Object> restoreBackup(
      long actor, long tenantId, long backupId, String confirmCode, boolean acknowledged) {
    Map<String, Object> tenant = tenantDetail(actor, tenantId);
    requireRestoreConfirmation(tenant, confirmCode, acknowledged);
    List<Map<String, Object>> backups = masterQuery.rows(MasterJpaQueryText.Q_1912, backupId, tenantId);
    if (backups.isEmpty())
      throw error("MSG-55", "Bản sao lưu không tồn tại hoặc chưa hoàn tất", HttpStatus.UNPROCESSABLE_ENTITY);
    restoreSnapshot(actor, tenantId, confirmCode, backups.getFirst());
    platformAudit(actor, "RESTORE", backupId, tenantId, Map.of("source", "BACKUP", "backupId", backupId));
    return Map.of("tenantId", tenantId, "status", "RESTORED");
  }

  private void requireRestoreConfirmation(Map<String, Object> tenant, String confirmCode, boolean acknowledged) {
    if (!Objects.equals(confirmCode, tenant.get("code")) || !acknowledged)
      throw error("MSG-58", "Cần xác nhận tenantCode và acknowledgeBackedUp", HttpStatus.BAD_REQUEST);
  }

  private void restoreSnapshot(long actor, long tenantId, String code, Map<String, Object> record) {
    byte[] content = (byte[]) record.get("file_content");
    if (content == null || content.length == 0)
      throw error("MSG-56", "Nội dung bản sao lưu không còn", HttpStatus.UNPROCESSABLE_ENTITY);
    String checksum = Objects.toString(record.get("checksum_sha256"), "");
    if (!MessageDigest.isEqual(sha256Hex(content).getBytes(StandardCharsets.UTF_8),
        checksum.getBytes(StandardCharsets.UTF_8)))
      throw error("MSG-55", "Checksum tệp phục hồi không khớp", HttpStatus.UNPROCESSABLE_ENTITY);
    Map<?, ?> snapshot;
    try {
      snapshot = readBackupSnapshot(content, code);
    } catch (IOException | tools.jackson.core.JacksonException ex) {
      throw error("MSG-54", "Tệp sao lưu sai định dạng", HttpStatus.BAD_REQUEST);
    }
    Map<?, ?> tables = (Map<?, ?>) snapshot.get("tables");
    Set<String> names = new HashSet<>();
    tables.keySet().forEach(name -> names.add(name.toString().toLowerCase(Locale.ROOT)));
    if (!names.containsAll(Set.of("users", "departments", "roles", "tickets", "form_templates", "workflows")))
      throw error("MSG-55", "Bản sao lưu thiếu bảng dữ liệu chính của tenant", HttpStatus.UNPROCESSABLE_ENTITY);
    applySnapshot(actor, tenantId, code, tables, Boolean.TRUE.equals(snapshot.get("postgresSnapshot")));
  }

  private void applySnapshot(long actor, long tenantId, String code, Map<?, ?> data, boolean postgresSnapshot) {
    String version = normalizeBackupVersion(tenantSchemaVersion(code));
    try {
      String schema = databasePerTenant ? "public" : "tenant_" + code;
      String previous = TenantContext.current();
      try {
        if (databasePerTenant) TenantContext.set(code);
        requiresNew.executeWithoutResult(
            status -> {
              List<String> tables = infrastructure.baseTables(schema, false);
              Set<String> existingTables = new HashSet<>(tables);
              Map<?, ?> restorableData = data.entrySet().stream()
                  .filter(entry -> !"rag_schema_version".equals(entry.getKey()))
                  .collect(java.util.stream.Collectors.toMap(
                      Map.Entry::getKey, Map.Entry::getValue, (left, right) -> left, LinkedHashMap::new));
              if (restorableData.isEmpty())
                throw error("MSG-55", "Bản sao lưu không chứa bảng dữ liệu tenant", HttpStatus.UNPROCESSABLE_ENTITY);
              for (Object table : restorableData.keySet())
                if (!existingTables.contains(table))
                  throw error(
                      "MSG-55",
                      "Bản sao lưu chứa bảng không tồn tại trong tenant",
                      HttpStatus.UNPROCESSABLE_ENTITY);
              boolean postgres = infrastructure.isPostgres();
              if (postgres) infrastructure.lockSnapshotTables(schema, tables);
              // Ghi bản cứu hộ ở master trước khi thay dữ liệu. Khóa DB tenant giữ nguyên
              // dữ liệu vừa sao cho tới khi giao dịch phục hồi commit hoặc rollback.
              saveBackup(actor, tenantId, version, "PRE_RESTORE", snapshotJson(code, schema, version, tables));
              if (postgres) {
                infrastructure.restorePostgresSnapshot(schema, tables, restorableData, objectMapper, postgresSnapshot);
                return;
              }
              infrastructure.truncateTables(schema, tables);
              for (Map.Entry<?, ?> entry : restorableData.entrySet()) {
                for (Object raw : (Collection<?>) entry.getValue()) {
                  Map<?, ?> row = (Map<?, ?>) raw;
                  List<String> columns = row.keySet().stream().map(Object::toString).toList();
                  infrastructure.insertRow(schema, entry.getKey().toString(), columns,
                      columns.stream().map(row::get).toArray());
                }
              }
            });
      } finally {
        restoreTenantContext(previous);
      }
    } catch (BusinessException ex) {
      throw ex;
    } catch (Exception ex) {
      log.error("Không thể phục hồi vùng dữ liệu tenantId={}", tenantId, ex);
      throw error("MSG-51", "Không thể phục hồi vùng dữ liệu", HttpStatus.SERVICE_UNAVAILABLE);
    }
  }

  public PageResult<Map<String, Object>> usages(long actor, int page, int size, Map<String, String> filters) {
    requireSystemAdmin(actor);
    if (page < 0 || size < 1 || size > 100)
      throw error("MSG-58", "Tham số phân trang không hợp lệ", HttpStatus.BAD_REQUEST);
    String q = filters.get("q");
    String month = filters.get("month");
    // BE-18: lọc packageId/status như tenants() thay vì bỏ qua hai tham số này.
    String statuses = filters.get("status"), packageIds = filters.get("packageId");
    validateTenantListFilters(statuses, packageIds, filters);
    if (statuses != null) statuses = statuses.replace("TERMINATED", "DELETED");
    List<String> statusList = statuses == null ? null : java.util.Arrays.asList(statuses.split(","));
    List<Long> packageIdList = packageIds == null ? null
        : java.util.Arrays.stream(packageIds.split(",")).map(Long::parseLong).toList();
    try { if (month != null) YearMonth.parse(month); }
    catch (Exception ex) { throw error("MSG-58", "month phải có định dạng yyyy-MM", HttpStatus.BAD_REQUEST); }
    List<Map<String, Object>> rows = new ArrayList<>();
    for (Map<String, Object> t :
        masterQuery.rows(MasterJpaQueryText.Q_2121, q == null || q.isBlank() ? null : "%" + q + "%", q == null || q.isBlank() ? null : "%" + q + "%", q == null || q.isBlank() ? null : "%" + q + "%")) {
      if (statusList != null && !statusList.contains(Objects.toString(t.get("status"), ""))) continue;
      Map<String, Object> u = tenantUsage(actor, ((Number) t.get("id")).longValue());
      Map<String, Object> packageRow = masterQuery.row(MasterJpaQueryText.Q_2016, ((Number)t.get("id")).longValue());
      if (packageIdList != null && !packageIdList.contains(packageRow.get("id"))) continue;
      YearMonth usageMonth = month == null ? YearMonth.now(ZoneId.of("Asia/Ho_Chi_Minh")) : YearMonth.parse(month);
      List<Map<String, Object>> monthlyUsage = masterQuery.rows(MasterJpaQueryText.Q_2127, ((Number)t.get("id")).longValue(), usageMonth.atDay(1));
      long aiCalls = monthlyUsage.isEmpty() ? 0L : ((Number)monthlyUsage.getFirst().get("ai_call_count")).longValue();
      long knowledgeChunks = monthlyUsage.isEmpty() ? 0L : ((Number)monthlyUsage.getFirst().get("knowledge_chunk_count")).longValue();
      Map<String, Object> counts = new LinkedHashMap<>();
      counts.put("maxUsers", u.get("users"));
      counts.put("maxDepartments", u.get("departments"));
      counts.put("storageLimitGb", 0L);
      counts.put("maxFormTemplates", u.get("forms"));
      counts.put("maxTicketsPerMonth", u.get("tickets"));
      counts.put("maxAiCallsPerMonth", aiCalls);
      counts.put("maxKnowledgeChunks", knowledgeChunks);
      Map<String, Object> metrics = new LinkedHashMap<>();
      double maxPercent = 0;
      for (Map.Entry<String, Object> metric : counts.entrySet()) {
        String key = metric.getKey();
        String column = toSnakeCase(key);
        Number limitValue = (Number) packageRow.get(column);
        long used = ((Number)metric.getValue()).longValue();
        Double percent = limitValue == null || limitValue.longValue() == 0 ? null : used * 100.0 / limitValue.longValue();
        if (percent != null) maxPercent = Math.max(maxPercent, percent);
        Map<String, Object> metricValue = new LinkedHashMap<>();
        metricValue.put("limit", limitValue);
        metricValue.put("used", used);
        metricValue.put("percent", percent);
        metrics.put(key, metricValue);
      }
      Map<String, Object> row = new LinkedHashMap<>();
      row.put("tenantId", t.get("id"));
      row.put("tenantCode", t.get("code"));
      row.put("tenantName", t.get("display_name"));
      row.put("packageId", packageRow.get("id"));
      row.put("packageName", packageRow.get("package_name"));
      row.put("metrics", metrics);
      row.put("maxPercent", maxPercent);
      row.put("updatedAt", java.time.Instant.now().toString());
      rows.add(row);
    }
    long exceeded = rows.stream().filter(r -> ((Number)r.get("maxPercent")).doubleValue() > 100).count();
    long near = rows.stream().filter(r -> ((Number)r.get("maxPercent")).doubleValue() >= 90 && ((Number)r.get("maxPercent")).doubleValue() <= 100).count();
    int start = Math.min(page * size, rows.size());
    int end = Math.min(start + size, rows.size());
    return PageResult.of(rows.subList(start, end), PageMeta.builder().page(page).size(size).totalElements(rows.size()).totalPages((int)Math.ceil(rows.size()/(double)size)).summary(Map.of("exceededCount",exceeded,"nearCount",near,"periodHasData",!rows.isEmpty())).build());
  }

  private String toSnakeCase(String camelCase) {
    return camelCase.replaceAll("([a-z])([A-Z])", "$1_$2").toLowerCase(Locale.ROOT);
  }

  public Map<String, Object> schemaVersions(long actor) {
    requireSystemAdmin(actor);
    List<Map<String, Object>> rows = new ArrayList<>();
    for (Map<String, Object> t : masterQuery.rows(MasterJpaQueryText.Q_2178)) {
      long tenantId = ((Number) t.get("id")).longValue();
      String code = Objects.toString(t.get("code"));
      String version = tenantSchemaVersion("tenant_" + code);
      if (version != null) masterQuery.execute(MasterJpaQueryText.Q_2036, version, tenantId, version);
      List<Map<String, Object>> lastRuns = masterQuery.rows(MasterJpaQueryText.Q_2183, tenantId);
      Map<String, Object> row = new LinkedHashMap<>();
      row.put("tenantId", t.get("id")); row.put("tenantCode", t.get("code"));
      row.put("tenantName", t.get("display_name"));       row.put(
          "tenantStatus",
          "DELETED".equals(t.get("status")) ? "TERMINATED" : t.get("status"));
      row.put("schemaVersion", version); row.put("lastRun", lastRuns.isEmpty() ? null : lastRuns.getFirst());
      rows.add(row);
    }
    return Map.of("targetVersion", LATEST_TENANT_SCHEMA_VERSION, "tenants", rows);
  }

  @Transactional
  public Map<String, Object> startSchemaUpgrade(long actor, Object rawIds) {
    requireSystemAdmin(actor);
    if (!(rawIds instanceof Collection<?> values) || values.isEmpty() || values.size() > 200)
      throw error("MSG-58", "tenantIds phải là mảng từ 1 đến 200 phần tử", HttpStatus.BAD_REQUEST);
    LinkedHashSet<Long> tenantIds = new LinkedHashSet<>();
    for (Object value : values) {
      Long id = number(value);
      if (id == null || id < 1) throw error("MSG-58", "tenantIds chứa khoá không hợp lệ", HttpStatus.BAD_REQUEST);
      tenantIds.add(id);
    }
    String runCode = UUID.randomUUID().toString();
    for (Long tenantId : tenantIds) {
      List<Map<String, Object>> tenants = masterQuery.rows(MasterJpaQueryText.Q_2208, tenantId);
      if (tenants.isEmpty()) throw error("MSG-32", "Không tìm thấy doanh nghiệp", HttpStatus.NOT_FOUND);
      String code = Objects.toString(tenants.getFirst().get("code"));
      String fromVersion = tenantSchemaVersion("tenant_" + code);
      java.time.OffsetDateTime upgradeNow = java.time.OffsetDateTime.now();
      masterQuery.save(TenantSchemaUpgrade.builder()
          .runCode(UUID.fromString(runCode)).tenantId(tenantId).fromVersion(fromVersion)
          .targetVersion(LATEST_TENANT_SCHEMA_VERSION).status("RUNNING").triggeredByAdminId(actor)
          .startedAt(upgradeNow).createdAt(upgradeNow).updatedAt(upgradeNow).build());
    }
    TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
      @Override public void afterCommit() { schemaUpgradeWorker.run(runCode, actor); }
    });
    return Map.of("runCode", runCode);
  }

  public PageResult<Map<String, Object>> schemaUpgradeResults(long actor, int page, int size, Map<String, String> filters) {
    requireSystemAdmin(actor);
    if (page < 0 || size < 1 || size > 200)
      throw error("MSG-58", "Tham số phân trang không hợp lệ", HttpStatus.BAD_REQUEST);
    String runCode = filters.get("runCode"), status = filters.get("status");
    String tenantId = filters.get("tenantId");
    try {
      if (runCode != null && !UUID.fromString(runCode).toString().equalsIgnoreCase(runCode)) throw new IllegalArgumentException();
      if (tenantId != null && Long.parseLong(tenantId) < 1) throw new IllegalArgumentException();
      if (status != null && !Set.of("RUNNING", "SUCCESS", "FAILED").contains(status)) throw new IllegalArgumentException();
    } catch (Exception ex) { throw error("MSG-58", "Bộ lọc nâng cấp cấu trúc không hợp lệ", HttpStatus.BAD_REQUEST); }
    Object[] args = {
        runCode != null,
        runCode == null ? java.util.UUID.randomUUID() : java.util.UUID.fromString(runCode),
        tenantId != null,
        tenantId == null ? 0L : Long.parseLong(tenantId),
        status != null,
        status == null ? "" : status
    };
    List<Map<String, Object>> rows = masterQuery.rows(MasterJpaQueryText.Q_69, append(args, size, page * size));
    Long total = masterQuery.scalar(MasterJpaQueryText.Q_72, Long.class, args);
    long count = total == null ? 0 : total;
    return PageResult.of(rows, PageMeta.builder().page(page).size(size).totalElements(count)
        .totalPages((int) Math.ceil(count / (double) size)).sort("id,asc").build());
  }

  public PageResult<Map<String, Object>> backups(long actor, long tenantId, int page, int size) {
    tenantDetail(actor, tenantId);
    if (page < 0 || size < 1 || size > 100)
      throw error("MSG-58", "Tham số phân trang không hợp lệ", HttpStatus.BAD_REQUEST);
    List<Map<String, Object>> rows = masterQuery.rows(MasterJpaQueryText.Q_2249, tenantId, size, page * size);
    rows.forEach(row -> {
      if ("FULL".equals(row.get("backupType"))) row.put("backupType", "MANUAL");
      row.put("schemaVersion", normalizeBackupVersion(row.get("schemaVersion")));
      Object createdById = row.remove("createdById");
      Object createdByName = row.remove("createdByName");
      Map<String, Object> createdBy = null;
      if (createdById != null) {
        createdBy = new LinkedHashMap<>();
        createdBy.put("id", createdById);
        createdBy.put("fullName", createdByName);
      }
      row.put("createdBy", createdBy);
    });
    Long total = masterQuery.scalar(MasterJpaQueryText.Q_2167, Long.class, tenantId);
    long count = total == null ? 0 : total;
    return PageResult.of(
        rows,
        PageMeta.builder().page(page).size(size).totalElements(count)
            .totalPages((int) Math.ceil(count / (double) size)).build());
  }

  public List<Map<String, Object>> platformNotifications(long actor, int days) {
    requireSystemAdmin(actor);
    List<Map<String, Object>> alerts = new ArrayList<>();
    for (Map<String, Object> row : masterQuery.rows(MasterJpaQueryText.Q_2273, days)) {
      alerts.add(platformAlert(
          "PAYMENT_SUSPICIOUS",
          "Giao dịch thanh toán nghi vấn: " + row.get("invoice_number"),
          row.get("occurred_at"),
          "/invoices/" + row.get("invoice_id")));
    }
    for (Map<String, Object> row : masterQuery.rows(MasterJpaQueryText.Q_2280, days)) {
      alerts.add(platformAlert(
          "SECURITY_ALERT",
          "Cảnh báo bảo mật #" + row.get("id"),
          row.get("created_at"),
          "/audit-logs"));
    }
    for (Map<String, Object> row : masterQuery.rows(MasterJpaQueryText.Q_2287, days)) {
      alerts.add(platformAlert(
          "BACKUP_FAILED",
          "Sao lưu thất bại: " + row.get("code"),
          row.get("created_at"),
          "/backups?tenantId=" + row.get("tenant_id")));
    }
    for (Map<String, Object> request : orgMaster.newContactAlerts(days)) {
      alerts.add(platformAlert(
          "CONTACT_REQUEST_NEW",
          "Đăng ký tư vấn mới: " + request.get("companyName"),
          request.get("createdAt"),
          "/contact-requests?requestId=" + request.get("id")));
    }
    alerts.sort(Comparator.comparing(
        row -> ((OffsetDateTime) row.get("occurredAt")).toInstant(), Comparator.reverseOrder()));
    return alerts;
  }

  private Map<String, Object> platformAlert(String type, String title, Object occurredAt, String link) {
    Map<String, Object> alert = new LinkedHashMap<>();
    alert.put("type", type);
    alert.put("title", title);
    alert.put("occurredAt", occurredAt);
    alert.put("link", link);
    return alert;
  }

  public Map<String, Object> tenantBillingSubscriptions(long actor, int page, int size) {
    requireTenantAdmin(actor);
    if (page < 0 || size < 1 || size > 100) throw error("MSG-58", "Tham số phân trang không hợp lệ", HttpStatus.BAD_REQUEST);
    String code = TenantContext.current();
    Long id = masterQuery.scalar(MasterJpaQueryText.Q_2217, Long.class, code);
    List<Map<String, Object>> rows = masterQuery.rows(MasterJpaQueryText.Q_2313, id, size, page * size);
    Long total = masterQuery.scalar(MasterJpaQueryText.Q_2219, Long.class, id);
    return Map.of("items", rows, "total", total == null ? 0 : total, "overview", tenantBillingOverview(id));
  }

  private Map<String, Object> tenantBillingOverview(long tenantId) {
    List<Map<String, Object>> rows = masterQuery.rows(MasterJpaQueryText.Q_2319, tenantId);
    if (rows.isEmpty()) rows = masterQuery.rows(MasterJpaQueryText.Q_2320, tenantId);
    Map<String, Object> result = new LinkedHashMap<>(rows.getFirst());
    result.put("expireDate", apiDate(result.get("expireDate")));
    result.put("unpaidCount", masterQuery.scalar(MasterJpaQueryText.Q_2228, Long.class, tenantId));
    return result;
  }

  public Map<String, Object> tenantBillingInvoices(long actor, int page, int size, String status) {
    requireTenantAdmin(actor);
    if (page < 0 || size < 1 || size > 100) throw error("MSG-58", "Tham số phân trang không hợp lệ", HttpStatus.BAD_REQUEST);
    String code = TenantContext.current();
    Long id = masterQuery.scalar(MasterJpaQueryText.Q_2236, Long.class, code);
    List<String> statuses = status == null || status.isBlank() ? List.of() : Arrays.stream(status.split(",")).filter(s -> !s.isBlank()).toList();
    List<Object> args = new ArrayList<>();
    args.add(id);
    args.add(!statuses.isEmpty());
    args.add(statuses.isEmpty() ? List.of("") : statuses);
    args.add(size);
    args.add(page * size);
    List<Map<String, Object>> rows = masterQuery.rows(MasterJpaQueryText.Q_74, args.toArray());
    rows.forEach(r -> {
      r.put("issueDate", apiDate(r.get("issueDate"))); r.put("dueDate", apiDate(r.get("dueDate")));
      r.put("retryAt", invoiceRetryAt(r.get("status"), r.get("id")));
      Map<String, Object> period = new LinkedHashMap<>();
      period.put("subscriptionId", r.remove("subscriptionId")); period.put("startDate", apiDate(r.remove("startDate")));
      period.put("endDate", apiDate(r.remove("endDate"))); period.put("packageName", r.remove("packageName"));
      r.put("period", period);
    });
    List<Object> countArgs = new ArrayList<>();
    countArgs.add(id);
    countArgs.add(!statuses.isEmpty());
    countArgs.add(statuses.isEmpty() ? List.of("") : statuses);
    Long total = masterQuery.scalar(MasterJpaQueryText.Q_75, Long.class, countArgs.toArray());
    return Map.of("items", rows, "total", total == null ? 0 : total);
  }

  public Map<String, Object> billingInvoice(long actor, String number) {
    if (TenantContext.current() == null)
      throw error("MSG-16", "Yêu cầu phiên tenant", HttpStatus.UNAUTHORIZED);
    List<Map<String, Object>> rows =
        masterQuery.rows(MasterJpaQueryText.Q_2353, number, TenantContext.current());
    if (rows.isEmpty()) throw error("MSG-32", "Không tìm thấy hoá đơn", HttpStatus.NOT_FOUND);
    Map<String, Object> result = rows.getFirst();
    result.put("retryAt", invoiceRetryAt(result.get("status"), result.get("id")));
    return result;
  }

  /** BE-81: the signed frontend payment page, also embedded in the invoice email. */
  public String paymentLink(long actor, long invoiceId) {
    String number = orgMaster.invoiceNumber(invoiceId);
    if (number == null) throw error("MSG-32", "Không tìm thấy hoá đơn", HttpStatus.NOT_FOUND);
    return signedPaymentPageUrl(number);
  }

  private String signedPaymentPageUrl(String invoiceNo) {
    String base = Objects.toString(publicBaseUrl, "https://sflow.io.vn").trim();
    if (base.endsWith("/")) base = base.substring(0, base.length() - 1);
    long exp = java.time.Instant.now().plusSeconds(30L * 24 * 3600).getEpochSecond();
    return base + "/pay/" + urlEncode(invoiceNo) + "?exp=" + exp
        + "&sig=" + signSha256(invoiceNo + "|" + exp);
  }

  @Transactional
  public Map<String, Object> createPaymentUrl(String number, Map<String, Object> request) {
    verifyPublicPayment(number, Objects.toString(request.get("exp"), null),
        Objects.toString(request.get("sig"), null));
    Map<String, Object> invoice = publicInvoice(number);
    // BE-122: hoá đơn PROCESSING đã quá 900 giây (khách bỏ dở ở cổng) được tạo giao dịch mới,
    // cùng điều kiện với publicInvoiceApi. Giao dịch cũ giữ nguyên làm vết.
    boolean staleProcessing =
        "PROCESSING".equals(invoice.get("status"))
            && invoice.get("id") instanceof Number n
            && orgMaster.processingTimedOut(n.longValue());
    if (!Set.of("PENDING", "FAILED").contains(invoice.get("status")) && !staleProcessing)
      throw error(
          "MSG-34", "Hoá đơn đã thanh toán hoặc đang có giao dịch xử lý", HttpStatus.CONFLICT);
    long exp = java.time.Instant.now().plusSeconds(900).getEpochSecond();
    String reference = number + "-" + UUID.randomUUID().toString().substring(0, 12);
    String bankCode = Objects.toString(request.getOrDefault("bankCode", ""), "");
    Map<String, String> params = new TreeMap<>();
    params.put(
        "vnp_Amount",
        ((java.math.BigDecimal) invoice.get("amount"))
            .movePointRight(2)
            .setScale(0)
            .toPlainString());
    params.put("vnp_Command", "pay");
    params.put(
        "vnp_CreateDate",
        java.time.format.DateTimeFormatter.ofPattern("yyyyMMddHHmmss")
            .withZone(java.time.ZoneOffset.UTC)
            .format(java.time.Instant.now()));
    params.put("vnp_CurrCode", Objects.toString(invoice.get("currency"), "VND"));
    params.put(
        "vnp_ExpireDate",
        java.time.format.DateTimeFormatter.ofPattern("yyyyMMddHHmmss")
            .withZone(java.time.ZoneOffset.UTC)
            .format(java.time.Instant.ofEpochSecond(exp)));
    params.put("vnp_IpAddr", "127.0.0.1");
    params.put("vnp_Locale", "vn");
    params.put("vnp_OrderInfo", "Thanh toan hoa don " + number);
    params.put("vnp_OrderType", "other");
    params.put(
        "vnp_ReturnUrl",
        Objects.toString(request.getOrDefault("returnUrl", "/api/payment/vnpay-return")));
    params.put("vnp_TmnCode", Objects.toString(vnpayTmnCode, ""));
    params.put("vnp_TxnRef", reference);
    params.put("vnp_Version", "2.1.0");
    if (!bankCode.isBlank()) params.put("vnp_BankCode", bankCode);
    String query =
        params.entrySet().stream()
            .map(e -> urlEncode(e.getKey()) + "=" + urlEncode(e.getValue()))
            .collect(java.util.stream.Collectors.joining("&"));
    String url =
        Objects.toString(vnpayUrl, "https://sandbox.vnpayment.vn/paymentv2/vpcpay.html")
            + "?"
            + query
            + "&vnp_SecureHash="
            + hmac(query);
    masterQuery.execute(MasterJpaQueryText.Q_2277, invoice.get("id"), reference, invoice.get("amount"), bankCode.isBlank() ? null : bankCode);
    masterQuery.execute(MasterJpaQueryText.Q_2278, invoice.get("id"));
    return Map.of("paymentUrl", url, "txnRef", reference, "expiresInSeconds", 900);
  }

  public Map<String, Object> publicInvoice(String number) {
    return Optional.ofNullable(orgMaster.publicInvoice(number))
        .orElseThrow(() -> error("MSG-32", "Không tìm thấy hoá đơn", HttpStatus.NOT_FOUND));
  }


  /**
   * BE-81: bad/missing signature is indistinguishable from a missing invoice (404); an expired
   * link is a separate 410. The returned body is the flat `PublicInvoice` consumed by /pay.
   */
  public Map<String, Object> verifyPublicPayment(String number, String exp, String signature) {
    long epoch;
    try {
      epoch = Long.parseLong(exp);
    } catch (RuntimeException ex) {
      throw error("MSG-32", "Không tìm thấy hoá đơn", HttpStatus.NOT_FOUND);
    }
    if (signature == null || signature.isBlank()
        || !MessageDigest.isEqual(
            signSha256(number + "|" + epoch).getBytes(StandardCharsets.UTF_8),
            signature.getBytes(StandardCharsets.UTF_8)))
      throw error("MSG-32", "Không tìm thấy hoá đơn", HttpStatus.NOT_FOUND);
    if (epoch < java.time.Instant.now().getEpochSecond())
      throw error("MSG-32", "Liên kết thanh toán đã hết hạn", HttpStatus.GONE);
    return publicInvoiceApi(number);
  }

  /** Flat invoice shape for the public payment page (EP-03-53). */
  private Map<String, Object> publicInvoiceApi(String number) {
    Map<String, Object> result = orgMaster.publicInvoiceApi(number);
    if (result == null) throw error("MSG-32", "Không tìm thấy hoá đơn", HttpStatus.NOT_FOUND);
    result.put("periodStart", apiDate(result.get("periodStart")));
    result.put("periodEnd", apiDate(result.get("periodEnd")));
    result.put("issueDate", apiDate(result.get("issueDate")));
    result.put("dueDate", apiDate(result.get("dueDate")));
    return result;
  }


  @Transactional("masterTransactionManager")
  public Map<String, Object> processPaymentIpn(Map<String, String> params) {
    String reference = params.get("vnp_TxnRef"), provided = params.get("vnp_SecureHash");
    if (reference == null
        || provided == null
        || !MessageDigest.isEqual(
            signIpn(params).getBytes(StandardCharsets.UTF_8),
            provided.getBytes(StandardCharsets.UTF_8)))
      return Map.of("RspCode", "97", "Message", "Invalid signature");
    List<Map<String, Object>> rows =
        masterQuery.rows(MasterJpaQueryText.Q_2529, reference);
    if (rows.isEmpty()) return Map.of("RspCode", "01", "Message", "Order not found");
    Map<String, Object> transaction = rows.getFirst();
    if (Set.of("SUCCESS", "FAILED", "SUSPICIOUS").contains(transaction.get("status")))
      return Map.of("RspCode", "02", "Message", "Order already confirmed");
    java.math.BigDecimal received;
    try {
      received =
          new java.math.BigDecimal(Objects.toString(params.get("vnp_Amount"))).movePointLeft(2);
    } catch (Exception ex) {
      return Map.of("RspCode", "04", "Message", "Invalid amount");
    }
    if (received.compareTo((java.math.BigDecimal) transaction.get("amount")) != 0) {
      masterQuery.execute(MasterJpaQueryText.Q_2386, params.get("vnp_ResponseCode"), writeFeatures(params), transaction.get("id"));
      return Map.of("RspCode", "04", "Message", "Invalid amount");
    }
    boolean success = "00".equals(params.get("vnp_ResponseCode"));
    long invoiceId = ((Number) transaction.get("invoice_id")).longValue();
    String invoiceStatus = orgMaster.lockInvoiceStatus(invoiceId);
    if (invoiceStatus == null || Set.of("PAID", "CANCELLED").contains(invoiceStatus))
      return Map.of("RspCode", "02", "Message", "Order already confirmed");
    int confirmed = masterQuery.execute(MasterJpaQueryText.Q_2390, params.get("vnp_TransactionNo"),
        params.get("vnp_ResponseCode"), success ? "SUCCESS" : "FAILED", writeFeatures(params), transaction.get("id"));
    if (confirmed == 0) return Map.of("RspCode", "02", "Message", "Order already confirmed");
    masterQuery.execute(MasterJpaQueryText.Q_2391, success ? "PAID" : "FAILED", success, invoiceId);
    if (success) applyPaidSubscription(invoiceId);
    return Map.of("RspCode", "00", "Message", "Confirm Success");
  }

  private void applyPaidSubscription(long invoiceId) {
    Long tenantId = orgMaster.invoiceSubscriptionTenant(invoiceId);
    if (tenantId == null) return;
    Tenant tenant = orgMaster.lockTenant(tenantId);
    TenantSubscription subscription = orgMaster.invoiceSubscription(invoiceId);
    if (tenant == null || subscription == null || "CANCELLED".equals(subscription.getStatus())) return;
    LocalDate today = LocalDate.now();
    Long replacedId = subscription.getReplacesSubscriptionId();
    if (replacedId != null) {
      if (!"PENDING".equals(subscription.getStatus())) return;
      if (subscription.getEndDate().isBefore(today)) {
        subscription.setStatus("EXPIRED");
        subscription.setUpdatedAt(OffsetDateTime.now());
        return;
      }
      TenantSubscription previous = orgMaster.currentSubscription(tenantId, today);
      if (previous == null || !replacedId.equals(previous.getId())) return;
      previous.setStatus("CANCELLED");
      previous.setUpdatedAt(OffsetDateTime.now());
      activateSubscription(tenant, subscription);
    } else if (subscription.getEndDate() != null
        && (tenant.getExpireDate() == null || subscription.getEndDate().isAfter(tenant.getExpireDate()))) {
      tenant.setExpireDate(subscription.getEndDate());
      if ("EXPIRED".equals(tenant.getStatus()) && !subscription.getStartDate().isAfter(today)
          && !subscription.getEndDate().isBefore(today)) tenant.setStatus("ACTIVE");
      tenant.setUpdatedAt(OffsetDateTime.now());
      evictRuntimeAfterCommit(tenant.getCode());
    }
  }

  @Scheduled(cron = "${sflow.tenant.subscription-activation-cron:0 0 0 * * *}")
  @Transactional("masterTransactionManager")
  public void activateDueSubscriptions() {
    LocalDate today = LocalDate.now();
    for (Long tenantId : orgMaster.tenantsWithDueSubscriptions(today)) {
      Tenant tenant = orgMaster.lockTenant(tenantId);
      if (tenant == null || Set.of("TERMINATED", "DELETED").contains(tenant.getStatus())) continue;
      TenantSubscription current = orgMaster.currentSubscription(tenantId, today);
      if (current != null && "PENDING".equals(current.getStatus())) activateSubscription(tenant, current);
    }
  }

  private void activateSubscription(Tenant tenant, TenantSubscription subscription) {
    OffsetDateTime now = OffsetDateTime.now();
    orgMaster.expirePreviousSubscriptions(tenant.getId(), LocalDate.now());
    subscription.setStatus("ACTIVE");
    subscription.setUpdatedAt(now);
    tenant.setPackageId(subscription.getPackageId());
    tenant.setUpdatedAt(now);
    evictRuntimeAfterCommit(tenant.getCode());
  }

  private void evictRuntimeAfterCommit(String tenantCode) {
    TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
      @Override
      public void afterCommit() {
        evictRagRuntime(tenantCode);
      }
    });
  }

  private String sign(String value) {
    return hmac(value);
  }

  /** BE-81: public pay-link signing. No VNPay required; fall back to VNPay secret for compat. */
  private String paymentSigningKey() {
    String key = paymentLinkSecret == null ? "" : paymentLinkSecret.trim();
    if (key.isEmpty()) key = vnpaySecret == null ? "" : vnpaySecret.trim();
    if (key.isEmpty())
      throw error(
          "MSG-58",
          "Chưa cấu hình khoá ký liên kết thanh toán (SFLOW_PAYMENT_LINK_SECRET hoặc SFLOW_PAYMENT_VNPAY_SECRET)",
          HttpStatus.SERVICE_UNAVAILABLE);
    return key;
  }

  private String signSha256(String value) {
    try {
      Mac mac = Mac.getInstance("HmacSHA256");
      mac.init(
          new SecretKeySpec(
              paymentSigningKey().getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
      byte[] bytes = mac.doFinal(value.getBytes(StandardCharsets.UTF_8));
      StringBuilder out = new StringBuilder();
      for (byte b : bytes) out.append(String.format("%02x", b));
      return out.toString();
    } catch (Exception ex) {
      throw new IllegalStateException("Unable to sign public payment link", ex);
    }
  }

  public Map<String, Object> paymentReturn(Map<String, String> params) {
    String reference = params.get("vnp_TxnRef");
    if (reference == null || !validIpnSignature(params))
      throw error("MSG-32", "Không tìm thấy giao dịch", HttpStatus.NOT_FOUND);
    List<Map<String, Object>> rows =
        masterQuery.rows(MasterJpaQueryText.Q_2593, reference);
    if (rows.isEmpty()) throw error("MSG-32", "Không tìm thấy giao dịch", HttpStatus.NOT_FOUND);
    Map<String, Object> row = rows.getFirst();
    String status = Objects.toString(row.get("status"));
    Map<String, Object> result = new LinkedHashMap<>();
    result.put("result", "SUCCESS".equals(status) ? "SUCCESS" : "FAILED".equals(status) ? "FAILED" : "PENDING");
    result.put("invoiceNo", row.get("invoice_number"));
    result.put("responseCode", Objects.toString(params.get("vnp_ResponseCode"),
        Objects.toString(row.get("response_code"), "")));
    result.put("newExpireDate", "SUCCESS".equals(status) ? apiDate(row.get("expire_date")) : null);
    return result;
  }

  private String urlEncode(String value) {
    return java.net.URLEncoder.encode(value, StandardCharsets.UTF_8);
  }

  private boolean validIpnSignature(Map<String, String> params) {
    String provided = params.get("vnp_SecureHash");
    return provided != null
        && MessageDigest.isEqual(
            signIpn(params).getBytes(StandardCharsets.UTF_8),
            provided.getBytes(StandardCharsets.UTF_8));
  }

  private String signIpn(Map<String, String> params) {
    return hmac(
        params.entrySet().stream()
            .filter(
                e ->
                    !"vnp_SecureHash".equals(e.getKey())
                        && !e.getKey().startsWith("vnp_SecureHashType"))
            .sorted(Map.Entry.comparingByKey())
            .map(e -> e.getKey() + "=" + e.getValue())
            .collect(java.util.stream.Collectors.joining("&")));
  }

  /** VNPay gateway signing - requires VNPay secret only. */
  private String vnpaySigningKey() {
    String key = vnpaySecret == null ? "" : vnpaySecret.trim();
    if (key.isEmpty())
      throw error(
          "MSG-58",
          "Chưa cấu hình VNPay (SFLOW_PAYMENT_VNPAY_SECRET). Hệ thống hiện không dùng VNPay.",
          HttpStatus.SERVICE_UNAVAILABLE);
    return key;
  }

  private String hmac(String value) {
    try {
      Mac mac = Mac.getInstance("HmacSHA512");
      mac.init(
          new SecretKeySpec(
              vnpaySigningKey().getBytes(StandardCharsets.UTF_8), "HmacSHA512"));
      byte[] bytes = mac.doFinal(value.getBytes(StandardCharsets.UTF_8));
      StringBuilder out = new StringBuilder();
      for (byte b : bytes) out.append(String.format("%02x", b));
      return out.toString();
    } catch (Exception ex) {
      throw new IllegalStateException("Unable to sign payment request", ex);
    }
  }

  private byte[] zipSnapshot(byte[] json) throws IOException {
    ByteArrayOutputStream out = new ByteArrayOutputStream();
    try (ZipOutputStream zip = new ZipOutputStream(out, StandardCharsets.UTF_8)) {
      zip.putNextEntry(new ZipEntry("tenant-snapshot.json"));
      zip.write(json);
      zip.closeEntry();
    }
    return out.toByteArray();
  }

  private byte[] unwrapBackup(byte[] value) throws IOException {
    if (value.length >= 4 && value[0] == 'P' && value[1] == 'K') {
      try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(value), StandardCharsets.UTF_8)) {
        ZipEntry entry = zip.getNextEntry();
        if (entry == null || entry.isDirectory() || !"tenant-snapshot.json".equals(entry.getName()))
          throw new IOException("Unsupported backup archive");
        ByteArrayOutputStream json = new ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        int read;
        while ((read = zip.read(buffer)) != -1) {
          if (json.size() + read > 512L * 1024 * 1024)
            throw new IOException("Backup archive exceeds supported limits");
          json.write(buffer, 0, read);
        }
        if (zip.getNextEntry() != null)
          throw new IOException("Backup archive exceeds supported limits");
        return json.toByteArray();
      }
    }
    return ungzipIfNeeded(value);
  }

  private byte[] ungzipIfNeeded(byte[] value) throws IOException {
    if (value.length >= 2 && (value[0] & 255) == 31 && (value[1] & 255) == 139) {
      try (GZIPInputStream gzip = new GZIPInputStream(new java.io.ByteArrayInputStream(value))) {
        return gzip.readAllBytes();
      }
    }
    return value;
  }

  /** BE-84: a real XLSX template with the current department/role catalogues as reference rows. */
  public byte[] importTemplate(long actor) {
    requireTenantAdmin(actor);
    List<String> departments = tenantQuery.scalarsPaged(
        OrgQueryText.Q_76, String.class, 200, 0);
    List<String> roles = tenantQuery.scalarsPaged(
        OrgQueryText.Q_77, String.class, 200, 0);
    List<List<?>> sheet = new ArrayList<>();
    sheet.add(List.of("username", "fullName", "email", "phone", "departmentCode", "roleCodes"));
    sheet.add(List.of("nguyenvana", "Nguyễn Văn A", "nguyenvana@example.com", "0900000000",
        departments.isEmpty() ? "" : departments.getFirst(), roles.isEmpty() ? "" : roles.getFirst()));
    List<List<?>> catalogue = new ArrayList<>();
    catalogue.add(List.of("departmentCode"));
    departments.forEach(code -> catalogue.add(List.of(code)));
    List<List<?>> roleSheet = new ArrayList<>();
    roleSheet.add(List.of("roleCode"));
    roles.forEach(code -> roleSheet.add(List.of(code)));
    // BE-84: Map.of has an unspecified iteration order; the importer reads the first sheet.
    Map<String, List<List<?>>> sheets = new LinkedHashMap<>();
    sheets.put("Nhan vien", sheet);
    sheets.put("Phong ban", catalogue);
    sheets.put("Vai tro", roleSheet);
    return XlsxWorkbookWriter.write(sheets);
  }

  public Map<String, Object> importPreview(long actor, Map<String, Object> body) {
    requireTenantAdmin(actor);
    Object raw = body.get("rows");
    if (!(raw instanceof Collection<?> collection))
      throw error("MSG-58", "rows phải là mảng", HttpStatus.BAD_REQUEST);
    if (collection.size() > 500)
      throw error("MSG-111", "Tệp không được vượt quá 500 dòng", HttpStatus.BAD_REQUEST);
    Set<String> usernames = new HashSet<>();
    List<Map<String, Object>> result = new ArrayList<>();
    int rowNumber = 1;
    for (Object rawRow : collection) {
      Map<String, Object> row = rawRow instanceof Map<?, ?> m ? toStringMap(m) : Map.of();
      List<Map<String, String>> errors = new ArrayList<>();
      String username = Objects.toString(row.get("username"), "").trim();
      String fullName = Objects.toString(row.get("fullName"), "").trim();
      if (!username.matches("^[a-zA-Z0-9._-]{3,50}$"))
        errors.add(Map.of("column", "username", "message", "Tên đăng nhập không hợp lệ."));
      if (!usernames.add(username.toLowerCase(Locale.ROOT)))
        errors.add(Map.of("column", "username", "message", "Tên đăng nhập bị trùng trong tệp."));
      if (!fullName.matches("^.{3,100}$"))
        errors.add(Map.of("column", "fullName", "message", "Họ tên phải dài 3–100 ký tự."));
      if (userRepository.existsByUsernameIgnoreCase(username))
        errors.add(Map.of("column", "username", "message", "Tên đăng nhập đã tồn tại."));
      String email = Objects.toString(row.get("email"), "").trim();
      if (!email.isBlank() && !email.matches("^[^@\\s]{1,64}@[^@\\s]{1,255}$"))
        errors.add(Map.of("column", "email", "message", "Email không hợp lệ."));
      int sheetRow = row.get("__row") instanceof Number n ? n.intValue() : rowNumber + 1;
      result.add(
          Map.of(
              "row",
              sheetRow,
              "valid",
              errors.isEmpty(),
              "username",
              username,
              "fullName",
              fullName,
              "errors",
              errors));
      rowNumber++;
    }
    int valid = (int) result.stream().filter(r -> Boolean.TRUE.equals(r.get("valid"))).count();
    Map<String, Object> quota = importQuota();
    return Map.of(
        "rows",
        result,
        "fileName",
        Objects.toString(body.getOrDefault("fileName", ""), ""),
        "validCount",
        valid,
        "errorCount",
        result.size() - valid,
        "quota",
        quota);
  }

  public Map<String, Object> importUsers(long actor, Map<String, Object> body) {
    Map<String, Object> preview = importPreview(actor, body);
    int valid = ((Number) preview.get("validCount")).intValue();
    Map<String, Object> quota = (Map<String, Object>) preview.get("quota");
    if (valid > ((Number) quota.get("remaining")).intValue())
      throw error(
          "MSG-112", "Lô nhập vượt hạn mức người dùng còn lại", HttpStatus.TOO_MANY_REQUESTS);
    String tenant = TenantContext.current();
    UUID job = UUID.randomUUID();
    List<?> rows = (List<?>) body.get("rows");
    int created = 0, skipped = 0;
    List<Map<String, Object>> failures = new ArrayList<>();
    for (int i = 0; i < rows.size(); i++) {
      Map<String, Object> row = toStringMap((Map<?, ?>) rows.get(i));
      Map<String, Object> checked = (Map<String, Object>) ((List<?>) preview.get("rows")).get(i);
      if (!Boolean.TRUE.equals(checked.get("valid"))) {
        skipped++;
        failures.add(Map.of("row", i + 2, "errors", checked.get("errors")));
        continue;
      }
      createUser(row);
      created++;
    }
    masterQuery.save(BulkImportJob.builder()
        .id(job).tenantCode(tenant)
        .fileName(Objects.toString(body.getOrDefault("fileName", "import.json"), "import.json"))
        .totalRows(rows.size()).createdRows(created).skippedRows(skipped)
        .status("COMPLETED").errorDetails(writeFeatures(failures)).createdBy(actor)
        .createdAt(java.time.OffsetDateTime.now()).build());
    audit(
        actor,
        "USER_IMPORT",
        actor,
        Map.of(
            "fileName",
            body.getOrDefault("fileName", "import.json"),
            "created",
            created,
            "skipped",
            skipped));
    return Map.of("created", created, "skipped", skipped, "mailFailed", 0, "jobId", job.toString());
  }

  private Map<String, Object> importQuota() {
    String tenant = TenantContext.current();
    long current = tenantQuery.count(OrgQueryText.Q_78);
    Integer limit =
        masterQuery.scalar(MasterJpaQueryText.Q_2724, Integer.class, tenant);
    long used = current;
    long max = limit == null ? Long.MAX_VALUE : limit;
    return Map.of("limit", max, "current", used, "remaining", Math.max(0, max - used));
  }

  private Map<String, Object> toStringMap(Map<?, ?> source) {
    Map<String, Object> result = new LinkedHashMap<>();
    source.forEach((key, value) -> result.put(Objects.toString(key), value));
    return result;
  }

  /** BE-84: multipart preview — the frontend uploads the same XLSX it later confirms. */
  public Map<String, Object> importPreviewFile(long actor, MultipartFile file) {
    requireTenantAdmin(actor);
    return importPreview(actor, Map.of("rows", readImportXlsx(file),
        "fileName", Objects.toString(file.getOriginalFilename(), "import.xlsx")));
  }

  @Transactional
  public Map<String, Object> importUsersFile(long actor, MultipartFile file) {
    requireTenantAdmin(actor);
    return importUsers(actor, Map.of("rows", readImportXlsx(file),
        "fileName", Objects.toString(file.getOriginalFilename(), "import.xlsx")));
  }

  private List<Map<String, Object>> readImportXlsx(MultipartFile file) {
    if (file == null || file.isEmpty() || file.getSize() > 2 * 1024 * 1024)
      throw error("MSG-84", "Tệp trống hoặc vượt 2 MiB", HttpStatus.BAD_REQUEST);
    String name = Objects.toString(file.getOriginalFilename(), "").toLowerCase(Locale.ROOT);
    if (!name.endsWith(".xlsx"))
      throw error("MSG-84", "Chỉ nhận tệp XLSX", HttpStatus.BAD_REQUEST);
    byte[] head;
    try {
      head = Arrays.copyOf(file.getBytes(), 2);
    } catch (IOException ex) {
      throw error("MSG-84", "Không đọc được tệp", HttpStatus.BAD_REQUEST);
    }
    if (head.length < 2 || head[0] != 'P' || head[1] != 'K')
      throw error("MSG-84", "Tệp không đúng định dạng XLSX", HttpStatus.BAD_REQUEST);
    List<Map<String, Object>> rows = new ArrayList<>();
    try (InputStream input = file.getInputStream(); Workbook workbook = new XSSFWorkbook(input)) {
      Sheet sheet = workbook.getSheetAt(0);
      if (sheet.getPhysicalNumberOfRows() < 2)
        throw error("MSG-84", "Tệp phải có hàng tiêu đề và ít nhất một dòng dữ liệu", HttpStatus.BAD_REQUEST);
      Row header = sheet.getRow(sheet.getFirstRowNum());
      if (header == null)
        throw error("MSG-84", "Thiếu hàng tiêu đề", HttpStatus.BAD_REQUEST);
      Map<String, Integer> columns = new HashMap<>();
      for (Cell cell : header) columns.put(cell.getStringCellValue().trim(), cell.getColumnIndex());
      if (!columns.containsKey("username") || !columns.containsKey("fullName"))
        throw error("MSG-84", "Thiếu cột username hoặc fullName", HttpStatus.BAD_REQUEST);
      for (int i = sheet.getFirstRowNum() + 1; i <= sheet.getLastRowNum(); i++) {
        Row row = sheet.getRow(i);
        if (row == null) continue;
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("__row", i + 1); // header is line 1
        item.put("username", cellText(row.getCell(columns.get("username"))));
        item.put("fullName", cellText(row.getCell(columns.get("fullName"))));
        for (String optional : List.of("email", "phone", "departmentCode", "roleCodes")) {
          if (columns.containsKey(optional))
            item.put(optional, cellText(row.getCell(columns.get(optional))));
        }
        if (columns.containsKey("departmentCode")) {
          Long id = departmentIdByCode(cellText(row.getCell(columns.get("departmentCode"))));
          if (id != null) item.put("departmentId", id);
        }
        if (columns.containsKey("departmentId"))
          item.put("departmentId", longOrNull(cellText(row.getCell(columns.get("departmentId")))));
        rows.add(item);
      }
    } catch (BusinessException ex) {
      throw ex;
    } catch (IOException | RuntimeException ex) {
      throw error("MSG-84", "Không đọc được tệp XLSX", HttpStatus.BAD_REQUEST);
    }
    return rows;
  }

  private Long departmentIdByCode(String code) {
    if (code == null || code.isBlank()) return null;
    return departmentRepository.findFirstByCodeIgnoreCase(code).map(Department::getId).orElse(null);
  }

  private String cellText(Cell cell) {
    if (cell == null) return "";
    return switch (cell.getCellType()) {
      case STRING -> cell.getStringCellValue().trim();
      case NUMERIC ->
          DateUtil.isCellDateFormatted(cell)
              ? cell.getLocalDateTimeCellValue().toString()
              : new DataFormatter().formatCellValue(cell).trim();
      case BOOLEAN -> Boolean.toString(cell.getBooleanCellValue());
      default -> "";
    };
  }

  private Long longOrNull(String value) {
    return value == null || value.isBlank() ? null : Long.valueOf(value);
  }

  public Map<String, Object> reportsDashboard(long actor) {
    java.time.LocalDate first = java.time.LocalDate.now().withDayOfMonth(1);
    return reportsDashboard(actor, first.toString(), first.plusMonths(1).minusDays(1).toString());
  }

  public Map<String, Object> reportsDashboard(long actor, String from, String to) {
    if (from == null || to == null) {
      java.time.LocalDate first = java.time.LocalDate.now().withDayOfMonth(1);
      from = first.toString(); to = first.plusMonths(1).minusDays(1).toString();
    }
    requireSystemAdmin(actor);
    java.time.LocalDate start = java.time.LocalDate.parse(from);
    java.time.LocalDate end = java.time.LocalDate.parse(to);
    long days = java.time.temporal.ChronoUnit.DAYS.between(start, end) + 1;
    java.time.LocalDate previousStart = start.minusDays(days), previousEnd = start.minusDays(1);
    Map<String, Object> result = new LinkedHashMap<>();
    result.put("firstMonth", masterQuery.scalar(MasterJpaQueryText.Q_2841, String.class));
    result.put("tenantTotal", masterQuery.scalar(MasterJpaQueryText.Q_2842, Long.class));
    result.put("newInPeriod", masterQuery.scalar(MasterJpaQueryText.Q_2843, Long.class, start, end));
    Map<String, Object> byStatus = new LinkedHashMap<>();
    for (String status : List.of("PENDING", "PROVISIONING", "PROVISION_FAILED", "ACTIVE", "SUSPENDED", "EXPIRED", "TERMINATED")) {
      // DB lưu trạng thái chấm dứt là `DELETED`; hợp đồng FE là `TERMINATED`.
      Long count;
      if ("TERMINATED".equals(status)) {
        count =
            masterQuery.scalar(MasterJpaQueryText.Q_2850, Long.class);
      } else {
        count =
            masterQuery.scalar(MasterJpaQueryText.Q_2853, Long.class, status);
      }
      byStatus.put(status, count == null ? 0 : count);
    }
    result.put("byStatus", byStatus);
    result.put("revenue", paidRevenue(start, end));
    result.put("previousRevenue", paidRevenue(previousStart, previousEnd));
    result.put("outstanding", masterQuery.row(MasterJpaQueryText.Q_2845));
    List<Map<String, Object>> packageCounts = new ArrayList<>();
    for (Map<String, Object> row : masterQuery.rows(MasterJpaQueryText.Q_2970)) {
      packageCounts.add(Map.of("packageId", row.get("package_id"), "packageName", row.get("package_name"), "count", row.get("tenant_count")));
    }
    result.put("tenantsByPackage", packageCounts);
    Map<String, Object> alerts = new LinkedHashMap<>();
    alerts.put("provisionFailed", List.of());
    alerts.put("overQuota", List.of());
    alerts.put("outdatedSchema", List.of());
    List<Map<String, Object>> expiring = new ArrayList<>();
    for (Map<String, Object> row : masterQuery.rows(MasterJpaQueryText.Q_2979)) {
      expiring.add(Map.of("tenantId", row.get("tenant_id"), "tenantCode", row.get("tenant_code"),
          "tenantName", row.get("tenant_name"), "expireDate", apiDate(row.get("expire_date")), "daysLeft", row.get("days_left")));
    }
    alerts.put("expiringSoon", expiring);
    result.put("alerts", alerts);
    return result;
  }

  public Map<String, Object> revenueReport(long actor) {
    java.time.LocalDate end = java.time.LocalDate.now();
    return revenueReport(actor, end.minusMonths(11).withDayOfMonth(1).toString(), end.toString(), null);
  }

  public Map<String, Object> revenueReport(long actor, String from, String to, String month) {
    if (from == null || to == null) {
      java.time.LocalDate end = java.time.LocalDate.now();
      from = end.minusMonths(11).withDayOfMonth(1).toString(); to = end.toString();
    }
    requireSystemAdmin(actor);
    java.time.LocalDate start = java.time.LocalDate.parse(from), end = java.time.LocalDate.parse(to);
    Map<String, Object> result = new LinkedHashMap<>();
    Map<String, Object> summary = masterQuery.row(MasterJpaQueryText.Q_2878, start, end);
    result.put("summary", nullableMap("collected", summary.get("collected"), "paidCount", summary.get("paid_count"),
        "outstanding", summary.get("outstanding"), "overdueCount", summary.get("overdue_count"), "invoiceCount", summary.get("invoice_count")));
    List<Map<String, Object>> byMonth = new ArrayList<>();
    for (java.time.YearMonth cursor = java.time.YearMonth.from(start); !cursor.isAfter(java.time.YearMonth.from(end)); cursor = cursor.plusMonths(1)) {
      java.time.LocalDate monthStart = cursor.atDay(1), monthEnd = cursor.atEndOfMonth();
      Map<String, Object> agg = masterQuery.row(MasterJpaQueryText.Q_2884, monthStart, monthEnd);
      byMonth.add(nullableMap("month", cursor.toString(), "amount", agg.get("amount"), "count", agg.get("invoice_count")));
    }
    result.put("byMonth", byMonth);
    List<Map<String, Object>> byPackage = new ArrayList<>();
    for (Map<String, Object> row : masterQuery.rows(MasterJpaQueryText.Q_3017, start, end)) {
      byPackage.add(nullableMap("packageId", row.get("package_id"), "packageName", row.get("package_name"), "amount", row.get("amount"), "count", row.get("invoice_count")));
    }
    result.put("byPackage", byPackage);
    java.time.LocalDate unpaidFrom = month == null ? start : java.time.YearMonth.parse(month).atDay(1);
    java.time.LocalDate unpaidTo = month == null ? end : java.time.YearMonth.parse(month).atEndOfMonth();
    List<Map<String, Object>> unpaidInvoices = new ArrayList<>();
    for (Map<String, Object> row : masterQuery.rows(MasterJpaQueryText.Q_3024, unpaidFrom, unpaidTo)) {
      unpaidInvoices.add(nullableMap("invoiceId", row.get("invoice_id"), "invoiceNo", row.get("invoice_no"),
          "tenantName", row.get("tenant_name"), "amount", row.get("amount"), "dueDate", apiDate(row.get("due_date")),
          "overdueDays", row.get("overdue_days"), "status", row.get("status")));
    }
    result.put("unpaidInvoices", unpaidInvoices);
    result.put("packages", masterQuery.rows(MasterJpaQueryText.Q_3030));
    return result;
  }

  private java.math.BigDecimal paidRevenue(java.time.LocalDate from, java.time.LocalDate to) {
    return masterQuery.scalar(MasterJpaQueryText.Q_2928, java.math.BigDecimal.class, from, to);
  }

  public PageResult<Map<String, Object>> platformAuditLogs(
      long actor, int page, int size, org.springframework.util.MultiValueMap<String, String> filters) {
    requireSystemAdmin(actor);
    if (page < 0 || size < 1 || size > 200)
      throw error("MSG-58", "Tham số phân trang không hợp lệ", HttpStatus.BAD_REQUEST);
    String from = filters.getFirst("from"), to = filters.getFirst("to");
    validateDateRange(from, to);
    List<String> actions =
        filters.getOrDefault("action", List.of()).stream()
            .filter(value -> value != null && !value.isBlank())
            .toList();
    // Chuỗi gửi qua JDBC mang kiểu varchar; so với CASE bigint phải parse thành số hoặc 400 (BE-18).
    Long tenantId = null;
    String rawTenantId = filters.getFirst("tenantId");
    if (rawTenantId != null && !rawTenantId.isBlank()) {
      if (!rawTenantId.matches("[0-9]{1,18}"))
        throw error("MSG-58", "tenantId phải là số", HttpStatus.BAD_REQUEST);
      tenantId = Long.valueOf(rawTenantId);
    }
    // Cờ boolean + ngày/list dummy thay cho `?::type is null`; json_value thay cho ->> / regex PG.
    Object[] args = {
        from != null,
        from == null ? LocalDate.of(2000, 1, 1) : LocalDate.parse(from),
        to != null,
        to == null ? LocalDate.of(2999, 12, 31) : LocalDate.parse(to),
        !actions.isEmpty(),
        actions.isEmpty() ? List.of("") : actions,
        tenantId != null,
        tenantId == null ? 0L : tenantId
    };
    List<Map<String, Object>> rows = new ArrayList<>();
    List<Map<String, Object>> rawRows = masterQuery.rows(MasterJpaQueryText.Q_80, append(args, size, page * size));
    for (Map<String, Object> raw : rawRows) {
      Map<String, Object> item = new LinkedHashMap<>();
      item.put("id", raw.get("id"));
      item.put("createdAt", raw.get("created_at"));
      Object actorId = raw.get("actor_admin_id");
      item.put("actor", actorId == null ? null : Map.of("id", actorId,
          "fullName", Objects.toString(raw.get("actor_name"), "System Admin")));
      item.put("action", raw.get("action"));
      Object tid = raw.get("tenant_id");
      item.put("tenant", tid == null ? null : Map.of("id", tid,
          "tenantCode", raw.get("tenant_code"), "tenantName", raw.get("tenant_name"), "deleted", false));
      Object detail = raw.get("detail");
      // BE-10: `detail` is stored as a JSON string, not a Map — parse it for the flat links.
      Map<?, ?> detailMap = parseAuditDetail(detail);
      item.put("targetType", detailMap.get("targetType"));
      item.put("targetId", Objects.toString(detailMap.get("targetId"), null));
      item.put("detail", detail == null ? null : detail.toString());
      item.put("ipAddress", null);
      rows.add(item);
    }
    Long total = masterQuery.scalar(MasterJpaQueryText.Q_84, Long.class, args);
    return PageResult.of(rows, PageMeta.builder().page(page).size(size)
        .totalElements(total == null ? 0 : total)
        .totalPages((int)Math.ceil((total == null ? 0 : total)/(double)size))
        .sort("createdAt,desc").build());
  }

  public Map<String, Object> restoreInspect(long actor, long tenantId) {
    tenantDetail(actor, tenantId);
    return Map.of("tenantId", tenantId, "requiresConfirmation", true, "supported", true);
  }

  public byte[] platformAuditLogsExport(
      long actor, org.springframework.util.MultiValueMap<String, String> filters) {
    List<Map<String, Object>> rows = platformAuditLogs(actor, 0, 200, filters).getData();
    List<List<?>> sheet = new ArrayList<>();
    sheet.add(List.of("Mã", "Người thực hiện", "Thao tác", "Doanh nghiệp", "Đối tượng",
        "Mã đối tượng", "Chi tiết", "Thời điểm"));
    for (Map<String, Object> row : rows) {
      Map<?, ?> actorRow = (Map<?, ?>) row.get("actor"), tenantRow = (Map<?, ?>) row.get("tenant");
      sheet.add(Arrays.asList(row.get("id"),
          actorRow == null ? "" : actorRow.get("fullName"),
          row.get("action"),
          tenantRow == null ? "" : tenantRow.get("tenantName"),
          row.get("targetType"), row.get("targetId"), row.get("detail"), row.get("createdAt")));
    }
    return XlsxWorkbookWriter.write(Map.of("Nhật ký", sheet));
  }

  public byte[] tenantAuditLogsExport(long actor, org.springframework.util.MultiValueMap<String, String> filters) {
    List<Map<String, Object>> rows = auditLogs(actor, 0, 200, filters).getData();
    List<List<?>> sheet = new ArrayList<>();
    sheet.add(List.of("Mã", "Người thực hiện", "Thao tác", "Đối tượng", "Mã đối tượng",
        "Tên đối tượng", "Chi tiết", "Địa chỉ IP", "Thời điểm"));
    for (Map<String, Object> row : rows) {
      Map<?, ?> actorRow = (Map<?, ?>) row.get("actor");
      sheet.add(Arrays.asList(row.get("id"),
          actorRow == null ? "" : actorRow.get("fullName"),
          row.get("action"), row.get("targetType"), row.get("targetId"), row.get("targetLabel"),
          row.get("detail"), row.get("ipAddress"), row.get("createdAt")));
    }
    return XlsxWorkbookWriter.write(Map.of("Nhật ký doanh nghiệp", sheet));
  }

  public byte[] invoiceExport(long actor, Map<String, String> filters) {
    List<Map<String, Object>> rows = new ArrayList<>();
    int page = 0;
    while (true) {
      PageResult<Map<String, Object>> result = invoices(actor, page++, 100, filters);
      rows.addAll(result.getData());
      PageMeta meta = result.getMeta();
      if (rows.size() >= meta.getTotalElements() || result.getData().isEmpty()) break;
    }
    List<List<?>> sheet = new ArrayList<>();
    sheet.add(List.of("Mã hóa đơn", "Doanh nghiệp", "Mã tenant", "Gói", "Từ ngày", "Đến ngày", "Số tiền", "Trạng thái", "Hạn thanh toán", "Ngày thanh toán"));
    for (Map<String, Object> row : rows) {
      Map<?, ?> tenant = (Map<?, ?>) row.get("tenant"), period = (Map<?, ?>) row.get("period");
      sheet.add(Arrays.asList(row.get("invoiceNo"), tenant.get("tenantName"), tenant.get("tenantCode"),
          period.get("packageName"), period.get("startDate"), period.get("endDate"), row.get("amount"),
          row.get("status"), row.get("dueDate"), row.get("paidAt")));
    }
    return XlsxWorkbookWriter.write(Map.of("Hoá đơn", sheet));
  }

  public byte[] usageExport(long actor, Map<String, String> filters) {
    // Tải theo trang 100 (giới hạn của `usages`) thay vì size 10.000 vốn bị chặn 400 (BE-36).
    List<Map<String, Object>> rows = new ArrayList<>();
    for (int page = 0;; page++) {
      PageResult<Map<String, Object>> result = usages(actor, page, 100, filters);
      List<Map<String, Object>> data = result.getData();
      if (data.isEmpty()) break;
      rows.addAll(data);
      PageMeta meta = result.getMeta();
      if (rows.size() >= meta.getTotalElements() || page > 1000) break;
    }
    List<List<?>> sheet = new ArrayList<>();
    sheet.add(List.of("Mã tenant", "Doanh nghiệp", "Gói", "Người dùng", "Giới hạn người dùng",
        "Phòng ban", "Giới hạn phòng ban", "Mẫu đơn", "Giới hạn mẫu đơn", "Đơn kỳ này",
        "Giới hạn đơn", "Mức sử dụng cao nhất (%)"));
    for (Map<String, Object> row : rows) {
      Map<?, ?> metrics = (Map<?, ?>) row.get("metrics");
      Map<?, ?> users = (Map<?, ?>) metrics.get("maxUsers"), depts = (Map<?, ?>) metrics.get("maxDepartments");
      Map<?, ?> forms = (Map<?, ?>) metrics.get("maxFormTemplates"), tickets = (Map<?, ?>) metrics.get("maxTicketsPerMonth");
      sheet.add(Arrays.asList(row.get("tenantCode"), row.get("tenantName"), row.get("packageName"),
          users.get("used"), users.get("limit"), depts.get("used"), depts.get("limit"),
          forms.get("used"), forms.get("limit"), tickets.get("used"), tickets.get("limit"), row.get("maxPercent")));
    }
    return XlsxWorkbookWriter.write(Map.of("Mức sử dụng", sheet));
  }

  public byte[] revenueExport(long actor) {
    return revenueExport(actor, null, null, null);
  }

  public byte[] revenueExport(long actor, String from, String to, String month) {
    Map<String, Object> report = revenueReport(actor, from, to, month);
    List<Map<String, Object>> months = (List<Map<String, Object>>) report.get("byMonth");
    List<Map<String, Object>> packages = (List<Map<String, Object>>) report.get("byPackage");
    List<Map<String, Object>> unpaid = (List<Map<String, Object>>) report.get("unpaidInvoices");
    return XlsxWorkbookWriter.write(Map.of(
        "Theo tháng", table(months, "month:Tháng", "amount:Doanh thu", "count:Số hoá đơn"),
        "Theo gói", table(packages, "packageName:Gói dịch vụ", "amount:Doanh thu", "count:Số hoá đơn"),
        "Chưa thanh toán", table(unpaid, "invoiceNo:Mã hoá đơn", "tenantName:Doanh nghiệp",
            "amount:Số tiền", "dueDate:Hạn thanh toán", "overdueDays:Trễ (ngày)", "status:Trạng thái")));
  }

  /** Builds a sheet; column names accept "field:Tiêu đề tiếng Việt" to override the header. */
  private List<List<?>> table(List<Map<String, Object>> rows, String... columns) {
    List<List<?>> result = new ArrayList<>();
    List<Object> headers = new ArrayList<>();
    String[] fields = new String[columns.length];
    for (int i = 0; i < columns.length; i++) {
      int split = columns[i].indexOf(':');
      if (split > 0) {
        fields[i] = columns[i].substring(0, split);
        headers.add(columns[i].substring(split + 1));
      } else {
        fields[i] = columns[i];
        headers.add(columns[i]);
      }
    }
    result.add(headers);
    for (Map<String, Object> row : rows) {
      List<Object> values = new ArrayList<>();
      for (String column : fields) values.add(row.get(column));
      result.add(values);
    }
    return result;
  }

  @Transactional
  public Map<String, Object> createTenant(long actor, Map<String, Object> body) {
    requireSystemAdmin(actor);
    // Accept the frontend API contract (tenantCode/tenantName) and legacy aliases.
    String code = Objects.toString(body.get("tenantCode"), Objects.toString(body.get("code"), ""))
        .trim().toLowerCase(Locale.ROOT);
    String name = Objects.toString(body.get("tenantName"), Objects.toString(body.get("displayName"), ""))
        .trim();
    if (!code.matches("[a-z0-9][a-z0-9-]{2,29}") || name.isBlank() || name.length() > 200)
      throw error("MSG-58", "code hoặc displayName không hợp lệ", HttpStatus.BAD_REQUEST);
    String adminEmail = Objects.toString(body.get("adminEmail"), "").trim().toLowerCase(Locale.ROOT);
    String adminUsername = Objects.toString(body.get("adminUsername"), "").trim();
    String adminFullName = Objects.toString(body.get("adminFullName"), "").trim();
    String language = Objects.toString(body.getOrDefault("defaultLanguage", "vi"));
    String taxCode = Objects.toString(body.get("taxCode"), "").trim();
    String phone = Objects.toString(body.get("phone"), "").trim();
    if (!adminEmail.matches("(?i)^[A-Z0-9._%+-]{1,64}@[A-Z0-9.-]{1,255}\\.[A-Z]{2,}$")
        || adminEmail.length() > 100 || !adminUsername.matches("[A-Za-z0-9._-]{3,50}")
        || adminFullName.length() < 3 || adminFullName.length() > 100)
      throw error("MSG-58", "Thông tin quản trị viên tenant không hợp lệ", HttpStatus.BAD_REQUEST);
    if ((!taxCode.isBlank() && !taxCode.matches("[0-9]{10}(-[0-9]{3})?"))
        || (!phone.isBlank() && !phone.matches("[0-9+().\\s-]{9,20}")))
      throw error("MSG-58", "Mã số thuế hoặc số điện thoại không hợp lệ", HttpStatus.BAD_REQUEST);
    if (!Set.of("vi", "en").contains(language))
      throw error("MSG-58", "Ngôn ngữ mặc định không hợp lệ", HttpStatus.BAD_REQUEST);
    LocalDate effectiveDate;
    try {
      effectiveDate = LocalDate.parse(Objects.toString(body.get("effectiveDate"), ""));
    } catch (DateTimeParseException e) {
      throw error("MSG-58", "Ngày hiệu lực không hợp lệ", HttpStatus.BAD_REQUEST);
    }
    if (effectiveDate.isBefore(LocalDate.now()) || effectiveDate.isAfter(LocalDate.now().plusDays(90)))
      throw error("MSG-58", "Ngày hiệu lực phải từ hôm nay đến 90 ngày tới", HttpStatus.BAD_REQUEST);
    List<Map<String, Object>> existingTenants =
        masterQuery.rows(MasterJpaQueryText.Q_3266, code);
    if (!existingTenants.isEmpty()) {
      Map<String, Object> existing = existingTenants.getFirst();
      if ("PROVISION_FAILED".equals(existing.get("status")))
        // A failed provisioning keeps its audit record, but submitting the same form
        // should resume that tenant instead of creating an unusable duplicate.
        return retryTenantProvision(actor, ((Number) existing.get("id")).longValue());
      // Mã đã bị chiếm (kể cả đang khởi tạo) trả 409 kèm ô lỗi theo BE-54; FE tự chặn gửi trùng
      // khi bấm đúp nên không cần nhánh gắn lại provisioning đang chạy.
      throw duplicateCode("tenantCode", "Mã doanh nghiệp đã tồn tại");
    }
    Long packageId;
    try {
      packageId = body.get("packageId") == null ? null : Long.valueOf(body.get("packageId").toString());
    } catch (NumberFormatException e) {
      throw error("MSG-58", "Gói dịch vụ không hợp lệ", HttpStatus.BAD_REQUEST);
    }
    if (packageId == null
        || !Boolean.TRUE.equals(
            masterQuery.scalar(MasterJpaQueryText.Q_3178, Boolean.class, packageId)))
      throw error(
          "MSG-32", "Gói dịch vụ không tồn tại hoặc không hoạt động", HttpStatus.BAD_REQUEST);
    java.time.OffsetDateTime tenantNow = java.time.OffsetDateTime.now();
    Long id;
    try {
      id = masterQuery.save(Tenant.builder()
          .code(code).displayName(name)
          .logoUrl(Objects.toString(body.get("logoUrl"), null))
          .primaryColor(Objects.toString(body.get("primaryColor"), null))
          .defaultLanguage(language).status("PROVISIONING").packageId(packageId)
          .taxCode(taxCode.isBlank() ? null : taxCode).adminEmail(adminEmail)
          .phone(phone.isBlank() ? null : phone)
          .address(Objects.toString(body.get("address"), null))
          .effectiveDate(effectiveDate)
          .expireDate(effectiveDate.plusMonths(
              masterQuery.scalar(MasterJpaQueryText.Q_3186, Integer.class, packageId)))
          .adminUsername(adminUsername).adminFullName(adminFullName)
          .createdAt(tenantNow).updatedAt(tenantNow).build()).getId();
    } catch (org.springframework.dao.DataIntegrityViolationException race) {
      // Giữ ngữ nghĩa "on conflict (code) do nothing returning id": mã đã bị chiếm
      // (bấm đúp đồng thời) thì trả 409; lỗi ràng buộc khác vẫn ném nguyên vẹn.
      if (!masterQuery.rows(MasterJpaQueryText.Q_3266, code).isEmpty())
        throw duplicateCode("tenantCode", "Mã doanh nghiệp đã tồn tại");
      throw race;
    }
    int duration = masterQuery.scalar(MasterJpaQueryText.Q_3186, Integer.class, packageId);
    LocalDate expireDate = effectiveDate.plusMonths(duration);
    masterQuery.execute(MasterJpaQueryText.Q_3092, id, effectiveDate, expireDate, packageId);
    pendingProvisionSteps(id);
    String initialPassword = randomInitialPassword();
    Map<String, Object> response = new LinkedHashMap<>();
    response.put("id", id);
    response.put("tenantCode", code);
    response.put("status", "PROVISIONING");
    response.put("adminUsername", adminUsername);
    Runnable provisionTask = () -> {
      try {
        response.put("mailQueued", runProvisioning(id, code, name, adminUsername, adminFullName,
            adminEmail, initialPassword, language));
        response.put("status", "ACTIVE");
      } catch (RuntimeException e) {
        response.put("status", "PROVISION_FAILED");
      }
    };
    if (TransactionSynchronizationManager.isActualTransactionActive()) {
      TransactionSynchronizationManager.registerSynchronization(
          new TransactionSynchronization() {
            @Override
            public void afterCommit() {
              tenantProvisioningExecutor.execute(provisionTask);
            }
          });
    } else {
      provisionTask.run();
    }
    platformAudit(actor, "TENANT_CREATE", id, id, Map.of("code", code));
    return response;
  }

  private String randomInitialPassword() {
    byte[] bytes = new byte[18];
    secureRandom.nextBytes(bytes);
    return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
  }

  /** @return {@code true} khi thư tài khoản quản trị đã vào hàng đợi trước lúc kích hoạt. */
  private boolean runProvisioning(long tenantId, String code, String tenantName, String username,
      String fullName, String email, String initialPassword, String language) {
    String[] names = {"CREATE_DATABASE", "CREATE_DB_USER", "MIGRATE", "SEED_CATALOG", "CREATE_ADMIN", "ACTIVATE"};
    int failedStep = 1;
    try {
      markProvisionStep(tenantId, 1, "RUNNING");
      TenantSecretCipher cipher = secretCipher;
      if (cipher == null)
        throw new IllegalStateException("SFLOW_APP_AES_KEY_BASE64 is required to provision tenant databases");
      runProvisioningStep("CREATE_DATABASE", provisioningDatabaseTimeoutSeconds, () -> {
        provisionTenantDatabase(code, cipher);
        return null;
      });
      markProvisionStep(tenantId, 1, "DONE");
      markProvisionStep(tenantId, 2, "DONE");

      failedStep = 3;
      markProvisionStep(tenantId, 3, "RUNNING");
      TenantSchemaMigrationRunner runner = tenantSchemaMigrationRunnerProvider.getIfAvailable();
      if (runner == null) throw new IllegalStateException("Tenant schema migration runner is unavailable");
      // Database-per-tenant: database riêng đã tạo ở bước 1, nhưng schema tenant_ptit trong
      // database sflow chưa tồn tại — phải provision schema trước khi Flyway chạy migrations.
      runProvisioningStep("MIGRATE", () -> {
        runner.provisionTenantSchema(code);
        return null;
      });
      String schemaVersion = tenantSchemaVersion(code);
      if (schemaVersion != null)
        requiresNew.executeWithoutResult(status -> masterQuery.execute(MasterJpaQueryText.Q_3162, schemaVersion, tenantId));
      markProvisionStep(tenantId, 3, "DONE");

      failedStep = 4;
      markProvisionStep(tenantId, 4, "RUNNING");
      seedTenantCatalog(code, tenantName);
      markProvisionStep(tenantId, 4, "DONE");

      failedStep = 5;
      markProvisionStep(tenantId, 5, "RUNNING");
      runProvisioningStep("CREATE_ADMIN", () -> {
        String previous = TenantContext.current();
        try {
          TenantContext.set(code);
          Long roleId = bootstrap.adminRoleId(code);
          Long departmentId = bootstrap.rootDepartmentId(code);
          bootstrap.createAdmin(code, username, passwordEncoder.encode(initialPassword), fullName,
              email, language, departmentId, roleId);
        } finally {
          restoreTenantContext(previous);
        }
        return null;
      });
      markProvisionStep(tenantId, 5, "DONE");
      failedStep = 6;
      markProvisionStep(tenantId, 6, "RUNNING");
      // BE-125: xếp thư tài khoản TRƯỚC khi chuyển ACTIVE. Tiến trình chết sau lệnh này vẫn còn
      // mật khẩu trong hàng đợi; chết trước thì lần chạy lại sinh mật khẩu mới và xếp lại.
      boolean mailQueued = false;
      try {
        credentialMailOutbox.enqueueTenantCredentials(tenantId, email, fullName, tenantName, code,
            username, initialPassword);
        mailQueued = true;
      } catch (RuntimeException mailQueueFailure) {
        log.error("Credential email could not be queued before activation; tenantId={}", tenantId,
            mailQueueFailure);
      }
      requiresNew.executeWithoutResult(status -> masterQuery.execute(MasterJpaQueryText.Q_3199, tenantId));
      evictRagRuntimeById(tenantId);
      // Không xếp được thư thì bước 6 báo FAILED để quản trị biết; tenant vẫn ACTIVE vì tài
      // khoản đã tạo xong và có thể dùng *Gửi lại thư tài khoản*.
      if (!mailQueued) markProvisionStep(tenantId, 6, "FAILED");
      return mailQueued;
    } catch (RuntimeException e) {
      log.error("Tenant provisioning failed at step {} for tenant {}", names[failedStep - 1], tenantId, e);
      markProvisionStep(tenantId, failedStep, "FAILED");
      for (int i = failedStep + 1; i <= 6; i++) markProvisionStep(tenantId, i, "PENDING");
      Throwable rootCause = e;
      while (rootCause.getCause() != null) rootCause = rootCause.getCause();
      String detail = Objects.toString(e.getMessage(), "Lỗi khởi tạo tenant").trim();
      if (rootCause != e && rootCause.getMessage() != null
          && !rootCause.getMessage().equals(e.getMessage())) {
        detail += ": " + rootCause.getMessage().trim();
      }
      while (detail.endsWith(".") || detail.endsWith("。")) detail = detail.substring(0, detail.length() - 1).trim();
      String failure = names[failedStep - 1] + ": " + detail;
      requiresNew.executeWithoutResult(status -> masterQuery.execute(MasterJpaQueryText.Q_3214, failure, tenantId));
      evictRagRuntimeById(tenantId);
      throw e;
    }
  }

  /**
   * Cấp một CSDL PostgreSQL riêng cho tenant (hợp đồng rag-service §7):
   * vai trò `tenant_<mã>_app` chỉ kết nối được CSDL của mình (REVOKE CONNECT FROM PUBLIC),
   * là chủ CSDL nên tự tạo được bảng tri thức; mật khẩu được mã hoá AES-256-GCM
   * và ghi cùng thông số kết nối vào Master `tenants` cho điểm cuối runtime (RBE-05).
   */




  private void provisionTenantDatabase(String code, TenantSecretCipher cipher) {
    if (!code.matches("[a-z0-9][a-z0-9-]{0,29}"))
      throw new IllegalStateException("Tenant code is not a safe database identifier: " + code);
    String dbName = "tenant_" + code;
    String roleName = ("tenant_" + code + "_app").replace("-", "_");
    if (!roleName.matches("[a-z_][a-z0-9_]{2,62}"))
      throw new IllegalStateException("Tenant role name is not a safe identifier: " + roleName);
    String dbPassword = randomInitialPassword();
    if (tenantClusterEnabled) {
      provisionTenantCluster(code, cipher, dbPassword);
      return;
    }
    Integer maxUsers = masterQuery.scalar(MasterJpaQueryText.Q_3354, Integer.class, code);
    int connectionLimit = Math.max(5, Math.min(100, (maxUsers == null ? 10 : maxUsers) + 5));
    infrastructure.provisionDatabase(code, dbPassword, connectionLimit);
    String jdbcHost = jdbcHost();
    masterQuery.execute(MasterJpaQueryText.Q_3297, jdbcHost, jdbcPort(), dbName, roleName, cipher.encrypt(dbPassword), code);
  }

  private void provisionTenantCluster(String code, TenantSecretCipher cipher, String dbPassword) {
    String roleName = ("tenant_" + code + "_app").replace("-", "_");
    Map<String, Object> limits = masterQuery.row(MasterJpaQueryText.Q_3386, code);
    TenantClusterConnection connection =
        tenantClusterProvisioner.provision(code, roleName, dbPassword,
            ((Number) limits.get("cpu_limit_millicores")).intValue(),
            ((Number) limits.get("ram_limit_mb")).intValue(),
            ((Number) limits.get("storage_limit_gb")).intValue());
    masterQuery.execute(MasterJpaQueryText.Q_3308, connection.getHost(), connection.getPort(), connection.getDatabase(), connection.getUsername(), cipher.encrypt(connection.getPassword()), code);
  }

  private void restoreTenantContext(String previous) {
    if (previous == null) TenantContext.clear(); else TenantContext.set(previous);
  }

  private void dropTenantDatabase(String code, String database) {
    infrastructure.dropDatabase(code, database);
  }




  @Scheduled(cron = "${SFLOW_TENANT_CLEANUP_CRON:0 15 3 * * *}")
  public void cleanupExpiredTenantDatabases() {
    if (!databasePerTenant) return;
    for (Map<String, Object> tenant : masterQuery.rows(MasterJpaQueryText.Q_3589)) {
      try {
        if (tenantClusterEnabled) {
          tenantClusterProvisioner.delete(Objects.toString(tenant.get("code")));
        } else {
          dropTenantDatabase(
              Objects.toString(tenant.get("code")),
              Objects.toString(tenant.get("db_name")));
        }
        masterQuery.execute(MasterJpaQueryText.Q_3355, tenant.get("id"));
        platformAudit(0, "TENANT_DATABASE_CLEANUP", ((Number) tenant.get("id")).longValue(),
            Map.of("database", Objects.toString(tenant.get("db_name"))));
      } catch (RuntimeException ex) {
        log.error("Could not clean up expired tenant database; tenantId={}", tenant.get("id"), ex);
      }
    }
  }

  private String jdbcHost() {
    return infrastructure.jdbcHost(defaultDbHost);
  }


  private int jdbcPort() {
    return infrastructure.jdbcPort(defaultDbPort);
  }


  /**
   * BE-111: every provisioning step gets a hard deadline. The work runs on a daemon thread so a
   * hung JDBC/Hibernate call cannot keep the single provisioning executor or the JVM alive.
   */
  private <T> T runProvisioningStep(String step, Callable<T> work) {
    return runProvisioningStep(step, provisioningStepTimeoutSeconds, work);
  }

  private <T> T runProvisioningStep(String step, long timeoutSeconds, Callable<T> work) {
    String tenant = TenantContext.current();
    ExecutorService executor = Executors.newSingleThreadExecutor(runnable -> {
      Thread thread = new Thread(runnable, "tenant-provision-" + step);
      thread.setDaemon(true);
      return thread;
    });
    Future<T> future = executor.submit(() -> {
      String workerPrevious = TenantContext.current();
      try {
        if (tenant == null) TenantContext.clear(); else TenantContext.set(tenant);
        return work.call();
      } finally {
        restoreTenantContext(workerPrevious);
      }
    });
    try {
      return future.get(timeoutSeconds, TimeUnit.SECONDS);
    } catch (TimeoutException ex) {
      future.cancel(true);
      throw new IllegalStateException(
          step + " timed out after " + timeoutSeconds + "s", ex);
    } catch (java.util.concurrent.ExecutionException ex) {
      Throwable cause = ex.getCause();
      if (cause instanceof RuntimeException runtime) throw runtime;
      if (cause instanceof Error error) throw error;
      throw new IllegalStateException(step + " failed", cause);
    } catch (InterruptedException ex) {
      Thread.currentThread().interrupt();
      future.cancel(true);
      throw new IllegalStateException(step + " interrupted", ex);
    } finally {
      executor.shutdownNow();
    }
  }

  private void seedTenantCatalog(String code, String tenantName) {
    runProvisioningStep("SEED_CATALOG", () -> {
      String previous = TenantContext.current();
      try {
        TenantContext.set(code);
        bootstrap.seedCatalog(code, tenantName, TENANT_ADMIN_PERMISSIONS, MANAGER_PERMISSIONS,
            STAFF_PERMISSIONS);
      } finally {
        restoreTenantContext(previous);
      }
      return null;
    });
  }

  private void markProvisionStep(long tenantId, int no, String state) {
    String previous = TenantContext.current();
    try {
      TenantContext.clear();
      requiresNew.executeWithoutResult(status -> masterQuery.execute(MasterJpaQueryText.Q_3452, state, tenantId, no));
    } finally {
      if (previous != null) TenantContext.set(previous);
    }
  }

  /**
   * BE-125: tiến trình khởi tạo chạy trong bộ nhớ, org-service ngừng giữa chừng thì bước đang
   * RUNNING kẹt mãi. Khi khởi động lại, đánh dấu các bước RUNNING đã cũ thành FAILED; tenant còn
   * PROVISIONING được đánh hỏng kèm lý do để quản trị thấy và chạy lại được.
   */
  @EventListener(ApplicationReadyEvent.class)
  public void recoverStaleProvisioningSteps() {
    try {
      OffsetDateTime cutoff = OffsetDateTime.now().minusMinutes(10);
      List<Map<String, Object>> stale = masterQuery.rows(MasterJpaQueryText.Q_6074, cutoff);
      for (Map<String, Object> row : stale) {
        long tenantId = ((Number) row.get("tenant_id")).longValue();
        int stepNo = ((Number) row.get("step_no")).intValue();
        String stepName = Objects.toString(row.get("step_name"), "ACTIVATE");
        masterQuery.execute(MasterJpaQueryText.Q_6075, tenantId, (short) stepNo);
        // Tenant đã ACTIVE thì giữ nguyên đăng nhập; quản trị dùng *Gửi lại thư tài khoản*.
        if ("PROVISIONING".equals(Objects.toString(row.get("tenant_status"), ""))) {
          String reason = stepName + ": tiến trình khởi tạo bị ngắt khi dịch vụ khởi động lại";
          masterQuery.execute(MasterJpaQueryText.Q_6076, reason, tenantId);
          evictRagRuntimeById(tenantId);
        }
        log.warn("Marked stale provisioning step FAILED; tenantId={} step={}", tenantId, stepNo);
      }
    } catch (RuntimeException ex) {
      // Không để dọn dẹp lúc khởi động làm sập dịch vụ (ví dụ schema master chưa sẵn sàng).
      log.warn("Skipped stale provisioning recovery: {}", ex.getMessage());
    }
  }

  /**
   * BE-125: quản trị nền tảng gửi lại thư tài khoản quản trị doanh nghiệp — sinh mật khẩu tạm mới
   * và buộc đổi khi đăng nhập lần đầu. Dùng khi mật khẩu ban đầu bị mất (bước 6 hỏng).
   */
  @Transactional
  public Map<String, Object> resendTenantCredentials(long actor, long tenantId) {
    requireSystemAdmin(actor);
    Map<String, Object> tenant = tenantDetail(actor, tenantId);
    String code = Objects.toString(tenant.get("code"), "");
    String email = Objects.toString(tenant.get("admin_email"), "");
    String username = Objects.toString(tenant.get("admin_username"), "");
    String fullName = Objects.toString(tenant.get("admin_full_name"), "");
    String tenantName = Objects.toString(tenant.get("display_name"), code);
    if (email.isBlank() || username.isBlank())
      throw error("MSG-58", "Doanh nghiệp chưa có thư hoặc tên đăng nhập quản trị", HttpStatus.BAD_REQUEST);
    String initialPassword = randomInitialPassword();
    String previous = TenantContext.current();
    try {
      TenantContext.set(code);
      User admin = userRepository.findByUsernameIgnoreCase(username)
          .orElseThrow(() -> error("MSG-32", "Không tìm thấy quản trị doanh nghiệp", HttpStatus.NOT_FOUND));
      admin.setPasswordHash(passwordEncoder.encode(initialPassword));
      admin.setMustChangePassword(true);
      admin.setFailedLoginAttempts(0);
      admin.setLockedUntil(null);
      admin.setUpdatedAt(OffsetDateTime.now());
      userRepository.save(admin);
    } finally {
      restoreTenantContext(previous);
    }
    credentialMailOutbox.enqueueTenantCredentials(tenantId, email, fullName, tenantName, code,
        username, initialPassword);
    markProvisionStep(tenantId, 6, "RUNNING");
    platformAudit(actor, "TENANT_RESEND_CREDENTIALS", tenantId, tenantId, Map.of("code", code));
    Map<String, Object> result = new LinkedHashMap<>();
    result.put("status", "QUEUED");
    result.put("mailTo", email);
    return result;
  }

  @Transactional
  public Map<String, Object> retryTenantProvision(long actor, long tenantId) {
    return retryTenantProvision(actor, tenantId, false);
  }

  private Map<String, Object> retryTenantProvision(
      long actor, long tenantId, boolean allowMissingClusterRecovery) {
    requireSystemAdmin(actor);
    Map<String, Object> tenant = tenantDetail(actor, tenantId);
    String tenantStatus = Objects.toString(tenant.get("status"), "");
    boolean missingClusterRecovery = allowMissingClusterRecovery
        && databasePerTenant
        && tenantClusterEnabled
        && "ACTIVE".equals(tenantStatus)
        && !tenantClusterProvisioner.hasTenantCluster(Objects.toString(tenant.get("code")));
    if (!"PROVISION_FAILED".equals(tenantStatus) && !missingClusterRecovery)
      throw error(
          "MSG-58",
          "Chỉ có thể chạy lại tenant lỗi khởi tạo hoặc tenant ACTIVE bị mất cụm CSDL",
          HttpStatus.CONFLICT);
    pendingProvisionSteps(tenantId);
    masterQuery.execute(MasterJpaQueryText.Q_3479, tenantId);
    masterQuery.execute(MasterJpaQueryText.Q_3480, tenantId);
    evictRagRuntimeById(tenantId);
    Map<String, Object> result = new LinkedHashMap<>();
    result.put("id", tenantId);
    result.put("tenantCode", tenant.get("code"));
    result.put("status", "PROVISIONING");
    String initialPassword = randomInitialPassword();
    String language = Objects.toString(tenant.get("default_language"), "vi");
    Runnable retryTask = () -> {
      try {
        result.put("mailQueued", runProvisioning(tenantId, Objects.toString(tenant.get("code")),
            Objects.toString(tenant.get("display_name")),
            Objects.toString(tenant.get("admin_username")), Objects.toString(tenant.get("admin_full_name")),
            Objects.toString(tenant.get("admin_email")), initialPassword, language));
        result.put("status", "ACTIVE");
      } catch (RuntimeException ex) {
        result.put("status", "PROVISION_FAILED");
        log.error("Tenant reprovisioning failed; tenantId={}", tenantId, ex);
      }
    };
    if (TransactionSynchronizationManager.isActualTransactionActive()) {
      TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
        @Override public void afterCommit() {
          tenantProvisioningExecutor.execute(retryTask);
        }
      });
    } else {
      retryTask.run();
    }
    return result;
  }

  public Map<String, Object> resetTenantProvision(long actor, long tenantId, String confirmCode) {
    requireSystemAdmin(actor);
    Map<String, Object> tenant = tenantDetail(actor, tenantId);
    if (!Objects.equals(Objects.toString(tenant.get("code")), confirmCode))
      throw error("MSG-58", "Mã tenant xác nhận không khớp", HttpStatus.BAD_REQUEST);
    return retryTenantProvision(actor, tenantId, true);
  }

  @Transactional
  public Map<String, Object> createServicePackage(long actor, Map<String, Object> body) {
    requireSystemAdmin(actor);
    validatePackage(body, true);
    String code = string(body, "packageCode"), name = string(body, "packageName");
    if (Boolean.TRUE.equals(
        masterQuery.scalar(MasterJpaQueryText.Q_3655, Boolean.class, code))) throw duplicateField("packageCode", "Mã gói đã tồn tại");
    String features = writeFeatures(body.get("features"));
    java.time.OffsetDateTime packageNow = java.time.OffsetDateTime.now();
    Object isActive = body.getOrDefault("isActive", true);
    Long id = masterQuery.save(ServicePackage.builder()
        .packageCode(code).packageName(name)
        .description(Objects.toString(body.get("description"), null))
        .maxUsers(numberInt(body, "maxUsers")).maxDepartments(numberInt(body, "maxDepartments"))
        .storageLimitGb(numberInt(body, "storageLimitGb"))
        .maxFormTemplates(numberInt(body, "maxFormTemplates"))
        .maxTicketsPerMonth(numberInt(body, "maxTicketsPerMonth"))
        .maxAiCallsPerMonth(numberInt(body, "maxAiCallsPerMonth"))
        .maxKnowledgeChunks(numberInt(body, "maxKnowledgeChunks")).featuresJson(features)
        .cpuLimitCores(numberInt(body, "cpuLimitCores"))
        .cpuLimitMillicores(numberInt(body, "cpuLimitMillicores"))
        .ramLimitMb(numberInt(body, "ramLimitMb"))
        .price(new java.math.BigDecimal(body.get("price").toString()))
        .durationMonths(numberInt(body, "durationMonths"))
        .active(isActive instanceof Boolean flag ? flag : Boolean.parseBoolean(isActive.toString()))
        .createdAt(packageNow).updatedAt(packageNow).build()).getId();
    Map<String, Object> created = packageById(id);
    platformAudit(actor, "PACKAGE_CREATE", id, Map.of("packageCode", code));
    return created;
  }

  @Transactional
  public Map<String, Object> updateServicePackage(long actor, long id, Map<String, Object> body) {
    requireSystemAdmin(actor);
    Map<String, Object> old = packageById(id);
    Map<String, Object> values = new HashMap<>(old);
    values.putAll(body);
    validatePackage(values, false);
    String newCode = string(values, "packageCode");
    Boolean duplicate =
        masterQuery.scalar(MasterJpaQueryText.Q_3673, Boolean.class, newCode, id);
    if (Boolean.TRUE.equals(duplicate))
      throw duplicateField("packageCode", "Mã gói đã tồn tại");
    int active = activeSubscriptionCount(id);
    boolean over = overLimitForAssignedTenants(id, values);
    if (over && !Boolean.TRUE.equals(body.get("acknowledgeOverLimit")))
      throw error(
          "MSG-58",
          "Giảm hạn mức sẽ khiến doanh nghiệp đang dùng gói vượt mức; cần xác nhận"
              + " acknowledgeOverLimit",
          HttpStatus.BAD_REQUEST);
    masterQuery.execute(MasterJpaQueryText.Q_3566, newCode, string(values, "packageName"), values.get("description"), numberInt(values, "maxUsers"), numberInt(values, "maxDepartments"), numberInt(values, "storageLimitGb"), numberInt(values, "maxFormTemplates"), numberInt(values, "maxTicketsPerMonth"), numberInt(values, "maxAiCallsPerMonth"), numberInt(values, "maxKnowledgeChunks"), writeFeatures(values.get("features")), numberInt(values, "cpuLimitCores"), numberInt(values, "cpuLimitMillicores"), numberInt(values, "ramLimitMb"), new java.math.BigDecimal(values.get("price").toString()), numberInt(values, "durationMonths"), values.getOrDefault("isActive", true), id);
    Map<String, Object> result = packageById(id);
    result.put("activeSubscriptionCount", active);
    // Cờ trợ lý / hạn mức của gói đổi → xoá đệm thông số chạy của các doanh nghiệp đang dùng (RBE-05).
    evictRagRuntimeForPackage(id);
    platformAudit(actor, "PACKAGE_UPDATE", id, Map.of("packageCode", newCode));
    return result;
  }

  @Transactional
  public Map<String, Object> setServicePackageStatus(long actor, long id, boolean active) {
    requireSystemAdmin(actor);
    packageById(id);
    masterQuery.execute(MasterJpaQueryText.Q_3579, active, id);
    evictRagRuntimeForPackage(id);
    // Nhật ký nền tảng cho ngừng / mở bán gói (BE-10).
    platformAudit(actor, "PACKAGE_UPDATE", id, Map.of("active", active));
    return packageById(id);
  }

  @Transactional
  public void deleteServicePackage(long actor, long id) {
    requireSystemAdmin(actor);
    packageById(id);
    Long refs =
        masterQuery.scalar(MasterJpaQueryText.Q_3731, Long.class, id, id);
    if (refs != null && refs > 0)
      throw error(
          "MSG-60",
          "Gói còn doanh nghiệp hoặc hợp đồng tham chiếu; hãy ngừng bán gói",
          HttpStatus.UNPROCESSABLE_ENTITY);
    masterQuery.execute(MasterJpaQueryText.Q_3597, id);
  }

  private Map<String, Object> packageById(long id) {
    List<Map<String, Object>> rows =
        masterQuery.rows(MasterJpaQueryText.Q_3904, id);
    if (rows.isEmpty()) throw error("MSG-32", "Không tìm thấy gói dịch vụ", HttpStatus.NOT_FOUND);
    return packageApiItem(rows.getFirst());
  }

  private Map<String, Object> packageApiItem(Map<String, Object> row) {
    return mapPackageApiItem(row);
  }

  static Map<String, Object> mapPackageApiItem(Map<String, Object> row) {
    Map<String, Object> result = new LinkedHashMap<>();
    row.forEach(
        (key, value) -> {
          // BE-101: accept both the SQL aliases used by the list query and the JPA aliases used by
          // the detail query so both endpoints expose the same contract.
          if (!"features_json".equals(key) && !"featuresJson".equals(key))
            result.put(toCamelCase(key), value);
        });
    Object features = row.containsKey("features_json") ? row.get("features_json") : row.get("featuresJson");
    result.put("features", parseFeatures(features));
    if (!result.containsKey("isActive"))
      result.put("isActive", row.containsKey("is_active") ? row.get("is_active") : row.get("active"));
    result.putIfAbsent("maxKnowledgeChunks", null);
    return result;
  }

  private Map<String, Object> tenantApiItem(Map<String, Object> row) {
    Map<String, Object> result = new LinkedHashMap<>();
    result.put("id", row.get("id"));
    result.put("tenantCode", row.get("code"));
    result.put("tenantName", row.get("display_name"));
    result.put(
        "status",
        "DELETED".equals(row.get("status")) ? "TERMINATED" : row.get("status"));

    Map<String, Object> packageRef = new LinkedHashMap<>();
    packageRef.put("id", row.getOrDefault("effective_package_id", row.get("package_id")));
    packageRef.put("packageName", row.get("package_name"));
    result.put("package", packageRef);

    result.put("effectiveDate", apiDate(row.get("start_date") == null ? row.get("effective_date") : row.get("start_date")));
    result.put("expireDate", apiDate(row.get("end_date") == null ? row.get("expire_date") : row.get("end_date")));
    result.put("schemaVersion", Objects.toString(row.get("schema_version"), null));
    result.put("provisionError", row.get("provisioning_error"));
    result.put("userCount", null);
    result.put("maxUsers", row.get("max_users"));
    return result;
  }

  /** Map.of() rejects null; aggregate SQL over zero rows can legitimately return null columns. */
  private static Map<String, Object> nullableMap(Object... keyValues) {
    Map<String, Object> map = new LinkedHashMap<>();
    for (int i = 0; i < keyValues.length; i += 2) {
      map.put((String) keyValues[i], keyValues[i + 1]);
    }
    return map;
  }

  /** Return SQL DATE values as yyyy-MM-dd; the UI uses this value for date arithmetic. */
  private String apiDate(Object value) {
    if (value == null) return null;
    if (value instanceof java.sql.Date date) return date.toLocalDate().toString();
    if (value instanceof java.time.LocalDate date) return date.toString();
    String text = value.toString();
    return text.length() >= 10 ? text.substring(0, 10) : text;
  }

  private static String toCamelCase(String snakeCase) {
    StringBuilder result = new StringBuilder(snakeCase.length());
    boolean uppercaseNext = false;
    for (char character : snakeCase.toCharArray()) {
      if (character == '_') uppercaseNext = true;
      else {
        result.append(uppercaseNext ? Character.toUpperCase(character) : character);
        uppercaseNext = false;
      }
    }
    return result.toString();
  }

  private int activeSubscriptionCount(long id) {
    Long n =
        masterQuery.scalar(MasterJpaQueryText.Q_3805, Long.class, id);
    return n == null ? 0 : n.intValue();
  }

  private boolean overLimitForAssignedTenants(long id, Map<String, Object> limits) {
    List<Map<String, Object>> tenants =
        masterQuery.rows(MasterJpaQueryText.Q_3978, id);
    for (Map<String, Object> tenant : tenants) {
      String previous = TenantContext.current();
      try {
        TenantContext.set(Objects.toString(tenant.get("code")));
        int users = (int) tenantQuery.count(OrgQueryText.Q_24);
        int departments = (int) tenantQuery.count(OrgQueryText.Q_25);
        Integer maxUsers = numberInt(limits, "maxUsers");
        Integer maxDepartments = numberInt(limits, "maxDepartments");
        if ((maxUsers != null && users > maxUsers)
            || (maxDepartments != null && departments > maxDepartments)) return true;
      } finally {
        if (previous == null) TenantContext.clear();
        else TenantContext.set(previous);
      }
    }
    return false;
  }

  /** Parses features_json; missing module keys default like /api/t/me does (tickets=true, report/ai=false). */
  private static Map<String, Object> parseFeatures(Object raw) {
    Map<String, Object> parsed;
    try {
      parsed = new com.fasterxml.jackson.databind.ObjectMapper()
          .readValue(
              Objects.toString(raw, "{}"),
              new com.fasterxml.jackson.core.type.TypeReference<Map<String, Object>>() {});
    } catch (Exception ex) {
      parsed = new LinkedHashMap<>();
    }
    parsed.putIfAbsent("tickets", true);
    parsed.putIfAbsent("report", false);
    parsed.putIfAbsent("ai", false);
    return parsed;
  }

  /**
   * BE-43: đảm bảo features_json luôn đủ ba khoá modules (tickets, report, ai) — khoá thiếu coi như
   * false để /api/t/me và EP-03-01 luôn trả đủ ba mô-đun cho frontend.
   */
  private String writeFeatures(Object raw) {
    Map<String, Object> normalized = new LinkedHashMap<>();
    normalized.put("tickets", false);
    normalized.put("report", false);
    normalized.put("ai", false);
    if (raw instanceof Map<?, ?> map) {
      for (Map.Entry<?, ?> e : map.entrySet()) {
        if (e.getKey() != null) normalized.put(e.getKey().toString(), e.getValue());
      }
    } else if (raw != null) {
      throw error("MSG-58", "features phải là đối tượng JSON hợp lệ", HttpStatus.BAD_REQUEST);
    }
    try {
      return new com.fasterxml.jackson.databind.ObjectMapper().writeValueAsString(normalized);
    } catch (Exception ex) {
      throw error("MSG-58", "features phải là đối tượng JSON hợp lệ", HttpStatus.BAD_REQUEST);
    }
  }

  private void validatePackage(Map<String, Object> b, boolean create) {
    String code = string(b, "packageCode"), name = string(b, "packageName");
    if (code == null
        || !code.matches("[A-Za-z0-9_-]{2,30}")
        || name == null
        || name.isBlank()
        || name.length() > 100)
      throw error("MSG-58", "packageCode hoặc packageName không hợp lệ", HttpStatus.BAD_REQUEST);
    try {
      if (new java.math.BigDecimal(Objects.toString(b.get("price"))).signum() < 0
          || numberInt(b, "durationMonths") == null
          || numberInt(b, "durationMonths") < 1) throw new IllegalArgumentException();
    } catch (Exception ex) {
      throw error("MSG-58", "price phải >= 0 và durationMonths phải > 0", HttpStatus.BAD_REQUEST);
    }
    for (String k :
        List.of(
            "maxUsers",
            "maxDepartments",
            "storageLimitGb",
            "maxFormTemplates",
            "maxTicketsPerMonth",
            "maxAiCallsPerMonth",
            "maxKnowledgeChunks",
            "cpuLimitCores",
            "cpuLimitMillicores",
            "ramLimitMb")) {
      Integer n = numberInt(b, k);
      if (n != null && n < 0)
        throw error("MSG-58", "Giới hạn gói không thể âm: " + k, HttpStatus.BAD_REQUEST);
      if ("cpuLimitMillicores".equals(k) && n != null && (n < 250 || n > 64000))
        throw error("MSG-58", "CPU phải nằm trong khoảng 250m đến 64000m", HttpStatus.BAD_REQUEST);
    }
    if (b.get("features") != null && !(b.get("features") instanceof Map<?, ?>))
      throw error("MSG-58", "features phải là đối tượng", HttpStatus.BAD_REQUEST);
  }

  private String string(Map<String, Object> b, String key) {
    Object v = b.get(key);
    return v == null ? null : v.toString();
  }

  private Integer numberInt(Map<String, Object> b, String key) {
    Object v = b.get(key);
    return v == null ? null : Integer.valueOf(v.toString());
  }

  public PageResult<Map<String, Object>> auditLogs(
      long actor, int page, int size, org.springframework.util.MultiValueMap<String, String> filters) {
    if (!hasPermission(actor, "AUDIT_VIEW"))
      throw error("MSG-30", "Thiếu quyền AUDIT_VIEW", HttpStatus.FORBIDDEN);
    if (page < 0 || size < 1 || size > 200)
      throw error("MSG-58", "Tham số phân trang không hợp lệ", HttpStatus.BAD_REQUEST);
    // FE gửi lọc theo mảng (action lặp) và actorUserId (BE-57).
    List<String> actions =
        filters.getOrDefault("action", List.of()).stream()
            .filter(value -> value != null && !value.isBlank())
            .toList();
    Long actorUserId = parseOptionalId(filters.getFirst("actorUserId"));
    String entityType = filters.getFirst("entityType"),
        from = filters.getFirst("from"),
        to = filters.getFirst("to"),
        q = filters.getFirst("q");
    validateDateRange(from, to);
    List<String> conditions = new ArrayList<>();
    List<Object> args = new ArrayList<>();
    if (actorUserId != null) {
      conditions.add("l.actorUserId=?" + (args.size() + 1));
      args.add(actorUserId);
    }
    if (from != null && !from.isBlank()) {
      // SQL cũ: l.created_at::date >= ?::date — ép kiểu phía CSDL theo TimeZone phiên.
      conditions.add("cast(l.createdAt as LocalDate)>=?" + (args.size() + 1));
      args.add(java.time.LocalDate.parse(from));
    }
    if (to != null && !to.isBlank()) {
      conditions.add("cast(l.createdAt as LocalDate)<=?" + (args.size() + 1));
      args.add(java.time.LocalDate.parse(to));
    }
    if (!actions.isEmpty()) {
      conditions.add("l.action in ?" + (args.size() + 1));
      args.add(actions);
    }
    if (entityType != null && !entityType.isBlank()) {
      conditions.add("l.entityType=?" + (args.size() + 1));
      args.add(entityType);
    }
    if (q != null && !q.isBlank()) {
      String like = "%" + q.trim() + "%";
      conditions.add(
          OrgQueryText.Q_87
              + (args.size() + 1)
              + ")) or lower(coalesce(l.entityType,'')) like lower(?"
              + (args.size() + 2)
              + ") or lower(coalesce(l.targetId,'')) like lower(?"
              + (args.size() + 3)
              + "))");
      args.add(like);
      args.add(like);
      args.add(like);
    }
    String where = conditions.isEmpty() ? "" : OrgQueryText.Q_88 + String.join(" and ", conditions);
    // Kiểu FE `AuditLogRow`: actor {id, fullName}, targetType, targetLabel, detail chuỗi (BE-57).
    List<Map<String, Object>> rows = new ArrayList<>();
    List<Map<String, Object>> rawRows =
        tenantQuery.rowsPaged(
            OrgQueryText.Q_89
                + "l.entityType as entityType,l.targetId as targetId,l.detail as detail,"
                + "l.ipAddress as ipAddress,l.createdAt as createdAt"
                + OrgQueryText.Q_90
                + where
                + OrgQueryText.Q_91,
            size, page * size, args.toArray());
    enrichAuditActorNames(rawRows);
    for (Map<String, Object> raw : rawRows) {
      Map<String, Object> item = new LinkedHashMap<>();
      item.put("id", raw.get("id"));
      item.put("createdAt", raw.get("createdAt"));
      Object actorId = raw.get("actorUserId");
      item.put(
          "actor",
          actorId == null
              ? null
              : Map.of("id", actorId, "fullName", Objects.toString(raw.get("actorName"), "Hệ thống")));
      item.put("action", raw.get("action"));
      item.put("targetType", raw.get("entityType"));
      item.put("targetId", Objects.toString(raw.get("targetId"), null));
      item.put("targetLabel", raw.get("targetLabel"));
      item.put("detail", auditDetailText(raw.get("detail")));
      item.put("ipAddress", raw.get("ipAddress"));
      rows.add(item);
    }
    long total = tenantQuery.count(OrgQueryText.Q_92 + where, args.toArray());
    return PageResult.of(
        rows,
        PageMeta.builder()
            .page(page)
            .size(size)
            .totalElements(total)
            .totalPages((int) Math.ceil(total / (double) size))
            .sort("createdAt,desc")
            .build());
  }

  /** Thay hai LEFT JOIN users của SQL cũ bằng hai tra cứu HQL trên tập bản ghi đã phân trang. */
  private void enrichAuditActorNames(List<Map<String, Object>> rows) {
    Set<Long> actorIds = new HashSet<>(), targetIds = new HashSet<>();
    for (Map<String, Object> row : rows) {
      if (row.get("actorUserId") instanceof Number n) actorIds.add(n.longValue());
      if ("USER".equals(row.get("entityType"))
          && row.get("targetId") != null
          && row.get("targetId").toString().matches("[0-9]+"))
        targetIds.add(Long.valueOf(row.get("targetId").toString()));
    }
    Map<Long, Object> names = new HashMap<>();
    if (!actorIds.isEmpty() || !targetIds.isEmpty()) {
      Set<Long> all = new HashSet<>(actorIds);
      all.addAll(targetIds);
      for (Map<String, Object> row :
          tenantQuery.rows(
              OrgQueryText.Q_93,
              new ArrayList<>(all)))
        names.put(((Number) row.get("id")).longValue(), row.get("fullName"));
    }
    for (Map<String, Object> row : rows) {
      if (row.get("actorUserId") instanceof Number n) {
        Object actorName = names.get(n.longValue());
        row.put("actorName", actorName == null ? "Hệ thống" : actorName);
      }
      if ("USER".equals(row.get("entityType"))
          && row.get("targetId") != null
          && row.get("targetId").toString().matches("[0-9]+"))
        row.put(
            "targetLabel",
            names.get(Long.valueOf(row.get("targetId").toString())));
    }
  }

  /** Đổi chi tiết JSONB thành chuỗi đọc được (`key=value; …`), rỗng trả `null` (BE-57). */
  private String auditDetailText(Object detail) {
    if (detail == null) return null;
    String text = detail.toString();
    try {
      Object parsed = objectMapper.readValue(text, Object.class);
      if (parsed instanceof Map<?, ?> map) {
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<?, ?> entry : map.entrySet()) {
          if (!sb.isEmpty()) sb.append("; ");
          sb.append(entry.getKey()).append('=').append(entry.getValue());
        }
        return sb.isEmpty() ? null : sb.toString();
      }
      if (parsed instanceof String s && !s.isBlank()) return s;
    } catch (Exception ignored) {
      // Không giải được JSON thì trả nguyên văn chuỗi.
    }
    return text;
  }

  private Long parseOptionalId(String value) {
    if (value == null || value.isBlank()) return null;
    if (!value.matches("[0-9]{1,18}"))
      throw error("MSG-58", "Giá trị lọc phải là số", HttpStatus.BAD_REQUEST);
    return Long.valueOf(value);
  }

  private Object[] append(Object[] values, Object... extra) {
    Object[] out = Arrays.copyOf(values, values.length + extra.length);
    System.arraycopy(extra, 0, out, values.length, extra.length);
    return out;
  }

  private void validateDateRange(String from, String to) {
    try {
      LocalDate start = from == null || from.isBlank() ? null : LocalDate.parse(from);
      LocalDate end = to == null || to.isBlank() ? null : LocalDate.parse(to);
      if (start != null && end != null && start.isAfter(end))
        throw error("MSG-58", "Ngày bắt đầu không được sau ngày kết thúc", HttpStatus.BAD_REQUEST);
    } catch (DateTimeParseException ex) {
      throw error("MSG-58", "Ngày phải có định dạng yyyy-MM-dd", HttpStatus.BAD_REQUEST);
    }
  }

  /**
   * The legacy department/role endpoints do not carry an actor argument. Resolve it from the
   * authenticated JWT here so those endpoints cannot be used as unauthorised write primitives when
   * method security is not enabled by the host application.
   */
  private void requireOrgPermission(String permission) {
    var authentication =
        org.springframework.security.core.context.SecurityContextHolder.getContext()
            .getAuthentication();
    if (!(authentication
        instanceof
        org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken
                token)) {
      throw error("MSG-16", "Cần đăng nhập", HttpStatus.UNAUTHORIZED);
    }
    long actor;
    try {
      actor = Long.parseLong(token.getToken().getSubject());
    } catch (RuntimeException ex) {
      throw error("MSG-16", "Danh tính phiên không hợp lệ", HttpStatus.UNAUTHORIZED);
    }
    boolean allowed = hasPermission(actor, permission);
    if (!allowed && "ORG_VIEW".equals(permission)) allowed = hasPermission(actor, "ORG_EDIT");
    if (!allowed) {
      throw error("MSG-30", "Thiếu quyền " + permission, HttpStatus.FORBIDDEN);
    }
  }

  /** BE-77: guard read endpoints that expose more than the caller's own records. */
  public void requirePermission(long actor, String code) {
    if (!hasPermission(actor, code))
      throw error("MSG-30", "Thiếu quyền " + code, HttpStatus.FORBIDDEN);
  }

  private boolean hasPermission(long actor, String code) {
    List<Long> roleIds = heldRoleIds(actor);
    if (roleIds.isEmpty()) return false;
    return tenantQuery.exists(
        OrgQueryText.Q_94,
        code, roleIds);
  }

  public Map<String, Object> branding(long actor) {
    requireBranding(actor);
    String tenant = com.doan.sflow.tenancy.TenantContext.current();
    if (tenant == null) throw error("MSG-16", "Thiếu ngữ cảnh tenant", HttpStatus.UNAUTHORIZED);
    try {
      return masterQuery.row(MasterJpaQueryText.Q_4114, tenant);
    } catch (org.springframework.dao.EmptyResultDataAccessException ex) {
      throw error("MSG-32", "Không tìm thấy doanh nghiệp", HttpStatus.NOT_FOUND);
    }
  }

  @Transactional
  public Map<String, Object> updateBranding(long actor, Map<String, Object> req) {
    requireBranding(actor);
    String color = Objects.toString(req.get("primaryColor"), "");
    String name = Objects.toString(req.get("displayName"), "").trim();
    if (!color.matches("^#[0-9A-Fa-f]{6}$") || name.length() < 3 || name.length() > 200)
      throw error(
          "MSG-58",
          "Màu phải theo #RRGGBB và tên hiển thị dài 3–200 ký tự",
          HttpStatus.BAD_REQUEST);
    String tenant = com.doan.sflow.tenancy.TenantContext.current();
    masterQuery.execute(MasterJpaQueryText.Q_4017, name, color, tenant);
    Map<String, Object> result = branding(actor);
    result.put("contrastRatio", contrastWithWhite(color));
    auditEntity("BRANDING_CHANGE", "TENANT_SETTINGS", tenant, Map.of("displayName", name, "primaryColor", color));
    return result;
  }

  @Transactional
  public Map<String, Object> resetBranding(long actor) {
    requireBranding(actor);
    String tenant = com.doan.sflow.tenancy.TenantContext.current();
    masterQuery.execute(MasterJpaQueryText.Q_4028, tenant);
    Map<String, Object> result = branding(actor);
    auditEntity("BRANDING_CHANGE", "TENANT_SETTINGS", tenant, Map.of("action", "RESET"));
    return result;
  }

  @Transactional
  public Map<String, Object> uploadBrandingLogo(long actor, MultipartFile file) {
    requireBranding(actor);
    if (file == null || file.isEmpty() || file.getSize() > 1024 * 1024)
      throw error("MSG-84", "Logo phải có dung lượng tối đa 1 MiB", HttpStatus.BAD_REQUEST);
    String filename = Objects.toString(file.getOriginalFilename(), "").toLowerCase(Locale.ROOT);
    String type;
    try {
      byte[] bytes = file.getBytes();
      if (filename.endsWith(".png")) {
        var image = ImageIO.read(new ByteArrayInputStream(bytes));
        if (image == null || image.getWidth() > 1024 || image.getHeight() > 1024)
          throw error("MSG-84", "Logo PNG không hợp lệ hoặc vượt 1024 px", HttpStatus.BAD_REQUEST);
        type = "image/png";
      } else if (filename.endsWith(".jpg") || filename.endsWith(".jpeg")) {
        var image = ImageIO.read(new ByteArrayInputStream(bytes));
        if (image == null || image.getWidth() > 1024 || image.getHeight() > 1024)
          throw error("MSG-84", "Logo JPEG không hợp lệ hoặc vượt 1024 px", HttpStatus.BAD_REQUEST);
        type = "image/jpeg";
      } else if (filename.endsWith(".svg")) {
        String svg = new String(bytes, java.nio.charset.StandardCharsets.UTF_8);
        if (!svg.stripLeading().startsWith("<svg") && !svg.contains("<svg "))
          throw error("MSG-84", "SVG không hợp lệ", HttpStatus.BAD_REQUEST);
        String safe =
            svg.replaceAll("(?is)<script\\b[^>]*>.*?</script\\s*>", "")
                .replaceAll("(?i)\\s+on[a-z]+\\s*=\\s*(\"[^\"]*\"|'[^']*'|[^\\s>]+)", "")
                .replaceAll(
                    "(?i)(href|xlink:href)\\s*=\\s*([\"'])\\s*(javascript:|https?://).*?\\2", "");
        bytes = safe.getBytes(java.nio.charset.StandardCharsets.UTF_8);
        type = "image/svg+xml";
      } else throw error("MSG-84", "Chỉ nhận logo PNG, JPEG hoặc SVG", HttpStatus.BAD_REQUEST);
      String dataUrl = "data:" + type + ";base64," + Base64.getEncoder().encodeToString(bytes);
      String tenantCode = com.doan.sflow.tenancy.TenantContext.current();
      masterQuery.execute(MasterJpaQueryText.Q_4067, dataUrl, tenantCode);
      Map<String, Object> result = branding(actor);
      auditEntity("BRANDING_CHANGE", "TENANT_SETTINGS", tenantCode, Map.of("action", "LOGO_UPLOAD"));
      return result;
    } catch (java.io.IOException ex) {
      throw error("MSG-84", "Không đọc được tệp logo", HttpStatus.BAD_REQUEST);
    }
  }

  private void requireBranding(long actor) {
    if (!hasPermission(actor, "BRANDING_EDIT"))
      throw error("MSG-30", "Thiếu quyền BRANDING_EDIT", HttpStatus.FORBIDDEN);
  }

  private double contrastWithWhite(String color) {
    int r = Integer.parseInt(color.substring(1, 3), 16),
        g = Integer.parseInt(color.substring(3, 5), 16),
        b = Integer.parseInt(color.substring(5, 7), 16);
    double luminance =
        .2126 * linear(r / 255.0) + .7152 * linear(g / 255.0) + .0722 * linear(b / 255.0);
    return Math.round((1.05 / (luminance + .05)) * 100.0) / 100.0;
  }

  private double linear(double c) {
    return c <= .04045 ? c / 12.92 : Math.pow((c + .055) / 1.055, 2.4);
  }

  @Transactional
  public void softDeleteUser(long id, long actor) {
    if (!hasPermission(actor, "USER_EDIT"))
      throw error("MSG-30", "Thiếu quyền USER_EDIT", HttpStatus.FORBIDDEN);
    Map<String, Object> target = user(id);
    ensureNotLastSystemAdmin(id);
    if (id == actor && hasSystemRole(id))
      throw error(
          "MSG-81",
          "Không thể tự xoá tài khoản quản trị cuối cùng",
          HttpStatus.UNPROCESSABLE_ENTITY);
    if (departmentRepository.countByManagerUserIdOrDeputyManagerUserId(id, id) > 0)
      throw error(
          "MSG-83",
          "Hãy chuyển quyền quản lý đơn vị trước khi xoá người dùng",
          HttpStatus.UNPROCESSABLE_ENTITY);
    cancelUserDelegations(id);
    userRepository
        .findById(id)
        .ifPresent(
            entity -> {
              entity.setStatus("INACTIVE");
              entity.setDeletedAt(java.time.OffsetDateTime.now());
              entity.setUpdatedAt(java.time.OffsetDateTime.now());
              userRepository.save(entity);
            });
    audit(actor, "USER_DELETE", id, Map.of("username", target.get("username")));
  }

  @Transactional
  public Map<String, Object> anonymizeUser(long id, long actor, String confirmName, String reason) {
    if (!hasPermission(actor, "USER_EDIT"))
      throw error("MSG-30", "Thiếu quyền USER_EDIT", HttpStatus.FORBIDDEN);
    Map<String, Object> target = user(id);
    if (!Objects.equals(target.get("fullName"), confirmName))
      throw error("MSG-58", "confirmFullName phải khớp chính xác hồ sơ", HttpStatus.BAD_REQUEST);
    if (reason == null || reason.trim().length() < 5 || reason.length() > 500)
      throw error("MSG-58", "reason phải dài 5–500 ký tự", HttpStatus.BAD_REQUEST);
    ensureNotLastSystemAdmin(id);
    if (departmentRepository.countByManagerUserIdOrDeputyManagerUserId(id, id) > 0)
      throw error(
          "MSG-83",
          "Hãy chuyển quyền quản lý đơn vị trước khi ẩn danh",
          HttpStatus.UNPROCESSABLE_ENTITY);
    cancelUserDelegations(id);
    userRepository
        .findById(id)
        .ifPresent(
            entity -> {
              entity.setFullName("Người dùng đã xoá #" + id);
              entity.setUsername("deleted-" + id);
              entity.setEmail("deleted-" + id + "@invalid");
              entity.setPhone(null);
              entity.setGender(null);
              entity.setBirthDate(null);
              entity.setAvatarUrl(null);
              // BE-78: các guard xoá đơn vị/chức danh/vai trò chỉ bỏ qua ANONYMIZED.
              entity.setStatus("ANONYMIZED");
              entity.setDeletedAt(java.time.OffsetDateTime.now());
              entity.setFailedLoginAttempts(0);
              entity.setLockedUntil(null);
              entity.setUpdatedAt(java.time.OffsetDateTime.now());
              userRepository.save(entity);
            });
    audit(actor, "USER_ANONYMIZE", id, Map.of("reason", reason.trim()));
    try {
      if (ragServiceInternalClient.anonymizePersonalData(id) == null) {
        // RBE-16: keep a retryable trace — the chat sessions may still be there.
        audit(actor, "RAG_ANONYMIZE_PENDING", id, Map.of("reason", reason.trim()));
      }
    } catch (RuntimeException ex) {
      audit(actor, "RAG_ANONYMIZE_PENDING", id, Map.of("reason", reason.trim()));
    }
    return user(id);
  }

  private void cancelUserDelegations(long userId) {
    tenantQuery.execute(
        OrgQueryText.Q_95
            + " and (d.delegatorId=?1 or d.delegateId=?2)",
        userId, userId);
  }

  /**
   * BE-92 / RBE-16: flat `PersonalData` for the browser-side PDF, with every subsystem contributing
   * a section. A missing assistant contribution is an error, not a silently incomplete export.
   */
  public Map<String, Object> personalData(long id, long actor) {
    if (!hasPermission(actor, "USER_EDIT"))
      throw error("MSG-30", "Thiếu quyền USER_EDIT", HttpStatus.FORBIDDEN);
    Map<String, Object> profile = user(id);
    List<Map<String, Object>> tickets = tenantQuery.rows(
        OrgQueryText.Q_96
            + OrgQueryText.Q_97
            + OrgQueryText.Q_98,
        id);
    Map<String, Object> assistant = ragServiceInternalClient.fetchPersonalData(id);
    if (assistant == null)
      throw error("MSG-59", "Không xuất được dữ liệu trợ lý; hãy thử lại", HttpStatus.BAD_GATEWAY);
    if (assistant.get("sections") == null)
      assistant = Map.of("module", "assistant", "sections", List.of(
          assistantSection("chatSessions", "Phiên hỏi đáp trợ lý"),
          assistantSection("chatMessages", "Tin nhắn hỏi đáp")));
    Map<String, Object> result = new LinkedHashMap<>();
    // BE-92: gender / dob / department / position are nullable profile columns — Map.of would NPE.
    Map<String, Object> identity = new LinkedHashMap<>();
    identity.put("username", Objects.toString(profile.get("username"), ""));
    identity.put("fullName", Objects.toString(profile.get("fullName"), ""));
    identity.put("gender", profile.get("gender"));
    identity.put("dob", profile.get("dob"));
    result.put("identity", identity);
    result.put("contact", Map.of("email", Objects.toString(profile.get("email"), ""),
        "phone", profile.get("phone") == null ? "" : profile.get("phone")));
    Map<String, Object> organization = new LinkedHashMap<>();
    organization.put("departmentName", profile.get("deptName"));
    organization.put("positionName", profile.get("positionName"));
    result.put("organization", organization);
    result.put("roles", rolesOfUser(id).stream()
        .map(r -> Objects.toString(r.get("roleName"), "")).toList());
    result.put("tickets", tickets);
    long processed = tenantQuery.count(
        OrgQueryText.Q_99, id);
    result.put("processedStepCount", processed);
    result.put("delegations", tenantQuery.rows(
        OrgQueryText.Q_100
            + OrgQueryText.Q_101
            + OrgQueryText.Q_102
            + OrgQueryText.Q_103, id));
    result.put("notifications", tenantQuery.rowsPaged(
        OrgQueryText.Q_104
            + OrgQueryText.Q_105,
        200, 0, id));
    result.put("assistant", assistant);
    result.put("exportedAt", java.time.Instant.now().toString());
    audit(actor, "USER_EXPORT_DATA", id, Map.of("targetUserId", id));
    return result;
  }

  private Map<String, Object> assistantSection(String key, String title) {
    return Map.of("key", key, "title", title, "rows", List.of());
  }

  private boolean hasSystemRole(long id) {
    List<Long> held = heldRoleIds(id);
    if (held.isEmpty()) return false;
    return tenantQuery.exists(OrgQueryText.Q_106, held);
  }

  private void ensureNotLastSystemAdmin(long id) {
    if (!hasSystemRole(id)) return;
    long n =
        tenantQuery.count(
            OrgQueryText.Q_107
                + OrgQueryText.Q_108
                + OrgQueryText.Q_109
                + OrgQueryText.Q_110,
            id);
    if (n == 0)
      throw error(
          "MSG-81",
          "Không thể gỡ người dùng giữ vai trò hệ thống cuối cùng",
          HttpStatus.UNPROCESSABLE_ENTITY);
  }

  private void audit(long actor, String action, long target, Object detail) {
    try {
      String json = new tools.jackson.databind.ObjectMapper().writeValueAsString(detail);
      auditLogRepository.save(auditLog(actor, action, "USER", Long.toString(target), json));
    } catch (Exception ex) {
      throw error("MSG-58", "Không thể ghi nhật ký kiểm toán", HttpStatus.INTERNAL_SERVER_ERROR);
    }
  }

  private TenantAuditLog auditLog(
      long actor, String action, String entityType, String targetId, String detailJson) {
    TenantAuditLog log = new TenantAuditLog();
    log.setActorUserId(actor);
    log.setAction(action);
    log.setEntityType(entityType);
    log.setTargetId(targetId);
    log.setDetail(detailJson);
    log.setCreatedAt(java.time.OffsetDateTime.now());
    return log;
  }

  /**
   * Ghi các thao tác cấu hình doanh nghiệp vào nhật ký tenant (BE-89). Người thực hiện được lấy từ
   * JWT hiện hành; lỗi ghi nhật ký không được làm hỏng thao tác chính.
   */
  private void auditEntity(String action, String entityType, Object target, Object detail) {
    try {
      String json = objectMapper.writeValueAsString(detail == null ? Map.of() : detail);
      auditLogRepository.save(
          auditLog(currentActor(), action, entityType, Objects.toString(target, null), json));
    } catch (Exception ex) {
      log.warn("Không ghi được nhật ký tenant action={} entity={} target={}", action, entityType, target, ex);
    }
  }

  public PageResult<Map<String, Object>> platformAdmins(
      long actor, int page, int size, String status, String q) {
    requirePlatformAdmin(actor);
    if (page < 0 || size < 1 || size > 100)
      throw error("MSG-58", "Tham số phân trang không hợp lệ", HttpStatus.BAD_REQUEST);
    String like = q == null ? null : "%" + q.trim() + "%";
    // Q_112/Q_115 có đúng 6 tham số: cờ trạng thái, trạng thái, cờ tìm kiếm, giá trị tìm kiếm,
    // và hai like (fullName, email). Thêm một like thừa làm lệch cả size/offset gây lỗi 500.
    Object[] args = {
        status != null,
        status == null ? "" : status,
        q != null,
        q == null ? "" : q,
        like == null ? "" : like,
        like == null ? "" : like
    };
    List<Map<String, Object>> data =
        masterQuery.rows(MasterJpaQueryText.Q_113, append(args, size, page * size));
    Long total = masterQuery.scalar(MasterJpaQueryText.Q_115, Long.class, args);
    return PageResult.of(
        data,
        PageMeta.builder()
            .page(page)
            .size(size)
            .totalElements(total == null ? 0 : total)
            .totalPages((int) Math.ceil((total == null ? 0 : total) / (double) size))
            .sort("createdAt,desc")
            .build());
  }

  @Transactional
  public Map<String, Object> createPlatformAdmin(long actor, Map<String, Object> req) {
    requirePlatformAdmin(actor);
    String username = required(req, "username"),
        name = required(req, "fullName"),
        email = required(req, "email");
    if (!username.matches("[A-Za-z0-9._-]{3,50}")
        || name.length() < 3
        || name.length() > 100
        || !email.matches("(?i)^[A-Z0-9._%+-]+@[A-Z0-9.-]+\\.[A-Z]{2,}$"))
      throw error("MSG-58", "Thông tin quản trị viên không hợp lệ", HttpStatus.BAD_REQUEST);
    boolean usernameExists =
        Boolean.TRUE.equals(
            masterQuery.scalar(MasterJpaQueryText.Q_4501, Boolean.class, username));
    boolean emailExists =
        Boolean.TRUE.equals(
            masterQuery.scalar(MasterJpaQueryText.Q_4504, Boolean.class, email));
    if (usernameExists || emailExists) {
      List<FieldErrorDetail> fields = new ArrayList<>();
      if (usernameExists)
        fields.add(
            FieldErrorDetail.builder()
                .key("username")
                .message("Tên đăng nhập đã tồn tại")
                .build());
      if (emailExists)
        fields.add(
            FieldErrorDetail.builder()
                .key("email")
                .message("Địa chỉ email đã tồn tại")
                .build());
      throw new BusinessException(
          "MSG-61",
          "Tên đăng nhập hoặc email đã tồn tại",
          HttpStatus.CONFLICT,
          fields);
    }
    String initial =
        req.get("initialPassword") instanceof String s && !s.isBlank() ? s : randomPassword();
    validateInitialPassword(initial);
    Long id = masterQuery.save(SystemAdmin.builder()
        .username(username).passwordHash(passwordEncoder.encode(initial))
        .fullName(name).email(email).status("ACTIVE").mustChangePassword(true)
        .createdAt(java.time.OffsetDateTime.now()).build()).getId();
    platformAudit(
        actor, "ADMIN_CREATE", Objects.requireNonNull(id), Map.of("username", username));
    boolean mailSent = credentialMailOutbox.enqueuePlatformAdminCredentials(email, name, username, initial, false);
    Map<String, Object> admin = new LinkedHashMap<>();
    admin.put("id", id);
    admin.put("username", username);
    admin.put("fullName", name);
    admin.put("email", email);
    admin.put("status", "ACTIVE");
    // FE SystemAdminCreateResult: { admin: {...SystemAdminRow}, mailSent } (BE-56).
    return Map.of("admin", admin, "mailSent", mailSent);
  }

  @Transactional
  public Map<String, Object> setPlatformAdminStatus(long actor, long id, String status) {
    requirePlatformAdmin(actor);
    if (!Set.of("ACTIVE", "INACTIVE").contains(status))
      throw error("MSG-58", "targetStatus chỉ nhận ACTIVE hoặc INACTIVE", HttpStatus.BAD_REQUEST);
    Map<String, Object> target = platformAdmin(id);
    if ("INACTIVE".equals(status) && "ACTIVE".equals(target.get("status"))) {
      Long remaining =
          masterQuery.scalar(MasterJpaQueryText.Q_4551, Long.class, id);
      if (remaining == null || remaining == 0)
        throw error(
            "MSG-71",
            "Không thể khoá tài khoản quản trị viên đang hoạt động cuối cùng",
            HttpStatus.UNPROCESSABLE_ENTITY);
    }
    masterQuery.execute(MasterJpaQueryText.Q_4402, status, id);
    platformAudit(actor, "ADMIN_LOCK", id, Map.of("status", status));
    return platformAdmin(id);
  }

  @Transactional
  public Map<String, Object> unlockPlatformAdmin(long actor, long id) {
    requirePlatformAdmin(actor);
    Map<String, Object> target = platformAdmin(id);
    masterQuery.execute(MasterJpaQueryText.Q_4411, id);
    platformAudit(actor, "ADMIN_LOCK", id, Map.of("unlocked", true));
    return platformAdmin(id);
  }

  @Transactional
  public Map<String, Object> resetPlatformAdminPassword(long actor, long id) {
    requirePlatformAdmin(actor);
    Map<String, Object> target = platformAdmin(id);
    String password = randomPassword();
    masterQuery.execute(MasterJpaQueryText.Q_4421, passwordEncoder.encode(password), id);
    boolean mailSent = credentialMailOutbox.enqueuePlatformAdminCredentials(
        Objects.toString(target.get("email"), ""),
        Objects.toString(target.get("fullName"), ""),
        Objects.toString(target.get("username"), ""),
        password,
        true);
    // FE chỉ có enum PLATFORM_AUDIT_ACTIONS: đặt lại mật khẩu quản trị ghi là SECURITY_ALERT.
    platformAudit(actor, "SECURITY_ALERT", id, Map.of("username", target.get("username"), "reason", "resetPassword"));
    Map<String, Object> result = new LinkedHashMap<>(platformAdmin(id));
    result.put("mailSent", mailSent);
    return result;
  }

  private void requirePlatformAdmin(long actor) {
    Long n =
        masterQuery.scalar(MasterJpaQueryText.Q_4599, Long.class, actor);
    if (n == null || n == 0)
      throw error(
          "MSG-30",
          "Chỉ quản trị viên nền tảng đang hoạt động được phép thực hiện",
          HttpStatus.FORBIDDEN);
  }

  private Map<String, Object> platformAdmin(long id) {
    try {
      return masterQuery.row(MasterJpaQueryText.Q_4579, id);
    } catch (org.springframework.dao.EmptyResultDataAccessException e) {
      throw error("MSG-32", "Không tìm thấy quản trị viên", HttpStatus.NOT_FOUND);
    }
  }

  private String randomPassword() {
    String alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz23456789!@#$%";
    java.security.SecureRandom random = new java.security.SecureRandom();
    StringBuilder b = new StringBuilder();
    for (int i = 0; i < 16; i++) b.append(alphabet.charAt(random.nextInt(alphabet.length())));
    return b.toString();
  }

  private void validateInitialPassword(String value) {
    if (value.length() < 8
        || value.length() > 128
        || value.chars().noneMatch(Character::isLetter)
        || value.chars().noneMatch(Character::isDigit))
      throw error(
          "MSG-25",
          "Mật khẩu phải có ít nhất 8 ký tự, gồm chữ cái và chữ số",
          HttpStatus.BAD_REQUEST);
  }

  private void platformAudit(long actor, String action, long target, Object detail) {
    platformAudit(actor, action, target, null, detail);
  }

  /**
   * Ghi nhật ký nền tảng. `detail` luôn mang `targetId`, `targetType` và `tenantId` (khi thao tác
   * gắn doanh nghiệp) để trang nhật ký mở được đối tượng bị tác động (BE-10).
   */
  private void platformAudit(long actor, String action, long target, Long tenantId, Object detail) {
    try {
      Map<String, Object> enriched = new LinkedHashMap<>();
      if (detail instanceof Map<?, ?> map) enriched.putAll((Map<? extends String, ?>) map);
      enriched.put("targetId", Long.toString(target));
      enriched.put("targetType", platformAuditTargetType(action));
      if (tenantId != null) enriched.put("tenantId", Long.toString(tenantId));
      String json = new tools.jackson.databind.ObjectMapper().writeValueAsString(enriched);
      masterQuery.execute(MasterJpaQueryText.Q_4488, actor, action, json);
    } catch (Exception ex) {
      throw error("MSG-58", "Không thể ghi nhật ký nền tảng", HttpStatus.INTERNAL_SERVER_ERROR);
    }
  }

  private String platformAuditTargetType(String action) {
    if (action.startsWith("TENANT") || "DATA_DELETE".equals(action)) return "TENANT";
    if (action.startsWith("PACKAGE")) return "PACKAGE";
    if (action.startsWith("INVOICE") || "PAYMENT_RECONCILE".equals(action)) return "INVOICE";
    if (action.startsWith("ADMIN")) return "ADMIN";
    if (action.startsWith("BACKUP") || action.startsWith("RESTORE")) return "BACKUP";
    return null;
  }

  /** BE-10: audit detail is a JSON string on the master DB; tolerate already-parsed maps too. */
  private Map<?, ?> parseAuditDetail(Object detail) {
    if (detail instanceof Map<?, ?> map) return map;
    if (!(detail instanceof String text) || text.isBlank()) return Map.of();
    try {
      Map<?, ?> parsed = objectMapper.readValue(text, Map.class);
      return parsed == null ? Map.of() : parsed;
    } catch (Exception ex) {
      log.debug("Platform audit detail is not valid JSON; leaving target fields empty");
      return Map.of();
    }
  }

  public List<Map<String, Object>> orgLevels() {
    return tenantQuery.rows(
        OrgQueryText.Q_116
            + OrgQueryText.Q_117
            + OrgQueryText.Q_118);
  }

  @Transactional
  public Map<String, Object> createOrgLevel(Map<String, Object> req) {
    String name = required(req, "levelName");
    if (orgLevelRepository.count() >= 5)
      throw error("MSG-72", "Không thể tạo quá 5 cấp tổ chức", HttpStatus.UNPROCESSABLE_ENTITY);
    if (orgLevelRepository.existsByLevelNameIgnoreCase(name))
      throw error("MSG-61", "Tên cấp tổ chức đã tồn tại", HttpStatus.BAD_REQUEST);
    OrgLevel last = orgLevelRepository.findFirstByOrderByLevelOrderDesc();
    int order = last == null ? 1 : last.getLevelOrder() + 1;
    OrgLevel entity = new OrgLevel();
    entity.setLevelName(name);
    entity.setLevelOrder(order);
    entity.setDescription((String) req.get("description"));
    Map<String, Object> created = orgLevel(orgLevelRepository.save(entity).getId());
    auditEntity("ORG_CHANGE", "ORG_LEVEL", created.get("id"), Map.of("action", "CREATE", "name", name));
    return created;
  }

  @Transactional
  public Map<String, Object> updateOrgLevel(long id, Map<String, Object> req) {
    Map<String, Object> old = orgLevel(id);
    String name = Objects.toString(req.getOrDefault("levelName", old.get("levelName")));
    if (orgLevelRepository.existsByLevelNameIgnoreCaseAndIdNot(name, id))
      throw error("MSG-61", "Tên cấp tổ chức đã tồn tại", HttpStatus.BAD_REQUEST);
    orgLevelRepository
        .findById(id)
        .ifPresent(
            entity -> {
              entity.setLevelName(name);
              entity.setDescription(
                  Objects.toString(req.getOrDefault("description", old.get("description")), null));
              orgLevelRepository.save(entity);
            });
    Map<String, Object> updated = orgLevel(id);
    auditEntity("ORG_CHANGE", "ORG_LEVEL", id, Map.of("action", "UPDATE", "name", name));
    return updated;
  }

  @Transactional
  public List<Map<String, Object>> reorderOrgLevels(List<Long> ids) {
    List<Long> existing =
        tenantQuery.scalars(OrgQueryText.Q_119, Long.class);
    if (ids == null
        || ids.size() != existing.size()
        || new HashSet<>(ids).size() != ids.size()
        || !new HashSet<>(ids).equals(new HashSet<>(existing)))
      throw error(
          "MSG-58",
          "orderedIds phải chứa chính xác một lần tất cả cấp tổ chức",
          HttpStatus.BAD_REQUEST);
    for (int i = 0; i < ids.size(); i++) {
      OrgLevel level = orgLevelRepository.findById(ids.get(i)).orElseThrow(() -> error("MSG-32", "Không tìm thấy dữ liệu", HttpStatus.NOT_FOUND));
      level.setLevelOrder(i + 1);
      orgLevelRepository.save(level);
    }
    List<Map<String, Object>> result = orgLevels();
    auditEntity("ORG_CHANGE", "ORG_LEVEL", null, Map.of("action", "REORDER", "orderedIds", ids));
    return result;
  }

  @Transactional
  public void deleteOrgLevel(long id) {
    orgLevel(id);
    long used = departmentRepository.countByOrgLevelId(id);
    if (used > 0)
      throw error(
          "MSG-74",
          "Không thể xóa cấp tổ chức đang được đơn vị sử dụng",
          HttpStatus.UNPROCESSABLE_ENTITY);
    orgLevelRepository.findById(id).ifPresent(orgLevelRepository::delete);
    auditEntity("ORG_CHANGE", "ORG_LEVEL", id, Map.of("action", "DELETE"));
  }

  public Map<String, Object> orgLevel(long id) {
    List<Map<String, Object>> rows = tenantQuery.rows(
        OrgQueryText.Q_116
            + OrgQueryText.Q_120, id);
    if (rows.isEmpty()) throw error("MSG-32", "Không tìm thấy dữ liệu", HttpStatus.NOT_FOUND);
    return rows.getFirst();
  }

  public List<Map<String, Object>> departmentTree() {
    requireOrgPermission("ORG_VIEW");
    List<Map<String, Object>> sourceRows =
        tenantQuery.rows(
            OrgQueryText.Q_121
                + "d.orgLevel.id as levelId,l.levelOrder as levelOrder,l.levelName as levelName,"
                + "d.parent.id as parentId,p.name as parentName,"
                + "d.managerUserId as managerId,m.fullName as managerName,"
                + "d.deputyManagerUserId as deputyManagerId,dm.fullName as deputyManagerName,"
                + OrgQueryText.Q_122
                + " and u.status='ACTIVE') as memberCount,"
                + OrgQueryText.Q_123
                + OrgQueryText.Q_124
                + OrgQueryText.Q_125
                + OrgQueryText.Q_126
                + OrgQueryText.Q_127
                + OrgQueryText.Q_128);
    List<Map<String, Object>> rows = new ArrayList<>();
    Map<Long, Map<String, Object>> byId = new LinkedHashMap<>();
    for (Map<String, Object> source : sourceRows) {
      Map<String, Object> node = new LinkedHashMap<>();
      node.put("id", source.get("id"));
      node.put("deptCode", source.get("deptCode"));
      node.put("deptName", source.get("deptName"));
      node.put("description", source.get("description"));
      Map<String, Object> level = new LinkedHashMap<>();
      level.put("id", source.get("levelId"));
      level.put("levelOrder", source.get("levelOrder"));
      level.put("levelName", source.get("levelName"));
      node.put("level", level);
      node.put("parent", source.get("parentId") == null ? null : Map.of(
          "id", source.get("parentId"), "deptName", source.get("parentName")));
      node.put("manager", personRef(source.get("managerId"), source.get("managerName")));
      node.put("deputyManager", personRef(source.get("deputyManagerId"), source.get("deputyManagerName")));
      node.put("memberCount", source.get("memberCount"));
      node.put("childCount", source.get("childCount"));
      node.put("children", new ArrayList<Map<String, Object>>());
      rows.add(node);
      byId.put(((Number) source.get("id")).longValue(), node);
    }
    List<Map<String, Object>> roots = new ArrayList<>();
    for (int i = 0; i < rows.size(); i++) {
      Map<String, Object> node = rows.get(i);
      Object parent = sourceRows.get(i).get("parentId");
      if (parent instanceof Number n && byId.containsKey(n.longValue()))
        ((List<Map<String, Object>>) byId.get(n.longValue()).get("children")).add(node);
      else roots.add(node);
    }
    return roots;
  }

  private Map<String, Object> personRef(Object id, Object fullName) {
    if (id == null) return null;
    Map<String, Object> person = new LinkedHashMap<>();
    person.put("id", id);
    person.put("fullName", fullName);
    return person;
  }

  public PageResult<Map<String, Object>> pagedDepartments(
      int page, int size, Long levelId, Long parentId, String q, String sort) {
    requireOrgPermission("ORG_VIEW");
    if (page < 0 || size < 1 || size > 100)
      throw error("MSG-58", "Tham số phân trang không hợp lệ", HttpStatus.BAD_REQUEST);
    String[] parts = sort == null ? new String[] {"deptName", "asc"} : sort.split(",", -1);
    Map<String, String> cols = Map.of("deptCode", "d.code", "deptName", "d.name");
    String col = cols.get(parts[0]);
    if (col == null || parts.length != 2 || !Set.of("asc", "desc").contains(parts[1]))
      throw error("MSG-58", "Tham số sort không hợp lệ", HttpStatus.BAD_REQUEST);
    List<String> conditions = new ArrayList<>();
    List<Object> args = new ArrayList<>();
    if (levelId != null) {
      conditions.add("d.orgLevel.id=?" + (args.size() + 1));
      args.add(levelId);
    }
    if (parentId != null) {
      conditions.add("d.parent.id=?" + (args.size() + 1));
      args.add(parentId);
    }
    if (q != null && !q.isBlank()) {
      String like = "%" + q.trim() + "%";
      conditions.add("(lower(d.name) like lower(?" + (args.size() + 1) + ")"
          + " or lower(coalesce(d.code,'')) like lower(?" + (args.size() + 2) + "))");
      args.add(like);
      args.add(like);
    }
    String where = conditions.isEmpty() ? "" : OrgQueryText.Q_88 + String.join(" and ", conditions);
    String base =
        OrgQueryText.Q_129
            + OrgQueryText.Q_126
            + OrgQueryText.Q_127;
    String select =
        OrgQueryText.Q_121
            + "d.orgLevel.id as levelId,l.levelName as levelName,d.parent.id as parentId,p.name as parentName,"
            + "d.managerUserId as managerId,m.fullName as managerName,"
            + "d.deputyManagerUserId as deputyManagerId,dm.fullName as deputyManagerName,"
            + OrgQueryText.Q_130
            + OrgQueryText.Q_131;
    List<Map<String, Object>> data =
        tenantQuery.rowsPaged(
            select + base + where + OrgQueryText.Q_32 + col + " " + parts[1] + ",d.id",
            size, page * size, args.toArray());
    long total = tenantQuery.count(OrgQueryText.Q_132 + base + where, args.toArray());
    return PageResult.of(
        data,
        PageMeta.builder()
            .page(page)
            .size(size)
            .totalElements(total)
            .totalPages((int) Math.ceil(total / (double) size))
            .sort(parts[0] + "," + parts[1])
            .build());
  }

  @Transactional
  public Map<String, Object> createDepartment(Map<String, Object> request) {
    requireOrgPermission("ORG_EDIT");
    if (request == null)
      throw error("MSG-58", "Nội dung đơn vị là bắt buộc", HttpStatus.BAD_REQUEST);
    // BE-110: validate before deriving the level so null/blank fields cannot corrupt the tree.
    Object rawName = request.containsKey("deptName") ? request.get("deptName") : request.get("name");
    Object rawCode = request.containsKey("deptCode") ? request.get("deptCode") : request.get("code");
    Long parent = number(request.get("parentId"));
    boolean rootAllowed = departmentRepository.countByParentIsNull() == 0;
    DepartmentInput input =
        validateDepartmentInput(rawName, rawCode, request.get("levelId"), parent, rootAllowed);
    String name = input.name();
    String deptCode = input.code();
    // Mã đơn vị duy nhất trong doanh nghiệp — trùng trả 409 kèm ô lỗi (BE-54).
    lockDepartmentCode(deptCode);
    if (departmentRepository.existsByCodeIgnoreCase(deptCode))
      throw duplicateCode("deptCode", "Mã đơn vị đã tồn tại");
    int level = 1;
    if (parent != null) {
      Map<String, Object> p = department(parent);
      level = ((Number) p.get("level")).intValue() + 1;
      if (level > 5)
        throw error(
            "MSG-52", "Cây phòng ban không được vượt quá 5 cấp", HttpStatus.UNPROCESSABLE_ENTITY);
    }
    int departmentLevel = level;
    OrgLevel levelEntity =
        orgLevelRepository.findByLevelOrder(departmentLevel).orElseThrow(() ->
            error("MSG-76", "Chưa cấu hình cấp tổ chức tương ứng", HttpStatus.UNPROCESSABLE_ENTITY));
    if (input.levelId().longValue() != levelEntity.getId())
      throw error(
          "MSG-76",
          "Cấp của đơn vị phải liền sau cấp của đơn vị cha",
          HttpStatus.UNPROCESSABLE_ENTITY);
    Department entity = new Department();
    entity.setName(name);
    entity.setParent(parent == null ? null : departmentRepository.findById(parent).orElseThrow(() -> error("MSG-32", "Không tìm thấy dữ liệu", HttpStatus.NOT_FOUND)));
    entity.setCode(deptCode);
    entity.setLevel(departmentLevel);
    entity.setOrgLevel(levelEntity);
    entity.setDescription((String) request.get("description"));
    entity.setManagerUserId(number(request.get("managerId")));
    entity.setDeputyManagerUserId(number(request.get("deputyManagerId")));
    entity.setSortOrder(number(request.getOrDefault("sortOrder", 0)).intValue());
    entity.setCreatedAt(java.time.OffsetDateTime.now());
    Map<String, Object> created = department(departmentRepository.save(entity).getId());
    auditEntity("ORG_CHANGE", "DEPARTMENT", created.get("id"), Map.of("action", "CREATE", "name", name));
    return created;
  }

  public Map<String, Object> department(long id) {
    requireOrgPermission("ORG_VIEW");
    List<Map<String, Object>> rows = tenantQuery.rows(
        OrgQueryText.Q_121
            + "d.level as level,d.orgLevel.id as levelId,l.levelName as levelName,"
            + "d.parent.id as parentId,d.managerUserId as managerId,"
            + "d.deputyManagerUserId as deputyManagerId,d.sortOrder as sortOrder"
            + OrgQueryText.Q_133, id);
    if (rows.isEmpty()) throw error("MSG-32", "Không tìm thấy dữ liệu", HttpStatus.NOT_FOUND);
    return rows.getFirst();
  }

  @Transactional
  public Map<String, Object> updateDepartment(long id, Map<String, Object> request) {
    requireOrgPermission("ORG_EDIT");
    if (request == null)
      throw error("MSG-58", "Nội dung đơn vị là bắt buộc", HttpStatus.BAD_REQUEST);
    Map<String, Object> old = department(id);
    // BE-110: an explicitly null field is an error, not a request to clear the column.
    Object rawName =
        request.containsKey("deptName")
            ? request.get("deptName")
            : request.containsKey("name") ? request.get("name") : old.get("deptName");
    Object rawCode =
        request.containsKey("deptCode")
            ? request.get("deptCode")
            : request.containsKey("code") ? request.get("code") : old.get("deptCode");
    Object rawLevelId =
        request.containsKey("levelId") ? request.get("levelId") : old.get("levelId");
    Long parent =
        request.containsKey("parentId")
            ? number(request.get("parentId"))
            : (old.get("parentId") instanceof Number n ? n.longValue() : null);
    boolean rootAllowed = old.get("parentId") == null;
    DepartmentInput input =
        validateDepartmentInput(rawName, rawCode, rawLevelId, parent, rootAllowed);
    String name = input.name();
    if (parent != null && (parent == id || isDescendant(parent, id)))
      throw error(
          "MSG-75",
          "Không thể chuyển đơn vị xuống bên dưới chính nó",
          HttpStatus.UNPROCESSABLE_ENTITY);
    int level = 1;
    if (parent != null) level = ((Number) department(parent).get("level")).intValue() + 1;
    if (level > 5)
      throw error(
          "MSG-76", "Cây đơn vị không được vượt quá 5 cấp", HttpStatus.UNPROCESSABLE_ENTITY);
    OrgLevel levelEntity =
        orgLevelRepository.findByLevelOrder(level).orElseThrow(() ->
            error("MSG-76", "Chưa cấu hình cấp tổ chức tương ứng", HttpStatus.UNPROCESSABLE_ENTITY));
    if (input.levelId().longValue() != levelEntity.getId())
      throw error(
          "MSG-76",
          "Cấp của đơn vị phải liền sau cấp của đơn vị cha",
          HttpStatus.UNPROCESSABLE_ENTITY);
    Department entity = departmentRepository.findById(id).orElseThrow(() -> error("MSG-32", "Không tìm thấy dữ liệu", HttpStatus.NOT_FOUND));
    entity.setName(name);
    entity.setParent(parent == null ? null : departmentRepository.findById(parent).orElseThrow(() -> error("MSG-32", "Không tìm thấy dữ liệu", HttpStatus.NOT_FOUND)));
    entity.setCode(input.code());
    entity.setLevel(level);
    entity.setOrgLevel(levelEntity);
    entity.setDescription(
        Objects.toString(request.getOrDefault("description", old.get("description")), null));
    entity.setManagerUserId(number(request.getOrDefault("managerId", old.get("managerId"))));
    entity.setDeputyManagerUserId(number(request.getOrDefault("deputyManagerId", old.get("deputyManagerId"))));
    entity.setSortOrder(number(request.getOrDefault("sortOrder", old.get("sortOrder"))).intValue());
    departmentRepository.save(entity);
    Map<String, Object> updated = department(id);
    auditEntity("ORG_CHANGE", "DEPARTMENT", id, Map.of("action", "UPDATE", "name", name));
    return updated;
  }

  @Transactional
  public Map<String, Object> moveDepartment(long id, Map<String, Object> request) {
    Map<String, Object> current = department(id);
    Long parent = number(request.get("parentId"));
    if (parent != null && (parent == id || isDescendant(parent, id)))
      throw error(
          "MSG-75",
          "Không thể chuyển đơn vị xuống bên dưới chính nó",
          HttpStatus.UNPROCESSABLE_ENTITY);
    int level = parent == null ? 1 : ((Number) department(parent).get("level")).intValue() + 1;
    List<Department> subtree = subtree(id);
    int minLevel = subtree.stream().mapToInt(Department::getLevel).min().orElse(level);
    int maxLevel = subtree.stream().mapToInt(Department::getLevel).max().orElse(level);
    int branchDepth = maxLevel - minLevel;
    if (level + branchDepth > 5)
      throw error("MSG-76", "Nhánh đơn vị vượt quá 5 cấp", HttpStatus.UNPROCESSABLE_ENTITY);
    orgLevelRepository.findByLevelOrder(level).orElseThrow(() ->
        error("MSG-76", "Chưa cấu hình cấp tổ chức tương ứng", HttpStatus.UNPROCESSABLE_ENTITY));
    // Chụp cây CŨ trước khi đổi parent của root: SQL cũ tính depth theo cây trước move.
    Map<Long, Long> oldParentByDepartment = new HashMap<>();
    for (Department all : departmentRepository.findAll())
      oldParentByDepartment.put(all.getId(), all.getParent() == null ? null : all.getParent().getId());
    Department entity = departmentRepository.findById(id).orElseThrow(() -> error("MSG-32", "Không tìm thấy dữ liệu", HttpStatus.NOT_FOUND));
    entity.setParent(parent == null ? null : departmentRepository.findById(parent).orElseThrow(() -> error("MSG-32", "Không tìm thấy dữ liệu", HttpStatus.NOT_FOUND)));
    departmentRepository.save(entity);
    for (Department node : subtree) {
      // SQL cũ dùng depth trong cây (root = 0) và join org_levels: thiếu cấp thì bỏ qua node đó.
      int depth = 0;
      Long cursor = node.getId();
      while (cursor != null && !cursor.equals(id) && depth < 100) {
        cursor = oldParentByDepartment.get(cursor);
        depth++;
      }
      int targetLevel = level + depth;
      OrgLevel nodeLevel = orgLevelRepository.findByLevelOrder(targetLevel).orElse(null);
      if (nodeLevel == null) continue;
      node.setLevel(targetLevel);
      node.setOrgLevel(nodeLevel);
      departmentRepository.save(node);
    }
    Map<String, Object> moved = department(id);
    auditEntity("ORG_CHANGE", "DEPARTMENT", id, Map.of("action", "MOVE", "parentId", parent));
    return moved;
  }

  @Transactional
  public void deleteDepartment(long id) {
    requireOrgPermission("ORG_EDIT");
    department(id);
    long count = departmentRepository.countByParentId(id)
        + tenantQuery.count(OrgQueryText.Q_134, id);
    if (count > 0)
      throw error(
          "MSG-77",
          "Không thể xóa đơn vị đang có nhân viên hoặc đơn vị con",
          HttpStatus.UNPROCESSABLE_ENTITY);
    tenantQuery.execute(
        OrgQueryText.Q_135, id);
    departmentRepository.findById(id).ifPresent(departmentRepository::delete);
    auditEntity("ORG_CHANGE", "DEPARTMENT", id, Map.of("action", "DELETE"));
  }

  private boolean isDescendant(long candidate, long ancestor) {
    return subtree(ancestor).stream().anyMatch(d -> d.getId() == candidate);
  }

  /** Cây con tính từ một đơn vị — thay recursive CTE bằng một lần đọc danh sách đơn vị. */
  private List<Department> subtree(long rootId) {
    List<Department> all = departmentRepository.findAll();
    Map<Long, List<Department>> children = new HashMap<>();
    for (Department department : all) {
      Long parentId = department.getParent() == null ? null : department.getParent().getId();
      children.computeIfAbsent(parentId == null ? -1L : parentId, key -> new ArrayList<>())
          .add(department);
    }
    List<Department> result = new ArrayList<>();
    Deque<Long> queue = new ArrayDeque<>();
    queue.add(rootId);
    while (!queue.isEmpty()) {
      Long current = queue.removeFirst();
      for (Department child : children.getOrDefault(current, List.of())) {
        result.add(child);
        queue.addLast(child.getId());
      }
    }
    Department root = all.stream().filter(d -> d.getId() == rootId).findFirst().orElse(null);
    if (root != null) result.add(0, root);
    return result;
  }

  public List<Map<String, Object>> members(long id) {
    requireOrgPermission("ORG_VIEW");
    department(id);
    return tenantQuery.rows(
        OrgQueryText.Q_136
            + OrgQueryText.Q_137,
        id);
  }

  public List<Map<String, Object>> positions() {
    return tenantQuery.rows(
        OrgQueryText.Q_138);
  }

  public PageResult<Map<String, Object>> pagedPositionContract(int page, int size, Long departmentId) {
    if (page < 0 || size < 1 || size > 100)
      throw error("MSG-58", "Tham số phân trang không hợp lệ", HttpStatus.BAD_REQUEST);
    String filter = departmentId == null ? "" : OrgQueryText.Q_139;
    String order = OrgQueryText.Q_140;
    List<Long> ids = departmentId == null
        ? tenantQuery.scalarsPaged(OrgQueryText.Q_141 + order, Long.class, size, page * size)
        : tenantQuery.scalarsPaged(OrgQueryText.Q_141 + filter + order, Long.class, size, page * size, departmentId);
    long count = departmentId == null
        ? tenantQuery.count(OrgQueryText.Q_142)
        : tenantQuery.count(OrgQueryText.Q_142 + filter, departmentId);
    List<Map<String, Object>> data = ids.stream().map(this::positionContract).toList();
    return PageResult.of(data, PageMeta.builder().page(page).size(size)
        .totalElements(count).totalPages((int) Math.ceil(count / (double) size))
        .sort("rankLevel,asc").build());
  }

  public Map<String, Object> positionContract(long id) { return positionContract(id, true); }

  private Map<String, Object> positionContract(long id, boolean required) {
    List<Map<String, Object>> rows = tenantQuery.rows(
        OrgQueryText.Q_143
            + "p.rankLevel as rankLevel,p.department.id as departmentId,d.name as departmentName,"
            + "p.description as description,"
            + OrgQueryText.Q_144
            + OrgQueryText.Q_145, id);
    if (rows.isEmpty()) {
      if (required) throw error("MSG-32", "Không tìm thấy chức danh", HttpStatus.NOT_FOUND);
      return Map.of();
    }
    Map<String, Object> row = new LinkedHashMap<>(rows.getFirst());
    Object deptId = row.remove("departmentId"), deptName = row.remove("departmentName");
    row.put("department", deptId == null ? null : Map.of("id", deptId, "deptName", deptName));
    Long positionId = ((Number) row.get("id")).longValue();
    row.put("defaultRoles", tenantQuery.rows(
        OrgQueryText.Q_146
            + OrgQueryText.Q_147, positionId));
    return row;
  }

  @Transactional
  public Map<String, Object> createPosition(Map<String, Object> req) {
    String code = required(req, "positionCode");
    String name = required(req, "positionName");
    int rank = Math.toIntExact(number(req.get("rankLevel")) == null ? 99L : number(req.get("rankLevel")));
    if (rank < 1 || rank > 99) throw error("MSG-58", "rankLevel phải từ 1 đến 99", HttpStatus.BAD_REQUEST);
    if (positionRepository.existsByPositionCodeIgnoreCase(code))
      throw duplicateCode("positionCode", "Mã chức danh đã được dùng: " + code);
    Position entity = new Position();
    entity.setPositionCode(code);
    entity.setName(name);
    entity.setRankLevel(rank);
    entity.setDescription((String) req.get("description"));
    entity.setCreatedAt(java.time.OffsetDateTime.now());
    Long departmentId = number(req.get("departmentId"));
    if (departmentId != null) entity.setDepartment(departmentRepository.getReferenceById(departmentId));
    long id = positionRepository.save(entity).getId();
    replacePositionRoles(id, req.get("defaultRoleIds"));
    Map<String, Object> result = positionContract(id);
    result.put("rankWarning", null);
    auditEntity("ORG_CHANGE", "POSITION", id, Map.of("action", "CREATE", "code", code));
    return result;
  }

  public Map<String, Object> position(long id) {
    return oneRow(
        OrgQueryText.Q_148, id);
  }

  @Transactional
  public Map<String, Object> updatePosition(long id, Map<String, Object> req) {
    Map<String, Object> old = positionContract(id);
    int rank = Math.toIntExact(number(req.getOrDefault("rankLevel", old.get("rankLevel"))).longValue());
    if (rank < 1 || rank > 99) throw error("MSG-58", "rankLevel phải từ 1 đến 99", HttpStatus.BAD_REQUEST);
    Object department = req.containsKey("departmentId") ? number(req.get("departmentId")) :
        old.get("department") == null ? null : ((Map<?, ?>) old.get("department")).get("id");
    Position entity = positionRepository.findById(id).orElseThrow(() -> error("MSG-32", "Không tìm thấy dữ liệu", HttpStatus.NOT_FOUND));
    entity.setName(Objects.toString(req.getOrDefault("positionName", old.get("positionName"))));
    entity.setRankLevel(rank);
    entity.setDepartment(department == null ? null : departmentRepository.getReferenceById(((Number) department).longValue()));
    entity.setDescription((String) req.getOrDefault("description", old.get("description")));
    positionRepository.save(entity);
    if (req.containsKey("defaultRoleIds")) replacePositionRoles(id, req.get("defaultRoleIds"));
    Map<String, Object> result = positionContract(id);
    result.put("rankWarning", null);
    auditEntity("ORG_CHANGE", "POSITION", id, Map.of("action", "UPDATE"));
    return result;
  }

  private void replacePositionRoles(long positionId, Object raw) {
    tenantQuery.execute(OrgQueryText.Q_149, positionId);
    if (!(raw instanceof Collection<?> values)) return;
    for (Object value : values) {
      Long roleId = number(value);
      if (roleId == null) throw error("MSG-58", "defaultRoleIds phải chứa id số", HttpStatus.BAD_REQUEST);
      role(roleId);
      // Giữ đúng ngữ nghĩa `on conflict do nothing` của prod: check-then-insert có thể trùng khi
      // hai request cấp cùng một vai trò cho chức danh trong cùng lúc.
      tenantQuery.nativeUpdate(OrgQueryText.Q_150, positionId, roleId);
    }
    // Vai trò mặc định của chức danh đổi → quyền kế thừa của mọi người giữ chức danh đổi.
    for (Long holder : tenantQuery.scalars(OrgQueryText.Q_152, Long.class, positionId))
      authServiceInternalClient.evictPermissionCache(holder);
  }

  @Transactional
  public void deletePosition(long id) {
    position(id);
    long count = tenantQuery.count(OrgQueryText.Q_153, id);
    if (count > 0)
      throw error("MSG-34", "Chức danh đang có người giữ", HttpStatus.CONFLICT);
    tenantQuery.execute(OrgQueryText.Q_154, id);
    tenantQuery.execute(OrgQueryText.Q_149, id);
    positionRepository.deleteById(id);
    auditEntity("ORG_CHANGE", "POSITION", id, Map.of("action", "DELETE"));
  }

  public List<Map<String, Object>> roles() {
    List<Map<String, Object>> result = new ArrayList<>();
    for (Map<String, Object> row : tenantQuery.rows(
        OrgQueryText.Q_155)) {
      Map<String, Object> copy = new LinkedHashMap<>(row);
      copy.put("permissions", permissionCodesOf(((Number) row.get("id")).longValue()));
      result.add(copy);
    }
    return result;
  }

  public PageResult<Map<String, Object>> pagedRoleContract(int page, int size, String sort) {
    if (page < 0 || size < 1 || size > 100)
      throw error("MSG-58", "Tham số phân trang không hợp lệ", HttpStatus.BAD_REQUEST);
    String order = "roleName".equals(sort) ? "r.name" : "r.createdAt";
    List<Long> ids = tenantQuery.scalarsPaged(OrgQueryText.Q_156 + order + ",r.id", Long.class, size, page * size);
    long count = tenantQuery.count(OrgQueryText.Q_157);
    List<Map<String, Object>> data = ids.stream().map(this::roleContract).toList();
    return PageResult.of(data, PageMeta.builder().page(page).size(size)
        .totalElements(count).totalPages((int) Math.ceil(count / (double) size))
        .sort(("roleName".equals(sort) ? "roleName" : "createdAt") + ",asc").build());
  }

  public Map<String, Object> roleContract(long id) {
    List<Map<String, Object>> rows = tenantQuery.rows(
        OrgQueryText.Q_158
            + OrgQueryText.Q_159, id);
    if (rows.isEmpty()) throw error("MSG-32", "Không tìm thấy vai trò", HttpStatus.NOT_FOUND);
    Map<String, Object> result = new LinkedHashMap<>(rows.getFirst());
    result.put("permissionCount", tenantQuery.count(OrgQueryText.Q_160, id));
    Set<Long> holders = new LinkedHashSet<>(tenantQuery.scalars(
        OrgQueryText.Q_161, Long.class, id));
    holders.addAll(tenantQuery.scalars(
        OrgQueryText.Q_162,
        Long.class, id));
    result.put("holderCount", (long) holders.size());
    String permissions = String.join(",", permissionCodesOf(id));
    result.put("permissionList", permissions);
    String codes = Objects.toString(result.remove("permissionList"), "");
    result.put("permissionCodes", codes.isBlank() ? List.of() : List.of(codes.split(",")));
    return result;
  }

  public Map<String, Object> role(long id) {
    Map<String, Object> row = oneRow(
        OrgQueryText.Q_163,
        id);
    row.put("permissions", permissionCodesOf(id));
    return row;
  }

  /** Mã quyền của một vai trò, theo thứ tự ổn định để giữ đúng `string_agg(... order by ...)` trước đây. */
  private List<String> permissionCodesOf(long roleId) {
    return tenantQuery.scalars(
        OrgQueryText.Q_164,
        String.class, roleId);
  }

  public List<String> permissionCodes() {
    return List.of("ORG_VIEW","ORG_EDIT","ORG_LEVEL_EDIT","POSITION_VIEW","POSITION_EDIT",
        "USER_VIEW","USER_CREATE","USER_EDIT","USER_LOCK","USER_RESET_PASSWORD","ROLE_VIEW","ROLE_EDIT",
        "CATEGORY_EDIT","FORM_VIEW","FORM_CREATE","FORM_EDIT","FORM_PUBLISH","FORM_ARCHIVE",
        "WORKFLOW_VIEW","WORKFLOW_EDIT","WORKFLOW_PUBLISH","ASSIGNMENT_RULE_EDIT","TICKET_CREATE",
        "TICKET_VIEW_OWN","TICKET_VIEW_DEPT","TICKET_VIEW_ALL","TICKET_APPROVE","TICKET_PROCESS",
        "TICKET_FORWARD","TICKET_REASSIGN","DELEGATION_MANAGE","REPORT_VIEW","REPORT_EXPORT",
        "KNOWLEDGE_MANAGE","KNOWLEDGE_QUERY","AUDIT_VIEW","BRANDING_EDIT");
  }

  public List<Map<String, Object>> permissionGroups() {
    Map<String, List<String>> groups = new LinkedHashMap<>();
    groups.put("organization", List.of("ORG_VIEW","ORG_EDIT","ORG_LEVEL_EDIT","POSITION_VIEW","POSITION_EDIT"));
    groups.put("people", List.of("USER_VIEW","USER_CREATE","USER_EDIT","USER_LOCK","USER_RESET_PASSWORD"));
    groups.put("access", List.of("ROLE_VIEW","ROLE_EDIT"));
    groups.put("form", List.of("CATEGORY_EDIT","FORM_VIEW","FORM_CREATE","FORM_EDIT","FORM_PUBLISH","FORM_ARCHIVE"));
    groups.put("workflow", List.of("WORKFLOW_VIEW","WORKFLOW_EDIT","WORKFLOW_PUBLISH","ASSIGNMENT_RULE_EDIT"));
    groups.put("ticket", List.of("TICKET_CREATE","TICKET_VIEW_OWN","TICKET_VIEW_DEPT","TICKET_VIEW_ALL","TICKET_APPROVE","TICKET_PROCESS","TICKET_FORWARD","TICKET_REASSIGN","DELEGATION_MANAGE"));
    groups.put("report", List.of("REPORT_VIEW","REPORT_EXPORT"));
    groups.put("assistant", List.of("KNOWLEDGE_MANAGE","KNOWLEDGE_QUERY"));
    groups.put("system", List.of("AUDIT_VIEW","BRANDING_EDIT"));
    Map<String, String> labels = Map.ofEntries(
        Map.entry("ORG_VIEW","Xem cơ cấu tổ chức"),Map.entry("ORG_EDIT","Sửa cơ cấu tổ chức"),Map.entry("ORG_LEVEL_EDIT","Quản lý cấp tổ chức"),Map.entry("POSITION_VIEW","Xem chức danh"),Map.entry("POSITION_EDIT","Quản lý chức danh"),
        Map.entry("USER_VIEW","Xem nhân viên"),Map.entry("USER_CREATE","Thêm nhân viên"),Map.entry("USER_EDIT","Sửa nhân viên"),Map.entry("USER_LOCK","Khoá tài khoản"),Map.entry("USER_RESET_PASSWORD","Đặt lại mật khẩu"),
        Map.entry("ROLE_VIEW","Xem vai trò"),Map.entry("ROLE_EDIT","Quản lý vai trò"),Map.entry("CATEGORY_EDIT","Quản lý lĩnh vực"),Map.entry("FORM_VIEW","Xem mẫu đơn"),Map.entry("FORM_CREATE","Tạo mẫu đơn"),Map.entry("FORM_EDIT","Sửa mẫu đơn"),Map.entry("FORM_PUBLISH","Xuất bản mẫu đơn"),Map.entry("FORM_ARCHIVE","Lưu trữ mẫu đơn"),
        Map.entry("WORKFLOW_VIEW","Xem quy trình"),Map.entry("WORKFLOW_EDIT","Sửa quy trình"),Map.entry("WORKFLOW_PUBLISH","Xuất bản quy trình"),Map.entry("ASSIGNMENT_RULE_EDIT","Sửa luật phân công"),Map.entry("TICKET_CREATE","Tạo đơn"),Map.entry("TICKET_VIEW_OWN","Xem đơn của mình"),Map.entry("TICKET_VIEW_DEPT","Xem đơn của đơn vị"),Map.entry("TICKET_VIEW_ALL","Xem mọi đơn"),Map.entry("TICKET_APPROVE","Duyệt đơn"),Map.entry("TICKET_PROCESS","Xử lý đơn"),Map.entry("TICKET_FORWARD","Chuyển bước xử lý"),Map.entry("TICKET_REASSIGN","Giao lại bước xử lý"),Map.entry("DELEGATION_MANAGE","Quản lý uỷ quyền"),Map.entry("REPORT_VIEW","Xem báo cáo"),Map.entry("REPORT_EXPORT","Xuất báo cáo"),Map.entry("KNOWLEDGE_MANAGE","Quản lý kho tri thức"),Map.entry("KNOWLEDGE_QUERY","Hỏi trợ lý"),Map.entry("AUDIT_VIEW","Xem nhật ký"),Map.entry("BRANDING_EDIT","Sửa nhận diện doanh nghiệp"));
    List<Map<String, Object>> result = new ArrayList<>();
    groups.forEach((group, codes) -> result.add(Map.of("group", group, "permissions",
        codes.stream().map(code -> Map.of("code", code, "name", labels.get(code), "description", "")).toList())));
    return result;
  }

  @Transactional
  public Map<String, Object> createRole(Map<String, Object> req) {
    String name = required(req, req.containsKey("roleName") ? "roleName" : "name");
    String code = required(req, "roleCode");
    if (roleRepository.existsByRoleCodeIgnoreCase(code))
      throw duplicateCode("roleCode", "Mã vai trò đã được dùng: " + code);
    Role entity = new Role();
    entity.setRoleCode(code);
    entity.setName(name);
    entity.setDescription((String) req.get("description"));
    entity.setIsSystem(false);
    entity.setCreatedAt(java.time.OffsetDateTime.now());
    long id = roleRepository.save(entity).getId();
    replacePermissions(id, req.containsKey("permissionCodes") ? req.get("permissionCodes") : req.get("permissions"));
    Map<String, Object> created = role(id);
    auditEntity("ROLE_CHANGE", "ROLE", id, Map.of("action", "CREATE", "code", code));
    return created;
  }

  @Transactional
  public Map<String, Object> updateRole(long id, Map<String, Object> req) {
    Map<String, Object> old = role(id);
    Role entity = roleRepository.findById(id).orElseThrow(() -> error("MSG-32", "Không tìm thấy dữ liệu", HttpStatus.NOT_FOUND));
    entity.setName(Objects.toString(req.getOrDefault("roleName", req.getOrDefault("name", old.get("name")))));
    entity.setDescription((String) req.getOrDefault("description", old.get("description")));
    roleRepository.save(entity);
    if (req.containsKey("permissionCodes") || req.containsKey("permissions"))
      replacePermissions(id, req.containsKey("permissionCodes") ? req.get("permissionCodes") : req.get("permissions"));
    Map<String, Object> updated = role(id);
    auditEntity("ROLE_CHANGE", "ROLE", id, Map.of("action", "UPDATE"));
    return updated;
  }

  @Transactional
  public void deleteRole(long id) {
    Map<String, Object> r = role(id);
    if (Boolean.TRUE.equals(r.get("is_system")))
      throw error("MSG-34", "Không thể xóa vai trò hệ thống", HttpStatus.CONFLICT);
    Set<Long> holders = new LinkedHashSet<>(tenantQuery.scalars(
        OrgQueryText.Q_161, Long.class, id));
    holders.addAll(tenantQuery.scalars(
        OrgQueryText.Q_162,
        Long.class, id));
    if (!holders.isEmpty())
      throw error("MSG-34", "Vai trò đang được gán cho nhân viên", HttpStatus.CONFLICT);
    for (UserRole link : tenantQuery.scalars(
        OrgQueryText.Q_165, UserRole.class, id))
      tenantQuery.delete(link);
    tenantQuery.execute(OrgQueryText.Q_166, id);
    roleRepository.deleteById(id);
    auditEntity("ROLE_CHANGE", "ROLE", id, Map.of("action", "DELETE"));
  }

  /**
   * Một trang danh sách nhân viên theo hợp đồng EP-05-22: mỗi dòng mang `department`, `position` và `roles` dạng khối
   * lồng đúng kiểu `UserRow` của giao diện, không phải mã phẳng. Bộ lọc đơn vị gồm cả đơn vị con; bỏ trống `status`
   * nghĩa là chỉ lấy người đang hoạt động.
   */
  public PageResult<Map<String, Object>> pagedUsers(
      int page,
      int size,
      List<String> statuses,
      List<Long> departmentIds,
      List<Long> positionIds,
      List<Long> roleIds,
      String q,
      String sort) {
    requireOrgPermission("USER_VIEW");
    if (page < 0 || size < 1 || size > 100)
      throw error("MSG-58", "Tham số phân trang không hợp lệ", HttpStatus.BAD_REQUEST);
    String[] pieces = sort == null ? new String[] {"createdAt", "desc"} : sort.split(",", -1);
    String field = pieces[0];
    String direction = (pieces.length > 1 ? pieces[1] : "asc").toLowerCase(Locale.ROOT);
    String col = USER_SORT_COLUMNS.get(field);
    if (col == null || !("asc".equals(direction) || "desc".equals(direction)))
      throw error("MSG-58", "Trường sắp xếp không hợp lệ", HttpStatus.BAD_REQUEST);
    List<String> statusList = normalizeUserStatuses(statuses);

    List<Object> args = new ArrayList<>();
    StringBuilder where = new StringBuilder(OrgQueryText.Q_167).append(inClause(statusList, args));
    if (departmentIds != null && !departmentIds.isEmpty()) {
      Set<Long> scope = new LinkedHashSet<>();
      for (Long departmentId : departmentIds)
        if (departmentId != null)
          subtree(departmentId).forEach(department -> scope.add(department.getId()));
      if (!scope.isEmpty())
        where.append(" and u.department.id in ").append(inClause(new ArrayList<>(scope), args));
    }
    if (positionIds != null && !positionIds.isEmpty())
      where.append(" and u.position.id in ").append(inClause(positionIds, args));
    if (roleIds != null && !roleIds.isEmpty()) {
      String directRoles = inClause(roleIds, args);
      String inheritedRoles = inClause(roleIds, args);
      where.append(OrgQueryText.Q_168)
          .append(directRoles)
          .append(OrgQueryText.Q_169)
          .append(inheritedRoles)
          .append(" and pr.position.id=x.position.id))");
    }
    if (q != null && !q.isBlank()) {
      // SQL cũ để DB tự lower(?) — giữ nguyên cách xử lý ký tự không-ASCII theo collation CSDL.
      String pattern = "%" + q.trim() + "%";
      where.append(" and (lower(u.username) like lower(")
          .append(bindArg(args, pattern))
          .append(") or lower(u.fullName) like lower(")
          .append(bindArg(args, pattern))
          .append(") or lower(coalesce(u.email,'')) like lower(")
          .append(bindArg(args, pattern))
          .append("))");
    }
    String hql =
        OrgQueryText.Q_170
            + "u.avatarUrl as avatarUrl,u.status as status,u.lockedUntil as lockedUntil,"
            + "u.lastLoginAt as lastLoginAt,u.createdAt as createdAt,"
            + "u.department.id as departmentId,u.position.id as positionId,"
            + "d.name as deptName,case when d.managerUserId=u.id then true else false end as isManager,"
            + "p.name as positionName,p.rankLevel as positionRankLevel"
            + OrgQueryText.Q_171
            + where
            + OrgQueryText.Q_32 + col + " " + direction + ",u.id " + direction;
    List<Map<String, Object>> rows = tenantQuery.rowsPaged(hql, size, page * size, args.toArray());
    long total = tenantQuery.count(OrgQueryText.Q_37 + where, args.toArray());

    Map<Long, Map<Long, String>> roleNames = new HashMap<>();
    List<Long> ids =
        rows.stream().map(row -> ((Number) row.get("id")).longValue()).toList();
    if (!ids.isEmpty()) {
      List<Object> roleArgs = new ArrayList<>();
      String idIn = inClause(ids, roleArgs);
      for (Map<String, Object> row : tenantQuery.rows(
          OrgQueryText.Q_172
              + OrgQueryText.Q_173 + idIn, roleArgs.toArray()))
        addRoleName(roleNames, row);
      for (Map<String, Object> row : tenantQuery.rows(
          OrgQueryText.Q_174
              + OrgQueryText.Q_175 + idIn, roleArgs.toArray()))
        addRoleName(roleNames, row);
    }
    Map<Long, List<Map<String, Object>>> rolesByUser = new HashMap<>();
    roleNames.forEach((userId, byRole) -> rolesByUser.put(userId, byRole.entrySet().stream()
        .sorted(Comparator.comparing((Map.Entry<Long, String> entry) -> entry.getValue())
            .thenComparing(Map.Entry::getKey))
        .map(entry -> Map.<String, Object>of("id", entry.getKey(), "roleName", entry.getValue()))
        .toList()));

    List<Map<String, Object>> data = new ArrayList<>(rows.size());
    for (Map<String, Object> row : rows) {
      long id = ((Number) row.get("id")).longValue();
      Map<String, Object> item = new LinkedHashMap<>();
      item.put("id", id);
      item.put("username", row.get("username"));
      item.put("fullName", row.get("fullName"));
      item.put("email", row.get("email"));
      item.put("avatarUrl", row.get("avatarUrl"));
      Object departmentId = row.get("departmentId");
      item.put("departmentId", departmentId);
      item.put(
          "department",
          departmentId == null
              ? null
              : Map.of(
                  "id",
                  ((Number) departmentId).longValue(),
                  "deptName",
                  Objects.toString(row.get("deptName"), ""),
                  "isManager",
                  Boolean.TRUE.equals(row.get("isManager"))));
      Object positionId = row.get("positionId");
      Object rankLevel = row.get("positionRankLevel");
      item.put("positionId", positionId);
      item.put(
          "position",
          positionId == null
              ? null
              : Map.of(
                  "id",
                  ((Number) positionId).longValue(),
                  "positionName",
                  Objects.toString(row.get("positionName"), ""),
                  "rankLevel",
                  rankLevel == null ? 0 : ((Number) rankLevel).intValue()));
      item.put("roles", rolesByUser.getOrDefault(id, List.of()));
      item.put("status", row.get("status"));
      item.put("lockedUntil", row.get("lockedUntil"));
      item.put("lastLoginAt", row.get("lastLoginAt"));
      item.put("createdAt", row.get("createdAt"));
      data.add(item);
    }
    return PageResult.of(
        data,
        PageMeta.builder()
            .page(page)
            .size(size)
            .totalElements(total)
            .totalPages((int) Math.ceil(total / (double) size))
            .sort(field + "," + direction)
            .build());
  }

  /** Sinh danh sách tham số `?1,...,?n` cho mệnh đề `in (...)` và đưa giá trị vào `args`. */
  private static String inClause(Collection<?> values, List<Object> args) {
    StringBuilder placeholders = new StringBuilder("(");
    for (Object value : values) {
      if (placeholders.length() > 1) placeholders.append(',');
      placeholders.append(bindArg(args, value));
    }
    return placeholders.append(')').toString();
  }

  /** Đăng ký một tham số vị trí và trả về placeholder tương ứng. */
  private static String bindArg(List<Object> args, Object value) {
    args.add(value);
    return "?" + args.size();
  }

  /** Gom vai trò trực tiếp và kế thừa theo từng người dùng, bỏ trùng theo id vai trò. */
  private static void addRoleName(Map<Long, Map<Long, String>> target, Map<String, Object> row) {
    long userId = ((Number) row.get("userId")).longValue();
    long roleId = ((Number) row.get("roleId")).longValue();
    target.computeIfAbsent(userId, key -> new HashMap<>())
        .putIfAbsent(roleId, Objects.toString(row.get("roleName"), ""));
  }

  /** Tên hiển thị của một khối lồng (đơn vị, chức danh) trong tệp xuất; rỗng khi chưa gán. */
  private static String cellName(Object block, String key) {
    return block instanceof Map<?, ?> map ? Objects.toString(map.get(key), "") : "";
  }

  /** Đọc danh sách mã số từ một tham số lọc, bỏ giá trị sai; rỗng khi không lọc. */
  private List<Long> idList(String raw) {
    if (raw == null || raw.isBlank()) return List.of();
    List<Long> ids = new ArrayList<>();
    for (String piece : raw.split(",")) {
      String value = piece.trim();
      if (value.isEmpty()) continue;
      try {
        ids.add(Long.valueOf(value));
      } catch (NumberFormatException ex) {
        throw error("MSG-58", "Mã lọc không hợp lệ", HttpStatus.BAD_REQUEST);
      }
    }
    return ids;
  }

  public List<Map<String, Object>> usersForExport(long actor, Map<String, String> filters) {
    if (!hasPermission(actor, "USER_VIEW"))
      throw error("MSG-30", "Thiếu quyền USER_VIEW", HttpStatus.FORBIDDEN);
    String status = filters.get("status"), q = filters.get("q");
    List<String> statuses = status == null || status.isBlank() ? null : List.of(status);
    List<Long> department = idList(filters.get("departmentId"));
    List<Long> position = idList(filters.get("positionId"));
    List<Long> role = idList(filters.get("roleId"));
    String sort = filters.getOrDefault("sort", "createdAt,desc");
    PageResult<Map<String, Object>> first =
        pagedUsers(0, 100, statuses, department, position, role, q, sort);
    int pages = first.getMeta().getTotalPages();
    List<Map<String, Object>> result =
        new ArrayList<>(first.getData());
    if (pages > 200)
      throw error("MSG-58", "Xuất dữ liệu tối đa 20.000 nhân viên mỗi lần", HttpStatus.BAD_REQUEST);
    for (int p = 1; p < pages; p++)
      result.addAll(
          pagedUsers(p, 100, statuses, department, position, role, q, sort).getData());
    audit(actor, "USER_EXPORT_DATA", actor, Map.of("rowCount", result.size(), "filters", filters));
    return result;
  }

  public byte[] usersExportXlsx(long actor, Map<String, String> filters) {
    List<Map<String, Object>> rows = usersForExport(actor, filters);
    List<List<?>> table = new ArrayList<>();
    table.add(
        List.of(
            "id:Mã",
            "username:Tên đăng nhập",
            "fullName:Họ và tên",
            "email:Thư điện tử",
            "avatarUrl:Ảnh đại diện",
            "status:Trạng thái",
            "lockedUntil:Khoá đến",
            "lastLoginAt:Đăng nhập cuối",
            "department:Đơn vị",
            "position:Chức danh"));
    for (Map<String, Object> r : rows)
      table.add(
          List.of(
              r.get("id"),
              r.get("username"),
              Objects.toString(r.get("fullName"), ""),
              Objects.toString(r.get("email"), ""),
              Objects.toString(r.get("avatarUrl"), ""),
              r.get("status"),
              Objects.toString(r.get("lockedUntil"), ""),
              Objects.toString(r.get("lastLoginAt"), ""),
              cellName(r.get("department"), "deptName"),
              cellName(r.get("position"), "positionName")));
    return XlsxWorkbookWriter.write(Map.of("Nhân viên", table));
  }

  /** Hồ sơ đầy đủ một nhân viên theo hợp đồng EP-05-24: khối lồng `department`, `position`, `roles`, quyền hiệu lực, đơn vị đang làm trưởng và thống kê đơn từ. */
  public Map<String, Object> user(long id) {
    List<Map<String, Object>> rows = tenantQuery.rows(
        OrgQueryText.Q_170
            + "u.phone as phone,u.gender as gender,u.birthDate as dob,u.avatarUrl as avatarUrl,"
            + "u.language as language,u.department.id as departmentId,u.position.id as positionId,"
            + "u.status as status,u.mustChangePassword as mustChangePassword,"
            + "u.lockedUntil as lockedUntil,u.lastLoginAt as lastLoginAt,u.createdAt as createdAt,"
            + "u.updatedAt as updatedAt,d.name as deptName,p.name as positionName,"
            + "p.rankLevel as positionRankLevel"
            + OrgQueryText.Q_176, id);
    if (rows.isEmpty()) throw error("MSG-32", "Không tìm thấy người dùng", HttpStatus.NOT_FOUND);
    Map<String, Object> row = rows.getFirst();
    Map<String, Object> result = new LinkedHashMap<>(row);
    // Hợp đồng EP-05-24: `dob` là chuỗi `yyyy-MM-dd` (JPA trả LocalDate, vẫn cắt cùng định dạng).
    Object dobValue = row.get("dob");
    result.put(
        "dob",
        dobValue == null || dobValue.toString().length() < 10 ? dobValue : dobValue.toString().substring(0, 10));
    Object departmentId = row.get("departmentId");
    result.put(
        "department",
        departmentId == null
            ? null
            : Map.of("id", ((Number) departmentId).longValue(), "deptName", Objects.toString(row.get("deptName"), "")));
    Object positionId = row.get("positionId");
    Object rankLevel = row.get("positionRankLevel");
    result.put(
        "position",
        positionId == null
            ? null
            : Map.of(
                "id",
                ((Number) positionId).longValue(),
                "positionName",
                Objects.toString(row.get("positionName"), ""),
                "rankLevel",
                rankLevel == null ? 0 : ((Number) rankLevel).intValue()));
    result.put("roles", rolesOfUser(id));
    result.put("effectivePermissions", effectivePermissionsOf(id));
    result.put("managedDepartments", managedDepartmentsOf(id));
    result.put("ticketStats", ticketStatsOf(id));
    return result;
  }

  /** Vai trò đang giữ: gán trực tiếp qua `user_roles` và kế thừa qua chức danh (`position_roles`). */
  private List<Map<String, Object>> rolesOfUser(long userId) {
    String inheritedRoles =
        OrgQueryText.Q_177
            + OrgQueryText.Q_178;
    return tenantQuery.rows(
        OrgQueryText.Q_179
            + OrgQueryText.Q_180
            + " or r.id in (" + inheritedRoles + OrgQueryText.Q_181,
        userId, userId);
  }

  /** Quyền hiệu lực: hợp các tập quyền của mọi vai trò đang giữ, bỏ trùng. */
  private List<String> effectivePermissionsOf(long userId) {
    String inheritedRoles =
        OrgQueryText.Q_177
            + OrgQueryText.Q_178;
    return tenantQuery.scalars(
        OrgQueryText.Q_182
            + OrgQueryText.Q_183
            + " or rp.id.roleId in (" + inheritedRoles + ")"
            + OrgQueryText.Q_6,
        String.class, userId, userId);
  }

  /** Các đơn vị người này đang làm trưởng, kèm số nhân viên đang hoạt động trực thuộc. */
  private List<Map<String, Object>> managedDepartmentsOf(long userId) {
    return tenantQuery.rows(
        OrgQueryText.Q_184
            + OrgQueryText.Q_185
            + " and m.status not in ('INACTIVE','ANONYMIZED')) as memberCount"
            + OrgQueryText.Q_186, userId);
  }

  /** Thống kê đơn từ của một người: đã gửi, đã xử lý, đang giữ chưa xong. */
  private Map<String, Object> ticketStatsOf(long userId) {
    int submitted = (int) tenantQuery.count(
        OrgQueryText.Q_187, userId);
    int processed = (int) tenantQuery.count(
        OrgQueryText.Q_188
            + " and s.status in ('DONE','COMPLETED','FORWARDED','SKIPPED')", userId);
    int pending = (int) tenantQuery.count(
        OrgQueryText.Q_188
            + " and s.status in ('PENDING','IN_PROGRESS')", userId);
    return Map.of("submitted", submitted, "processed", processed, "pending", pending);
  }

  /** Tạo tài khoản nhân viên (EP-05-25): kiểm trùng MSG-61, sinh mật khẩu tạm và xếp MAIL-07 vào hàng đợi; trả `{id, username, mailSent}`. */
  @Transactional
  public Map<String, Object> createUser(Map<String, Object> req) {
    String username = required(req, "username"), fullName = required(req, "fullName");
    String email = Objects.toString(req.get("email"), "").trim();
    if (!username.matches("[A-Za-z0-9._-]{3,50}"))
      throw error("MSG-58", "Tên đăng nhập 3–50 ký tự: chữ, số, chấm, gạch dưới, gạch ngang", HttpStatus.BAD_REQUEST);
    if (email.isBlank() || !email.matches("(?i)^[A-Z0-9._%+-]{1,64}@[A-Z0-9.-]{1,255}\\.[A-Z]{2,}$"))
      throw error("MSG-58", "Thư điện tử không hợp lệ", HttpStatus.BAD_REQUEST);
    if (tenantQuery.exists(
        OrgQueryText.Q_189, username))
      throw error("MSG-61", "Tên đăng nhập đã được dùng: " + username, HttpStatus.BAD_REQUEST);
    if (tenantQuery.exists(
        OrgQueryText.Q_190, email))
      throw error("MSG-61", "Thư điện tử đã được dùng: " + email, HttpStatus.BAD_REQUEST);
    String initial = UUID.randomUUID().toString() + "!A1";
    User entity = new User();
    entity.setUsername(username);
    entity.setPasswordHash(passwordEncoder.encode(initial));
    entity.setFullName(fullName);
    entity.setEmail(email);
    entity.setPhone((String) req.get("phone"));
    entity.setGender((String) req.get("gender"));
    Object dob = req.get("dob");
    entity.setBirthDate(dob == null || dob.toString().isBlank() ? null : LocalDate.parse(dob.toString()));
    entity.setLanguage(Objects.toString(req.getOrDefault("language", "vi"), "vi"));
    Long departmentId = number(req.get("departmentId"));
    Long positionId = number(req.get("positionId"));
    Long managerId = number(req.get("managerId"));
    if (departmentId != null) entity.setDepartment(departmentRepository.getReferenceById(departmentId));
    if (positionId != null) entity.setPosition(positionRepository.getReferenceById(positionId));
    if (managerId != null) entity.setManager(userRepository.getReferenceById(managerId));
    entity.setStatus("ACTIVE");
    entity.setMustChangePassword(Boolean.TRUE.equals(req.getOrDefault("mustChangePassword", true)));
    entity.setPrivacyNoticeAck(false);
    entity.setFailedLoginAttempts(0);
    entity.setCreatedAt(java.time.OffsetDateTime.now());
    entity.setUpdatedAt(entity.getCreatedAt());
    long id = userRepository.save(entity).getId();
    boolean mailSent = enqueueAccountMail(id, username, fullName, email, initial);
    try {
      audit(currentActor(), "USER_CREATE", id, Map.of("username", username, "fullName", fullName, "mailSent", mailSent));
    } catch (Exception ignored) {
      // Nhật ký không được chặn việc tạo tài khoản
    }
    return Map.of("id", id, "username", username, "mailSent", mailSent);
  }

  /**
   * Xếp thư thông tin tài khoản (MAIL-07) vào hàng đợi trên MASTER DB.
   *
   * @return `false` khi dịch vụ thư chưa bật hoặc xếp hàng lỗi — tài khoản vẫn được tạo, giao diện hiện dải báo và
   *     cho gửi lại qua EP-05-29.
   */
  private boolean enqueueAccountMail(long userId, String username, String fullName, String email, String password) {
    String tenantCode = TenantContext.current();
    if (tenantCode == null || email.isBlank()) return false;
    String tenantName;
    try {
      tenantName =
          masterQuery.scalar(MasterJpaQueryText.Q_5755, String.class, tenantCode);
    } catch (Exception ex) {
      tenantName = tenantCode;
    }
    try {
      return credentialMailOutbox.enqueueUserCredentials(
          email, fullName, tenantName == null ? tenantCode : tenantName, tenantCode, username, password);
    } catch (Exception ex) {
      return false;
    }
  }

  /** Khoá người dùng hiện hành từ JWT; dùng cho ghi nhật ký và kiểm quyền ở các thao tác tài khoản. */
  private long currentActor() {
    var authentication =
        org.springframework.security.core.context.SecurityContextHolder.getContext().getAuthentication();
    if (authentication
        instanceof org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken token) {
      return Long.parseLong(token.getToken().getSubject());
    }
    throw error("MSG-16", "Cần đăng nhập", HttpStatus.UNAUTHORIZED);
  }

  @Transactional
  public Map<String, Object> updateUser(long id, Map<String, Object> req) {
    Map<String, Object> old = user(id);
    // Giao diện gửi `dob`; nhận thêm `birthDate` để tương thích klient cũ.
    Object dob = req.containsKey("dob") ? req.get("dob") : req.get("birthDate");
    if (dob == null) dob = old.get("dob");
    Object oldPositionId = old.get("positionId");
    User entity = userRepository.findById(id).orElseThrow(() -> error("MSG-32", "Không tìm thấy dữ liệu", HttpStatus.NOT_FOUND));
    entity.setFullName(Objects.toString(req.getOrDefault("fullName", old.get("fullName")), null));
    entity.setEmail(stringOrNull(req.getOrDefault("email", old.get("email"))));
    entity.setPhone(stringOrNull(req.getOrDefault("phone", old.get("phone"))));
    entity.setGender(stringOrNull(req.getOrDefault("gender", old.get("gender"))));
    entity.setBirthDate(dob == null || dob.toString().isBlank() ? null : LocalDate.parse(dob.toString()));
    Long departmentId = number(req.getOrDefault("departmentId", old.get("departmentId")));
    Long positionId = number(req.getOrDefault("positionId", old.get("positionId")));
    Long managerId = number(req.getOrDefault("managerId", old.get("managerId")));
    entity.setDepartment(departmentId == null ? null : departmentRepository.getReferenceById(departmentId));
    entity.setPosition(positionId == null ? null : positionRepository.getReferenceById(positionId));
    entity.setManager(managerId == null ? null : userRepository.getReferenceById(managerId));
    entity.setLanguage(Objects.toString(req.getOrDefault("language", old.get("language")), null));
    entity.setMustChangePassword(
        Boolean.TRUE.equals(req.containsKey("mustChangePassword")
            ? req.get("mustChangePassword") : old.get("mustChangePassword")));
    entity.setUpdatedAt(java.time.OffsetDateTime.now());
    userRepository.save(entity);
    // Đổi chức danh làm thay đổi quyền kế thừa → buộc làm mới bộ đệm quyền.
    Object newPositionId = req.containsKey("positionId") ? req.get("positionId") : oldPositionId;
    if (!java.util.Objects.equals(Objects.toString(newPositionId, null), Objects.toString(oldPositionId, null)))
      authServiceInternalClient.evictPermissionCache(id);
    return user(id);
  }

  private static String stringOrNull(Object value) {
    return value == null ? null : value.toString();
  }

  @Transactional
  public Map<String, Object> changeUserStatus(long id, String status) {
    user(id);
    if (!Set.of("ACTIVE", "LOCKED", "ANONYMIZED").contains(status))
      throw error("MSG-58", "Trạng thái không hợp lệ", HttpStatus.BAD_REQUEST);
    User entity = userRepository.findById(id).orElseThrow(() -> error("MSG-32", "Không tìm thấy dữ liệu", HttpStatus.NOT_FOUND));
    if ("ANONYMIZED".equals(status)) {
      cancelUserDelegations(id);
      entity.setUsername("anon-" + id);
      entity.setFullName("Người dùng đã ẩn danh");
      entity.setEmail(null);
      entity.setPhone(null);
      entity.setGender(null);
      entity.setBirthDate(null);
      entity.setAvatarUrl(null);
      entity.setStatus("ANONYMIZED");
    } else {
      entity.setStatus(status);
      entity.setFailedLoginAttempts(0);
      entity.setLockedUntil(null);
    }
    entity.setUpdatedAt(java.time.OffsetDateTime.now());
    userRepository.save(entity);
    // Khoá/mở/ẩn danh đổi tập quyền hiệu lực → buộc làm mới bộ đệm quyền.
    authServiceInternalClient.evictPermissionCache(id);
    return user(id);
  }

  /** Đặt lại mật khẩu (EP-05-29): `mode` GENERATE (sinh mật khẩu và gửi MAIL-07) hoặc SPECIFIC (đặt mật khẩu cụ thể); trả `{mailSent}`. */
  @Transactional
  public Map<String, Object> resetUserPassword(long id, Map<String, Object> req) {
    Map<String, Object> target = user(id);
    String mode = Objects.toString(req.getOrDefault("mode", "GENERATE"), "GENERATE");
    boolean mustChange = Boolean.TRUE.equals(req.getOrDefault("mustChangePassword", true));
    String initial;
    if ("SPECIFIC".equals(mode)) {
      Object candidate = req.get("newPassword");
      if (candidate == null || candidate.toString().length() < 8)
        throw error("MSG-25", "Mật khẩu phải có ít nhất 8 ký tự", HttpStatus.BAD_REQUEST);
      initial = candidate.toString();
    } else {
      initial = UUID.randomUUID() + "!A1";
    }
    User entity = userRepository.findById(id).orElseThrow(() -> error("MSG-32", "Không tìm thấy dữ liệu", HttpStatus.NOT_FOUND));
    entity.setPasswordHash(passwordEncoder.encode(initial));
    entity.setMustChangePassword(mustChange);
    entity.setFailedLoginAttempts(0);
    entity.setLockedUntil(null);
    entity.setUpdatedAt(java.time.OffsetDateTime.now());
    userRepository.save(entity);
    boolean mailSent =
        enqueueAccountMail(
            id,
            Objects.toString(target.get("username"), ""),
            Objects.toString(target.get("fullName"), ""),
            Objects.toString(target.get("email"), ""),
            initial);
    try {
      audit(
          currentActor(),
          "USER_RESET_PASSWORD",
          id,
          Map.of("username", target.get("username"), "mode", mode, "mailSent", mailSent));
    } catch (Exception ignored) {
      // Nhật ký không được chặn việc đặt lại mật khẩu
    }
    return Map.of("mailSent", mailSent);
  }

  /** Gán vai trò hàng loạt (EP-05-32): `mode` ADD (mặc định, thêm vào) hoặc REPLACE (ghi lại toàn bộ vai trò gán trực tiếp); trả `{updated}`. */
  @Transactional
  public Map<String, Object> assignRolesBulk(Map<String, Object> req) {
    Object rawUsers = req.get("userIds"), rawRoles = req.get("roleIds");
    if (!(rawUsers instanceof Collection<?> userIds) || userIds.isEmpty())
      throw error("MSG-58", "userIds phải là mảng khác rỗng", HttpStatus.BAD_REQUEST);
    if (!(rawRoles instanceof Collection<?> roleIds))
      throw error("MSG-58", "roleIds phải là mảng", HttpStatus.BAD_REQUEST);
    String mode = Objects.toString(req.getOrDefault("mode", "ADD"), "ADD");
    if (!Set.of("ADD", "REPLACE").contains(mode))
      throw error("MSG-58", "mode phải là ADD hoặc REPLACE", HttpStatus.BAD_REQUEST);
    int updated = 0;
    List<Long> touched = new ArrayList<>();
    for (Object user : userIds) {
      if (!(user instanceof Number)) continue;
      long userId = ((Number) user).longValue();
      user(userId);
      if ("REPLACE".equals(mode))
        tenantQuery.execute(OrgQueryText.Q_191, userId);
      for (Object role : roleIds) {
        if (!(role instanceof Number)) continue;
        long roleId = ((Number) role).longValue();
        role(roleId);
        grantRoleIfAbsent(userId, roleId);
      }
      touched.add(userId);
      updated++;
    }
    evictUsersAfterCommit(touched);
    auditEntity("ROLE_CHANGE", "USER", null, Map.of("action", mode, "userIds", userIds, "roleIds", roleIds));
    return Map.of("updated", updated);
  }

  public List<Map<String, Object>> anonymizedUsers() {
    requireOrgPermission("USER_VIEW");
    return tenantQuery.rows(
        OrgQueryText.Q_192
            + OrgQueryText.Q_193
            + OrgQueryText.Q_194);
  }

  @Transactional
  public Map<String, Object> assignRole(long userId, long roleId) {
    requireOrgPermission("ROLE_EDIT");
    user(userId);
    role(roleId);
    grantRoleIfAbsent(userId, roleId);
    evictUsersAfterCommit(List.of(userId));
    auditEntity("ROLE_CHANGE", "USER", userId, Map.of("action", "GRANT", "roleId", roleId));
    return Map.of("userId", userId, "roleId", roleId);
  }

  @Transactional
  public void removeRole(long userId, long roleId) {
    requireOrgPermission("ROLE_EDIT");
    user(userId);
    tenantQuery.execute(OrgQueryText.Q_195, userId, roleId);
    evictUsersAfterCommit(List.of(userId));
    auditEntity("ROLE_CHANGE", "USER", userId, Map.of("action", "REVOKE", "roleId", roleId));
  }

  /** Tương đương `insert ... on conflict do nothing` của bảng `user_roles`. */
  private void grantRoleIfAbsent(long userId, long roleId) {
    tenantQuery.nativeUpdate(OrgQueryText.Q_196, userId, roleId);
  }

  private void replacePermissions(long roleId, Object raw) {
    List<String> values = new ArrayList<>();
    if (raw instanceof Collection<?> codes) {
      Set<String> allowed = new HashSet<>(permissionCodes());
      for (Object code : codes) {
        String value = String.valueOf(code);
        if (!allowed.contains(value))
          throw new BusinessException("MSG-58", "Mã quyền không hợp lệ: " + value,
              HttpStatus.BAD_REQUEST,
              List.of(FieldErrorDetail.builder().key("permissionCodes").message("Mã quyền không hợp lệ: " + value).build()));
        values.add(value);
      }
    }
    tenantQuery.execute(OrgQueryText.Q_198, roleId);
    for (String value : values) {
      RolePermission link = new RolePermission();
      link.setId(new RolePermission.RolePermissionId(roleId, value));
      link.setRole(roleRepository.getReferenceById(roleId));
      tenantQuery.save(link);
    }
    auditEntity("PERMISSION_CHANGE", "ROLE", roleId, Map.of("permissionCodes", values));
    evictRoleHoldersAfterCommit(roleId);
  }

  /** Xoá bộ đệm quyền của mọi người giữ vai trò — trực tiếp hoặc qua chức danh — sau khi giao dịch đã ghi. */
  private void evictRoleHoldersAfterCommit(long roleId) {
    Set<Long> holders = new LinkedHashSet<>();
    holders.addAll(tenantQuery.scalars(OrgQueryText.Q_199, Long.class, roleId));
    holders.addAll(tenantQuery.scalars(
        OrgQueryText.Q_200,
        Long.class, roleId));
    evictUsersAfterCommit(holders);
  }

  /** Xoá bộ đệm quyền của danh sách người dùng sau khi giao dịch đã ghi. */
  private void evictUsersAfterCommit(Collection<Long> userIds) {
    if (userIds == null || userIds.isEmpty()) return;
    Set<Long> targets = new LinkedHashSet<>(userIds);
    Runnable evict = () -> targets.forEach(authServiceInternalClient::evictPermissionCache);
    if (org.springframework.transaction.support.TransactionSynchronizationManager
        .isSynchronizationActive())
      org.springframework.transaction.support.TransactionSynchronizationManager.registerSynchronization(
          new org.springframework.transaction.support.TransactionSynchronization() {
            @Override
            public void afterCommit() {
              evict.run();
            }
          });
    else evict.run();
  }

  private Map<String, Object> oneRow(String hql, Object id) {
    List<Map<String, Object>> rows = tenantQuery.rows(hql, id);
    if (rows.isEmpty()) throw error("MSG-32", "Không tìm thấy dữ liệu", HttpStatus.NOT_FOUND);
    return rows.getFirst();
  }

  private String required(Map<String, Object> m, String key) {
    Object v = m.get(key);
    if (v == null || v.toString().isBlank())
      throw error("MSG-58", "Thiếu trường bắt buộc: " + key, HttpStatus.BAD_REQUEST);
    return v.toString().trim();
  }

  private Long number(Object n) {
    return n == null ? null : ((Number) n).longValue();
  }

  record DepartmentInput(String name, String code, Long levelId) {}

  /**
   * BE-110: direct API calls must not be able to wipe a department's code/name/level or silently
   * create a second root. All invalid fields are returned together as 400 MSG-58 with field keys.
   *
   * @param rootAllowed whether this department may legitimately have no parent
   */
  static DepartmentInput validateDepartmentInput(
      Object name, Object code, Object levelId, Long parentId, boolean rootAllowed) {
    List<FieldErrorDetail> errors = new ArrayList<>();
    String textName = departmentText(name);
    if (textName.isEmpty()) errors.add(fieldError("deptName", "Tên đơn vị là bắt buộc"));
    else if (textName.length() < 3 || textName.length() > 200)
      errors.add(fieldError("deptName", "Tên đơn vị phải có từ 3 đến 200 ký tự"));
    String textCode = departmentText(code);
    if (textCode.isEmpty()) errors.add(fieldError("deptCode", "Mã đơn vị là bắt buộc"));
    Long level = departmentId(levelId);
    if (level == null) errors.add(fieldError("levelId", "Cấp tổ chức là bắt buộc"));
    if (parentId == null && !rootAllowed)
      errors.add(fieldError("parentId", "Chỉ đơn vị gốc được không có đơn vị cha"));
    if (!errors.isEmpty())
      throw new BusinessException(
          "MSG-58", "Dữ liệu đơn vị không hợp lệ", HttpStatus.BAD_REQUEST, errors);
    return new DepartmentInput(textName, textCode, level);
  }

  private static String departmentText(Object value) {
    return value == null ? "" : value.toString().trim();
  }

  private static Long departmentId(Object value) {
    if (value instanceof Number number) return number.longValue();
    String text = departmentText(value);
    if (text.isEmpty()) return null;
    try {
      return Long.valueOf(text);
    } catch (NumberFormatException ex) {
      return null;
    }
  }

  private static FieldErrorDetail fieldError(String key, String message) {
    return FieldErrorDetail.builder().key(key).message(message).build();
  }

  private double safeDivideByGb(Number bytes) {
    return bytes == null ? 0.0 : bytes.doubleValue() / 1073741824.0;
  }

  private void lockDepartmentCode(String code) {
    // Serialize the check-and-insert for one code across app replicas in this tenant database.
    // Native SQL là bắt buộc ở đây: PostgreSQL advisory lock không có biểu diễn HQL/JPQL;
    // trên H2 (môi trường test) bỏ qua vì hàm không tồn tại và không cần khoá ngoài transaction test.
    if (!tenantQuery.isPostgres()) return;
    tenantQuery.nativeScalar(
        OrgQueryText.Q_201,
        Object.class, code);
  }

  private BusinessException error(String c, String m, HttpStatus s) {
    return new BusinessException(c, m, s);
  }

  private BusinessException duplicateField(String key, String message) {
    return new BusinessException("MSG-63", message, HttpStatus.CONFLICT,
        List.of(FieldErrorDetail.builder().key(key).message(message).build()));
  }

  /** Mã trùng theo mục "mã trùng" của tài liệu API: `409 MSG-61` kèm ô lỗi (BE-11, BE-54). */
  private BusinessException duplicateCode(String key, String message) {
    return new BusinessException("MSG-61", message, HttpStatus.CONFLICT,
        List.of(FieldErrorDetail.builder().key(key).message(message).build()));
  }

  /**
   * Xoá đệm thông số chạy `rag:runtime:<mã>` của rag-service — đổi trạng thái hoặc gói của doanh
   * nghiệp phải có hiệu lực ngay, không chờ đệm 5 phút hết hạn (RBE-05).
   */
  private void evictRagRuntime(String tenantCode) {
    if (tenantCode == null || tenantCode.isBlank()) return;
    try {
      ragRuntimeCache.delete("rag:runtime:" + tenantCode);
    } catch (RuntimeException ex) {
      // Redis không tới được thì bỏ qua — đệm của rag-service tự hết hạn sau 5 phút.
    }
  }

  private void evictRagRuntimeById(long tenantId) {
    try {
      evictRagRuntime(masterQuery.scalar(MasterJpaQueryText.Q_6073, String.class, tenantId));
    } catch (RuntimeException ignored) {
      // Tenant vừa bị xoá hoặc chưa có — không có đệm để xoá.
    }
  }

  /** Xoá đệm thông số chạy của mọi doanh nghiệp đang dùng gói (RBE-05). */
  private void evictRagRuntimeForPackage(long packageId) {
    for (String code :
        masterQuery.scalars(MasterJpaQueryText.Q_5898, String.class, packageId))
      evictRagRuntime(code);
  }

  private String hex(byte[] bytes) {
    StringBuilder result = new StringBuilder(bytes.length * 2);
    for (byte value : bytes) result.append(String.format("%02x", value));
    return result.toString();
  }

  private String sha256Hex(byte[] bytes) {
    try {
      return hex(MessageDigest.getInstance("SHA-256").digest(bytes));
    } catch (java.security.NoSuchAlgorithmException ex) {
      throw new IllegalStateException("SHA-256 is unavailable", ex);
    }
  }
}
