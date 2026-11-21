package com.doan.sflow.org.service;

import com.doan.sflow.exception.BusinessException;
import com.doan.sflow.export.XlsxWorkbookWriter;
import com.doan.sflow.response.PageMeta;
import com.doan.sflow.response.FieldErrorDetail;
import com.doan.sflow.tenancy.TenantContext;
import com.doan.sflow.tenancy.TenantDatasource;
import com.doan.sflow.tenancy.TenantDatasourceProvider;
import com.doan.sflow.tenancy.TenantSchemaMigrationRunner;
import com.doan.sflow.tenancy.TenantSecretCipher;
import com.zaxxer.hikari.HikariDataSource;
import lombok.extern.slf4j.Slf4j;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.sql.Connection;
import java.sql.Statement;
import java.util.*;
import java.util.zip.GZIPInputStream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import javax.imageio.ImageIO;
import javax.sql.DataSource;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowCallbackHandler;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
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
import java.util.concurrent.Executor;
import tools.jackson.databind.ObjectMapper;

@Service
@Slf4j
public class OrganizationService {
  private static final String LATEST_TENANT_SCHEMA_VERSION = "16";
  /** Cột sắp xếp danh sách nhân viên nhận được — khoá là tên trường trên giao diện (EP-05-22). */
  private static final Map<String, String> USER_SORT_COLUMNS =
      Map.ofEntries(
          Map.entry("id", "u.id"),
          Map.entry("username", "u.username"),
          Map.entry("fullName", "u.full_name"),
          Map.entry("email", "u.email"),
          Map.entry("createdAt", "u.created_at"),
          Map.entry("lastLoginAt", "u.last_login_at"),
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

  private final JdbcTemplate jdbc;
  private final DataSource dataSource;
  private final DataSource tenantPool;
  /** Kết nối thẳng MASTER DB — dùng cho bảng nền tảng (`public.tenants`) và hàng đợi thư, không đi qua định tuyến tenant. */
  private final JdbcTemplate masterJdbc;
  private final ObjectMapper objectMapper;
  private final ObjectProvider<TenantSchemaMigrationRunner> tenantSchemaMigrationRunnerProvider;
  private final SchemaUpgradeWorker schemaUpgradeWorker;
  private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();
  private final TransactionTemplate requiresNew;
  private final CredentialMailOutbox credentialMailOutbox;
  private final SecureRandom secureRandom = new SecureRandom();
  private final TenantSecretCipher secretCipher;
  private final RagServiceInternalClient ragServiceInternalClient;
  private final TenantClusterProvisioner tenantClusterProvisioner;
  private final com.doan.sflow.org.service.AuthServiceInternalClient authServiceInternalClient;
  private final org.springframework.data.redis.core.StringRedisTemplate ragRuntimeCache;
  private final ObjectProvider<TenantDatasourceProvider> tenantDatasourceProvider;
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

  public OrganizationService(
      JdbcTemplate jdbc,
      DataSource dataSource,
      @org.springframework.beans.factory.annotation.Qualifier("tenantPool") DataSource tenantPool,
      ObjectMapper objectMapper,
      ObjectProvider<TenantSchemaMigrationRunner> tenantSchemaMigrationRunnerProvider,
      PlatformTransactionManager transactionManager,
      CredentialMailOutbox credentialMailOutbox,
      SchemaUpgradeWorker schemaUpgradeWorker,
      RagServiceInternalClient ragServiceInternalClient,
      TenantClusterProvisioner tenantClusterProvisioner,
      ObjectProvider<TenantDatasourceProvider> tenantDatasourceProvider,
      com.doan.sflow.org.service.AuthServiceInternalClient authServiceInternalClient,
      org.springframework.data.redis.core.StringRedisTemplate ragRuntimeCache,
      @Qualifier("tenantProvisioningExecutor") Executor tenantProvisioningExecutor,
      @Value("${sflow.security.app-aes-key-base64:}") String appAesKeyBase64) {
    this.jdbc = jdbc;
    this.dataSource = dataSource;
    this.tenantPool = tenantPool;
    this.masterJdbc = new JdbcTemplate(tenantPool);
    this.objectMapper = objectMapper;
    this.tenantSchemaMigrationRunnerProvider = tenantSchemaMigrationRunnerProvider;
    this.credentialMailOutbox = credentialMailOutbox;
    this.schemaUpgradeWorker = schemaUpgradeWorker;
    this.ragServiceInternalClient = ragServiceInternalClient;
    this.tenantClusterProvisioner = tenantClusterProvisioner;
    this.authServiceInternalClient = authServiceInternalClient;
    this.ragRuntimeCache = ragRuntimeCache;
    this.tenantDatasourceProvider = tenantDatasourceProvider;
    this.tenantProvisioningExecutor = tenantProvisioningExecutor;
    this.requiresNew = new TransactionTemplate(transactionManager);
    this.requiresNew.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    this.secretCipher = appAesKeyBase64 == null || appAesKeyBase64.isBlank() ? null : new TenantSecretCipher(appAesKeyBase64);
  }

  public Map<String, Object> internalAccessProfile(long userId) {
    List<Map<String, Object>> users = jdbc.queryForList(
        "select id,full_name,status,must_change_password,language,department_id,position_id "
            + "from users where id=?", userId);
    if (users.isEmpty()) throw error("MSG-32", "Không tìm thấy người dùng", HttpStatus.NOT_FOUND);
    Map<String, Object> user = users.getFirst();
    List<Long> roleIds = jdbc.queryForList(
        "select role_id from user_roles where user_id=? union "
            + "select pr.role_id from position_roles pr join users u on u.position_id=pr.position_id where u.id=? order by role_id",
        Long.class, userId, userId);
    List<String> permissions = jdbc.queryForList(
        "select distinct rp.permission_code from role_permissions rp where rp.role_id in ("
            + "select role_id from user_roles where user_id=? union "
            + "select pr.role_id from position_roles pr join users u on u.position_id=pr.position_id where u.id=?) "
            + "order by rp.permission_code", String.class, userId, userId);
    Object departmentId = user.get("department_id");
    List<Long> departmentChain = departmentId instanceof Number id
        ? jdbc.queryForList("with recursive chain(id,parent_id,depth) as ("
            + "select id,parent_id,0 from departments where id=? union all "
            + "select d.id,d.parent_id,c.depth+1 from departments d join chain c on d.id=c.parent_id) "
            + "select id from chain order by depth", Long.class, id.longValue())
        : List.of();
    List<Long> managedDepartmentIds = jdbc.queryForList(
        "select id from departments where manager_user_id=? order by id", Long.class, userId);
    Map<String, Object> result = new LinkedHashMap<>();
    result.put("userId", userId);
    result.put("fullName", user.get("full_name"));
    String userStatus = Objects.toString(user.get("status"), "INACTIVE");
    result.put("status", Set.of("ACTIVE", "LOCKED").contains(userStatus) ? userStatus : "INACTIVE");
    result.put("mustChangePassword", user.get("must_change_password"));
    result.put("language", user.get("language"));
    result.put("departmentId", departmentId);
    result.put("departmentChain", departmentChain);
    result.put("roleIds", roleIds);
    result.put("permissions", permissions);
    result.put("managedDepartmentIds", managedDepartmentIds);
    return result;
  }

  public List<Map<String, Object>> internalAiEnabledTenants() {
    return jdbc.queryForList(
        "select t.code as \"tenantCode\" from public.tenants t left join lateral"
            + " (select s.package_id,s.start_date,s.end_date from public.tenant_subscriptions s"
            + " where s.tenant_id=t.id and s.status in ('ACTIVE','PENDING')"
            + " and s.start_date<=current_date and (s.end_date is null or s.end_date>=current_date)"
            + " order by s.start_date desc,s.id desc limit 1) active_sub on true"
            + " join public.service_packages p on p.id=coalesce(active_sub.package_id,t.package_id)"
            + " where t.status='ACTIVE'"
            + " and (coalesce(active_sub.start_date,t.effective_date) is null"
            + " or coalesce(active_sub.start_date,t.effective_date)<=current_date)"
            + " and (coalesce(active_sub.end_date,t.expire_date) is null"
            + " or coalesce(active_sub.end_date,t.expire_date)>=current_date)"
            + " and coalesce((p.features_json::jsonb->>'ai')::boolean,false)"
            + " order by t.code");
  }

  public Map<String, Object> internalTenantRuntime(String tenantCode) {
    List<Map<String, Object>> rows = jdbc.queryForList("select t.id,t.code as \"tenantCode\",t.display_name as \"tenantName\", "
        + "t.status,coalesce(active_sub.start_date,t.effective_date) as \"effectiveDate\", "
        + "coalesce(active_sub.end_date,t.expire_date) as \"expireDate\",t.db_host as host,t.db_port as port, "
        + "t.db_name as \"dbName\",t.db_user as \"dbUser\",t.db_password_encrypted as \"dbPasswordEncrypted\", "
        + "p.package_code as \"packageCode\",p.package_name as \"packageName\", "
        + "coalesce((p.features_json::jsonb->>'ai')::boolean,false) as \"aiEnabled\", "
        + "p.max_ai_calls_per_month as \"maxAiCallsPerMonth\",p.max_knowledge_chunks as \"maxKnowledgeChunks\", "
        + "p.storage_limit_gb as \"storageLimitGb\" from public.tenants t "
        + "left join lateral(select s.start_date,s.end_date,p0.* from public.tenant_subscriptions s "
        + "join public.service_packages p0 on p0.id=s.package_id where s.tenant_id=t.id and s.status in ('ACTIVE','PENDING') "
        + "and s.start_date<=current_date and (s.end_date is null or s.end_date>=current_date) "
        + "order by s.start_date desc,s.id desc limit 1) active_sub on true "
        + "join public.service_packages p on p.id=coalesce(active_sub.id,t.package_id) where t.code=?", tenantCode);
    if (rows.isEmpty()) throw error("MSG-32", "Không tìm thấy doanh nghiệp", HttpStatus.NOT_FOUND);
    Map<String, Object> row = rows.getFirst();
    LocalDate expireDate = row.get("expireDate") instanceof java.sql.Date date ? date.toLocalDate() : null;
    String status = Objects.toString(row.get("status"), "PROVISIONING");
    if ("ACTIVE".equals(status) && expireDate != null && expireDate.isBefore(LocalDate.now())) {
      jdbc.update("update public.tenants set status='EXPIRED',updated_at=now() where id=? and status='ACTIVE'", row.get("id"));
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
    Integer limit = jdbc.queryForObject("select coalesce((select p.max_ai_calls_per_month from public.tenant_subscriptions s "
        + "join public.service_packages p on p.id=s.package_id where s.tenant_id=t.id and s.status in ('ACTIVE','PENDING') "
        + "and s.start_date<=current_date and (s.end_date is null or s.end_date>=current_date) "
        + "order by s.start_date desc,s.id desc limit 1),(select p.max_ai_calls_per_month from public.service_packages p where p.id=t.package_id)) "
        + "from public.tenants t where t.id=?", Integer.class, tenantId);
    jdbc.update("insert into public.tenant_usages(tenant_id,usage_month) values(?,?) on conflict do nothing", tenantId, monthStart);
    List<Long> updated = jdbc.queryForList("update public.tenant_usages set ai_call_count=ai_call_count+1,updated_at=now() "
        + "where tenant_id=? and usage_month=? and (?::integer is null or ai_call_count<?) returning ai_call_count",
        Long.class, tenantId, monthStart, limit, limit);
    Long used = updated.isEmpty() ? jdbc.queryForObject("select ai_call_count from public.tenant_usages where tenant_id=? and usage_month=?", Long.class, tenantId, monthStart) : updated.getFirst();
    Map<String, Object> result = new LinkedHashMap<>();
    result.put("granted", !updated.isEmpty()); result.put("month", month.toString());
    result.put("used", used == null ? 0L : used); result.put("limit", limit);
    return result;
  }

  public Map<String, Object> releaseAiCall(String tenantCode, String requestedMonth) {
    long tenantId = internalTenantId(tenantCode);
    YearMonth month = parseUsageMonth(requestedMonth);
    LocalDate monthStart = month.atDay(1);
    jdbc.update("insert into public.tenant_usages(tenant_id,usage_month) values(?,?) on conflict do nothing", tenantId, monthStart);
    Long used = jdbc.queryForObject("update public.tenant_usages set ai_call_count=greatest(0,ai_call_count-1),updated_at=now() "
        + "where tenant_id=? and usage_month=? returning ai_call_count", Long.class, tenantId, monthStart);
    return Map.of("month", month.toString(), "used", used == null ? 0L : used);
  }

  public Map<String, Object> updateKnowledgeChunkUsage(String tenantCode, long count) {
    if (count < 0) throw error("MSG-58", "count không hợp lệ", HttpStatus.BAD_REQUEST);
    long tenantId = internalTenantId(tenantCode);
    YearMonth month = YearMonth.now(ZoneId.of("Asia/Ho_Chi_Minh"));
    LocalDate monthStart = month.atDay(1);
    jdbc.update("insert into public.tenant_usages(tenant_id,usage_month,knowledge_chunk_count) values(?,?,?) "
        + "on conflict(tenant_id,usage_month) do update set knowledge_chunk_count=excluded.knowledge_chunk_count,updated_at=now()",
        tenantId, monthStart, count);
    return Map.of("month", month.toString(), "count", count);
  }

  public Map<String, Object> tenantAiUsage(String tenantCode, String requestedMonth) {
    long tenantId = internalTenantId(tenantCode);
    YearMonth month = requestedMonth == null || requestedMonth.isBlank()
        ? YearMonth.now(ZoneId.of("Asia/Ho_Chi_Minh")) : parseUsageMonth(requestedMonth);
    List<Map<String, Object>> rows = jdbc.queryForList("select ai_call_count as \"aiCallCount\", "
        + "knowledge_chunk_count as \"knowledgeChunkCount\" from public.tenant_usages where tenant_id=? and usage_month=?",
        tenantId, month.atDay(1));
    Map<String, Object> row = rows.isEmpty() ? Map.of("aiCallCount", 0L, "knowledgeChunkCount", 0L) : rows.getFirst();
    List<String> months = jdbc.queryForList("select to_char(usage_month,'YYYY-MM') from public.tenant_usages "
        + "where tenant_id=? order by usage_month desc", String.class, tenantId);
    Map<String, Object> result = new LinkedHashMap<>();
    result.put("month", month.toString()); result.put("hasData", !rows.isEmpty());
    result.putAll(row); result.put("months", months);
    return result;
  }

  private long internalTenantId(String tenantCode) {
    List<Long> ids = jdbc.queryForList("select id from public.tenants where code=?", Long.class, tenantCode);
    if (ids.isEmpty()) throw error("MSG-32", "Không tìm thấy doanh nghiệp", HttpStatus.NOT_FOUND);
    return ids.getFirst();
  }

  private YearMonth parseUsageMonth(String value) {
    try { return YearMonth.parse(value); }
    catch (Exception ex) { throw error("MSG-58", "month phải có định dạng yyyy-MM", HttpStatus.BAD_REQUEST); }
  }

  public Map<String, Object> internalDirectory(List<Long> departmentIds, List<Long> roleIds, List<Long> userIds) {
    Map<String, Object> result = new LinkedHashMap<>();
    result.put("departments", internalDirectoryRows("select id,name,parent_id as \"parentId\" from departments", departmentIds));
    result.put("roles", internalDirectoryRows("select id,name from roles", roleIds));
    result.put("users", internalDirectoryRows("select id,full_name as \"fullName\" from users", userIds));
    return result;
  }

  private List<Map<String, Object>> internalDirectoryRows(String select, List<Long> ids) {
    if (ids.isEmpty()) return List.of();
    String placeholders = String.join(",", Collections.nCopies(ids.size(), "?"));
    Object[] args = ids.toArray();
    return jdbc.queryForList(select + " where id in (" + placeholders + ") order by id", args);
  }

  public Map<String, Object> internalLlmKey(String tenantCode) {
    return tenantSetting(tenantCode);
  }

  public Map<String, Object> updateInternalLlmKey(String tenantCode, String encryptedKey) {
    if (encryptedKey != null && encryptedKey.length() > 500)
      throw error("MSG-58", "encryptedKey vượt quá 500 ký tự", HttpStatus.BAD_REQUEST);
    withTenantContext(tenantCode, () -> jdbc.update(
        "insert into tenant_settings(id,llm_api_key_encrypted,updated_at) values(1,?,now()) "
            + "on conflict(id) do update set llm_api_key_encrypted=excluded.llm_api_key_encrypted,updated_at=now()",
        encryptedKey));
    return tenantSetting(tenantCode);
  }

  public void deleteInternalLlmKey(String tenantCode) {
    withTenantContext(tenantCode, () -> jdbc.update(
        "update tenant_settings set llm_api_key_encrypted=null,updated_at=now() where id=1"));
  }

  private Map<String, Object> tenantSetting(String tenantCode) {
    List<Map<String, Object>> rows = withTenantContext(tenantCode, () -> jdbc.queryForList(
        "select llm_api_key_encrypted as \"encryptedKey\",updated_at as \"updatedAt\" from tenant_settings where id=1"));
    Map<String, Object> result = new LinkedHashMap<>();
    result.put("encryptedKey", rows.isEmpty() ? null : rows.getFirst().get("encryptedKey"));
    result.put("updatedAt", rows.isEmpty() ? null : rows.getFirst().get("updatedAt"));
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
    Long id = withTenantContext(tenantCode, () -> jdbc.queryForObject(
        "insert into tenant_audit_logs(actor_user_id,action,entity_type,target_id,detail,ip_address) "
            + "values(?,?,?,?,?::jsonb,?::inet) returning id", Long.class, actorId, action,
        entityType, targetId, detailJson, body.get("ipAddress")));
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
    for (Map<String, Object> row : jdbc.queryForList(
        "select * from public.service_packages where is_active=true order by price asc,id asc")) {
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
    if (packageId != null && !Boolean.TRUE.equals(jdbc.queryForObject(
        "select exists(select 1 from public.service_packages where id=? and is_active=true)", Boolean.class, packageId)))
      throw error("MSG-58", "Gói dịch vụ không còn được cung cấp", HttpStatus.BAD_REQUEST);
    jdbc.execute((ConnectionCallback<Void>) connection -> {
      try (java.sql.PreparedStatement statement = connection.prepareStatement(
          "select pg_advisory_xact_lock(hashtext(?))")) {
        statement.setString(1, ipAddress);
        statement.execute();
      }
      return null;
    });
    Long recent = jdbc.queryForObject("select count(*) from public.contact_requests "
        + "where ip_address=?::inet and created_at>now()-interval '10 minutes'", Long.class, ipAddress);
    if (recent != null && recent >= 3)
      throw error("MSG-17", "Bạn đã gửi quá nhiều yêu cầu. Vui lòng thử lại sau 10 phút.", HttpStatus.TOO_MANY_REQUESTS);
    Long id = jdbc.queryForObject("insert into public.contact_requests(company_name,contact_name,email,phone,"
        + "package_id,expected_users,message,ip_address) values(?,?,?,?,?,?,?,?::inet) returning id",
        Long.class, company, contact, email, phone, packageId, expectedUsers,
        message.isBlank() ? null : message, ipAddress);
    return Map.of("id", id, "accepted", true);
  }

  public Map<String, Object> contactRequests(int page, int size, Map<String, String> filters) {
    String q = filters.get("q");
    String like = q == null || q.isBlank() ? null : "%" + q.trim() + "%";
    String status = filters.get("status");
    List<Map<String, Object>> rows = jdbc.queryForList("select cr.*,p.package_name,t.code tenant_code,"
        + "t.display_name tenant_name from public.contact_requests cr left join public.service_packages p "
        + "on p.id=cr.package_id left join public.tenants t on t.id=cr.tenant_id where "
        + "(?::text is null or cr.status=?) and (?::text is null or cr.company_name ilike ? "
        + "or cr.contact_name ilike ? or cr.email ilike ? or cr.phone ilike ?) "
        + "order by cr.created_at desc,cr.id desc limit ? offset ?", status, status, like, like, like, like, like,
        size, page * size);
    Long total = jdbc.queryForObject("select count(*) from public.contact_requests cr where "
        + "(?::text is null or cr.status=?) and (?::text is null or cr.company_name ilike ? "
        + "or cr.contact_name ilike ? or cr.email ilike ? or cr.phone ilike ?)", Long.class,
        status, status, like, like, like, like, like);
    return Map.of("data", rows.stream().map(this::contactRequestApiItem).toList(), "meta",
        PageMeta.builder().page(page).size(size).totalElements(total == null ? 0 : total)
            .totalPages((int) Math.ceil((total == null ? 0 : total) / (double) size)).build());
  }

  public Map<String, Object> contactRequest(long id) {
    List<Map<String, Object>> rows = jdbc.queryForList("select cr.*,p.package_name,t.code tenant_code,"
        + "t.display_name tenant_name from public.contact_requests cr left join public.service_packages p "
        + "on p.id=cr.package_id left join public.tenants t on t.id=cr.tenant_id where cr.id=?", id);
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
      if (!Boolean.TRUE.equals(jdbc.queryForObject("select exists(select 1 from public.tenants where id=?)",
          Boolean.class, tenantId))) throw error("MSG-32", "Không tìm thấy doanh nghiệp", HttpStatus.NOT_FOUND);
    }
    jdbc.update("update public.contact_requests set status=?,note=?,tenant_id=?,updated_at=now() where id=?",
        status, note.isBlank() ? null : note, tenantId, id);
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
    Boolean allowed =
        jdbc.queryForObject(
            "select exists(select 1 from roles r where (r.role_code=? or r.name=?) and ("
                + "r.id in (select role_id from user_roles where user_id=?) or "
                + "r.id in (select pr.role_id from position_roles pr join users u on"
                + " u.position_id=pr.position_id where u.id=?)))",
            Boolean.class,
            roleName,
            roleName,
            actor,
            actor);
    return Boolean.TRUE.equals(allowed);
  }

  private void requireSystemAdmin(long actor) {
    Boolean allowed =
        jdbc.queryForObject(
            "select exists(select 1 from public.system_admins where id=? and status='ACTIVE')",
            Boolean.class,
            actor);
    if (!Boolean.TRUE.equals(allowed))
      throw error("MSG-30", "Yêu cầu tài khoản quản trị nền tảng", HttpStatus.FORBIDDEN);
  }

  public Map<String, Object> servicePackages(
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
        Map.of("packageCode", "package_code", "price", "price", "createdAt", "created_at");
    String col = sortCols.get(sort);
    if (col == null) throw error("MSG-58", "Trường sắp xếp không hợp lệ", HttpStatus.BAD_REQUEST);
    List<Map<String, Object>> rows =
        jdbc.queryForList(
            "select p.*, (select count(*) from public.tenant_subscriptions s where"
                + " s.package_id=p.id and s.status in ('ACTIVE','PENDING')"
                + " and s.start_date<=current_date and (s.end_date is null or s.end_date>=current_date))"
                + " as \"activeSubscriptionCount\","
                + " (select count(*) from public.tenants t where t.status<>'DELETED' and"
                + " coalesce((select s.package_id from public.tenant_subscriptions s where"
                + " s.tenant_id=t.id and s.status in ('ACTIVE','PENDING') and s.start_date<=current_date"
                + " and (s.end_date is null or s.end_date>=current_date) order by s.start_date desc,s.id desc"
                + " limit 1),t.package_id)=p.id) as \"tenantCount\" from"
                + " public.service_packages p where (?::boolean is null or p.is_active=?) and"
                + " (?::text is null or p.package_code ilike ? or p.package_name ilike ?) order by"
                + " p."
                + col
                + " "
                + direction
                + " limit ? offset ?",
            activeFilter,
            activeFilter,
            q,
            like,
            like,
            size,
            page * size);
    Long total =
        jdbc.queryForObject(
            "select count(*) from public.service_packages p where (?::boolean is null or"
                + " p.is_active=?) and (?::text is null or p.package_code ilike ? or p.package_name"
                + " ilike ?)",
            Long.class,
            activeFilter,
            activeFilter,
            q,
            like,
            like);
    rows.replaceAll(this::packageApiItem);
    return Map.of(
        "data",
        rows,
        "meta",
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
        jdbc.queryForList(
            "select t.id,t.code,t.display_name from public.tenants t where"
                + " coalesce((select s.package_id from public.tenant_subscriptions s"
                + " where s.tenant_id=t.id and s.status in ('ACTIVE','PENDING')"
                + " and s.start_date<=current_date and (s.end_date is null or s.end_date>=current_date)"
                + " order by s.start_date desc,s.id desc limit 1),t.package_id)=?",
            id);
    List<Map<String, Object>> over = new ArrayList<>();
    for (Map<String, Object> tenant : affected) {
      String code = Objects.toString(tenant.get("code"));
      try {
        TenantContext.set(code);
        int users =
            jdbc.queryForObject(
                "select count(*) from users where status <> 'ANONYMIZED'", Integer.class);
        int departments = jdbc.queryForObject("select count(*) from departments", Integer.class);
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

  public Map<String, Object> tenants(long actor, int page, int size, Map<String, String> filters) {
    requireSystemAdmin(actor);
    if (page < 0 || size < 1 || size > 100)
      throw error("MSG-58", "Tham số phân trang không hợp lệ", HttpStatus.BAD_REQUEST);
    String q = filters.get("q");
    String statuses = filters.get("status"), packageIds = filters.get("packageId");
    validateTenantListFilters(statuses, packageIds, filters);
    String like = q == null ? null : "%" + q.trim() + "%";
    // DB lưu trạng thái chấm dứt là `DELETED`; hợp đồng FE là `TERMINATED`.
    if (statuses != null) statuses = statuses.replace("TERMINATED", "DELETED");
    String orderBy = tenantOrderBy(filters.get("sort"));
    List<Map<String, Object>> rows =
        jdbc.queryForList(
            "select t.*,coalesce(active_subscription.package_id,t.package_id) as effective_package_id,"
                + "coalesce(active_subscription.package_name,p.package_name) as package_name,"
                + "coalesce(active_subscription.max_users,p.max_users) as max_users,"
                + "active_subscription.start_date,active_subscription.end_date from public.tenants t left join"
                + " public.service_packages p on p.id=t.package_id left join lateral (select"
                + " s.package_id,s.start_date,s.end_date,p0.package_name,p0.max_users"
                + " from public.tenant_subscriptions s join public.service_packages p0 on p0.id=s.package_id where"
                + " s.tenant_id=t.id and s.status in ('ACTIVE','PENDING') and s.start_date<=current_date"
                + " and (s.end_date is null or s.end_date>=current_date) order by s.start_date desc,s.id desc limit 1)"
                + " active_subscription on true where (?::text is null or t.code ilike ? or unaccent(lower(t.display_name)) ilike unaccent(lower(?)))"
                + " and (?::text is null or t.status=any(string_to_array(?,',')))"
                + " and (?::text is null or coalesce(active_subscription.package_id,t.package_id)=any(string_to_array(?,',')::bigint[]))"
                + " and (?::date is null or coalesce(active_subscription.end_date,t.expire_date)<=?::date)"
                + " order by " + orderBy + " limit ? offset ?",
            like,
            like,
            like,
            statuses, statuses,
            packageIds, packageIds,
            filters.get("expireBefore"), filters.get("expireBefore"),
            size,
            page * size);
    rows.replaceAll(row -> {
      Map<String, Object> item = tenantApiItem(row);
      item.put("userCount", tenantUserCount(Objects.toString(row.get("code"), "")));
      return item;
    });
    Long total =
        jdbc.queryForObject(
            "select count(*) from public.tenants t left join lateral (select s.package_id,s.end_date from public.tenant_subscriptions s "
                + "where s.tenant_id=t.id and s.status in ('ACTIVE','PENDING') and s.start_date<=current_date"
                + " and (s.end_date is null or s.end_date>=current_date) order by s.start_date desc,s.id desc limit 1) active_subscription on true "
                + "where (?::text is null or t.code ilike ? or"
                + " unaccent(lower(t.display_name)) ilike unaccent(lower(?))) and (?::text is null or t.status=any(string_to_array(?,',')))"
                + " and (?::text is null or coalesce(active_subscription.package_id,t.package_id)=any(string_to_array(?,',')::bigint[]))"
                + " and (?::date is null or coalesce(active_subscription.end_date,t.expire_date)<=?::date)",
            Long.class,
            like,
            like,
            like,
            statuses, statuses,
            packageIds, packageIds,
            filters.get("expireBefore"), filters.get("expireBefore"));
    return Map.of(
        "data",
        rows,
        "meta",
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
    if (sort == null || sort.isBlank())
      return "case when t.status='PROVISION_FAILED' then 0 when t.status='EXPIRED' then 1 "
          + "when t.status='SUSPENDED' then 2 when coalesce(active_subscription.end_date,t.expire_date)<current_date+30 then 3 else 4 end, t.created_at desc";
    String[] parts = sort.split(",", 2);
    String column = Map.of("tenantCode", "t.code", "tenantName", "t.display_name", "status", "t.status",
        "createdAt", "t.created_at", "expireDate", "coalesce(active_subscription.end_date,t.expire_date)",
        "packageName", "coalesce(active_subscription.package_name,p.package_name)").get(parts[0]);
    if (column == null) throw error("MSG-58", "Trường sắp xếp không hợp lệ", HttpStatus.BAD_REQUEST);
    String direction = parts.length == 2 && "asc".equalsIgnoreCase(parts[1]) ? "asc" : "desc";
    if (parts.length == 2 && !Set.of("asc", "desc").contains(parts[1].toLowerCase(Locale.ROOT)))
      throw error("MSG-58", "Chiều sắp xếp không hợp lệ", HttpStatus.BAD_REQUEST);
    return column + " " + direction + ",t.id desc";
  }

  private Long tenantUserCount(String code) {
    if (code == null || !code.matches("[a-z0-9][a-z0-9-]{0,29}")) return null;
    String previous = TenantContext.current();
    try {
      // Bảng `users` nằm trong CSDL riêng của tenant — bể định tuyến chỉ tới đúng khi có ngữ cảnh.
      TenantContext.set(code);
      return jdbc.queryForObject(
          "select count(*) from users where status not in ('ANONYMIZED','INACTIVE')",
          Long.class);
    } catch (RuntimeException ex) {
      log.warn("Could not read user count for tenant {}", code, ex);
      return null;
    } finally {
      restoreTenantContext(previous);
    }
  }

  /** FE CodeAvailability contract: { code, available, reason } — reason null when usable (EP-03-09). */
  public Map<String, Object> tenantCodeAvailability(long actor, String code) {
    requireSystemAdmin(actor);
    String normalized = code == null ? "" : code.trim().toLowerCase(Locale.ROOT);
    if (!normalized.matches("[a-z0-9][a-z0-9-]{1,29}"))
      return Map.of("code", normalized, "available", false, "reason", "INVALID_FORMAT");
    Boolean exists =
        jdbc.queryForObject(
            "select exists(select 1 from public.tenants "
                + "where code=? and status<>'PROVISION_FAILED')",
            Boolean.class,
            normalized);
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
        jdbc.queryForList(
            "select t.*,coalesce(active_subscription.package_id,t.package_id) as effective_package_id,"
                + "coalesce(active_subscription.start_date,t.effective_date) as start_date,"
                + "coalesce(active_subscription.end_date,t.expire_date) as end_date,"
                + "p.package_code,p.package_name,p.max_users from public.tenants t left join lateral"
                + " (select s.package_id,s.start_date,s.end_date from public.tenant_subscriptions s"
                + " where s.tenant_id=t.id and s.status in ('ACTIVE','PENDING')"
                + " and s.start_date<=current_date and (s.end_date is null or s.end_date>=current_date)"
                + " order by s.start_date desc,s.id desc limit 1) active_subscription on true"
                + " left join public.service_packages p on p.id=coalesce(active_subscription.package_id,t.package_id)"
                + " where t.id=?",
            id);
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
    return result;
  }

  /** Full response shape consumed by the platform tenant detail page (EP-03-11). */
  public Map<String, Object> tenantDetailPageApi(long actor, long id) {
    Map<String, Object> tenant = tenantDetail(actor, id);
    String code = Objects.toString(tenant.get("code"));
    Map<String, Object> result = new LinkedHashMap<>();
    result.put("info", tenantDetailApi(actor, id));
    result.put("connection", tenantConnectionInfo(code));
    result.put("subscriptions", tenantSubscriptions(actor, id, 0, 100).get("data"));
    result.put("invoices", tenantInvoiceBriefs(id));
    result.put("usage", tenantUsageApi(actor, id,
        java.time.YearMonth.now(java.time.ZoneId.of("Asia/Ho_Chi_Minh")).toString()));
    result.put("dataSummary", tenantDataSummary(code));
    return result;
  }

  private Map<String, Object> tenantConnectionInfo(String tenantCode) {
    String version = tenantSchemaVersion(tenantCode);
    if (databasePerTenant) {
      List<Map<String, Object>> rows = jdbc.queryForList(
          "select db_host,db_port,db_name,db_user from public.tenants where code=?", tenantCode);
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
    return jdbc.execute((ConnectionCallback<Map<String, Object>>) connection -> {
      java.sql.DatabaseMetaData metadata = connection.getMetaData();
      URI jdbcUri = URI.create(metadata.getURL().substring("jdbc:".length()));
      String path = jdbcUri.getPath();
      Map<String, Object> result = new LinkedHashMap<>();
      result.put("host", Objects.toString(jdbcUri.getHost(), ""));
      result.put("port", jdbcUri.getPort() < 0 ? 5432 : jdbcUri.getPort());
      result.put("dbName", path == null || path.length() < 2 ? databaseName : path.substring(1));
      result.put("dbUser", metadata.getUserName());
      result.put("schemaVersion", version);
      result.put("latestSchemaVersion", LATEST_TENANT_SCHEMA_VERSION);
      return result;
    });
  }

  private String tenantSchemaVersion(String schemaOrCode) {
    String code = schemaOrCode.startsWith("tenant_") ? schemaOrCode.substring("tenant_".length()) : schemaOrCode;
    if (databasePerTenant) {
      String previous = TenantContext.current();
      try {
        TenantContext.set(code);
        Boolean exists = jdbc.queryForObject(
            "select exists(select 1 from information_schema.tables where table_schema='public' and table_name='flyway_schema_history')",
            Boolean.class);
        if (!Boolean.TRUE.equals(exists)) return null;
        List<String> versions = jdbc.queryForList(
            "select version from public.flyway_schema_history where success=true and version is not null order by installed_rank desc limit 1",
            String.class);
        return versions.isEmpty() ? null : versions.getFirst();
      } catch (Exception ex) {
        log.warn("Could not read tenant schema version for {}: {}", code, ex.getMessage());
        return null;
      } finally {
        restoreTenantContext(previous);
      }
    }
    String schema = "tenant_" + code;
    Boolean exists = jdbc.queryForObject(
        "select exists(select 1 from information_schema.tables where table_schema=? "
            + "and table_name='flyway_schema_history')", Boolean.class, schema);
    if (!Boolean.TRUE.equals(exists)) return null;
    List<String> versions = jdbc.queryForList(
        "select version from \"" + schema.replace("\"", "\"\"")
            + "\".flyway_schema_history where success=true and version is not null "
            + "order by installed_rank desc limit 1", String.class);
    return versions.isEmpty() ? null : versions.getFirst();
  }

  private List<Map<String, Object>> tenantInvoiceBriefs(long tenantId) {
    List<Map<String, Object>> rows = jdbc.queryForList(
        "select i.id,i.invoice_number,i.amount,i.due_date,i.paid_at,i.status,i.created_at,"
            + "i.subscription_id,s.start_date,s.end_date,p.package_name from public.invoices i "
            + "left join public.tenant_subscriptions s on s.id=i.subscription_id "
            + "left join public.service_packages p on p.id=s.package_id "
            + "where i.tenant_id=? order by i.created_at desc,i.id desc limit 5", tenantId);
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
      invoice.put("period", period);
      result.add(invoice);
    }
    return result;
  }

  private Map<String, Object> tenantDataSummary(String tenantCode) {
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
        result.put("userCount", jdbc.queryForObject("select count(*) from users", Long.class));
      if (tenantTableExists("tickets"))
        result.put("ticketCount", jdbc.queryForObject("select count(*) from tickets", Long.class));
      if (tenantTableExists("knowledge_documents"))
        result.put(
            "documentCount",
            jdbc.queryForObject("select count(*) from knowledge_documents", Long.class));
      return result;
    } finally {
      if (previous == null) TenantContext.clear(); else TenantContext.set(previous);
    }
  }

  /** Whether the table exists in the database the current TenantContext routes to. */
  private boolean tenantTableExists(String table) {
    return Boolean.TRUE.equals(
        jdbc.queryForObject(
            "select exists(select 1 from information_schema.tables"
                + " where table_schema=current_schema() and lower(table_name)=lower(?))",
            Boolean.class,
            table));
  }

  private boolean tenantSchemaExists(String tenantCode) {
    if (databasePerTenant) {
      // A tenant row can exist while provisioning is still running; only a row with a
      // provisioned database can be addressed through the tenant datasource.
      return Boolean.TRUE.equals(jdbc.queryForObject(
          "select exists(select 1 from public.tenants where code=? and status in ('ACTIVE','PROVISIONING','SUSPENDED','EXPIRED')"
              + " and db_name is not null and db_user is not null and db_password_encrypted is not null)",
          Boolean.class, tenantCode));
    }
    return Boolean.TRUE.equals(jdbc.queryForObject(
        "select exists(select 1 from information_schema.schemata where schema_name=?)",
        Boolean.class, "tenant_" + tenantCode));
  }

  @Transactional
  public Map<String, Object> updateTenant(long actor, long id, Map<String, Object> body) {
    requireSystemAdmin(actor);
    tenantDetail(actor, id);
    if (body == null) body = Map.of();
    jdbc.update(
        "update public.tenants set"
            + " display_name=coalesce(?,display_name),tax_code=?,admin_email=?,phone=?,address=?,"
            + "default_language=coalesce(?,default_language),updated_at=now()"
            + " where id=?",
        body.getOrDefault("tenantName", body.get("displayName")),
        body.get("taxCode"), body.get("adminEmail"), body.get("phone"), body.get("address"),
        body.get("defaultLanguage"),
        id);
    String code = Objects.toString(tenantDetail(actor, id).get("code"));
    String previous = TenantContext.current();
    try {
      TenantContext.set(code);
      jdbc.update("update users set email=?,updated_at=now() where username=?",
          body.get("adminEmail"), tenantDetail(actor, id).get("admin_username"));
    } finally {
      if (previous == null) TenantContext.clear(); else TenantContext.set(previous);
    }
    return tenantDetailApi(actor, id);
  }

  public Map<String, Object> tenantProvisioning(long actor, long id) {
    Map<String, Object> tenant = tenantDetail(actor, id);
    long tenantId = ((Number) tenant.get("id")).longValue();
    List<Map<String, Object>> steps = jdbc.queryForList(
        "select step_no as no,step_name as name,state,duration_ms as \"durationMs\" "
            + "from public.tenant_provisioning_steps where tenant_id=? order by step_no", tenantId);
    if (steps.isEmpty()) steps = pendingProvisionSteps(tenantId);
    List<Map<String, Object>> mailRows = jdbc.queryForList(
        "select status,attempts,last_error as \"lastError\",sent_at as \"sentAt\" "
            + "from public.mail_outbox where tenant_id=? order by id desc limit 1", tenantId);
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
      jdbc.update("insert into public.tenant_provisioning_steps(tenant_id,step_no,step_name,state) "
          + "values(?,?,?,'PENDING') on conflict(tenant_id,step_no) do nothing", tenantId, i + 1, names[i]);
      result.add(provisionStep(i + 1, names[i], "PENDING"));
    }
    return result;
  }

  private List<Map<String, Object>> provisionStepRows(long tenantId) {
    return jdbc.queryForList("select step_no as no,step_name as name,state,duration_ms as \"durationMs\" "
        + "from public.tenant_provisioning_steps where tenant_id=? order by step_no", tenantId);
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
    jdbc.update("update public.tenants set status=?,terminated_at=case when ?='DELETED' then now() else terminated_at end,updated_at=now() where id=?", databaseStatus, databaseStatus, id);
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
        String currentDb = jdbc.queryForObject("select current_database()", String.class);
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
        jdbc.queryForObject(
            "select exists(select 1 from information_schema.schemata where schema_name=?)",
            Boolean.class,
            "tenant_" + code);
    return Map.of(
        "tenantId",
        id,
        "tenantCode",
        code,
        "reachable",
        Boolean.TRUE.equals(schema),
        "database",
        jdbc.queryForObject("select current_database()", String.class),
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
          ? jdbc.queryForObject("select count(*) from users", Long.class) : 0L);
      usage.put("departments", tenantTableExists("departments")
          ? jdbc.queryForObject("select count(*) from departments", Long.class) : 0L);
      usage.put("forms", tenantTableExists("form_templates")
          ? jdbc.queryForObject("select count(*) from form_templates", Long.class) : 0L);
      usage.put("tickets", tenantTableExists("tickets")
          ? jdbc.queryForObject("select count(*) from tickets", Long.class) : 0L);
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
    List<Map<String, Object>> platformUsage = masterJdbc.queryForList(
        "select ai_call_count,knowledge_chunk_count from public.tenant_usages"
            + " where tenant_id=? and usage_month=?",
        id, month.atDay(1));
    long aiCallsUsed = platformUsage.isEmpty()
        ? 0L : ((Number) platformUsage.getFirst().get("ai_call_count")).longValue();
    long chunksUsed = platformUsage.isEmpty()
        ? 0L : ((Number) platformUsage.getFirst().get("knowledge_chunk_count")).longValue();

    String previous = TenantContext.current();
    try {
      TenantContext.set(code);
      java.time.ZoneId zone = java.time.ZoneId.of("Asia/Ho_Chi_Minh");
      java.sql.Timestamp from =
          java.sql.Timestamp.from(month.atDay(1).atStartOfDay(zone).toInstant());
      java.sql.Timestamp to =
          java.sql.Timestamp.from(month.plusMonths(1).atDay(1).atStartOfDay(zone).toInstant());
      Map<String, Number> used = new LinkedHashMap<>();
      used.put("maxUsers", jdbc.queryForObject(
          "select count(*) from users where status<>'ANONYMIZED'", Long.class));
      used.put("maxDepartments", jdbc.queryForObject("select count(*) from departments", Long.class));
      // RAG owns its tables and creates them lazily; a tenant without knowledge data has none.
      used.put("storageLimitGb", tenantTableExists("knowledge_files")
          ? jdbc.queryForObject(
              "select coalesce(sum(file_size),0)::double precision/1073741824 from knowledge_files",
              Double.class)
          : 0.0);
      used.put("maxFormTemplates", jdbc.queryForObject("select count(*) from form_templates", Long.class));
      used.put("maxTicketsPerMonth", jdbc.queryForObject(
          "select count(*) from tickets where created_at>=? and created_at<?", Long.class, from, to));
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
  public Map<String, Object> tenantSubscriptions(long actor, long id, int page, int size) {
    tenantDetail(actor, id);
    String sql = "select * from ("
        + "select s.*,p.package_name,"
        + " row_number() over (order by s.created_at,s.id) as period_no,"
        + " i.id invoice_id,i.invoice_number,i.status invoice_status"
        + " from public.tenant_subscriptions s"
        + " join public.service_packages p on p.id=s.package_id"
        + " left join lateral ("
        + "  select i2.id,i2.invoice_number,i2.status from public.invoices i2"
        + "  where i2.subscription_id=s.id and i2.status<>'CANCELLED'"
        + "  order by case when i2.status='PAID' then 0 else 1 end,i2.created_at desc,i2.id desc limit 1"
        + " ) i on true"
        + " where s.tenant_id=?"
        + ") x order by created_at desc,id desc limit ? offset ?";
    List<Map<String, Object>> rows = jdbc.queryForList(sql, id, size, page * (long) size);
    Long total = jdbc.queryForObject(
        "select count(*) from public.tenant_subscriptions where tenant_id=?", Long.class, id);
    long count = total == null ? 0 : total;
    return Map.of("data", rows.stream().map(this::subscriptionApiItem).toList(), "meta",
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

  @Transactional
  public Map<String, Object> createSubscription(
      long actor, long tenantId, Map<String, Object> body) {
    Map<String, Object> tenant = tenantDetail(actor, tenantId);
    String kind = Objects.toString(body.getOrDefault("kind", "RENEW"));
    if (!Set.of("RENEW", "CHANGE_PACKAGE").contains(kind))
      throw error("MSG-58", "Loại kỳ hợp đồng không hợp lệ", HttpStatus.BAD_REQUEST);
    long packageId;
    try {
      packageId = body.get("packageId") == null
          ? ((Number) tenant.getOrDefault("effective_package_id", tenant.get("package_id"))).longValue()
          : Long.parseLong(body.get("packageId").toString());
    } catch (RuntimeException ex) {
      throw error("MSG-58", "Gói dịch vụ không hợp lệ", HttpStatus.BAD_REQUEST);
    }
    Map<String, Object> pkg = packageById(packageId);
    int cycles;
    try { cycles = Integer.parseInt(Objects.toString(body.getOrDefault("cycles", 1))); }
    catch (NumberFormatException ex) { throw error("MSG-58", "Số chu kỳ không hợp lệ", HttpStatus.BAD_REQUEST); }
    if (cycles < 1 || cycles > 120)
      throw error("MSG-58", "Số chu kỳ phải từ 1 đến 120", HttpStatus.BAD_REQUEST);
    int durationMonths = ((Number) pkg.get("durationMonths")).intValue();
    int months = Math.multiplyExact(durationMonths, cycles);
    java.time.LocalDate start;
    try {
      if (body.get("startDate") != null) start = java.time.LocalDate.parse(body.get("startDate").toString());
      else if ("RENEW".equals(kind)) {
        List<java.time.LocalDate> ends = jdbc.query("select max(end_date) from public.tenant_subscriptions where tenant_id=?",
            (rs, rowNum) -> rs.getObject(1, java.time.LocalDate.class), tenantId);
        start = !ends.isEmpty() && ends.getFirst() != null && ends.getFirst().isAfter(java.time.LocalDate.now())
            ? ends.getFirst() : java.time.LocalDate.now();
      } else start = java.time.LocalDate.now();
    } catch (java.time.DateTimeException ex) {
      throw error("MSG-58", "Ngày bắt đầu không hợp lệ", HttpStatus.BAD_REQUEST);
    }
    java.math.BigDecimal price;
    try { price = new java.math.BigDecimal(Objects.toString(body.getOrDefault("price", pkg.get("price")))); }
    catch (NumberFormatException ex) { throw error("MSG-58", "Giá kỳ hợp đồng không hợp lệ", HttpStatus.BAD_REQUEST); }
    if (price.signum() < 0) throw error("MSG-58", "Giá kỳ hợp đồng không được âm", HttpStatus.BAD_REQUEST);
    java.time.LocalDate end = start.plusMonths(months);
    // FE contract: kỳ tương lai (start sau hôm nay) là PENDING; kỳ bắt đầu ngay là ACTIVE.
    boolean futurePeriod = start.isAfter(java.time.LocalDate.now());
    Long id =
        jdbc.queryForObject(
            "insert into"
                + " public.tenant_subscriptions(tenant_id,package_id,start_date,end_date,price,status,note)"
                + " values(?,?,?,?,?,?,?) returning id",
            Long.class,
            tenantId,
            packageId,
            start,
            end,
            price,
            futurePeriod ? "PENDING" : "ACTIVE",
            body.get("note"));
    if (!futurePeriod)
      jdbc.update(
          "update public.tenant_subscriptions set status='EXPIRED' where tenant_id=? and id<>? and"
              + " status='ACTIVE'",
          tenantId,
          id);
    if (!futurePeriod) {
      jdbc.update(
          "update public.tenants set package_id=?,updated_at=now() where id=?", packageId, tenantId);
    }
    // Đổi gói có hiệu lực ngay với trợ lý: xoá đệm thông số chạy của rag-service (RBE-05).
    evictRagRuntime(Objects.toString(tenant.get("code"), null));
    platformAudit(actor, "TENANT_UPDATE", id, tenantId, Map.of(
        "kind", "subscription",
        "kindValue", Objects.toString(kind, ""),
        "packageId", packageId,
        "startDate", start.toString(),
        "endDate", end.toString(),
        "price", price.toString()));
    return subscriptionApiItem(jdbc.queryForMap(
        "select s.*,p.package_name,i.id invoice_id,i.invoice_number,i.status invoice_status "
            + "from public.tenant_subscriptions s join public.service_packages p on p.id=s.package_id "
            + "left join public.invoices i on i.subscription_id=s.id where s.id=?", id));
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
      quotas.put("maxUsers", jdbc.queryForObject(
          "select count(*) from users where status<>'ANONYMIZED'", Long.class));
      quotas.put("maxDepartments", jdbc.queryForObject(
          "select count(*) from departments", Long.class));
      quotas.put("storageLimitGb", tenantTableExists("knowledge_files")
          ? jdbc.queryForObject(
              "select coalesce(sum(file_size),0)::double precision/1073741824 from knowledge_files",
              Double.class)
          : 0.0);
      quotas.put("maxFormTemplates", jdbc.queryForObject(
          "select count(*) from form_templates", Long.class));
      java.time.ZoneId zone = java.time.ZoneId.of("Asia/Ho_Chi_Minh");
      java.time.YearMonth currentMonth = java.time.YearMonth.now(zone);
      quotas.put("maxTicketsPerMonth", jdbc.queryForObject(
          "select count(*) from tickets where created_at>=? and created_at<?",
          Long.class,
          java.sql.Timestamp.from(currentMonth.atDay(1).atStartOfDay(zone).toInstant()),
          java.sql.Timestamp.from(currentMonth.plusMonths(1).atDay(1).atStartOfDay(zone).toInstant())));
    } finally {
      if (previous == null) TenantContext.clear(); else TenantContext.set(previous);
    }
    return quotas;
  }

  public Map<String, Object> packageSuggestion(long actor, long tenantId) {
    Map<String, Object> usage = tenantUsage(actor, tenantId);
    List<Map<String, Object>> packages =
        jdbc.queryForList(
            "select * from public.service_packages where is_active=true order by price asc");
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

  public Map<String, Object> invoices(long actor, int page, int size, Map<String, String> filters) {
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
    String where = " where (?::text is null or (case when ?='OVERDUE' then i.status in ('PENDING','PROCESSING') and i.due_date<current_date else i.status=any(string_to_array(?,',')) end))"
        + " and (?::bigint is null or i.tenant_id=?::bigint)"
        + " and (?::boolean is null or (?::boolean=false or (i.status in ('PENDING','PROCESSING') and i.due_date<current_date)))"
        + " and (?::date is null or i.created_at::date>=?::date) and (?::date is null or i.created_at::date<=?::date)"
        + " and (?::text is null or i.invoice_number ilike ? or t.code ilike ? or t.display_name ilike ?)";
    Boolean overdue = filters.containsKey("overdueOnly") ? Boolean.parseBoolean(filters.get("overdueOnly")) : null;
    Object[] args = {statuses, statuses, statuses, tenantId, tenantId, overdue, overdue, from, from, to, to, like, like, like, like};
    List<Map<String, Object>> rawRows =
        jdbc.queryForList(
            "select i.id,i.invoice_number,i.amount,i.due_date,i.paid_at,i.status,i.created_at,"
                + "i.subscription_id,i.tenant_id,t.code tenant_code,t.display_name,"
                + "s.start_date,s.end_date,p.package_name from public.invoices i join"
                + " public.tenants t on t.id=i.tenant_id left join public.tenant_subscriptions s"
                + " on s.id=i.subscription_id left join public.service_packages p on p.id=s.package_id"
                + where + " order by i.created_at desc limit ? offset ?",
            append(args, size, page * size));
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
      item.put("period", period);
      item.put("tenant", tenant);
      rows.add(item);
    }
    Long total = jdbc.queryForObject("select count(*) from public.invoices i join public.tenants t on t.id=i.tenant_id" + where, Long.class, args);
    Map<String, Object> summary = jdbc.queryForMap(
        "select coalesce(sum(i.amount) filter(where i.status='PAID'),0) paid_amount,"
            + "coalesce(sum(i.amount) filter(where i.status in ('PENDING','PROCESSING','FAILED')),0) unpaid_amount,"
            + "count(*) filter(where i.status in ('PENDING','PROCESSING','FAILED') and i.due_date<current_date) overdue_count,"
            + "count(*) filter(where i.status='FAILED') failed_count from public.invoices i join"
            + " public.tenants t on t.id=i.tenant_id" + where,
        args);
    return Map.of(
        "data", rows,
        "meta", PageMeta.builder()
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
        jdbc.queryForMap(
            "select * from public.tenant_subscriptions where id=?", subscriptionId);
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
    Long id =
        jdbc.queryForObject(
            "insert into public.invoices(tenant_id,subscription_id,invoice_number,amount,due_date,created_at)"
                + " values(?,?,?,?,?,?) returning id",
            Long.class,
            tenantId,
            subscriptionId,
            number,
            amount,
            dueDate,
            java.sql.Timestamp.valueOf(issueDate.atStartOfDay()));
    platformAudit(actor, "INVOICE_CREATE", id, Map.of("invoiceNo", number, "tenantId", tenantId));
    Map<String, Object> mail = sendInvoiceMail(tenantId, number, amount, dueDate.toString());
    return Map.of(
        "id", id,
        "invoiceNo", number,
        "status", "PENDING",
        "mailSent", mail.get("mailSent"),
        "mailTo", mail.get("mailTo"));
  }

  /** Xếp thư hoá đơn MAIL-08 vào hàng đợi cho quản trị doanh nghiệp; trả `{mailSent, mailTo}` (BE-26). */
  private Map<String, Object> sendInvoiceMail(long tenantId, String invoiceNo, Object amount, String dueDate) {
    Map<String, Object> tenant = jdbc.queryForMap(
        "select code,display_name,admin_email from public.tenants where id=?", tenantId);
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

  private long invoiceTenantId(Map<String, Object> invoice) {
    Object tenant = invoice.get("tenant");
    if (tenant instanceof Map<?, ?> map && map.get("id") instanceof Number number) return number.longValue();
    return 0L;
  }

  public Map<String, Object> invoice(long actor, long id) {
    requireSystemAdmin(actor);
    List<Map<String, Object>> rows =
        jdbc.queryForList(
            "select i.id,i.invoice_number,i.amount,i.due_date,i.paid_at,i.status,i.created_at,"
                + "i.subscription_id,i.tenant_id,t.code tenant_code,t.display_name,"
                + "s.start_date,s.end_date,p.package_name from public.invoices i join"
                + " public.tenants t on t.id=i.tenant_id left join public.tenant_subscriptions s"
                + " on s.id=i.subscription_id left join public.service_packages p on p.id=s.package_id"
                + " where i.id=?",
            id);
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
    for (Map<String, Object> txn : jdbc.queryForList(
        "select id,txn_ref,gateway_txn_no,amount,bank_code,response_code,status,pay_date,created_at,raw_response"
            + " from public.payment_transactions where invoice_id=? order by created_at desc", id)) {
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
    result.put("period", period);
    result.put("tenant", tenant);
    result.put("taxCode", null);
    result.put("transactions", transactions);
    return result;
  }

  @Transactional
  public Map<String, Object> invoiceStatus(long actor, long id, String status) {
    requireSystemAdmin(actor);
    if (!Set.of("PAID", "CANCELLED").contains(status))
      throw error("MSG-58", "Trạng thái hoá đơn không hợp lệ", HttpStatus.BAD_REQUEST);
    Map<String, Object> invoice =
        jdbc.queryForMap("select tenant_id,status from public.invoices where id=?", id);
    Long tenantId = invoice.get("tenant_id") instanceof Number n ? n.longValue() : null;
    String currentStatus = Objects.toString(invoice.get("status"), "");
    if (!Set.of("PENDING", "FAILED").contains(currentStatus))
      throw error("MSG-34", "Chỉ hoá đơn chờ thanh toán hoặc thanh toán lỗi được cập nhật", HttpStatus.CONFLICT);
    int updated = jdbc.update(
        "update public.invoices set status=?,paid_at=case when ?='PAID' then now() else paid_at"
            + " end,updated_at=now() where id=? and status in ('PENDING','FAILED')",
        status,
        status,
        id);
    if (updated == 0)
      throw error("MSG-34", "Hoá đơn đã được cập nhật ở nơi khác; hãy tải lại", HttpStatus.CONFLICT);
    // Nhật ký nền tảng cho lập / huỷ / đánh dấu đã thu hoá đơn (BE-10).
    platformAudit(
        actor,
        "CANCELLED".equals(status) ? "INVOICE_CANCEL" : "PAYMENT_RECONCILE",
        id,
        tenantId,
        Map.of("invoiceStatus", status));
    return invoice(actor, id);
  }

  public Map<String, Object> markInvoicePaid(long actor, long id, String note) {
    if (note == null || note.trim().length() < 5 || note.trim().length() > 500)
      throw error("MSG-58", "Ghi chú đối soát phải có từ 5 đến 500 ký tự", HttpStatus.BAD_REQUEST);
    Map<String, Object> detail = invoiceStatus(actor, id, "PAID");
    Map<?, ?> period = (Map<?, ?>) detail.get("period");
    Map<String, Object> result = new LinkedHashMap<>();
    result.put("paidAt", detail.get("paidAt"));
    result.put("newExpireDate", period.get("endDate"));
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
      jdbc.update("update public.tenants set db_host=null,db_port=null,db_name=null,db_user=null,"
          + "db_password_encrypted=null,updated_at=now() where id=?", id);
      platformAudit(actor, "DATA_DELETE", id, id, Map.of("kind", "database", "database", "tenant_" + code));
      return Map.of("tenantId", id, "database", "tenant_" + code, "deleted", true);
    }
    String schema = "tenant_" + code;
    jdbc.execute("drop schema if exists " + quoteIdentifier(schema) + " cascade");
    platformAudit(actor, "DATA_DELETE", id, id, Map.of("kind", "schema", "schema", schema));
    return Map.of("tenantId", id, "schema", schema, "deleted", true);
  }

  public Map<String, Object> backup(long actor, long tenantId) {
    Map<String, Object> tenant = tenantDetail(actor, tenantId);
    String code = Objects.toString(tenant.get("code"));
    String schema = databasePerTenant ? "public" : "tenant_" + code;
    String schemaVersion = tenantSchemaVersion(code);
    Map<String, Object> snapshot = new LinkedHashMap<>();
    String previous = TenantContext.current();
    try {
      if (databasePerTenant) TenantContext.set(code);
      for (String table :
          jdbc.queryForList(
              "select table_name from information_schema.tables where table_schema=? and"
                  + " table_type='BASE TABLE' and table_name <> 'flyway_schema_history' order by table_name",
              String.class, schema))
        snapshot.put(table, jdbc.queryForList(
            "select * from " + quoteIdentifier(schema) + "." + quoteIdentifier(table)));
    } finally {
      restoreTenantContext(previous);
    }
    try {
      byte[] json =
          objectMapper.writeValueAsBytes(
              Map.of(
                  "tenantCode",
                  tenant.get("code"),
                  "schemaVersion",
                  schemaVersion == null ? "unknown" : "V" + schemaVersion,
                  "backedUpAt",
                  java.time.Instant.now().toString(),
                  "tables",
                  snapshot));
      byte[] content = zipSnapshot(json);
      String filename = "tenant-" + tenantId + "-" + UUID.randomUUID() + ".zip";
      String checksum = sha256Hex(content);
      Long id =
          jdbc.queryForObject(
              "insert into"
                  + " public.tenant_backups(tenant_id,status,backup_type,file_key,file_name,file_size_bytes,checksum_sha256,file_content,completed_at,created_by_admin_id,schema_version)"
                  + " values(?,'SUCCESS','FULL',?,?,?,?,?,now(),?,?) returning id",
              Long.class,
              tenantId,
              filename,
              filename,
              (long) content.length,
              checksum,
              content,
              actor,
              schemaVersion);
      platformAudit(actor, "BACKUP", id, tenantId, Map.of("fileName", filename, "fileSizeBytes", content.length));
      // Kiểu `BackupRow` của FE (BE-06): camelCase, có startedAt và createdBy.
      Map<String, Object> result = new LinkedHashMap<>();
      result.put("id", id);
      result.put("backupType", "FULL");
      result.put("status", "SUCCESS");
      result.put("fileName", filename);
      result.put("fileSizeBytes", (long) content.length);
      result.put("schemaVersion", schemaVersion);
      result.put("startedAt", java.time.Instant.now().toString());
      Map<String, Object> createdBy = new LinkedHashMap<>();
      createdBy.put("id", actor);
      createdBy.put("fullName", Objects.toString(
          jdbc.query(
              "select full_name from public.system_admins where id=?",
              (rs) -> rs.next() ? rs.getString(1) : null,
              actor), "System Admin"));
      result.put("createdBy", createdBy);
      return result;
    } catch (Exception ex) {
      throw error("MSG-51", "Không tạo được bản sao lưu", HttpStatus.SERVICE_UNAVAILABLE);
    }
  }

  public byte[] backupFile(long actor, long backupId) {
    requireSystemAdmin(actor);
    List<byte[]> files =
        jdbc.query(
            "select file_content from public.tenant_backups where id=? and status='SUCCESS'",
            (rs, i) -> rs.getBytes(1),
            backupId);
    if (files.isEmpty() || files.getFirst() == null)
      throw error("MSG-56", "Tệp sao lưu không còn tồn tại", HttpStatus.UNPROCESSABLE_ENTITY);
    return files.getFirst();
  }

  @Transactional
  public Map<String, Object> inspectRestore(long actor, long tenantId, MultipartFile file) {
    requireSystemAdmin(actor);
    Map<String, Object> tenant = tenantDetail(actor, tenantId);
    try {
      if (file == null || file.isEmpty() || file.getSize() > 2L * 1024 * 1024 * 1024)
        throw error("MSG-54", "Tệp sao lưu rỗng hoặc vượt 2 GB", HttpStatus.BAD_REQUEST);
      byte[] bytes = file.getBytes();
      Map<?, ?> snapshot = objectMapper.readValue(unwrapBackup(bytes), Map.class);
      String source = Objects.toString(snapshot.get("tenantCode"));
      if (!Objects.equals(source, tenant.get("code")))
        throw error("MSG-55", "Mã tenant trong tệp không khớp", HttpStatus.UNPROCESSABLE_ENTITY);
      if (!(snapshot.get("tables") instanceof Map<?, ?> tables) || tables.isEmpty())
        throw error("MSG-54", "Tệp sao lưu không chứa dữ liệu tenant hợp lệ", HttpStatus.BAD_REQUEST);
      String checksum = sha256Hex(bytes);
      UUID id = UUID.randomUUID();
      jdbc.update(
          "insert into"
              + " public.restore_uploads(id,tenant_id,file_content,tenant_code,checksum_sha256,expires_at)"
              + " values(?,?,?,?,?,now()+interval '30 minutes')",
          id,
          tenantId,
          bytes,
          source,
          checksum);
      return Map.of(
          "uploadId",
          id.toString(),
          "tenantCodeInFile",
          source,
          "backedUpAt",
          snapshot.get("backedUpAt"),
          "schemaVersion",
          snapshot.get("schemaVersion"),
          "checksumSha256",
          checksum,
          "matchesTarget",
          true);
    } catch (BusinessException ex) {
      throw ex;
    } catch (Exception ex) {
      throw error("MSG-54", "Tệp sao lưu sai định dạng", HttpStatus.BAD_REQUEST);
    }
  }

  public Map<String, Object> restoreUpload(
      long actor, long tenantId, String uploadId, String confirmCode, boolean acknowledged) {
    requireSystemAdmin(actor);
    Map<String, Object> tenant = tenantDetail(actor, tenantId);
    if (!Objects.equals(confirmCode, tenant.get("code")) || !acknowledged)
      throw error(
          "MSG-58", "Cần xác nhận tenantCode và acknowledgeBackedUp", HttpStatus.BAD_REQUEST);
    backup(actor, tenantId);
    jdbc.update(
        "update public.tenant_backups set backup_type='PRE_RESTORE' where id=(select max(id) from"
            + " public.tenant_backups where tenant_id=?)",
        tenantId);
    Map<String, Object> upload;
    try {
      upload =
          jdbc.queryForMap(
              "select file_content,checksum_sha256 from public.restore_uploads where id=?::uuid and"
                  + " tenant_id=? and expires_at>now()",
              uploadId,
              tenantId);
    } catch (Exception ex) {
      throw error(
          "MSG-55", "Tệp phục hồi không tồn tại hoặc đã hết hạn", HttpStatus.UNPROCESSABLE_ENTITY);
    }
    byte[] content = (byte[]) upload.get("file_content");
    String expected = Objects.toString(upload.get("checksum_sha256"), "");
    if (!MessageDigest.isEqual(
        sha256Hex(content).getBytes(StandardCharsets.UTF_8),
        expected.getBytes(StandardCharsets.UTF_8)))
      throw error("MSG-55", "Checksum tệp phục hồi không khớp", HttpStatus.UNPROCESSABLE_ENTITY);
    applySnapshot(tenantId, content);
    jdbc.update("delete from public.restore_uploads where id=?::uuid", uploadId);
    platformAudit(actor, "RESTORE", tenantId, tenantId, Map.of("source", "UPLOAD"));
    return Map.of("tenantId", tenantId, "status", "RESTORED");
  }

  /**
   * Phục hồi từ chính bản sao hệ thống đã tạo (`source: BACKUP`, `backupId`) — BE-23. Lấy nội dung
   * của bản sao trong Master, áp lại dữ liệu doanh nghiệp như phục hồi từ tệp tải lên.
   */
  public Map<String, Object> restoreBackup(
      long actor, long tenantId, long backupId, String confirmCode, boolean acknowledged) {
    requireSystemAdmin(actor);
    Map<String, Object> tenant = tenantDetail(actor, tenantId);
    if (!Objects.equals(confirmCode, tenant.get("code")) || !acknowledged)
      throw error(
          "MSG-58", "Cần xác nhận tenantCode và acknowledgeBackedUp", HttpStatus.BAD_REQUEST);
    Map<String, Object> backup;
    try {
      backup =
          jdbc.queryForMap(
              "select file_content,tenant_id from public.tenant_backups where id=? and"
                  + " tenant_id=? and status='SUCCESS'",
              backupId,
              tenantId);
    } catch (Exception ex) {
      throw error(
          "MSG-55", "Bản sao lưu không tồn tại hoặc chưa hoàn tất", HttpStatus.UNPROCESSABLE_ENTITY);
    }
    byte[] content = (byte[]) backup.get("file_content");
    if (content == null || content.length == 0)
      throw error("MSG-56", "Nội dung bản sao lưu không còn", HttpStatus.UNPROCESSABLE_ENTITY);
    backup(actor, tenantId);
    jdbc.update(
        "update public.tenant_backups set backup_type='PRE_RESTORE' where id=(select max(id) from"
            + " public.tenant_backups where tenant_id=?)",
        tenantId);
    applySnapshot(tenantId, content);
    platformAudit(actor, "RESTORE", backupId, tenantId, Map.of("source", "BACKUP", "backupId", backupId));
    return Map.of("tenantId", tenantId, "status", "RESTORED");
  }

  /** Ghi đè dữ liệu doanh nghiệp bằng nội dung bản sao (dùng chung cho UPLOAD và BACKUP). */
  private void applySnapshot(long tenantId, byte[] content) {
    try {
      Map<?, ?> snapshot = objectMapper.readValue(unwrapBackup(content), Map.class);
      if (!(snapshot.get("tables") instanceof Map<?, ?> data) || data.isEmpty())
        throw error("MSG-55", "Bản sao lưu không chứa dữ liệu tenant hợp lệ", HttpStatus.UNPROCESSABLE_ENTITY);
      for (Map.Entry<?, ?> entry : data.entrySet()) {
        if (!(entry.getKey() instanceof String) || !(entry.getValue() instanceof Collection<?> rows))
          throw error("MSG-55", "Cấu trúc bảng trong bản sao lưu không hợp lệ", HttpStatus.UNPROCESSABLE_ENTITY);
        for (Object row : rows)
          if (!(row instanceof Map<?, ?>))
            throw error("MSG-55", "Dòng dữ liệu trong bản sao lưu không hợp lệ", HttpStatus.UNPROCESSABLE_ENTITY);
      }
      String code =
          Objects.toString(
              jdbc.queryForObject(
                  "select code from public.tenants where id=?", String.class, tenantId));
      String schema = databasePerTenant ? "public" : "tenant_" + code;
      String previous = TenantContext.current();
      try {
        if (databasePerTenant) TenantContext.set(code);
        requiresNew.executeWithoutResult(
            status -> {
              List<String> tables =
                  jdbc.queryForList(
                      "select table_name from information_schema.tables where table_schema=? "
                          + "and table_type='BASE TABLE' and table_name <> 'flyway_schema_history'",
                      String.class,
                      schema);
              Set<String> existingTables = new HashSet<>(tables);
              for (Object table : data.keySet())
                if (!existingTables.contains(table))
                  throw error(
                      "MSG-55",
                      "Bản sao lưu chứa bảng không tồn tại trong tenant",
                      HttpStatus.UNPROCESSABLE_ENTITY);
              for (String table : tables)
                jdbc.execute(
                    "truncate table "
                        + quoteIdentifier(schema)
                        + "."
                        + quoteIdentifier(table)
                        + " cascade");
              if (data != null)
                for (Map.Entry<?, ?> entry : data.entrySet())
                  if (entry.getValue() instanceof Collection<?> rows)
                    for (Object raw : rows)
                      if (raw instanceof Map<?, ?> row) {
                        List<String> columns =
                            row.keySet().stream().map(Object::toString).toList();
                        String sql =
                            "insert into "
                                + quoteIdentifier(schema)
                                + "."
                                + quoteIdentifier(entry.getKey().toString())
                                + " ("
                                + columns.stream()
                                    .map(OrganizationService::quoteIdentifier)
                                    .collect(java.util.stream.Collectors.joining(","))
                                + ") values ("
                                + String.join(",", Collections.nCopies(columns.size(), "?"))
                                + ")";
                        jdbc.update(sql, columns.stream().map(row::get).toArray());
                      }
            });
      } finally {
        restoreTenantContext(previous);
      }
    } catch (BusinessException ex) {
      throw ex;
    } catch (Exception ex) {
      throw error("MSG-51", "Không thể phục hồi vùng dữ liệu", HttpStatus.SERVICE_UNAVAILABLE);
    }
  }

  public Map<String, Object> usages(long actor, int page, int size, Map<String, String> filters) {
    requireSystemAdmin(actor);
    if (page < 0 || size < 1 || size > 100)
      throw error("MSG-58", "Tham số phân trang không hợp lệ", HttpStatus.BAD_REQUEST);
    String q = filters.get("q");
    String month = filters.get("month");
    try { if (month != null) YearMonth.parse(month); }
    catch (Exception ex) { throw error("MSG-58", "month phải có định dạng yyyy-MM", HttpStatus.BAD_REQUEST); }
    List<Map<String, Object>> rows = new ArrayList<>();
    for (Map<String, Object> t :
        jdbc.queryForList(
            "select id,code,display_name from public.tenants where status<>'DELETED' "
                + "and (?::text is null or code ilike ? or display_name ilike ?) order by code",
            q == null || q.isBlank() ? null : "%" + q + "%",
            q == null || q.isBlank() ? null : "%" + q + "%",
            q == null || q.isBlank() ? null : "%" + q + "%")) {
      Map<String, Object> u = tenantUsage(actor, ((Number) t.get("id")).longValue());
      Map<String, Object> packageRow = jdbc.queryForMap(
          "select p.* from public.tenants x join public.service_packages p on p.id=x.package_id where x.id=?",
          ((Number)t.get("id")).longValue());
      YearMonth usageMonth = month == null ? YearMonth.now(ZoneId.of("Asia/Ho_Chi_Minh")) : YearMonth.parse(month);
      List<Map<String, Object>> monthlyUsage = jdbc.queryForList(
          "select ai_call_count,knowledge_chunk_count from public.tenant_usages where tenant_id=? and usage_month=?",
          ((Number)t.get("id")).longValue(), usageMonth.atDay(1));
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
    return Map.of("data", rows.subList(start, end), "meta", PageMeta.builder().page(page).size(size).totalElements(rows.size()).totalPages((int)Math.ceil(rows.size()/(double)size)).summary(Map.of("exceededCount",exceeded,"nearCount",near,"periodHasData",!rows.isEmpty())).build());
  }

  private String toSnakeCase(String camelCase) {
    return camelCase.replaceAll("([a-z])([A-Z])", "$1_$2").toLowerCase(Locale.ROOT);
  }

  public Map<String, Object> schemaVersions(long actor) {
    requireSystemAdmin(actor);
    List<Map<String, Object>> rows = new ArrayList<>();
    for (Map<String, Object> t : jdbc.queryForList("select id,code,display_name,status from public.tenants order by id")) {
      long tenantId = ((Number) t.get("id")).longValue();
      String code = Objects.toString(t.get("code"));
      String version = tenantSchemaVersion("tenant_" + code);
      if (version != null) jdbc.update("update public.tenants set schema_version=? where id=? and schema_version is distinct from ?", version, tenantId, version);
      List<Map<String, Object>> lastRuns = jdbc.queryForList(
          "select id,run_code as \"runCode\",tenant_id as \"tenantId\",from_version as \"fromVersion\","
              + "target_version as \"targetVersion\",to_version as \"toVersion\",status,failed_script as \"failedScript\","
              + "error_message as \"errorMessage\",started_at as \"startedAt\",finished_at as \"finishedAt\",duration_ms as \"durationMs\" "
              + "from public.tenant_schema_upgrades where tenant_id=? order by started_at desc,id desc limit 1", tenantId);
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
      List<Map<String, Object>> tenants = jdbc.queryForList("select id,code from public.tenants where id=?", tenantId);
      if (tenants.isEmpty()) throw error("MSG-32", "Không tìm thấy doanh nghiệp", HttpStatus.NOT_FOUND);
      String code = Objects.toString(tenants.getFirst().get("code"));
      String fromVersion = tenantSchemaVersion("tenant_" + code);
      jdbc.update("insert into public.tenant_schema_upgrades(run_code,tenant_id,from_version,target_version,status,triggered_by_admin_id) "
              + "values(?::uuid,?,?,?,'RUNNING',?)", runCode, tenantId, fromVersion, LATEST_TENANT_SCHEMA_VERSION, actor);
    }
    TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
      @Override public void afterCommit() { schemaUpgradeWorker.run(runCode, actor); }
    });
    return Map.of("runCode", runCode);
  }

  public Map<String, Object> schemaUpgradeResults(long actor, int page, int size, Map<String, String> filters) {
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
    String where = " where (?::uuid is null or run_code=?::uuid) and (?::bigint is null or tenant_id=?::bigint) and (?::text is null or status=?)";
    Object[] args = {runCode, runCode, tenantId, tenantId, status, status};
    List<Map<String, Object>> rows = jdbc.queryForList(
        "select id,run_code as \"runCode\",tenant_id as \"tenantId\",from_version as \"fromVersion\","
            + "target_version as \"targetVersion\",to_version as \"toVersion\",status,failed_script as \"failedScript\","
            + "error_message as \"errorMessage\",started_at as \"startedAt\",finished_at as \"finishedAt\",duration_ms as \"durationMs\" "
            + "from public.tenant_schema_upgrades" + where + " order by id limit ? offset ?", append(args, size, page * size));
    Long total = jdbc.queryForObject("select count(*) from public.tenant_schema_upgrades" + where, Long.class, args);
    long count = total == null ? 0 : total;
    return Map.of("data", rows, "meta", PageMeta.builder().page(page).size(size).totalElements(count)
        .totalPages((int) Math.ceil(count / (double) size)).sort("id,asc").build());
  }

  public Map<String, Object> backups(long actor, long tenantId, int page, int size) {
    tenantDetail(actor, tenantId);
    if (page < 0 || size < 1 || size > 100)
      throw error("MSG-58", "Tham số phân trang không hợp lệ", HttpStatus.BAD_REQUEST);
    List<Map<String, Object>> rows = jdbc.queryForList(
        "select b.id,b.backup_type as \"backupType\",b.status,b.file_name as \"fileName\","
            + "b.file_size_bytes as \"fileSizeBytes\",b.schema_version as \"schemaVersion\","
            + "b.created_at as \"startedAt\",b.created_by_admin_id as \"createdById\","
            + "a.full_name as \"createdByName\" from public.tenant_backups b "
            + "left join public.system_admins a on a.id=b.created_by_admin_id "
            + "where b.tenant_id=? order by b.created_at desc,b.id desc limit ? offset ?",
        tenantId, size, page * size);
    rows.forEach(row -> {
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
    Long total = jdbc.queryForObject(
        "select count(*) from public.tenant_backups where tenant_id=?", Long.class, tenantId);
    long count = total == null ? 0 : total;
    return Map.of(
        "data", rows,
        "meta", PageMeta.builder().page(page).size(size).totalElements(count)
            .totalPages((int) Math.ceil(count / (double) size)).build());
  }

  public List<Map<String, Object>> platformNotifications(long actor, int days) {
    requireSystemAdmin(actor);
    List<Map<String, Object>> alerts = new ArrayList<>();
    for (Map<String, Object> row : jdbc.queryForList(
        "select pt.invoice_id,i.invoice_number,coalesce(pt.pay_date,pt.created_at) occurred_at"
            + " from public.payment_transactions pt join public.invoices i on i.id=pt.invoice_id"
            + " where pt.status='SUSPICIOUS' and coalesce(pt.pay_date,pt.created_at)>=now()-(? * interval '1 day')",
        days)) {
      alerts.add(platformAlert(
          "PAYMENT_SUSPICIOUS",
          "Giao dịch thanh toán nghi vấn: " + row.get("invoice_number"),
          row.get("occurred_at"),
          "/invoices/" + row.get("invoice_id")));
    }
    for (Map<String, Object> row : jdbc.queryForList(
        "select id,created_at from public.platform_audit_logs where action='SECURITY_ALERT'"
            + " and created_at>=now()-(? * interval '1 day')",
        days)) {
      alerts.add(platformAlert(
          "SECURITY_ALERT",
          "Cảnh báo bảo mật #" + row.get("id"),
          row.get("created_at"),
          "/audit-logs"));
    }
    for (Map<String, Object> row : jdbc.queryForList(
        "select b.tenant_id,t.code,b.created_at from public.tenant_backups b"
            + " join public.tenants t on t.id=b.tenant_id where b.status='FAILED'"
            + " and b.created_at>=now()-(? * interval '1 day')",
        days)) {
      alerts.add(platformAlert(
          "BACKUP_FAILED",
          "Sao lưu thất bại: " + row.get("code"),
          row.get("created_at"),
          "/backups?tenantId=" + row.get("tenant_id")));
    }
    alerts.sort(Comparator.comparing(
        row -> Objects.toString(row.get("occurredAt"), ""), Comparator.reverseOrder()));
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
    Long id = masterJdbc.queryForObject("select id from public.tenants where code=?", Long.class, code);
    List<Map<String, Object>> rows = masterJdbc.queryForList(
        "select s.id,row_number() over(order by s.created_at,s.id) as no,p.package_name as \"packageName\",s.start_date as \"startDate\",s.end_date as \"endDate\",s.price,s.status from public.tenant_subscriptions s join public.service_packages p on p.id=s.package_id where s.tenant_id=? order by s.created_at desc,s.id desc limit ? offset ?",
        id, size, page * size);
    Long total = masterJdbc.queryForObject("select count(*) from public.tenant_subscriptions where tenant_id=?", Long.class, id);
    return Map.of("items", rows, "total", total == null ? 0 : total, "overview", tenantBillingOverview(id));
  }

  private Map<String, Object> tenantBillingOverview(long tenantId) {
    List<Map<String, Object>> rows = masterJdbc.queryForList(
        "select p.package_name as \"packageName\",s.end_date as \"expireDate\" from public.tenant_subscriptions s join public.service_packages p on p.id=s.package_id where s.tenant_id=? and s.status in ('ACTIVE','PENDING') and s.start_date<=current_date and (s.end_date is null or s.end_date>=current_date) order by s.start_date desc,s.id desc limit 1",
        tenantId);
    if (rows.isEmpty()) rows = masterJdbc.queryForList(
        "select p.package_name as \"packageName\",null::date as \"expireDate\" from public.tenants t left join public.service_packages p on p.id=t.package_id where t.id=?", tenantId);
    Map<String, Object> result = new LinkedHashMap<>(rows.getFirst());
    result.put("expireDate", apiDate(result.get("expireDate")));
    result.put("unpaidCount", masterJdbc.queryForObject("select count(*) from public.invoices where tenant_id=? and status in ('PENDING','PROCESSING','FAILED')", Long.class, tenantId));
    return result;
  }

  public Map<String, Object> tenantBillingInvoices(long actor, int page, int size, String status) {
    requireTenantAdmin(actor);
    if (page < 0 || size < 1 || size > 100) throw error("MSG-58", "Tham số phân trang không hợp lệ", HttpStatus.BAD_REQUEST);
    String code = TenantContext.current();
    Long id = masterJdbc.queryForObject("select id from public.tenants where code=?", Long.class, code);
    List<String> statuses = status == null || status.isBlank() ? List.of() : Arrays.stream(status.split(",")).filter(s -> !s.isBlank()).toList();
    String statusClause = statuses.isEmpty() ? "" : " and i.status in (" + String.join(",", Collections.nCopies(statuses.size(), "?")) + ")";
    List<Object> args = new ArrayList<>(); args.add(id); args.addAll(statuses); args.add(size); args.add(page * size);
    List<Map<String, Object>> rows = masterJdbc.queryForList(
        "select i.id,i.invoice_number as \"invoiceNo\",i.amount,i.created_at::date as \"issueDate\",i.due_date as \"dueDate\",i.status,i.paid_at as \"paidAt\",s.id as \"subscriptionId\",s.start_date as \"startDate\",s.end_date as \"endDate\",p.package_name as \"packageName\" from public.invoices i left join public.tenant_subscriptions s on s.id=i.subscription_id left join public.service_packages p on p.id=s.package_id where i.tenant_id=?" + statusClause + " order by i.created_at desc,i.id desc limit ? offset ?", args.toArray());
    rows.forEach(r -> {
      r.put("issueDate", apiDate(r.get("issueDate"))); r.put("dueDate", apiDate(r.get("dueDate")));
      Map<String, Object> period = new LinkedHashMap<>();
      period.put("subscriptionId", r.remove("subscriptionId")); period.put("startDate", apiDate(r.remove("startDate")));
      period.put("endDate", apiDate(r.remove("endDate"))); period.put("packageName", r.remove("packageName"));
      r.put("period", period);
    });
    List<Object> countArgs = new ArrayList<>(); countArgs.add(id); countArgs.addAll(statuses);
    Long total = masterJdbc.queryForObject("select count(*) from public.invoices i where i.tenant_id=?" + statusClause, Long.class, countArgs.toArray());
    return Map.of("items", rows, "total", total == null ? 0 : total);
  }

  public Map<String, Object> billingInvoice(long actor, String number) {
    if (TenantContext.current() == null)
      throw error("MSG-16", "Yêu cầu phiên tenant", HttpStatus.UNAUTHORIZED);
    List<Map<String, Object>> rows =
        masterJdbc.queryForList(
            "select i.* from public.invoices i join public.tenants t on t.id=i.tenant_id where"
                + " i.invoice_number=? and t.code=?",
            number,
            TenantContext.current());
    if (rows.isEmpty()) throw error("MSG-32", "Không tìm thấy hoá đơn", HttpStatus.NOT_FOUND);
    return rows.getFirst();
  }

  /** BE-81: the signed frontend payment page, also embedded in the invoice email. */
  public String paymentLink(long actor, long invoiceId) {
    List<String> numbers = masterJdbc.query(
        "select invoice_number from public.invoices where id=?", (rs, n) -> rs.getString(1), invoiceId);
    if (numbers.isEmpty()) throw error("MSG-32", "Không tìm thấy hoá đơn", HttpStatus.NOT_FOUND);
    return signedPaymentPageUrl(numbers.getFirst());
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
    if (!Set.of("PENDING", "FAILED").contains(invoice.get("status")))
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
    masterJdbc.update(
        "insert into public.payment_transactions(invoice_id,txn_ref,amount,bank_code,status)"
            + " values(?,?,?,?,'INITIATED')",
        invoice.get("id"),
        reference,
        invoice.get("amount"),
        bankCode.isBlank() ? null : bankCode);
    masterJdbc.update(
        "update public.invoices set status='PROCESSING',updated_at=now() where id=?",
        invoice.get("id"));
    return Map.of("paymentUrl", url, "txnRef", reference, "expiresInSeconds", 900);
  }

  public Map<String, Object> publicInvoice(String number) {
    return masterJdbc.query(
        "select i.id,i.invoice_number,i.amount,i.currency,i.status,i.due_date,i.paid_at,t.code"
            + " tenant_code from public.invoices i join public.tenants t on t.id=i.tenant_id where"
            + " i.invoice_number=?",
        rs -> {
          if (!rs.next()) throw error("MSG-32", "Không tìm thấy hoá đơn", HttpStatus.NOT_FOUND);
          Map<String, Object> row = new LinkedHashMap<>();
          row.put("id", rs.getLong("id"));
          row.put("invoiceNo", rs.getString("invoice_number"));
          row.put("amount", rs.getBigDecimal("amount"));
          row.put("currency", rs.getString("currency"));
          row.put("status", rs.getString("status"));
          row.put("dueDate", rs.getObject("due_date"));
          row.put("paidAt", rs.getObject("paid_at"));
          row.put("tenantCode", rs.getString("tenant_code"));
          return row;
        });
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
    return masterJdbc.query(
        "select i.id,i.invoice_number,i.amount,i.status,i.created_at,i.due_date,i.paid_at,"
            + " t.display_name tenant_name,p.package_name,p.duration_months,"
            + " s.start_date,s.end_date"
            + " from public.invoices i join public.tenants t on t.id=i.tenant_id"
            + " left join public.tenant_subscriptions s on s.id=i.subscription_id"
            + " left join public.service_packages p on p.id=s.package_id"
            + " where i.invoice_number=?",
        rs -> {
          if (!rs.next()) throw error("MSG-32", "Không tìm thấy hoá đơn", HttpStatus.NOT_FOUND);
          long invoiceId = rs.getLong("id");
          String status = rs.getString("status");
          List<java.sql.Timestamp> attempts = masterJdbc.query(
              "select created_at from public.payment_transactions where invoice_id=?"
                  + " order by created_at desc,id desc limit 1",
              (row, n) -> row.getTimestamp(1), invoiceId);
          boolean timedOut = attempts.isEmpty() || attempts.getFirst() == null
              || attempts.getFirst().toInstant().isBefore(java.time.Instant.now().minusSeconds(900));
          boolean payable = "PENDING".equals(status) || "FAILED".equals(status)
              || ("PROCESSING".equals(status) && timedOut);
          Map<String, Object> result = new LinkedHashMap<>();
          result.put("invoiceNo", rs.getString("invoice_number"));
          result.put("tenantName", rs.getString("tenant_name"));
          result.put("packageName", Objects.toString(rs.getString("package_name"), ""));
          int duration = rs.getInt("duration_months");
          result.put("durationMonths", rs.wasNull() ? 0 : duration);
          result.put("periodStart", apiDate(rs.getDate("start_date")));
          result.put("periodEnd", apiDate(rs.getDate("end_date")));
          result.put("issueDate", apiDate(rs.getTimestamp("created_at")));
          result.put("dueDate", apiDate(rs.getDate("due_date")));
          result.put("amount", rs.getBigDecimal("amount"));
          result.put("status", status);
          result.put("payable", payable);
          result.put("paidAt", rs.getTimestamp("paid_at"));
          return result;
        });
  }

  @Transactional
  public Map<String, Object> processPaymentIpn(Map<String, String> params) {
    String reference = params.get("vnp_TxnRef"), provided = params.get("vnp_SecureHash");
    if (reference == null
        || provided == null
        || !MessageDigest.isEqual(
            signIpn(params).getBytes(StandardCharsets.UTF_8),
            provided.getBytes(StandardCharsets.UTF_8)))
      return Map.of("RspCode", "97", "Message", "Invalid signature");
    List<Map<String, Object>> rows =
        masterJdbc.queryForList(
            "select pt.id,pt.invoice_id,pt.amount,pt.status from public.payment_transactions pt"
                + " where pt.txn_ref=?",
            reference);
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
      masterJdbc.update(
          "update public.payment_transactions set"
              + " status='SUSPICIOUS',response_code=?,raw_response=?,updated_at=now() where id=?",
          params.get("vnp_ResponseCode"),
          writeFeatures(params),
          transaction.get("id"));
      return Map.of("RspCode", "04", "Message", "Invalid amount");
    }
    boolean success = "00".equals(params.get("vnp_ResponseCode"));
    masterJdbc.update(
        "update public.payment_transactions set"
            + " gateway_txn_no=?,response_code=?,status=?,raw_response=?,pay_date=now(),updated_at=now()"
            + " where id=?",
        params.get("vnp_TransactionNo"),
        params.get("vnp_ResponseCode"),
        success ? "SUCCESS" : "FAILED",
        writeFeatures(params),
        transaction.get("id"));
    masterJdbc.update(
        "update public.invoices set status=?,paid_at=case when ? then coalesce(paid_at,now()) else"
            + " paid_at end,updated_at=now() where id=?",
        success ? "PAID" : "FAILED",
        success,
        transaction.get("invoice_id"));
    return Map.of("RspCode", "00", "Message", "Confirm Success");
  }

  private String sign(String value) {
    return hmac(value);
  }

  private String signSha256(String value) {
    try {
      Mac mac = Mac.getInstance("HmacSHA256");
      mac.init(
          new SecretKeySpec(
              Objects.toString(vnpaySecret, "").getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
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
        masterJdbc.queryForList(
            "select pt.status,pt.response_code,i.invoice_number from public.payment_transactions pt"
                + " join public.invoices i on i.id=pt.invoice_id where pt.txn_ref=?",
            reference);
    if (rows.isEmpty()) throw error("MSG-32", "Không tìm thấy giao dịch", HttpStatus.NOT_FOUND);
    Map<String, Object> row = rows.getFirst();
    String status = Objects.toString(row.get("status"));
    return Map.of(
        "result",
        "SUCCESS".equals(status) ? "SUCCESS" : "FAILED".equals(status) ? "FAILED" : "PENDING",
        "invoiceNo",
        row.get("invoice_number"),
        "responseCode",
        Objects.toString(
            params.get("vnp_ResponseCode"), Objects.toString(row.get("response_code"), "")),
        "newExpireDate",
        null);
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

  private String hmac(String value) {
    try {
      Mac mac = Mac.getInstance("HmacSHA512");
      mac.init(
          new SecretKeySpec(
              Objects.toString(vnpaySecret, "").getBytes(StandardCharsets.UTF_8), "HmacSHA512"));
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
    List<String> departments = jdbc.query(
        "select code from departments where code is not null order by code limit 200",
        (rs, n) -> rs.getString(1));
    List<String> roles = jdbc.query(
        "select role_code from roles order by role_code limit 200", (rs, n) -> rs.getString(1));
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
    return XlsxWorkbookWriter.write(new LinkedHashMap<>(Map.of(
        "Nhan vien", sheet, "Phong ban", catalogue, "Vai tro", roleSheet)));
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
      Boolean exists =
          jdbc.queryForObject(
              "select exists(select 1 from users where lower(username)=lower(?))",
              Boolean.class,
              username);
      if (Boolean.TRUE.equals(exists))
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
    jdbc.update(
        "insert into"
            + " public.bulk_import_jobs(id,tenant_code,file_name,total_rows,created_rows,skipped_rows,status,error_details,created_by)"
            + " values(?::uuid,?,?,?,?,?,'COMPLETED',?::jsonb,?)",
        job,
        tenant,
        Objects.toString(body.getOrDefault("fileName", "import.json"), "import.json"),
        rows.size(),
        created,
        skipped,
        writeFeatures(failures),
        actor);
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
    Long current =
        jdbc.queryForObject("select count(*) from users where status='ACTIVE'", Long.class);
    Integer limit =
        masterJdbc.queryForObject(
            "select p.max_users from public.tenants t left join lateral"
                + " (select s.package_id from public.tenant_subscriptions s where s.tenant_id=t.id"
                + " and s.status in ('ACTIVE','PENDING') and s.start_date<=current_date"
                + " and (s.end_date is null or s.end_date>=current_date)"
                + " order by s.start_date desc,s.id desc limit 1) active_subscription on true"
                + " join public.service_packages p on p.id=coalesce(active_subscription.package_id,t.package_id)"
                + " where t.code=?",
            Integer.class,
            tenant);
    long used = current == null ? 0 : current;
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
    return jdbc.query("select id from departments where lower(code)=lower(?) limit 1",
        (rs, n) -> rs.getLong(1), code).stream().findFirst().orElse(null);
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
    result.put("firstMonth", masterJdbc.queryForObject("select to_char(min(created_at),'YYYY-MM') from public.tenants", String.class));
    result.put("tenantTotal", masterJdbc.queryForObject("select count(*) from public.tenants where status<>'DELETED'", Long.class));
    result.put("newInPeriod", masterJdbc.queryForObject("select count(*) from public.tenants where created_at::date between ? and ?", Long.class, start, end));
    Map<String, Object> byStatus = new LinkedHashMap<>();
    for (String status : List.of("PENDING", "PROVISIONING", "PROVISION_FAILED", "ACTIVE", "SUSPENDED", "EXPIRED", "TERMINATED")) {
      // DB lưu trạng thái chấm dứt là `DELETED`; hợp đồng FE là `TERMINATED`.
      Long count;
      if ("TERMINATED".equals(status)) {
        count =
            masterJdbc.queryForObject(
                "select count(*) from public.tenants where status in ('TERMINATED','DELETED')",
                Long.class);
      } else {
        count =
            masterJdbc.queryForObject(
                "select count(*) from public.tenants where status=?", Long.class, status);
      }
      byStatus.put(status, count == null ? 0 : count);
    }
    result.put("byStatus", byStatus);
    result.put("revenue", paidRevenue(start, end));
    result.put("previousRevenue", paidRevenue(previousStart, previousEnd));
    result.put("outstanding", masterJdbc.queryForMap(
        "select count(*) count,coalesce(sum(amount),0) amount from public.invoices where status in ('PENDING','PROCESSING','FAILED')"));
    List<Map<String, Object>> packageCounts = new ArrayList<>();
    for (Map<String, Object> row : masterJdbc.queryForList(
        "select p.id package_id,p.package_name,count(t.id) tenant_count from public.service_packages p"
            + " left join public.tenants t on t.status<>'DELETED' and coalesce((select s.package_id"
            + " from public.tenant_subscriptions s where s.tenant_id=t.id"
            + " and s.status in ('ACTIVE','PENDING') and s.start_date<=current_date"
            + " and (s.end_date is null or s.end_date>=current_date)"
            + " order by s.start_date desc,s.id desc limit 1),t.package_id)=p.id"
            + " group by p.id,p.package_name order by p.package_name")) {
      packageCounts.add(Map.of("packageId", row.get("package_id"), "packageName", row.get("package_name"), "count", row.get("tenant_count")));
    }
    result.put("tenantsByPackage", packageCounts);
    Map<String, Object> alerts = new LinkedHashMap<>();
    alerts.put("provisionFailed", List.of());
    alerts.put("overQuota", List.of());
    alerts.put("outdatedSchema", List.of());
    List<Map<String, Object>> expiring = new ArrayList<>();
    for (Map<String, Object> row : masterJdbc.queryForList(
        "select t.id tenant_id,t.code tenant_code,t.display_name tenant_name,s.end_date expire_date,(s.end_date-current_date) days_left from public.tenants t join public.tenant_subscriptions s on s.tenant_id=t.id and s.status in ('ACTIVE','PENDING') and s.start_date<=current_date and (s.end_date is null or s.end_date>=current_date) where t.status='ACTIVE' and s.end_date between current_date and current_date+30 order by s.end_date")) {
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
    Map<String, Object> summary = masterJdbc.queryForMap(
        "select coalesce(sum(amount) filter(where status='PAID'),0) collected,"
            + "count(*) filter(where status='PAID') paid_count,"
            + "coalesce(sum(amount) filter(where status in ('PENDING','PROCESSING','FAILED')),0) outstanding,"
            + "count(*) filter(where status in ('PENDING','PROCESSING','FAILED') and due_date<current_date) overdue_count,"
            + "count(*) invoice_count from public.invoices where created_at::date between ? and ?", start, end);
    result.put("summary", Map.of("collected", summary.get("collected"), "paidCount", summary.get("paid_count"),
        "outstanding", summary.get("outstanding"), "overdueCount", summary.get("overdue_count"), "invoiceCount", summary.get("invoice_count")));
    List<Map<String, Object>> byMonth = new ArrayList<>();
    for (java.time.YearMonth cursor = java.time.YearMonth.from(start); !cursor.isAfter(java.time.YearMonth.from(end)); cursor = cursor.plusMonths(1)) {
      java.time.LocalDate monthStart = cursor.atDay(1), monthEnd = cursor.atEndOfMonth();
      Map<String, Object> agg = masterJdbc.queryForMap("select coalesce(sum(amount),0) amount,count(*) invoice_count from public.invoices where status='PAID' and paid_at::date between ? and ?", monthStart, monthEnd);
      byMonth.add(Map.of("month", cursor.toString(), "amount", agg.get("amount"), "count", agg.get("invoice_count")));
    }
    result.put("byMonth", byMonth);
    List<Map<String, Object>> byPackage = new ArrayList<>();
    for (Map<String, Object> row : masterJdbc.queryForList(
        "select p.id package_id,p.package_name,sum(i.amount) amount,count(*) invoice_count from public.invoices i join public.tenant_subscriptions s on s.id=i.subscription_id join public.service_packages p on p.id=s.package_id where i.status='PAID' and i.paid_at::date between ? and ? group by p.id,p.package_name order by sum(i.amount) desc", start, end)) {
      byPackage.add(Map.of("packageId", row.get("package_id"), "packageName", row.get("package_name"), "amount", row.get("amount"), "count", row.get("invoice_count")));
    }
    result.put("byPackage", byPackage);
    java.time.LocalDate unpaidFrom = month == null ? start : java.time.YearMonth.parse(month).atDay(1);
    java.time.LocalDate unpaidTo = month == null ? end : java.time.YearMonth.parse(month).atEndOfMonth();
    List<Map<String, Object>> unpaidInvoices = new ArrayList<>();
    for (Map<String, Object> row : masterJdbc.queryForList(
        "select i.id invoice_id,i.invoice_number invoice_no,t.display_name tenant_name,i.amount,i.due_date,"
            + "greatest(current_date-coalesce(i.due_date,current_date),0) overdue_days,i.status from public.invoices i join public.tenants t on t.id=i.tenant_id "
            + "where i.status in ('PENDING','PROCESSING','FAILED') and i.created_at::date between ? and ? order by overdue_days desc,i.due_date", unpaidFrom, unpaidTo)) {
      unpaidInvoices.add(Map.of("invoiceId", row.get("invoice_id"), "invoiceNo", row.get("invoice_no"),
          "tenantName", row.get("tenant_name"), "amount", row.get("amount"), "dueDate", apiDate(row.get("due_date")),
          "overdueDays", row.get("overdue_days"), "status", row.get("status")));
    }
    result.put("unpaidInvoices", unpaidInvoices);
    result.put("packages", masterJdbc.queryForList("select id,name from (select id,package_name name from public.service_packages) p order by name"));
    return result;
  }

  private java.math.BigDecimal paidRevenue(java.time.LocalDate from, java.time.LocalDate to) {
    return masterJdbc.queryForObject("select coalesce(sum(amount),0) from public.invoices where status='PAID' and paid_at::date between ? and ?", java.math.BigDecimal.class, from, to);
  }

  public Map<String, Object> platformAuditLogs(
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
    StringBuilder where =
        new StringBuilder(
            " where (?::date is null or l.created_at::date>=?::date)"
                + " and (?::date is null or l.created_at::date<=?::date)");
    List<Object> args = new ArrayList<>();
    Collections.addAll(args, from, from, to, to);
    if (!actions.isEmpty()) {
      where
          .append(" and l.action in (")
          .append(String.join(",", Collections.nCopies(actions.size(), "?")))
          .append(")");
      args.addAll(actions);
    }
    where.append(
        " and (?::bigint is null or case when l.detail->>'tenantId' ~ '^[0-9]+$'"
            + " then (l.detail->>'tenantId')::bigint end=?::bigint)");
    Collections.addAll(args, tenantId, tenantId);
    List<Map<String, Object>> rows = new ArrayList<>();
    List<Map<String, Object>> rawRows = masterJdbc.queryForList(
        "select l.id,l.actor_admin_id,l.action,l.detail,l.created_at,"
            + "a.full_name actor_name,t.id tenant_id,t.code tenant_code,t.display_name tenant_name "
            + "from public.platform_audit_logs l left join public.system_admins a on a.id=l.actor_admin_id "
            + "left join public.tenants t on t.id=case when l.detail->>'tenantId' ~ '^[0-9]+$' then (l.detail->>'tenantId')::bigint end"
            + where + " order by l.created_at desc,l.id desc limit ? offset ?",
        append(args.toArray(), size, page * size));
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
      Map<?, ?> detailMap = detail instanceof Map<?, ?> map ? map : Map.of();
      item.put("targetType", detailMap.get("targetType"));
      item.put("targetId", Objects.toString(detailMap.get("targetId"), null));
      item.put("detail", detail == null ? null : detail.toString());
      item.put("ipAddress", null);
      rows.add(item);
    }
    Long total = masterJdbc.queryForObject(
        "select count(*) from public.platform_audit_logs l" + where, Long.class, args.toArray());
    return Map.of("data", rows, "meta", PageMeta.builder().page(page).size(size)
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
    List<Map<String, Object>> rows =
        (List<Map<String, Object>>) platformAuditLogs(actor, 0, 200, filters).get("data");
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
    List<Map<String, Object>> rows =
        (List<Map<String, Object>>) auditLogs(actor, 0, 200, filters).get("data");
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
      Map<String, Object> result = invoices(actor, page++, 100, filters);
      rows.addAll((List<Map<String, Object>>) result.get("data"));
      PageMeta meta = (PageMeta) result.get("meta");
      if (rows.size() >= meta.getTotalElements() || ((List<?>) result.get("data")).isEmpty()) break;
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
      Map<String, Object> result = usages(actor, page, 100, filters);
      List<Map<String, Object>> data = (List<Map<String, Object>>) result.get("data");
      if (data.isEmpty()) break;
      rows.addAll(data);
      PageMeta meta = (PageMeta) result.get("meta");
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
        jdbc.queryForList(
            "select id,status from public.tenants where code=? order by id desc limit 1", code);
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
            jdbc.queryForObject(
                "select exists(select 1 from public.service_packages where id=? and"
                    + " is_active=true)",
                Boolean.class,
                packageId)))
      throw error(
          "MSG-32", "Gói dịch vụ không tồn tại hoặc không hoạt động", HttpStatus.BAD_REQUEST);
    Long id =
        jdbc.queryForObject(
            "insert into"
            + " public.tenants(code,display_name,logo_url,primary_color,default_language,status,package_id,"
                + "tax_code,admin_email,phone,address,effective_date,expire_date,admin_username,admin_full_name)"
                + " values(?,?,?,?,?,'PROVISIONING',?,?,?,?,?,?,?,?,?) on conflict (code) do nothing returning id",
            Long.class,
            code,
            name,
            body.get("logoUrl"),
            body.get("primaryColor"),
            body.getOrDefault("defaultLanguage", "vi"),
            packageId,
            taxCode.isBlank() ? null : taxCode, adminEmail, phone.isBlank() ? null : phone, body.get("address"),
            effectiveDate,
            effectiveDate.plusMonths(
                jdbc.queryForObject("select duration_months from public.service_packages where id=?", Integer.class, packageId)),
            adminUsername, adminFullName);
    if (id == null)
      throw duplicateCode("tenantCode", "Mã doanh nghiệp đã tồn tại");
    int duration = jdbc.queryForObject("select duration_months from public.service_packages where id=?", Integer.class, packageId);
    LocalDate expireDate = effectiveDate.plusMonths(duration);
    jdbc.update("insert into public.tenant_subscriptions(tenant_id,package_id,start_date,end_date,price,status,note) "
        + "select ?,id,?,?,price,'ACTIVE','Kỳ đầu' from public.service_packages where id=?",
        id, effectiveDate, expireDate, packageId);
    pendingProvisionSteps(id);
    String initialPassword = randomInitialPassword();
    Map<String, Object> response = new LinkedHashMap<>();
    response.put("id", id);
    response.put("tenantCode", code);
    response.put("status", "PROVISIONING");
    response.put("adminUsername", adminUsername);
    Runnable provisionTask = () -> {
      try {
        runProvisioning(id, code, name, adminUsername, adminFullName, adminEmail, initialPassword, language);
        response.put("status", "ACTIVE");
        try {
          markProvisionStep(id, 6, "RUNNING");
          credentialMailOutbox.enqueueTenantCredentials(id, adminEmail, adminFullName, name,
              code, adminUsername, initialPassword);
          response.put("mailQueued", true);
        } catch (RuntimeException mailQueueFailure) {
          markProvisionStep(id, 6, "FAILED");
          response.put("mailQueued", false);
          log.error("Tenant provisioned but credential email could not be queued; tenantId={}", id,
              mailQueueFailure);
        }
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

  private void runProvisioning(long tenantId, String code, String tenantName, String username, String fullName,
      String email, String initialPassword, String language) {
    String[] names = {"CREATE_DATABASE", "CREATE_DB_USER", "MIGRATE", "SEED_CATALOG", "CREATE_ADMIN", "ACTIVATE"};
    int failedStep = 1;
    try {
      markProvisionStep(tenantId, 1, "RUNNING");
      TenantSecretCipher cipher = secretCipher;
      if (cipher == null)
        throw new IllegalStateException("SFLOW_APP_AES_KEY_BASE64 is required to provision tenant databases");
      provisionTenantDatabase(code, cipher);
      markProvisionStep(tenantId, 1, "DONE");
      markProvisionStep(tenantId, 2, "DONE");

      failedStep = 3;
      markProvisionStep(tenantId, 3, "RUNNING");
      TenantSchemaMigrationRunner runner = tenantSchemaMigrationRunnerProvider.getIfAvailable();
      if (runner == null) throw new IllegalStateException("Tenant schema migration runner is unavailable");
      // Database-per-tenant: database riêng đã tạo ở bước 1, nhưng schema tenant_ptit trong
      // database sflow chưa tồn tại — phải provision schema trước khi Flyway chạy migrations.
      runner.provisionTenantSchema(code);
      String schemaVersion = tenantSchemaVersion(code);
      if (schemaVersion != null)
        requiresNew.executeWithoutResult(status -> jdbc.update(
            "update public.tenants set schema_version=?,updated_at=now() where id=?", schemaVersion, tenantId));
      markProvisionStep(tenantId, 3, "DONE");

      failedStep = 4;
      markProvisionStep(tenantId, 4, "RUNNING");
      seedTenantCatalog(code, tenantName);
      markProvisionStep(tenantId, 4, "DONE");

      failedStep = 5;
      markProvisionStep(tenantId, 5, "RUNNING");
      String previous = TenantContext.current();
      try {
        TenantContext.set(code);
        JdbcTemplate tenantJdbc = tenantJdbc(code);
        Long roleId = tenantJdbc.queryForObject("select id from roles where name='TENANT_ADMIN' and is_system=true order by id limit 1", Long.class);
        Long departmentId = tenantJdbc.queryForObject("select id from departments where parent_id is null order by id limit 1", Long.class);
        List<Long> users = tenantJdbc.queryForList("select id from users where username=?", Long.class, username);
        String adminLang = (language == null || language.isBlank()) ? "vi" : language;
        Long userId = users.isEmpty()
            ? tenantJdbc.queryForObject(
                "insert into users(username,password_hash,full_name,email,language,department_id,status,must_change_password) "
                    + "values(?,?,?,?,?,?,'ACTIVE',true) returning id",
                Long.class, username, passwordEncoder.encode(initialPassword), fullName, email,
                adminLang,
                departmentId)
            : users.getFirst();
        if (!users.isEmpty()) {
          tenantJdbc.update("update users set password_hash=?,full_name=?,email=?,must_change_password=true,updated_at=now() where id=?",
              passwordEncoder.encode(initialPassword), fullName, email, userId);
        }
        tenantJdbc.update("insert into user_roles(user_id,role_id) values(?,?) on conflict do nothing", userId, roleId);
      } finally {
        if (previous == null) TenantContext.clear(); else TenantContext.set(previous);
      }
      markProvisionStep(tenantId, 5, "DONE");
      failedStep = 6;
      markProvisionStep(tenantId, 6, "RUNNING");
      requiresNew.executeWithoutResult(status -> jdbc.update(
          "update public.tenants set status='ACTIVE',provisioning_error=null,updated_at=now() where id=?", tenantId));
      evictRagRuntimeById(tenantId);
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
      requiresNew.executeWithoutResult(status -> jdbc.update(
          "update public.tenants set status='PROVISION_FAILED',provisioning_error=?,updated_at=now() where id=?",
          failure, tenantId));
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
  private boolean roleExists(java.sql.Connection connection, String roleName) throws java.sql.SQLException {
    try (var check = connection.prepareStatement("select 1 from pg_roles where rolname=?")) {
      check.setString(1, roleName);
      return check.executeQuery().next();
    }
  }

  private boolean databaseExists(java.sql.Connection connection, String dbName) throws java.sql.SQLException {
    try (var check = connection.prepareStatement("select 1 from pg_database where datname=?")) {
      check.setString(1, dbName);
      return check.executeQuery().next();
    }
  }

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
    Integer maxUsers = jdbc.queryForObject(
        "select coalesce(p.max_users,10) from public.tenants t "
            + "left join public.service_packages p on p.id=t.package_id where t.code=?",
        Integer.class, code);
    int connectionLimit = Math.max(5, Math.min(100, (maxUsers == null ? 10 : maxUsers) + 5));
    String quotedDb = quoteIdentifier(dbName);
    String quotedRole = quoteIdentifier(roleName);
    try (Connection connection = tenantPool.getConnection()) {
      // CREATE DATABASE is rejected inside a transaction. tenantPool is deliberately used
      // instead of JdbcTemplate so this connection cannot be bound to the request transaction.
      connection.setAutoCommit(true);
      String adminRole;
      try (var currentUser = connection.prepareStatement("select current_user");
          var result = currentUser.executeQuery()) {
        if (!result.next()) throw new IllegalStateException("Cannot determine PostgreSQL admin role");
        adminRole = result.getString(1);
      }

      // Retry after a partial failure must rotate the existing role password as well.
      if (!roleExists(connection, roleName)) {
        try (Statement statement = connection.createStatement()) {
          statement.execute("CREATE ROLE " + quotedRole + " LOGIN");
        }
      }
      try (Statement alterRole = connection.createStatement()) {
        alterRole.execute(
            "ALTER ROLE " + quotedRole + " LOGIN PASSWORD '" + dbPassword.replace("'", "''") + "'");
        alterRole.execute("ALTER ROLE " + quotedRole + " CONNECTION LIMIT " + connectionLimit);
      }
      try (Statement statement = connection.createStatement()) {
        statement.execute(
            "GRANT " + quotedRole + " TO " + quoteIdentifier(adminRole) + " WITH SET TRUE");
      }
      if (!databaseExists(connection, dbName)) {
        try (Statement statement = connection.createStatement()) {
          statement.execute("CREATE DATABASE " + quotedDb + " OWNER " + quotedRole);
        }
      }
      try (Statement statement = connection.createStatement()) {
        statement.execute("REVOKE CONNECT ON DATABASE " + quotedDb + " FROM PUBLIC");
        statement.execute("GRANT CONNECT ON DATABASE " + quotedDb + " TO " + quotedRole);
        statement.execute("GRANT CONNECT ON DATABASE " + quotedDb + " TO \"sflow_system_admin\"");
      }
    } catch (java.sql.SQLException e) {
      throw new IllegalStateException(
          "Cannot provision PostgreSQL database " + dbName + ": " + e.getMessage(), e);
    }
    String jdbcHost = jdbcHost();
    jdbc.update(
        "update public.tenants set db_host=?,db_port=?,db_name=?,db_user=?,db_password_encrypted=?,updated_at=now() "
            + "where code=?",
        jdbcHost, jdbcPort(), dbName, roleName, cipher.encrypt(dbPassword), code);
  }

  private void provisionTenantCluster(String code, TenantSecretCipher cipher, String dbPassword) {
    String roleName = ("tenant_" + code + "_app").replace("-", "_");
    Map<String, Object> limits = jdbc.queryForMap(
        "select coalesce(p.cpu_limit_millicores,250) as cpu_limit_millicores,"
            + "coalesce(p.ram_limit_mb,256) as ram_limit_mb,"
            + "coalesce(p.storage_limit_gb,1) as storage_limit_gb "
            + "from public.tenants t left join public.service_packages p on p.id=t.package_id "
            + "where t.code=?", code);
    TenantClusterProvisioner.TenantClusterConnection connection =
        tenantClusterProvisioner.provision(code, roleName, dbPassword,
            ((Number) limits.get("cpu_limit_millicores")).intValue(),
            ((Number) limits.get("ram_limit_mb")).intValue(),
            ((Number) limits.get("storage_limit_gb")).intValue());
    jdbc.update(
        "update public.tenants set db_host=?,db_port=?,db_name=?,db_user=?,"
            + "db_password_encrypted=?,updated_at=now() where code=?",
        connection.host(), connection.port(), connection.database(), connection.username(),
        cipher.encrypt(connection.password()), code);
  }

  private static String quoteIdentifier(String identifier) {
    return "\"" + identifier.replace("\"", "\"\"") + "\"";
  }

  private void restoreTenantContext(String previous) {
    if (previous == null) TenantContext.clear(); else TenantContext.set(previous);
  }

  private void dropTenantDatabase(String code, String database) {
    if (!database.equals("tenant_" + code) || !code.matches("[a-z0-9][a-z0-9-]{0,29}"))
      throw new IllegalArgumentException("Invalid tenant database identifier");
    String role = ("tenant_" + code + "_app").replace("-", "_");
    try (Connection connection = tenantPool.getConnection();
        Statement statement = connection.createStatement()) {
      connection.setAutoCommit(true);
      statement.execute("REVOKE CONNECT ON DATABASE " + quoteIdentifier(database)
          + " FROM PUBLIC, " + quoteIdentifier(role) + ", \"sflow_system_admin\"");
      statement.execute("SELECT pg_terminate_backend(pid) FROM pg_stat_activity "
          + "WHERE datname=" + quoteLiteral(database) + " AND pid <> pg_backend_pid()");
      statement.execute("SET ROLE " + quoteIdentifier(role));
      statement.execute("DROP DATABASE IF EXISTS " + quoteIdentifier(database));
      statement.execute("RESET ROLE");
      statement.execute("DROP ROLE IF EXISTS " + quoteIdentifier(role));
    } catch (java.sql.SQLException ex) {
      throw new IllegalStateException("Cannot clean up tenant database " + database, ex);
    }
  }

  private static String quoteLiteral(String value) {
    return "'" + value.replace("'", "''") + "'";
  }

  @Scheduled(cron = "${SFLOW_TENANT_CLEANUP_CRON:0 15 3 * * *}")
  public void cleanupExpiredTenantDatabases() {
    if (!databasePerTenant) return;
    for (Map<String, Object> tenant : jdbc.queryForList(
        "select id,code,db_name from public.tenants where status='DELETED' "
            + "and terminated_at is not null and terminated_at < now() - interval '90 days' "
            + "and db_name is not null")) {
      try {
        if (tenantClusterEnabled) {
          tenantClusterProvisioner.delete(Objects.toString(tenant.get("code")));
        } else {
          dropTenantDatabase(
              Objects.toString(tenant.get("code")),
              Objects.toString(tenant.get("db_name")));
        }
        jdbc.update("update public.tenants set db_host=null,db_port=null,db_name=null,db_user=null,"
            + "db_password_encrypted=null,updated_at=now() where id=?",
            tenant.get("id"));
        platformAudit(0, "TENANT_DATABASE_CLEANUP", ((Number) tenant.get("id")).longValue(),
            Map.of("database", Objects.toString(tenant.get("db_name"))));
      } catch (RuntimeException ex) {
        log.error("Could not clean up expired tenant database; tenantId={}", tenant.get("id"), ex);
      }
    }
  }

  private String jdbcHost() {
    try {
      return jdbc.execute((ConnectionCallback<String>) connection -> {
        java.sql.DatabaseMetaData metadata = connection.getMetaData();
        String url = metadata.getURL();
        if (url != null && url.startsWith("jdbc:")) {
          URI uri = URI.create(url.substring("jdbc:".length()));
          if (uri.getHost() != null) return uri.getHost();
        }
        return defaultDbHost;
      });
    } catch (Exception ex) {
      return defaultDbHost;
    }
  }

  private int jdbcPort() {
    try {
      return jdbc.execute((ConnectionCallback<Integer>) connection -> {
        java.sql.DatabaseMetaData metadata = connection.getMetaData();
        String url = metadata.getURL();
        if (url != null && url.startsWith("jdbc:")) {
          URI uri = URI.create(url.substring("jdbc:".length()));
          if (uri.getPort() > 0) return uri.getPort();
        }
        return defaultDbPort;
      });
    } catch (Exception ex) {
      return defaultDbPort;
    }
  }

  private void seedTenantCatalog(String code, String tenantName) {
    String previous = TenantContext.current();
    try {
      TenantContext.set(code);
      JdbcTemplate tenantJdbc = tenantJdbc(code);
      Long tenantAdmin = ensureSeedRole(tenantJdbc, "TENANT_ADMIN", "Quản trị doanh nghiệp", true);
      Long manager = ensureSeedRole(tenantJdbc, "MANAGER", "Quản lý", false);
      Long staff = ensureSeedRole(tenantJdbc, "STAFF", "Nhân viên", false);
      replaceSeedPermissions(tenantJdbc, tenantAdmin, TENANT_ADMIN_PERMISSIONS);
      replaceSeedPermissions(tenantJdbc, manager, MANAGER_PERMISSIONS);
      replaceSeedPermissions(tenantJdbc, staff, STAFF_PERMISSIONS);
      List<Long> roots = tenantJdbc.queryForList("select id from departments where parent_id is null order by id limit 1", Long.class);
      if (roots.isEmpty()) {
        Long levelId = tenantJdbc.queryForObject("select id from org_levels where level_order=1", Long.class);
        tenantJdbc.update("insert into departments(name,code,level,level_id,sort_order) values(?,?,1,?,0)", tenantName, "ROOT", levelId);
      }
    } finally {
      if (previous == null) TenantContext.clear(); else TenantContext.set(previous);
    }
  }

  private Long ensureSeedRole(JdbcTemplate tenantJdbc, String name, String description, boolean isSystem) {
    List<Long> ids = tenantJdbc.queryForList("select id from roles where name=? order by id limit 1", Long.class, name);
    if (ids.isEmpty()) {
      return tenantJdbc.queryForObject(
          "insert into roles(role_code,name,description,is_system) values(?,?,?,?) returning id",
          Long.class, name, name, description, isSystem);
    }
    tenantJdbc.update("update roles set description=?,is_system=? where id=?", description, isSystem, ids.getFirst());
    return ids.getFirst();
  }

  private JdbcTemplate tenantJdbc(String code) {
    TenantDatasourceProvider provider = tenantDatasourceProvider.getIfAvailable();
    if (databasePerTenant && provider != null) {
      TenantDatasource datasource = provider.datasource(code);
      if (datasource == null)
        throw new IllegalStateException("Tenant datasource is not configured: " + code);
      DriverManagerDataSource direct = new DriverManagerDataSource(
          datasource.jdbcUrl(), datasource.dbUser(), datasource.dbPassword());
      return new JdbcTemplate(direct);
    }
    return new JdbcTemplate(dataSource);
  }

  private void replaceSeedPermissions(JdbcTemplate tenantJdbc, Long roleId, List<String> permissionCodes) {
    tenantJdbc.update("delete from role_permissions where role_id=?", roleId);
    for (String code : permissionCodes) {
      tenantJdbc.update("insert into role_permissions(role_id,permission_code) values(?,?)", roleId, code);
    }
  }

  private void markProvisionStep(long tenantId, int no, String state) {
    String previous = TenantContext.current();
    try {
      TenantContext.clear();
      requiresNew.executeWithoutResult(status -> jdbc.update(
          "update public.tenant_provisioning_steps set state=?,updated_at=now() where tenant_id=? and step_no=?",
          state, tenantId, no));
    } finally {
      if (previous != null) TenantContext.set(previous);
    }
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
    jdbc.update("update public.tenant_provisioning_steps set state='PENDING',duration_ms=null,updated_at=now() where tenant_id=?", tenantId);
    jdbc.update("update public.tenants set status='PROVISIONING',provisioning_error=null,updated_at=now() where id=?", tenantId);
    evictRagRuntimeById(tenantId);
    Map<String, Object> result = new LinkedHashMap<>();
    result.put("id", tenantId);
    result.put("tenantCode", tenant.get("code"));
    result.put("status", "PROVISIONING");
    String initialPassword = randomInitialPassword();
    String language = Objects.toString(tenant.get("default_language"), "vi");
    Runnable retryTask = () -> {
      try {
        runProvisioning(tenantId, Objects.toString(tenant.get("code")), Objects.toString(tenant.get("display_name")),
            Objects.toString(tenant.get("admin_username")), Objects.toString(tenant.get("admin_full_name")),
            Objects.toString(tenant.get("admin_email")), initialPassword, language);
        result.put("status", "ACTIVE");
        try {
          markProvisionStep(tenantId, 6, "RUNNING");
          credentialMailOutbox.enqueueTenantCredentials(tenantId, Objects.toString(tenant.get("admin_email")),
              Objects.toString(tenant.get("admin_full_name")), Objects.toString(tenant.get("display_name")),
              Objects.toString(tenant.get("code")), Objects.toString(tenant.get("admin_username")), initialPassword);
          result.put("mailQueued", true);
        } catch (RuntimeException mailQueueFailure) {
          markProvisionStep(tenantId, 6, "FAILED");
          result.put("mailQueued", false);
          log.error("Tenant reprovisioned but credential email could not be queued; tenantId={}", tenantId,
              mailQueueFailure);
        }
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
        jdbc.queryForObject(
            "select exists(select 1 from public.service_packages where package_code=?)",
            Boolean.class,
            code))) throw duplicateField("packageCode", "Mã gói đã tồn tại");
    String features = writeFeatures(body.get("features"));
    Long id =
        jdbc.queryForObject(
            "insert into"
                + " public.service_packages(package_code,package_name,description,max_users,max_departments,storage_limit_gb,max_form_templates,max_tickets_per_month,max_ai_calls_per_month,max_knowledge_chunks,features_json,cpu_limit_cores,cpu_limit_millicores,ram_limit_mb,price,duration_months,is_active)"
                + " values(?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?) returning id",
            Long.class,
            code,
            name,
            body.get("description"),
            numberInt(body, "maxUsers"),
            numberInt(body, "maxDepartments"),
            numberInt(body, "storageLimitGb"),
            numberInt(body, "maxFormTemplates"),
            numberInt(body, "maxTicketsPerMonth"),
            numberInt(body, "maxAiCallsPerMonth"),
            numberInt(body, "maxKnowledgeChunks"),
            features,
            numberInt(body, "cpuLimitCores"),
            numberInt(body, "cpuLimitMillicores"),
            numberInt(body, "ramLimitMb"),
            new java.math.BigDecimal(body.get("price").toString()),
            numberInt(body, "durationMonths"),
            body.getOrDefault("isActive", true));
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
        jdbc.queryForObject(
            "select exists(select 1 from public.service_packages where package_code=? and id<>?)",
            Boolean.class,
            newCode,
            id);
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
    jdbc.update(
        "update public.service_packages set"
            + " package_code=?,package_name=?,description=?,max_users=?,max_departments=?,storage_limit_gb=?,max_form_templates=?,max_tickets_per_month=?,max_ai_calls_per_month=?,max_knowledge_chunks=?,features_json=?,cpu_limit_cores=?,cpu_limit_millicores=?,ram_limit_mb=?,price=?,duration_months=?,is_active=?,updated_at=now()"
            + " where id=?",
        newCode,
        string(values, "packageName"),
        values.get("description"),
        numberInt(values, "maxUsers"),
        numberInt(values, "maxDepartments"),
        numberInt(values, "storageLimitGb"),
        numberInt(values, "maxFormTemplates"),
        numberInt(values, "maxTicketsPerMonth"),
        numberInt(values, "maxAiCallsPerMonth"),
        numberInt(values, "maxKnowledgeChunks"),
        writeFeatures(values.get("features")),
        numberInt(values, "cpuLimitCores"),
        numberInt(values, "cpuLimitMillicores"),
        numberInt(values, "ramLimitMb"),
        new java.math.BigDecimal(values.get("price").toString()),
        numberInt(values, "durationMonths"),
        values.getOrDefault("isActive", true),
        id);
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
    jdbc.update(
        "update public.service_packages set is_active=?,updated_at=now() where id=?", active, id);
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
        jdbc.queryForObject(
            "select (select count(*) from public.tenant_subscriptions where package_id=?)+(select"
                + " count(*) from public.tenants where package_id=?)",
            Long.class,
            id,
            id);
    if (refs != null && refs > 0)
      throw error(
          "MSG-60",
          "Gói còn doanh nghiệp hoặc hợp đồng tham chiếu; hãy ngừng bán gói",
          HttpStatus.UNPROCESSABLE_ENTITY);
    jdbc.update("delete from public.service_packages where id=?", id);
  }

  private Map<String, Object> packageById(long id) {
    List<Map<String, Object>> rows =
        jdbc.queryForList(
            "select p.*, (select count(*) from public.tenant_subscriptions s where"
                + " s.package_id=p.id and s.status in ('ACTIVE','PENDING')"
                + " and s.start_date<=current_date and (s.end_date is null or s.end_date>=current_date))"
                + " as \"activeSubscriptionCount\",(select count(*) from public.tenants t"
                + " where t.status<>'DELETED' and coalesce((select s.package_id from"
                + " public.tenant_subscriptions s where s.tenant_id=t.id"
                + " and s.status in ('ACTIVE','PENDING') and s.start_date<=current_date"
                + " and (s.end_date is null or s.end_date>=current_date)"
                + " order by s.start_date desc,s.id desc limit 1),t.package_id)=p.id) as \"tenantCount\" from"
                + " public.service_packages p where p.id=?",
            id);
    if (rows.isEmpty()) throw error("MSG-32", "Không tìm thấy gói dịch vụ", HttpStatus.NOT_FOUND);
    return packageApiItem(rows.getFirst());
  }

  private Map<String, Object> packageApiItem(Map<String, Object> row) {
    Map<String, Object> result = new LinkedHashMap<>();
    row.forEach(
        (key, value) -> {
          if (!"features_json".equals(key)) result.put(toCamelCase(key), value);
        });
    result.put("features", parseFeatures(row.get("features_json")));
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

  /** Return SQL DATE values as yyyy-MM-dd; the UI uses this value for date arithmetic. */
  private String apiDate(Object value) {
    if (value == null) return null;
    if (value instanceof java.sql.Date date) return date.toLocalDate().toString();
    if (value instanceof java.time.LocalDate date) return date.toString();
    String text = value.toString();
    return text.length() >= 10 ? text.substring(0, 10) : text;
  }

  private String toCamelCase(String snakeCase) {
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
    Integer n =
        jdbc.queryForObject(
            "select count(*) from public.tenant_subscriptions where package_id=?"
                + " and status in ('ACTIVE','PENDING') and start_date<=current_date"
                + " and (end_date is null or end_date>=current_date)",
            Integer.class,
            id);
    return n == null ? 0 : n;
  }

  private boolean overLimitForAssignedTenants(long id, Map<String, Object> limits) {
    List<Map<String, Object>> tenants =
        jdbc.queryForList(
            "select t.code from public.tenants t where t.status<>'DELETED' and"
                + " coalesce((select s.package_id from public.tenant_subscriptions s"
                + " where s.tenant_id=t.id and s.status in ('ACTIVE','PENDING')"
                + " and s.start_date<=current_date and (s.end_date is null or s.end_date>=current_date)"
                + " order by s.start_date desc,s.id desc limit 1),t.package_id)=?",
            id);
    for (Map<String, Object> tenant : tenants) {
      String previous = TenantContext.current();
      try {
        TenantContext.set(Objects.toString(tenant.get("code")));
        Integer users =
            jdbc.queryForObject(
                "select count(*) from users where status <> 'ANONYMIZED'", Integer.class);
        Integer departments =
            jdbc.queryForObject("select count(*) from departments", Integer.class);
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
  private Map<String, Object> parseFeatures(Object raw) {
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

  public Map<String, Object> auditLogs(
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
    StringBuilder where =
        new StringBuilder(
            " where (?::bigint is null or l.actor_user_id=?::bigint)"
                + " and (?::date is null or l.created_at::date>=?::date) and"
                + " (?::date is null or l.created_at::date<=?::date)");
    List<Object> args = new ArrayList<>();
    Collections.addAll(args, actorUserId, actorUserId, from, from, to, to);
    if (!actions.isEmpty()) {
      where
          .append(" and l.action in (")
          .append(String.join(",", Collections.nCopies(actions.size(), "?")))
          .append(")");
      args.addAll(actions);
    }
    where.append(" and (?::text is null or l.entity_type=?)");
    Collections.addAll(args, entityType, entityType);
    if (q != null && !q.isBlank()) {
      String like = "%" + q.trim() + "%";
      where.append(
          " and (lower(coalesce(u.full_name,'')) like lower(?) or"
              + " lower(coalesce(l.entity_type,'')) like lower(?) or"
              + " lower(coalesce(l.target_id,'')) like lower(?))");
      Collections.addAll(args, like, like, like);
    }
    // Kiểu FE `AuditLogRow`: actor {id, fullName}, targetType, targetLabel, detail chuỗi (BE-57).
    List<Map<String, Object>> rows = new ArrayList<>();
    List<Map<String, Object>> rawRows =
        jdbc.queryForList(
            "select l.id,l.actor_user_id as \"actorUserId\",u.full_name as \"actorName\",l.action,"
                + "l.entity_type as \"entityType\",l.target_id as \"targetId\",l.detail,"
                + "l.ip_address as \"ipAddress\",l.created_at as \"createdAt\","
                + "tu.full_name as \"targetLabel\" from tenant_audit_logs l"
                + " left join users u on u.id=l.actor_user_id"
                + " left join users tu on tu.id=case when l.entity_type='USER' and"
                + " l.target_id ~ '^[0-9]+$' then l.target_id::bigint end"
                + where
                + " order by l.created_at desc,l.id desc limit ? offset ?",
            append(args.toArray(), size, page * size));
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
    Long total =
        jdbc.queryForObject(
            "select count(*) from tenant_audit_logs l left join users u on u.id=l.actor_user_id"
                + where,
            Long.class,
            args.toArray());
    return Map.of(
        "data",
        rows,
        "meta",
        PageMeta.builder()
            .page(page)
            .size(size)
            .totalElements(total == null ? 0 : total)
            .totalPages((int) Math.ceil((total == null ? 0 : total) / (double) size))
            .sort("createdAt,desc")
            .build());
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
    Integer n =
        jdbc.queryForObject(
            "select count(*) from role_permissions rp where rp.permission_code=? and rp.role_id in ("
                + "select role_id from user_roles where user_id=? union "
                + "select pr.role_id from position_roles pr join users u on u.position_id=pr.position_id"
                + " where u.id=?)",
            Integer.class,
            code,
            actor,
            actor);
    return n != null && n > 0;
  }

  public Map<String, Object> branding(long actor) {
    requireBranding(actor);
    String tenant = com.doan.sflow.tenancy.TenantContext.current();
    if (tenant == null) throw error("MSG-16", "Thiếu ngữ cảnh tenant", HttpStatus.UNAUTHORIZED);
    try {
      return masterJdbc.queryForMap(
          "select code as \"tenantCode\",display_name as"
              + " \"tenantName\",coalesce(branding_display_name,'') as \"displayName\",logo_url as"
              + " \"logoUrl\",primary_color as \"primaryColor\" from public.tenants where code=?",
          tenant);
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
    masterJdbc.update(
        "update public.tenants set branding_display_name=?,primary_color=?,updated_at=now() where"
            + " code=?",
        name,
        color,
        tenant);
    Map<String, Object> result = branding(actor);
    result.put("contrastRatio", contrastWithWhite(color));
    auditEntity("BRANDING_CHANGE", "TENANT_SETTINGS", tenant, Map.of("displayName", name, "primaryColor", color));
    return result;
  }

  @Transactional
  public Map<String, Object> resetBranding(long actor) {
    requireBranding(actor);
    String tenant = com.doan.sflow.tenancy.TenantContext.current();
    masterJdbc.update(
        "update public.tenants set"
            + " branding_display_name=null,logo_url=null,primary_color=null,updated_at=now() where"
            + " code=?",
        tenant);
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
      masterJdbc.update(
          "update public.tenants set logo_url=?,updated_at=now() where code=?",
          dataUrl,
          tenantCode);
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
    Integer manages =
        jdbc.queryForObject(
            "select count(*) from departments where manager_user_id=? or deputy_manager_user_id=?",
            Integer.class,
            id,
            id);
    if (manages != null && manages > 0)
      throw error(
          "MSG-83",
          "Hãy chuyển quyền quản lý đơn vị trước khi xoá người dùng",
          HttpStatus.UNPROCESSABLE_ENTITY);
    cancelUserDelegations(id);
    jdbc.update(
        "update users set status='INACTIVE',deleted_at=now(),updated_at=now() where id=?", id);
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
    Integer manages =
        jdbc.queryForObject(
            "select count(*) from departments where manager_user_id=? or deputy_manager_user_id=?",
            Integer.class,
            id,
            id);
    if (manages != null && manages > 0)
      throw error(
          "MSG-83",
          "Hãy chuyển quyền quản lý đơn vị trước khi ẩn danh",
          HttpStatus.UNPROCESSABLE_ENTITY);
    cancelUserDelegations(id);
    jdbc.update(
        "update users set"
            + " full_name=?,username=?,email=?,phone=null,gender=null,birth_date=null,avatar_url=null,status='INACTIVE',deleted_at=now(),failed_login_attempts=0,locked_until=null,updated_at=now()"
            + " where id=?",
        "Người dùng đã xoá #" + id,
        "deleted-" + id,
        "deleted-" + id + "@invalid",
        id);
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
    jdbc.update(
        "update delegations set status='CANCELLED' where status='ACTIVE' "
            + "and (delegator_id=? or delegate_id=?)",
        userId,
        userId);
  }

  /**
   * BE-92 / RBE-16: flat `PersonalData` for the browser-side PDF, with every subsystem contributing
   * a section. A missing assistant contribution is an error, not a silently incomplete export.
   */
  public Map<String, Object> personalData(long id, long actor) {
    if (!hasPermission(actor, "USER_EDIT"))
      throw error("MSG-30", "Thiếu quyền USER_EDIT", HttpStatus.FORBIDDEN);
    Map<String, Object> profile = user(id);
    List<Map<String, Object>> tickets = jdbc.queryForList(
        "select t.ticket_code as \"ticketCode\",f.name as \"title\",t.submitted_at as \"submittedAt\""
            + " from tickets t left join form_templates f on f.id=t.form_id"
            + " where t.submitter_id=? order by t.submitted_at desc nulls last,t.id desc",
        id);
    Map<String, Object> assistant = ragServiceInternalClient.fetchPersonalData(id);
    if (assistant == null)
      throw error("MSG-59", "Không xuất được dữ liệu trợ lý; hãy thử lại", HttpStatus.BAD_GATEWAY);
    if (assistant.get("sections") == null)
      assistant = Map.of("module", "assistant", "sections", List.of(
          assistantSection("chatSessions", "Phiên hỏi đáp trợ lý"),
          assistantSection("chatMessages", "Tin nhắn hỏi đáp")));
    Map<String, Object> result = new LinkedHashMap<>();
    result.put("identity", Map.of("username", Objects.toString(profile.get("username"), ""),
        "fullName", Objects.toString(profile.get("fullName"), ""),
        "gender", profile.get("gender"), "dob", profile.get("dob")));
    result.put("contact", Map.of("email", Objects.toString(profile.get("email"), ""),
        "phone", profile.get("phone") == null ? "" : profile.get("phone")));
    result.put("organization", Map.of("departmentName", profile.get("deptName"),
        "positionName", profile.get("positionName")));
    result.put("roles", rolesOfUser(id).stream()
        .map(r -> Objects.toString(r.get("roleName"), "")).toList());
    result.put("tickets", tickets);
    Integer processed = jdbc.queryForObject(
        "select count(*) from ticket_steps where assignee_user_id=? and action_at is not null",
        Integer.class, id);
    result.put("processedStepCount", processed == null ? 0 : processed);
    result.put("delegations", jdbc.queryForList(
        "select d.id,d.status,d.start_date as \"startDate\",d.end_date as \"endDate\","
            + " target.full_name as \"delegateName\" from delegations d"
            + " left join users target on target.id=d.delegate_id"
            + " where d.delegator_id=? order by d.start_date desc,d.id desc", id));
    result.put("notifications", jdbc.queryForList(
        "select id,type,title,created_at as \"createdAt\" from notifications"
            + " where user_id=? order by created_at desc limit 200", id));
    result.put("assistant", assistant);
    result.put("exportedAt", java.time.Instant.now().toString());
    audit(actor, "USER_EXPORT_DATA", id, Map.of("targetUserId", id));
    return result;
  }

  private Map<String, Object> assistantSection(String key, String title) {
    return Map.of("key", key, "title", title, "rows", List.of());
  }

  private boolean hasSystemRole(long id) {
    Integer n =
        jdbc.queryForObject(
            "select count(*) from (select ur.role_id from user_roles ur where ur.user_id=?"
                + " union select pr.role_id from position_roles pr join users u on"
                + " u.position_id=pr.position_id where u.id=?) held join roles r on r.id=held.role_id"
                + " where r.is_system=true",
            Integer.class,
            id,
            id);
    return n != null && n > 0;
  }

  private void ensureNotLastSystemAdmin(long id) {
    if (!hasSystemRole(id)) return;
    Integer n =
        jdbc.queryForObject(
            "select count(distinct u.id) from users u where u.status='ACTIVE' and u.id<>? and ("
                + "exists(select 1 from user_roles ur join roles r on r.id=ur.role_id where"
                + " ur.user_id=u.id and r.is_system=true) or exists(select 1 from position_roles pr"
                + " join roles r on r.id=pr.role_id where pr.position_id=u.position_id and"
                + " r.is_system=true))",
            Integer.class,
            id);
    if (n == null || n == 0)
      throw error(
          "MSG-81",
          "Không thể gỡ người dùng giữ vai trò hệ thống cuối cùng",
          HttpStatus.UNPROCESSABLE_ENTITY);
  }

  private void audit(long actor, String action, long target, Object detail) {
    try {
      String json = new tools.jackson.databind.ObjectMapper().writeValueAsString(detail);
      jdbc.update(
          "insert into tenant_audit_logs(actor_user_id,action,entity_type,target_id,detail)"
              + " values(?,?,'USER',?,?::jsonb)",
          actor,
          action,
          Long.toString(target),
          json);
    } catch (Exception ex) {
      throw error("MSG-58", "Không thể ghi nhật ký kiểm toán", HttpStatus.INTERNAL_SERVER_ERROR);
    }
  }

  /**
   * Ghi các thao tác cấu hình doanh nghiệp vào nhật ký tenant (BE-89). Người thực hiện được lấy từ
   * JWT hiện hành; lỗi ghi nhật ký không được làm hỏng thao tác chính.
   */
  private void auditEntity(String action, String entityType, Object target, Object detail) {
    try {
      String json = objectMapper.writeValueAsString(detail == null ? Map.of() : detail);
      jdbc.update(
          "insert into tenant_audit_logs(actor_user_id,action,entity_type,target_id,detail)"
              + " values(?,?,?,?,?::jsonb)",
          currentActor(),
          action,
          entityType,
          Objects.toString(target, null),
          json);
    } catch (Exception ex) {
      log.warn("Không ghi được nhật ký tenant action={} entity={} target={}", action, entityType, target, ex);
    }
  }

  public Map<String, Object> platformAdmins(
      long actor, int page, int size, String status, String q) {
    requirePlatformAdmin(actor);
    if (page < 0 || size < 1 || size > 100)
      throw error("MSG-58", "Tham số phân trang không hợp lệ", HttpStatus.BAD_REQUEST);
    String like = q == null ? null : "%" + q.trim() + "%";
    String where =
        " where (?::text is null or a.status=?) and (?::text is null or lower(a.username) like"
            + " lower(?) or lower(coalesce(a.full_name,'')) like lower(?) or"
            + " lower(coalesce(a.email,'')) like lower(?))";
    List<Map<String, Object>> data =
        jdbc.queryForList(
            "select a.id,a.username,a.full_name as \"fullName\",a.email,a.status,a.last_login_at as"
                + " \"lastLoginAt\",a.locked_until as \"lockedUntil\",a.created_at as \"createdAt\""
                + " from public.system_admins a"
                + where
                + " order by a.created_at desc,a.id desc limit ? offset ?",
            status,
            status,
            q,
            like,
            like,
            like,
            size,
            page * size);
    Long total =
        jdbc.queryForObject(
            "select count(*) from public.system_admins a" + where,
            Long.class,
            status,
            status,
            q,
            like,
            like,
            like);
    return Map.of(
        "data",
        data,
        "meta",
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
            jdbc.queryForObject(
                "select exists(select 1 from public.system_admins where lower(username)=lower(?))",
                Boolean.class,
                username));
    boolean emailExists =
        Boolean.TRUE.equals(
            jdbc.queryForObject(
                "select exists(select 1 from public.system_admins where lower(email)=lower(?))",
                Boolean.class,
                email));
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
    Long id =
        jdbc.queryForObject(
            "insert into"
                + " public.system_admins(username,password_hash,full_name,email,status,must_change_password)"
                + " values(?,?,?,?,'ACTIVE',true) returning id",
            Long.class,
            username,
            passwordEncoder.encode(initial),
            name,
            email);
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
      Integer remaining =
          jdbc.queryForObject(
              "select count(*) from public.system_admins where status='ACTIVE' and id<>?",
              Integer.class,
              id);
      if (remaining == null || remaining == 0)
        throw error(
            "MSG-71",
            "Không thể khoá tài khoản quản trị viên đang hoạt động cuối cùng",
            HttpStatus.UNPROCESSABLE_ENTITY);
    }
    jdbc.update("update public.system_admins set status=? where id=?", status, id);
    platformAudit(actor, "ADMIN_LOCK", id, Map.of("status", status));
    return platformAdmin(id);
  }

  @Transactional
  public Map<String, Object> unlockPlatformAdmin(long actor, long id) {
    requirePlatformAdmin(actor);
    Map<String, Object> target = platformAdmin(id);
    jdbc.update(
        "update public.system_admins set failed_login_attempts=0,locked_until=null where id=?", id);
    platformAudit(actor, "ADMIN_LOCK", id, Map.of("unlocked", true));
    return platformAdmin(id);
  }

  @Transactional
  public Map<String, Object> resetPlatformAdminPassword(long actor, long id) {
    requirePlatformAdmin(actor);
    Map<String, Object> target = platformAdmin(id);
    String password = randomPassword();
    jdbc.update(
        "update public.system_admins set"
            + " password_hash=?,failed_login_attempts=0,locked_until=null,must_change_password=true"
            + " where id=?",
        passwordEncoder.encode(password),
        id);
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
    Integer n =
        jdbc.queryForObject(
            "select count(*) from public.system_admins where id=? and status='ACTIVE'",
            Integer.class,
            actor);
    if (n == null || n == 0)
      throw error(
          "MSG-30",
          "Chỉ quản trị viên nền tảng đang hoạt động được phép thực hiện",
          HttpStatus.FORBIDDEN);
  }

  private Map<String, Object> platformAdmin(long id) {
    try {
      return jdbc.queryForMap(
          "select id,username,full_name as \"fullName\",email,status,must_change_password as"
              + " \"mustChangePassword\",failed_login_attempts as"
              + " \"failedLoginAttempts\",locked_until as \"lockedUntil\",last_login_at as"
              + " \"lastLoginAt\",created_at as \"createdAt\" from public.system_admins where id=?",
          id);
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
      jdbc.update(
          "insert into public.platform_audit_logs(actor_admin_id,action,detail)"
              + " values(?,?,?::jsonb)",
          actor,
          action,
          json);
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

  public List<Map<String, Object>> orgLevels() {
    return jdbc.queryForList(
        "select l.id,l.level_name as \"levelName\",l.level_order as"
            + " \"levelOrder\",l.description,(select count(*) from departments d where"
            + " d.level_id=l.id) as \"departmentCount\" from org_levels l order by l.level_order");
  }

  @Transactional
  public Map<String, Object> createOrgLevel(Map<String, Object> req) {
    String name = required(req, "levelName");
    Integer count = jdbc.queryForObject("select count(*) from org_levels", Integer.class);
    if (count != null && count >= 5)
      throw error("MSG-72", "Không thể tạo quá 5 cấp tổ chức", HttpStatus.UNPROCESSABLE_ENTITY);
    if (jdbc.queryForObject(
        "select exists(select 1 from org_levels where lower(level_name)=lower(?))",
        Boolean.class,
        name)) throw error("MSG-61", "Tên cấp tổ chức đã tồn tại", HttpStatus.BAD_REQUEST);
    Integer order =
        jdbc.queryForObject("select coalesce(max(level_order),0)+1 from org_levels", Integer.class);
    KeyHolder key = new GeneratedKeyHolder();
    jdbc.update(
        c -> {
          var p =
              c.prepareStatement(
                  "insert into org_levels(level_name,level_order,description) values(?,?,?)",
                  new String[] {"id"});
          p.setString(1, name);
          p.setInt(2, order == null ? 1 : order);
          p.setString(3, (String) req.get("description"));
          return p;
        },
        key);
    Map<String, Object> created = orgLevel(Objects.requireNonNull(key.getKey()).longValue());
    auditEntity("ORG_CHANGE", "ORG_LEVEL", created.get("id"), Map.of("action", "CREATE", "name", name));
    return created;
  }

  @Transactional
  public Map<String, Object> updateOrgLevel(long id, Map<String, Object> req) {
    Map<String, Object> old = orgLevel(id);
    String name = Objects.toString(req.getOrDefault("levelName", old.get("levelName")));
    if (jdbc.queryForObject(
        "select exists(select 1 from org_levels where lower(level_name)=lower(?) and id<>?)",
        Boolean.class,
        name,
        id)) throw error("MSG-61", "Tên cấp tổ chức đã tồn tại", HttpStatus.BAD_REQUEST);
    jdbc.update(
        "update org_levels set level_name=?,description=? where id=?",
        name,
        req.getOrDefault("description", old.get("description")),
        id);
    Map<String, Object> updated = orgLevel(id);
    auditEntity("ORG_CHANGE", "ORG_LEVEL", id, Map.of("action", "UPDATE", "name", name));
    return updated;
  }

  @Transactional
  public List<Map<String, Object>> reorderOrgLevels(List<Long> ids) {
    List<Long> existing =
        jdbc.query("select id from org_levels order by level_order", (rs, n) -> rs.getLong(1));
    if (ids == null
        || ids.size() != existing.size()
        || new HashSet<>(ids).size() != ids.size()
        || !new HashSet<>(ids).equals(new HashSet<>(existing)))
      throw error(
          "MSG-58",
          "orderedIds phải chứa chính xác một lần tất cả cấp tổ chức",
          HttpStatus.BAD_REQUEST);
    for (int i = 0; i < ids.size(); i++)
      jdbc.update("update org_levels set level_order=? where id=?", i + 1, ids.get(i));
    List<Map<String, Object>> result = orgLevels();
    auditEntity("ORG_CHANGE", "ORG_LEVEL", null, Map.of("action", "REORDER", "orderedIds", ids));
    return result;
  }

  @Transactional
  public void deleteOrgLevel(long id) {
    orgLevel(id);
    Integer used =
        jdbc.queryForObject("select count(*) from departments where level_id=?", Integer.class, id);
    if (used != null && used > 0)
      throw error(
          "MSG-74",
          "Không thể xóa cấp tổ chức đang được đơn vị sử dụng",
          HttpStatus.UNPROCESSABLE_ENTITY);
    jdbc.update("delete from org_levels where id=?", id);
    auditEntity("ORG_CHANGE", "ORG_LEVEL", id, Map.of("action", "DELETE"));
  }

  public Map<String, Object> orgLevel(long id) {
    return one(
        "select id,level_name as \"levelName\",level_order as \"levelOrder\",description from"
            + " org_levels where id=?",
        id);
  }

  public List<Map<String, Object>> departmentTree() {
    requireOrgPermission("ORG_VIEW");
    List<Map<String, Object>> sourceRows =
        jdbc.queryForList(
            "select d.id,d.code as \"deptCode\",d.name as \"deptName\",d.description,d.level_id as"
                + " \"levelId\",l.level_order as \"levelOrder\",l.level_name as \"levelName\","
                + "d.parent_id as \"parentId\",p.name as \"parentName\","
                + "d.manager_user_id as \"managerId\",m.full_name as \"managerName\","
                + "d.deputy_manager_user_id as \"deputyManagerId\",dm.full_name as \"deputyManagerName\","
                + "(select count(*) from users u where u.department_id=d.id"
                + " and u.status='ACTIVE') as \"memberCount\",(select count(*) from departments c"
                + " where c.parent_id=d.id) as \"childCount\",d.sort_order as \"sortOrder\" from"
                + " departments d left join org_levels l on l.id=d.level_id"
                + " left join departments p on p.id=d.parent_id"
                + " left join users m on m.id=d.manager_user_id"
                + " left join users dm on dm.id=d.deputy_manager_user_id"
                + " order by d.name,d.id");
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

  public Map<String, Object> pagedDepartments(
      int page, int size, Long levelId, Long parentId, String q, String sort) {
    requireOrgPermission("ORG_VIEW");
    if (page < 0 || size < 1 || size > 100)
      throw error("MSG-58", "Tham số phân trang không hợp lệ", HttpStatus.BAD_REQUEST);
    String[] parts = sort == null ? new String[] {"deptName", "asc"} : sort.split(",", -1);
    Map<String, String> cols = Map.of("deptCode", "d.code", "deptName", "d.name");
    String col = cols.get(parts[0]);
    if (col == null || parts.length != 2 || !Set.of("asc", "desc").contains(parts[1]))
      throw error("MSG-58", "Tham số sort không hợp lệ", HttpStatus.BAD_REQUEST);
    String where =
        " where (?::bigint is null or d.level_id=?) and (?::bigint is null or d.parent_id=?) and"
            + " (?::text is null or lower(d.name) like lower(?) or lower(coalesce(d.code,'')) like"
            + " lower(?))";
    String like = q == null || q.isBlank() ? null : "%" + q.trim() + "%";
    String base =
        " from departments d left join org_levels l on l.id=d.level_id left join departments p on"
            + " p.id=d.parent_id left join users m on m.id=d.manager_user_id left join users dm on"
            + " dm.id=d.deputy_manager_user_id";
    List<Map<String, Object>> data =
        jdbc.queryForList(
            "select d.id,d.code as \"deptCode\",d.name as \"deptName\",d.description,d.level_id as"
                + " \"levelId\",l.level_name as \"levelName\",d.parent_id as \"parentId\",p.name as"
                + " \"parentName\",d.manager_user_id as \"managerId\",m.full_name as"
                + " \"managerName\",d.deputy_manager_user_id as \"deputyManagerId\",dm.full_name as"
                + " \"deputyManagerName\",(select count(*) from users u where u.department_id=d.id"
                + " and u.status='ACTIVE') as \"memberCount\",(select count(*) from departments c"
                + " where c.parent_id=d.id) as \"childCount\""
                + base
                + where
                + " order by "
                + col
                + " "
                + parts[1]
                + ",d.id limit ? offset ?",
            levelId,
            levelId,
            parentId,
            parentId,
            q,
            like,
            like,
            size,
            page * size);
    Long total =
        jdbc.queryForObject(
            "select count(*)" + base + where,
            Long.class,
            levelId,
            levelId,
            parentId,
            parentId,
            q,
            like,
            like);
    return Map.of(
        "data",
        data,
        "meta",
        PageMeta.builder()
            .page(page)
            .size(size)
            .totalElements(total == null ? 0 : total)
            .totalPages((int) Math.ceil((total == null ? 0 : total) / (double) size))
            .sort(parts[0] + "," + parts[1])
            .build());
  }

  @Transactional
  public Map<String, Object> createDepartment(Map<String, Object> request) {
    requireOrgPermission("ORG_EDIT");
    if (request == null)
      throw error("MSG-58", "Nội dung đơn vị là bắt buộc", HttpStatus.BAD_REQUEST);
    String name = required(request, request.containsKey("deptName") ? "deptName" : "name");
    // Mã đơn vị duy nhất trong doanh nghiệp — trùng trả 409 kèm ô lỗi (BE-54).
    String deptCode = (String) request.getOrDefault("deptCode", request.get("code"));
    if (deptCode != null && !deptCode.isBlank()) {
      lockDepartmentCode(deptCode.trim());
      Boolean duplicate =
          jdbc.queryForObject(
              "select exists(select 1 from departments where lower(code)=lower(?))",
              Boolean.class,
              deptCode.trim());
      if (Boolean.TRUE.equals(duplicate))
        throw duplicateCode("deptCode", "Mã đơn vị đã tồn tại");
    }
    Long parent = number(request.get("parentId"));
    int level = 1;
    if (parent != null) {
      Map<String, Object> p = department(parent);
      level = ((Number) p.get("level")).intValue() + 1;
      if (level > 5)
        throw error(
            "MSG-52", "Cây phòng ban không được vượt quá 5 cấp", HttpStatus.UNPROCESSABLE_ENTITY);
    }
    int departmentLevel = level;
    Long levelId =
        jdbc.query(
            "select id from org_levels where level_order=?",
            rs -> rs.next() ? rs.getLong(1) : null,
            departmentLevel);
    if (levelId == null)
      throw error("MSG-76", "Chưa cấu hình cấp tổ chức tương ứng", HttpStatus.UNPROCESSABLE_ENTITY);
    if (request.get("levelId") instanceof Number requested && requested.longValue() != levelId)
      throw error(
          "MSG-76",
          "Cấp của đơn vị phải liền sau cấp của đơn vị cha",
          HttpStatus.UNPROCESSABLE_ENTITY);
    KeyHolder key = new GeneratedKeyHolder();
    jdbc.update(
        c -> {
          var ps =
              c.prepareStatement(
                  "insert into"
                      + " departments(name,parent_id,code,level,level_id,description,manager_user_id,deputy_manager_user_id,sort_order)"
                      + " values(?,?,?,?,?,?,?,?,?)",
                  new String[] {"id"});
          ps.setString(1, name);
          if (parent == null) ps.setNull(2, java.sql.Types.BIGINT);
          else ps.setLong(2, parent);
          ps.setString(3, (String) request.getOrDefault("deptCode", request.get("code")));
          ps.setInt(4, departmentLevel);
          ps.setLong(5, levelId);
          ps.setString(6, (String) request.get("description"));
          setLong(ps, 7, number(request.get("managerId")));
          setLong(ps, 8, number(request.get("deputyManagerId")));
          ps.setInt(9, number(request.getOrDefault("sortOrder", 0)).intValue());
          return ps;
        },
        key);
    Map<String, Object> created = department(Objects.requireNonNull(key.getKey()).longValue());
    auditEntity("ORG_CHANGE", "DEPARTMENT", created.get("id"), Map.of("action", "CREATE", "name", name));
    return created;
  }

  public Map<String, Object> department(long id) {
    requireOrgPermission("ORG_VIEW");
    return one(
        "select d.id,d.code as \"deptCode\",d.name as \"deptName\",d.description,d.level,d.level_id"
            + " as \"levelId\",l.level_name as \"levelName\",d.parent_id as"
            + " \"parentId\",d.manager_user_id as \"managerId\",d.deputy_manager_user_id as"
            + " \"deputyManagerId\",d.sort_order as \"sortOrder\" from departments d left join"
            + " org_levels l on l.id=d.level_id where d.id=?",
        id);
  }

  @Transactional
  public Map<String, Object> updateDepartment(long id, Map<String, Object> request) {
    requireOrgPermission("ORG_EDIT");
    if (request == null)
      throw error("MSG-58", "Nội dung đơn vị là bắt buộc", HttpStatus.BAD_REQUEST);
    Map<String, Object> old = department(id);
    String name =
        Objects.toString(
            request.getOrDefault("deptName", request.getOrDefault("name", old.get("deptName"))));
    Long parent =
        request.containsKey("parentId")
            ? number(request.get("parentId"))
            : (old.get("parentId") instanceof Number n ? n.longValue() : null);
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
    Long levelId =
        jdbc.query(
            "select id from org_levels where level_order=?",
            rs -> rs.next() ? rs.getLong(1) : null,
            level);
    if (levelId == null)
      throw error("MSG-76", "Chưa cấu hình cấp tổ chức tương ứng", HttpStatus.UNPROCESSABLE_ENTITY);
    Object code =
        request.getOrDefault("deptCode", request.getOrDefault("code", old.get("deptCode")));
    jdbc.update(
        "update departments set"
            + " name=?,parent_id=?,code=?,level=?,level_id=?,description=?,manager_user_id=?,deputy_manager_user_id=?,sort_order=?"
            + " where id=?",
        name,
        parent,
        code,
        level,
        levelId,
        request.getOrDefault("description", old.get("description")),
        request.getOrDefault("managerId", old.get("managerId")),
        request.getOrDefault("deputyManagerId", old.get("deputyManagerId")),
        number(request.getOrDefault("sortOrder", old.get("sortOrder"))),
        id);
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
    Integer branchDepth =
        jdbc.queryForObject(
            "with recursive tree as (select id,level from departments where id=? union all select"
                + " d.id,d.level from departments d join tree t on d.parent_id=t.id) select"
                + " max(level)-min(level) from tree",
            Integer.class,
            id);
    if (level + (branchDepth == null ? 0 : branchDepth) > 5)
      throw error("MSG-76", "Nhánh đơn vị vượt quá 5 cấp", HttpStatus.UNPROCESSABLE_ENTITY);
    Long levelId =
        jdbc.query(
            "select id from org_levels where level_order=?",
            rs -> rs.next() ? rs.getLong(1) : null,
            level);
    if (levelId == null)
      throw error("MSG-76", "Chưa cấu hình cấp tổ chức tương ứng", HttpStatus.UNPROCESSABLE_ENTITY);
    jdbc.update("update departments set parent_id=? where id=?", parent, id);
    jdbc.update(
        "with recursive tree as (select id,0 as depth from departments where id=? union all select"
            + " d.id,t.depth+1 from departments d join tree t on d.parent_id=t.id) update"
            + " departments d set level=?+tree.depth,level_id=l.id from tree join org_levels l on"
            + " l.level_order=?+tree.depth where d.id=tree.id",
        id,
        level,
        level);
    Map<String, Object> moved = department(id);
    auditEntity("ORG_CHANGE", "DEPARTMENT", id, Map.of("action", "MOVE", "parentId", parent));
    return moved;
  }

  @Transactional
  public void deleteDepartment(long id) {
    requireOrgPermission("ORG_EDIT");
    department(id);
    Integer count =
        jdbc.queryForObject(
            "select (select count(*) from departments where parent_id=?)+(select count(*) from"
                + " users where department_id=? and status='ACTIVE')",
            Integer.class,
            id,
            id);
    if (count != null && count > 0)
      throw error(
          "MSG-77",
          "Không thể xóa đơn vị đang có nhân viên hoặc đơn vị con",
          HttpStatus.UNPROCESSABLE_ENTITY);
    jdbc.update("update users set department_id=null where department_id=? and status<>'ACTIVE'", id);
    jdbc.update("delete from departments where id=?", id);
    auditEntity("ORG_CHANGE", "DEPARTMENT", id, Map.of("action", "DELETE"));
  }

  private boolean isDescendant(long candidate, long ancestor) {
    Integer n =
        jdbc.queryForObject(
            "with recursive tree as (select id,parent_id from departments where id=? union all"
                + " select d.id,d.parent_id from departments d join tree t on d.parent_id=t.id)"
                + " select count(*) from tree where id=?",
            Integer.class,
            ancestor,
            candidate);
    return n != null && n > 0;
  }

  public List<Map<String, Object>> members(long id) {
    requireOrgPermission("ORG_VIEW");
    department(id);
    return jdbc.queryForList(
        "select id,username,full_name,email,status from users where department_id=? order by"
            + " full_name,id",
        id);
  }

  public List<Map<String, Object>> positions() {
    return jdbc.queryForList("select id,name,description from positions order by name,id");
  }

  public Map<String, Object> pagedPositionContract(int page, int size, Long departmentId) {
    if (page < 0 || size < 1 || size > 100)
      throw error("MSG-58", "Tham số phân trang không hợp lệ", HttpStatus.BAD_REQUEST);
    List<Long> ids = jdbc.query(
        "select p.id from positions p where (?::bigint is null or p.department_id=? or p.department_id is null) order by p.rank_level,p.name,p.id limit ? offset ?",
        (rs, row) -> rs.getLong(1), departmentId, departmentId, size, page * size);
    Long total = jdbc.queryForObject(
        "select count(*) from positions p where (?::bigint is null or p.department_id=? or p.department_id is null)",
        Long.class, departmentId, departmentId);
    List<Map<String, Object>> data = ids.stream().map(this::positionContract).toList();
    long count = total == null ? 0 : total;
    return Map.of("data", data, "meta", PageMeta.builder().page(page).size(size)
        .totalElements(count).totalPages((int) Math.ceil(count / (double) size))
        .sort("rankLevel,asc").build());
  }

  public Map<String, Object> positionContract(long id) { return positionContract(id, true); }

  private Map<String, Object> positionContract(long id, boolean required) {
    List<Map<String, Object>> rows = jdbc.queryForList(
        "select p.id,p.position_code as \"positionCode\",p.name as \"positionName\",p.rank_level as \"rankLevel\",p.department_id as \"departmentId\",d.name as \"departmentName\",p.description,(select count(*) from users u where u.position_id=p.id and u.status='ACTIVE') as \"holderCount\" from positions p left join departments d on d.id=p.department_id where p.id=?", id);
    if (rows.isEmpty()) {
      if (required) throw error("MSG-32", "Không tìm thấy chức danh", HttpStatus.NOT_FOUND);
      return Map.of();
    }
    Map<String, Object> row = new LinkedHashMap<>(rows.getFirst());
    Object deptId = row.remove("departmentId"), deptName = row.remove("departmentName");
    row.put("department", deptId == null ? null : Map.of("id", deptId, "deptName", deptName));
    Long positionId = ((Number) row.get("id")).longValue();
    row.put("defaultRoles", jdbc.queryForList(
        "select r.id,r.name as \"roleName\" from position_roles pr join roles r on r.id=pr.role_id where pr.position_id=? order by r.name,r.id", positionId));
    return row;
  }

  @Transactional
  public Map<String, Object> createPosition(Map<String, Object> req) {
    String code = required(req, "positionCode");
    String name = required(req, "positionName");
    int rank = Math.toIntExact(number(req.get("rankLevel")) == null ? 99L : number(req.get("rankLevel")));
    if (rank < 1 || rank > 99) throw error("MSG-58", "rankLevel phải từ 1 đến 99", HttpStatus.BAD_REQUEST);
    if (codeExists("positions", "position_code", code, null))
      throw duplicateCode("positionCode", "Mã chức danh đã được dùng: " + code);
    KeyHolder k = new GeneratedKeyHolder();
    jdbc.update(
        c -> {
          var p =
              c.prepareStatement(
                  "insert into positions(position_code,name,rank_level,department_id,description) values(?,?,?,?,?)",
                  new String[] {"id"});
          p.setString(1, code);
          p.setString(2, name);
          p.setInt(3, rank);
          p.setObject(4, number(req.get("departmentId")));
          p.setString(5, (String) req.get("description"));
          return p;
        },
        k);
    long id = Objects.requireNonNull(k.getKey()).longValue();
    replacePositionRoles(id, req.get("defaultRoleIds"));
    Map<String, Object> result = positionContract(id);
    result.put("rankWarning", null);
    auditEntity("ORG_CHANGE", "POSITION", id, Map.of("action", "CREATE", "code", code));
    return result;
  }

  public Map<String, Object> position(long id) {
    return one("select id,name,description from positions where id=?", id);
  }

  @Transactional
  public Map<String, Object> updatePosition(long id, Map<String, Object> req) {
    Map<String, Object> old = positionContract(id);
    int rank = Math.toIntExact(number(req.getOrDefault("rankLevel", old.get("rankLevel"))).longValue());
    if (rank < 1 || rank > 99) throw error("MSG-58", "rankLevel phải từ 1 đến 99", HttpStatus.BAD_REQUEST);
    Object department = req.containsKey("departmentId") ? number(req.get("departmentId")) :
        old.get("department") == null ? null : ((Map<?, ?>) old.get("department")).get("id");
    jdbc.update(
        "update positions set name=?,rank_level=?,department_id=?,description=? where id=?",
        Objects.toString(req.getOrDefault("positionName", old.get("positionName"))),
        rank,
        department,
        req.getOrDefault("description", old.get("description")),
        id);
    if (req.containsKey("defaultRoleIds")) replacePositionRoles(id, req.get("defaultRoleIds"));
    Map<String, Object> result = positionContract(id);
    result.put("rankWarning", null);
    auditEntity("ORG_CHANGE", "POSITION", id, Map.of("action", "UPDATE"));
    return result;
  }

  private void replacePositionRoles(long positionId, Object raw) {
    jdbc.update("delete from position_roles where position_id=?", positionId);
    if (!(raw instanceof Collection<?> values)) return;
    for (Object value : values) {
      Long roleId = number(value);
      if (roleId == null) throw error("MSG-58", "defaultRoleIds phải chứa id số", HttpStatus.BAD_REQUEST);
      role(roleId);
      jdbc.update("insert into position_roles(position_id,role_id) values(?,?) on conflict do nothing", positionId, roleId);
    }
    // Vai trò mặc định của chức danh đổi → quyền kế thừa của mọi người giữ chức danh đổi.
    for (Long holder : jdbc.queryForList("select id from users where position_id=?", Long.class, positionId))
      authServiceInternalClient.evictPermissionCache(holder);
  }

  @Transactional
  public void deletePosition(long id) {
    position(id);
    Integer count =
        jdbc.queryForObject(
            "select count(*) from users where position_id=? and status='ACTIVE'", Integer.class, id);
    if (count != null && count > 0)
      throw error("MSG-34", "Chức danh đang có người giữ", HttpStatus.CONFLICT);
    jdbc.update("update users set position_id=null where position_id=? and status<>'ACTIVE'", id);
    jdbc.update("delete from position_roles where position_id=?", id);
    jdbc.update("delete from positions where id=?", id);
    auditEntity("ORG_CHANGE", "POSITION", id, Map.of("action", "DELETE"));
  }

  public List<Map<String, Object>> roles() {
    return jdbc.queryForList(
        "select r.id,r.name,r.description,r.is_system,coalesce(array_agg(rp.permission_code)"
            + " filter(where rp.permission_code is not null),'{}') permissions from roles r left"
            + " join role_permissions rp on rp.role_id=r.id group by r.id order by r.name");
  }

  public Map<String, Object> pagedRoleContract(int page, int size, String sort) {
    if (page < 0 || size < 1 || size > 100)
      throw error("MSG-58", "Tham số phân trang không hợp lệ", HttpStatus.BAD_REQUEST);
    String order = "roleName".equals(sort) ? "r.name" : "r.created_at";
    List<Long> ids = jdbc.query("select r.id from roles r order by " + order + ",r.id limit ? offset ?",
        (rs, row) -> rs.getLong(1), size, page * size);
    Long total = jdbc.queryForObject("select count(*) from roles", Long.class);
    List<Map<String, Object>> data = ids.stream().map(this::roleContract).toList();
    long count = total == null ? 0 : total;
    return Map.of("data", data, "meta", PageMeta.builder().page(page).size(size)
        .totalElements(count).totalPages((int) Math.ceil(count / (double) size))
        .sort(("roleName".equals(sort) ? "roleName" : "createdAt") + ",asc").build());
  }

  public Map<String, Object> roleContract(long id) {
    List<Map<String, Object>> rows = jdbc.queryForList(
        "select r.id,r.role_code as \"roleCode\",r.name as \"roleName\",r.description,r.is_system as \"isSystem\",r.created_at as \"createdAt\",(select count(*) from role_permissions rp where rp.role_id=r.id) as \"permissionCount\",(select count(distinct h.user_id) from (select ur.user_id from user_roles ur join users u on u.id=ur.user_id and u.status='ACTIVE' where ur.role_id=r.id union select u.id from users u join position_roles pr on pr.position_id=u.position_id where pr.role_id=r.id and u.status='ACTIVE') h) as \"holderCount\",coalesce((select string_agg(rp.permission_code, ',' order by rp.permission_code) from role_permissions rp where rp.role_id=r.id),'') as \"permissionList\" from roles r where r.id=?", id);
    if (rows.isEmpty()) throw error("MSG-32", "Không tìm thấy vai trò", HttpStatus.NOT_FOUND);
    Map<String, Object> result = new LinkedHashMap<>(rows.getFirst());
    String permissions = Objects.toString(result.remove("permissionList"), "");
    result.put("permissionCodes", permissions.isBlank() ? List.of() : List.of(permissions.split(",")));
    return result;
  }

  public Map<String, Object> role(long id) {
    return one(
        "select r.id,r.name,r.description,r.is_system,coalesce(array_agg(rp.permission_code)"
            + " filter(where rp.permission_code is not null),'{}') permissions from roles r left"
            + " join role_permissions rp on rp.role_id=r.id where r.id=? group by r.id",
        id);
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
    if (codeExists("roles", "role_code", code, null))
      throw duplicateCode("roleCode", "Mã vai trò đã được dùng: " + code);
    KeyHolder k = new GeneratedKeyHolder();
    jdbc.update(
        c -> {
          var p =
              c.prepareStatement(
                  "insert into roles(role_code,name,description) values(?,?,?)",
                  new String[] {"id"});
          p.setString(1, code);
          p.setString(2, name);
          p.setString(3, (String) req.get("description"));
          return p;
        },
        k);
    long id = Objects.requireNonNull(k.getKey()).longValue();
    replacePermissions(id, req.containsKey("permissionCodes") ? req.get("permissionCodes") : req.get("permissions"));
    Map<String, Object> created = role(id);
    auditEntity("ROLE_CHANGE", "ROLE", id, Map.of("action", "CREATE", "code", code));
    return created;
  }

  @Transactional
  public Map<String, Object> updateRole(long id, Map<String, Object> req) {
    Map<String, Object> old = role(id);
    jdbc.update(
        "update roles set name=?,description=? where id=?",
        Objects.toString(req.getOrDefault("roleName", req.getOrDefault("name", old.get("name")))),
        req.getOrDefault("description", old.get("description")),
        id);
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
    Integer holders =
        jdbc.queryForObject(
            "select (select count(*) from user_roles ur join users u on u.id=ur.user_id"
                + " where ur.role_id=? and u.status='ACTIVE')"
                + "+(select count(*) from position_roles pr join users u on u.position_id=pr.position_id"
                + " where pr.role_id=? and u.status='ACTIVE')",
            Integer.class,
            id,
            id);
    if (holders != null && holders > 0)
      throw error("MSG-34", "Vai trò đang được gán cho nhân viên", HttpStatus.CONFLICT);
    jdbc.update(
        "delete from user_roles where role_id=? and user_id in (select id from users where status<>'ACTIVE')",
        id);
    jdbc.update("delete from position_roles where role_id=?", id);
    jdbc.update("delete from roles where id=?", id);
    auditEntity("ROLE_CHANGE", "ROLE", id, Map.of("action", "DELETE"));
  }

  /**
   * Một trang danh sách nhân viên theo hợp đồng EP-05-22: mỗi dòng mang `department`, `position` và `roles` dạng khối
   * lồng đúng kiểu `UserRow` của giao diện, không phải mã phẳng. Bộ lọc đơn vị gồm cả đơn vị con; bỏ trống `status`
   * nghĩa là chỉ lấy người đang hoạt động.
   */
  public Map<String, Object> pagedUsers(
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

    String statusArray = sqlArray(statusList);
    String departmentArray = sqlArray(departmentIds);
    String positionArray = sqlArray(positionIds);
    String roleArray = sqlArray(roleIds);
    String like = q == null || q.isBlank() ? null : "%" + q.trim() + "%";
    String cte =
        "with recursive dept_tree as (select id from departments where id = any(?::bigint[]) union"
            + " select child.id from departments child join dept_tree parent on child.parent_id = parent.id)";
    String fromWhere =
        " from users u left join departments d on d.id = u.department_id"
            + " left join positions p on p.id = u.position_id"
            + " where u.status = any(?::text[])"
            + " and (?::bigint[] is null or u.department_id in (select id from dept_tree))"
            + " and (?::bigint[] is null or u.position_id = any(?::bigint[]))"
            + " and (?::bigint[] is null or u.id in (select ur.user_id from user_roles ur where"
            + " ur.role_id = any(?::bigint[]) union select holder.id from users holder join position_roles pr"
            + " on pr.position_id = holder.position_id where pr.role_id = any(?::bigint[])))"
            + " and (?::text is null or lower(u.username) like lower(?)"
            + " or lower(u.full_name) like lower(?) or lower(coalesce(u.email,'')) like lower(?))";
    List<Object> args = new ArrayList<>();
    args.add(departmentArray);
    args.add(statusArray);
    args.add(departmentArray);
    args.add(positionArray);
    args.add(positionArray);
    args.add(roleArray);
    args.add(roleArray);
    args.add(roleArray);
    args.add(like);
    args.add(like);
    args.add(like);
    args.add(like);
    List<Map<String, Object>> rows =
        jdbc.queryForList(
            cte
                + " select u.id,u.username,u.full_name as \"fullName\",u.email,u.avatar_url as"
                + " \"avatarUrl\",u.status,u.locked_until as \"lockedUntil\",u.last_login_at as"
                + " \"lastLoginAt\",u.created_at as \"createdAt\",u.department_id as \"departmentId\","
                + "u.position_id as \"positionId\",d.name as \"deptName\",(d.manager_user_id = u.id) as"
                + " \"isManager\",p.name as \"positionName\",p.rank_level as \"positionRankLevel\""
                + fromWhere
                + " order by "
                + col
                + " "
                + direction
                + ",u.id "
                + direction
                + " limit ? offset ?",
            appendArgs(args, size, page * size));
    Long total =
        jdbc.queryForObject(
            cte + " select count(*)" + fromWhere, Long.class, args.toArray());

    Map<Long, List<Map<String, Object>>> rolesByUser = new HashMap<>();
    List<Long> ids =
        rows.stream().map(row -> ((Number) row.get("id")).longValue()).toList();
    if (!ids.isEmpty()) {
      String idArray = sqlArray(ids);
      jdbc.query(
          "select x.user_id as \"userId\",x.role_id as \"roleId\",x.role_name as \"roleName\" from (select"
              + " ur.user_id,r.id as role_id,r.name as role_name from user_roles ur join roles r on r.id = ur.role_id"
              + " where ur.user_id = any(?::bigint[]) union select u.id,r.id,r.name from users u join"
              + " position_roles pr on pr.position_id = u.position_id join roles r on r.id = pr.role_id where"
              + " u.id = any(?::bigint[])) x order by x.role_name,x.role_id",
          (RowCallbackHandler)
              rs ->
                  rolesByUser
                      .computeIfAbsent(rs.getLong("userId"), key -> new ArrayList<>())
                      .add(
                          Map.of(
                              "id", rs.getLong("roleId"),
                              "roleName", rs.getString("roleName"))),
          idArray,
          idArray);
    }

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
    return Map.of(
        "data",
        data,
        "meta",
        PageMeta.builder()
            .page(page)
            .size(size)
            .totalElements(total == null ? 0 : total)
            .totalPages((int) Math.ceil((total == null ? 0 : total) / (double) size))
            .sort(field + "," + direction)
            .build());
  }

  /** Nối thêm tham số vào bản sao danh sách tham số truy vấn. */
  private static Object[] appendArgs(List<Object> args, Object... extra) {
    List<Object> all = new ArrayList<>(args);
    all.addAll(Arrays.asList(extra));
    return all.toArray();
  }

  /** Dựng literal mảng PostgreSQL cho tham số `?::bigint[]` hoặc `?::text[]`; `null` khi danh sách rỗng. */
  private static String sqlArray(Collection<?> values) {
    if (values == null || values.isEmpty()) return null;
    return "{" + String.join(",", values.stream().map(String::valueOf).toList()) + "}";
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
    Map<String, Object> first =
        pagedUsers(0, 100, statuses, department, position, role, q, sort);
    int pages = ((PageMeta) first.get("meta")).getTotalPages();
    List<Map<String, Object>> result =
        new ArrayList<>((List<Map<String, Object>>) first.get("data"));
    if (pages > 200)
      throw error("MSG-58", "Xuất dữ liệu tối đa 20.000 nhân viên mỗi lần", HttpStatus.BAD_REQUEST);
    for (int p = 1; p < pages; p++)
      result.addAll(
          (List<Map<String, Object>>)
              pagedUsers(p, 100, statuses, department, position, role, q, sort).get("data"));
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
    List<Map<String, Object>> rows =
        jdbc.queryForList(
            "select u.id,u.username,u.full_name as \"fullName\",u.email,u.phone,u.gender,"
                + "u.birth_date as \"dob\",u.avatar_url as \"avatarUrl\",u.language,"
                + "u.department_id as \"departmentId\",u.position_id as \"positionId\",u.status,"
                + "u.must_change_password as \"mustChangePassword\",u.locked_until as \"lockedUntil\","
                + "u.last_login_at as \"lastLoginAt\",u.created_at as \"createdAt\","
                + "u.updated_at as \"updatedAt\",d.name as \"deptName\","
                + "p.name as \"positionName\",p.rank_level as \"positionRankLevel\""
                + " from users u left join departments d on d.id = u.department_id"
                + " left join positions p on p.id = u.position_id where u.id=?",
            id);
    if (rows.isEmpty()) throw error("MSG-32", "Không tìm thấy người dùng", HttpStatus.NOT_FOUND);
    Map<String, Object> row = rows.getFirst();
    Map<String, Object> result = new LinkedHashMap<>(row);
    // Hợp đồng EP-05-24: `dob` là chuỗi `yyyy-MM-dd` (java.sql.Date của JDBC tuần tự hoá thành ISO timestamp).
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
    return jdbc.queryForList(
        "select r.id,r.name as \"roleName\" from (select ur.role_id from user_roles ur where ur.user_id=?"
            + " union select pr.role_id from position_roles pr join users u on u.position_id = pr.position_id"
            + " where u.id=?) ids join roles r on r.id = ids.role_id order by r.id",
        userId,
        userId);
  }

  /** Quyền hiệu lực: hợp các tập quyền của mọi vai trò đang giữ, bỏ trùng. */
  private List<String> effectivePermissionsOf(long userId) {
    return jdbc.queryForList(
        "select distinct rp.permission_code from role_permissions rp where rp.role_id in ("
            + "select role_id from user_roles where user_id=? union "
            + "select pr.role_id from position_roles pr join users u on u.position_id = pr.position_id where u.id=?)"
            + " order by rp.permission_code",
        String.class,
        userId,
        userId);
  }

  /** Các đơn vị người này đang làm trưởng, kèm số nhân viên đang hoạt động trực thuộc. */
  private List<Map<String, Object>> managedDepartmentsOf(long userId) {
    return jdbc.queryForList(
        "select d.id,d.name as \"deptName\","
            + "(select count(*) from users m where m.department_id = d.id"
            + " and m.status not in ('INACTIVE','ANONYMIZED')) as \"memberCount\""
            + " from departments d where d.manager_user_id = ? order by d.id",
        userId);
  }

  /** Thống kê đơn từ của một người: đã gửi, đã xử lý, đang giữ chưa xong. */
  private Map<String, Object> ticketStatsOf(long userId) {
    Integer submitted =
        jdbc.queryForObject(
            "select count(*) from tickets where submitter_id=? and status <> 'DRAFT'", Integer.class, userId);
    Integer processed =
        jdbc.queryForObject(
            "select count(*) from ticket_steps where assignee_user_id=?"
                + " and status in ('DONE','COMPLETED','FORWARDED','SKIPPED')",
            Integer.class,
            userId);
    Integer pending =
        jdbc.queryForObject(
            "select count(*) from ticket_steps where assignee_user_id=?"
                + " and status in ('PENDING','IN_PROGRESS')",
            Integer.class,
            userId);
    return Map.of(
        "submitted", submitted == null ? 0 : submitted,
        "processed", processed == null ? 0 : processed,
        "pending", pending == null ? 0 : pending);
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
    if (existingUsers("lower(username)=lower(?)", username) > 0)
      throw error("MSG-61", "Tên đăng nhập đã được dùng: " + username, HttpStatus.BAD_REQUEST);
    if (existingUsers("lower(email)=lower(?)", email) > 0)
      throw error("MSG-61", "Thư điện tử đã được dùng: " + email, HttpStatus.BAD_REQUEST);
    String initial = UUID.randomUUID().toString() + "!A1";
    KeyHolder k = new GeneratedKeyHolder();
    jdbc.update(
        c -> {
          var p =
              c.prepareStatement(
                  "insert into"
                      + " users(username,password_hash,full_name,email,phone,gender,birth_date,language,"
                      + "department_id,position_id,manager_id,status,must_change_password)"
                      + " values(?,?,?,?,?,?,?,?,?,?,?,'ACTIVE',?)",
                  new String[] {"id"});
          p.setString(1, username);
          p.setString(2, passwordEncoder.encode(initial));
          p.setString(3, fullName);
          p.setString(4, email);
          p.setString(5, (String) req.get("phone"));
          p.setString(6, (String) req.get("gender"));
          Object dob = req.get("dob");
          p.setDate(7, dob == null || dob.toString().isBlank() ? null : java.sql.Date.valueOf(dob.toString()));
          p.setString(8, Objects.toString(req.getOrDefault("language", "vi"), "vi"));
          setLong(p, 9, number(req.get("departmentId")));
          setLong(p, 10, number(req.get("positionId")));
          setLong(p, 11, number(req.get("managerId")));
          p.setBoolean(12, Boolean.TRUE.equals(req.getOrDefault("mustChangePassword", true)));
          return p;
        },
        k);
    long id = Objects.requireNonNull(k.getKey()).longValue();
    boolean mailSent = enqueueAccountMail(id, username, fullName, email, initial);
    try {
      audit(currentActor(), "USER_CREATE", id, Map.of("username", username, "fullName", fullName, "mailSent", mailSent));
    } catch (Exception ignored) {
      // Nhật ký không được chặn việc tạo tài khoản
    }
    return Map.of("id", id, "username", username, "mailSent", mailSent);
  }

  private int existingUsers(String condition, Object value) {
    Integer n =
        jdbc.queryForObject(
            "select count(*) from users where " + condition + " and status<>'ANONYMIZED'",
            Integer.class,
            value);
    return n == null ? 0 : n;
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
          masterJdbc.queryForObject(
              "select display_name from public.tenants where code=?", String.class, tenantCode);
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
    jdbc.update(
        "update users set"
            + " full_name=?,email=?,phone=?,gender=?,birth_date=?::date,department_id=?,position_id=?,manager_id=?,"
            + "language=?,must_change_password=?,updated_at=now()"
            + " where id=?",
        req.getOrDefault("fullName", old.get("fullName")),
        req.getOrDefault("email", old.get("email")),
        req.getOrDefault("phone", old.get("phone")),
        req.getOrDefault("gender", old.get("gender")),
        dob == null || dob.toString().isBlank() ? null : dob.toString(),
        req.getOrDefault("departmentId", old.get("departmentId")),
        req.getOrDefault("positionId", old.get("positionId")),
        req.getOrDefault("managerId", old.get("managerId")),
        req.getOrDefault("language", old.get("language")),
        req.containsKey("mustChangePassword") ? req.get("mustChangePassword") : old.get("mustChangePassword"),
        id);
    // Đổi chức danh làm thay đổi quyền kế thừa → buộc làm mới bộ đệm quyền.
    Object newPositionId = req.containsKey("positionId") ? req.get("positionId") : oldPositionId;
    if (!java.util.Objects.equals(Objects.toString(newPositionId, null), Objects.toString(oldPositionId, null)))
      authServiceInternalClient.evictPermissionCache(id);
    return user(id);
  }

  @Transactional
  public Map<String, Object> changeUserStatus(long id, String status) {
    user(id);
    if (!Set.of("ACTIVE", "LOCKED", "ANONYMIZED").contains(status))
      throw error("MSG-58", "Trạng thái không hợp lệ", HttpStatus.BAD_REQUEST);
    if ("ANONYMIZED".equals(status)) {
      cancelUserDelegations(id);
      jdbc.update(
          "update users set username=?,full_name='Người dùng đã ẩn"
              + " danh',email=null,phone=null,gender=null,birth_date=null,avatar_url=null,status='ANONYMIZED',updated_at=now()"
              + " where id=?",
          "anon-" + id,
          id);
    } else
      jdbc.update(
          "update users set status=?,failed_login_attempts=0,locked_until=null,updated_at=now()"
              + " where id=?",
          status,
          id);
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
    jdbc.update(
        "update users set"
            + " password_hash=?,must_change_password=?,failed_login_attempts=0,locked_until=null,updated_at=now()"
            + " where id=?",
        passwordEncoder.encode(initial),
        mustChange,
        id);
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
        jdbc.update("delete from user_roles where user_id=?", userId);
      for (Object role : roleIds) {
        if (!(role instanceof Number)) continue;
        long roleId = ((Number) role).longValue();
        role(roleId);
        jdbc.update(
            "insert into user_roles(user_id,role_id) values(?,?) on conflict do nothing",
            userId,
            roleId);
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
    return jdbc.queryForList(
        "select id,username,full_name as \"fullName\",status,updated_at as \"updatedAt\" from users"
            + " where status='ANONYMIZED' order by updated_at desc,id desc");
  }

  @Transactional
  public Map<String, Object> assignRole(long userId, long roleId) {
    requireOrgPermission("ROLE_EDIT");
    user(userId);
    role(roleId);
    jdbc.update(
        "insert into user_roles(user_id,role_id) values(?,?) on conflict do nothing",
        userId,
        roleId);
    evictUsersAfterCommit(List.of(userId));
    auditEntity("ROLE_CHANGE", "USER", userId, Map.of("action", "GRANT", "roleId", roleId));
    return Map.of("userId", userId, "roleId", roleId);
  }

  @Transactional
  public void removeRole(long userId, long roleId) {
    requireOrgPermission("ROLE_EDIT");
    user(userId);
    jdbc.update("delete from user_roles where user_id=? and role_id=?", userId, roleId);
    evictUsersAfterCommit(List.of(userId));
    auditEntity("ROLE_CHANGE", "USER", userId, Map.of("action", "REVOKE", "roleId", roleId));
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
    jdbc.update("delete from role_permissions where role_id=?", roleId);
    for (String value : values)
      jdbc.update("insert into role_permissions(role_id,permission_code) values(?,?)", roleId, value);
    auditEntity("PERMISSION_CHANGE", "ROLE", roleId, Map.of("permissionCodes", values));
    evictRoleHoldersAfterCommit(roleId);
  }

  /** Xoá bộ đệm quyền của mọi người giữ vai trò — trực tiếp hoặc qua chức danh — sau khi giao dịch đã ghi. */
  private void evictRoleHoldersAfterCommit(long roleId) {
    Set<Long> holders = new LinkedHashSet<>();
    holders.addAll(
        jdbc.queryForList("select user_id from user_roles where role_id=?", Long.class, roleId));
    holders.addAll(
        jdbc.queryForList(
            "select u.id from users u join position_roles pr on pr.position_id=u.position_id"
                + " where pr.role_id=?",
            Long.class,
            roleId));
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

  private Map<String, Object> one(String sql, Object id) {
    List<Map<String, Object>> rows = jdbc.queryForList(sql, id);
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

  private void setLong(java.sql.PreparedStatement p, int index, Long value)
      throws java.sql.SQLException {
    if (value == null) p.setNull(index, java.sql.Types.BIGINT);
    else p.setLong(index, value);
  }

  private void lockDepartmentCode(String code) {
    // Serialize the check-and-insert for one code across app replicas in this tenant database.
    jdbc.query(
        "select pg_advisory_xact_lock(hashtext('sflow.department-code'), hashtext(lower(?)))",
        (org.springframework.jdbc.core.ResultSetExtractor<Void>) rs -> {
          if (rs.next()) return null;
          return null;
        },
        code);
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

  private boolean codeExists(String table, String column, String code, Long excludeId) {
    Integer n = jdbc.queryForObject(
        "select count(*) from " + table + " where lower(" + column + ")=lower(?)"
            + (excludeId == null ? "" : " and id<>?"),
        Integer.class, excludeId == null ? new Object[] {code} : new Object[] {code, excludeId});
    return n != null && n > 0;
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
      evictRagRuntime(jdbc.queryForObject("select code from public.tenants where id=?", String.class, tenantId));
    } catch (RuntimeException ignored) {
      // Tenant vừa bị xoá hoặc chưa có — không có đệm để xoá.
    }
  }

  /** Xoá đệm thông số chạy của mọi doanh nghiệp đang dùng gói (RBE-05). */
  private void evictRagRuntimeForPackage(long packageId) {
    for (String code :
        jdbc.queryForList("select code from public.tenants where package_id=?", String.class, packageId))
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
