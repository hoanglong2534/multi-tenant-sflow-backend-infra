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

public interface OrganizationService {

  public Map<String, Object> internalAccessProfile(long userId);

  public List<Map<String, Object>> internalAiEnabledTenants();

  public Map<String, Object> internalTenantRuntime(String tenantCode);

  public Map<String, Object> reserveAiCall(String tenantCode);

  public Map<String, Object> releaseAiCall(String tenantCode, String requestedMonth);

  public Map<String, Object> updateKnowledgeChunkUsage(String tenantCode, long count);

  public Map<String, Object> tenantAiUsage(String tenantCode, String requestedMonth);

  public Map<String, Object> internalDirectory(List<Long> departmentIds, List<Long> roleIds, List<Long> userIds);

  public Map<String, Object> internalLlmKey(String tenantCode);

  public Map<String, Object> updateInternalLlmKey(String tenantCode, String encryptedKey);

  public void deleteInternalLlmKey(String tenantCode);

  public Map<String, Object> createInternalAuditLog(String tenantCode, Map<String, Object> body);

  public List<Map<String, Object>> publicPackages();

  public Map<String, Object> submitContactRequest(Map<String, Object> request, String ipAddress);

  public PageResult<Map<String, Object>> contactRequests(int page, int size, Map<String, String> filters);

  public Map<String, Object> contactRequest(long id);

  public Map<String, Object> updateContactRequest(long id, Map<String, Object> request);

  public PageResult<Map<String, Object>> servicePackages( long actor, int page, int size, Map<String, String> filters);

  public Map<String, Object> servicePackage(long actor, long id);

  public Map<String, Object> packageLimitImpact(long actor, long id, Map<String, Object> proposed);

  public PageResult<Map<String, Object>> tenants(long actor, int page, int size, Map<String, String> filters);

  public Map<String, Object> tenantCodeAvailability(long actor, String code);

  public Map<String, Object> tenantDetail(long actor, long id);

  public Map<String, Object> tenantDetailApi(long actor, long id);

  public Map<String, Object> tenantDetailPageApi(long actor, long id);

  public Map<String, Object> updateTenant(long actor, long id, Map<String, Object> body);

  public Map<String, Object> tenantProvisioning(long actor, long id);

  public Map<String, Object> setTenantStatus( long actor, long id, String targetStatus, String reason, String confirmCode);

  public Map<String, Object> tenantConnectionTest(long actor, long id);

  public Map<String, Object> tenantUsage(long actor, long id);

  public Map<String, Object> tenantUsageApi(long actor, long id, String requestedMonth);

  public PageResult<Map<String, Object>> tenantSubscriptions(long actor, long id, int page, int size);

  public Map<String, Object> createSubscription( long actor, long tenantId, Map<String, Object> body);

  public Map<String, Object> packageFit(long actor, long tenantId, long packageId);

  public Map<String, Object> packageSuggestion(long actor, long tenantId);

  public PageResult<Map<String, Object>> invoices(long actor, int page, int size, Map<String, String> filters);

  public Map<String, Object> createInvoice(long actor, Map<String, Object> body);

  public Map<String, Object> resendInvoiceMail(long actor, long id);

  public Map<String, Object> invoice(long actor, long id);

  public Map<String, Object> invoiceStatus(long actor, long id, String status);

  public Map<String, Object> markInvoicePaid(long actor, long id, String note);

  public Map<String, Object> deleteTenantData(long actor, long id, Map<String, Object> request);

  public Map<String, Object> backup(long actor, long tenantId);

  public byte[] backupFile(long actor, long backupId);

  public Map<String, Object> inspectRestore(long actor, long tenantId, MultipartFile file);

  public Map<String, Object> restoreUpload( long actor, long tenantId, String uploadId, String confirmCode, boolean acknowledged);

  public Map<String, Object> restoreBackup( long actor, long tenantId, long backupId, String confirmCode, boolean acknowledged);

  public PageResult<Map<String, Object>> usages(long actor, int page, int size, Map<String, String> filters);

  public Map<String, Object> schemaVersions(long actor);

  public Map<String, Object> startSchemaUpgrade(long actor, Object rawIds);

  public PageResult<Map<String, Object>> schemaUpgradeResults(long actor, int page, int size, Map<String, String> filters);

  public PageResult<Map<String, Object>> backups(long actor, long tenantId, int page, int size);

  public List<Map<String, Object>> platformNotifications(long actor, int days);

  public Map<String, Object> tenantBillingSubscriptions(long actor, int page, int size);

  public Map<String, Object> tenantBillingInvoices(long actor, int page, int size, String status);

  public Map<String, Object> billingInvoice(long actor, String number);

  public String paymentLink(long actor, long invoiceId);

  public Map<String, Object> createPaymentUrl(String number, Map<String, Object> request);

  public Map<String, Object> publicInvoice(String number);

  public Map<String, Object> verifyPublicPayment(String number, String exp, String signature);

  public Map<String, Object> processPaymentIpn(Map<String, String> params);

  public void activateDueSubscriptions();

  public Map<String, Object> paymentReturn(Map<String, String> params);

  public byte[] importTemplate(long actor);

  public Map<String, Object> importPreview(long actor, Map<String, Object> body);

  public Map<String, Object> importUsers(long actor, Map<String, Object> body);

  public Map<String, Object> importPreviewFile(long actor, MultipartFile file);

  public Map<String, Object> importUsersFile(long actor, MultipartFile file);

  public Map<String, Object> reportsDashboard(long actor);

  public Map<String, Object> reportsDashboard(long actor, String from, String to);

  public Map<String, Object> revenueReport(long actor);

  public Map<String, Object> revenueReport(long actor, String from, String to, String month);

  public PageResult<Map<String, Object>> platformAuditLogs( long actor, int page, int size, org.springframework.util.MultiValueMap<String, String> filters);

  public Map<String, Object> restoreInspect(long actor, long tenantId);

  public byte[] platformAuditLogsExport( long actor, org.springframework.util.MultiValueMap<String, String> filters);

  public byte[] tenantAuditLogsExport(long actor, org.springframework.util.MultiValueMap<String, String> filters);

  public byte[] invoiceExport(long actor, Map<String, String> filters);

  public byte[] usageExport(long actor, Map<String, String> filters);

  public byte[] revenueExport(long actor);

  public byte[] revenueExport(long actor, String from, String to, String month);

  public Map<String, Object> createTenant(long actor, Map<String, Object> body);

  public void cleanupExpiredTenantDatabases();

  public void recoverStaleProvisioningSteps();

  public Map<String, Object> resendTenantCredentials(long actor, long tenantId);

  public Map<String, Object> retryTenantProvision(long actor, long tenantId);

  public Map<String, Object> resetTenantProvision(long actor, long tenantId, String confirmCode);

  public Map<String, Object> createServicePackage(long actor, Map<String, Object> body);

  public Map<String, Object> updateServicePackage(long actor, long id, Map<String, Object> body);

  public Map<String, Object> setServicePackageStatus(long actor, long id, boolean active);

  public void deleteServicePackage(long actor, long id);

  public PageResult<Map<String, Object>> auditLogs( long actor, int page, int size, org.springframework.util.MultiValueMap<String, String> filters);

  public void requirePermission(long actor, String code);

  public Map<String, Object> branding(long actor);

  public Map<String, Object> updateBranding(long actor, Map<String, Object> req);

  public Map<String, Object> resetBranding(long actor);

  public Map<String, Object> uploadBrandingLogo(long actor, MultipartFile file);

  public void softDeleteUser(long id, long actor);

  public Map<String, Object> anonymizeUser(long id, long actor, String confirmName, String reason);

  public Map<String, Object> personalData(long id, long actor);

  public PageResult<Map<String, Object>> platformAdmins( long actor, int page, int size, String status, String q);

  public Map<String, Object> createPlatformAdmin(long actor, Map<String, Object> req);

  public Map<String, Object> setPlatformAdminStatus(long actor, long id, String status);

  public Map<String, Object> unlockPlatformAdmin(long actor, long id);

  public Map<String, Object> resetPlatformAdminPassword(long actor, long id);

  public List<Map<String, Object>> orgLevels();

  public Map<String, Object> createOrgLevel(Map<String, Object> req);

  public Map<String, Object> updateOrgLevel(long id, Map<String, Object> req);

  public List<Map<String, Object>> reorderOrgLevels(List<Long> ids);

  public void deleteOrgLevel(long id);

  public Map<String, Object> orgLevel(long id);

  public List<Map<String, Object>> departmentTree();

  public PageResult<Map<String, Object>> pagedDepartments( int page, int size, Long levelId, Long parentId, String q, String sort);

  public Map<String, Object> createDepartment(Map<String, Object> request);

  public Map<String, Object> department(long id);

  public Map<String, Object> updateDepartment(long id, Map<String, Object> request);

  public Map<String, Object> moveDepartment(long id, Map<String, Object> request);

  public void deleteDepartment(long id);

  public List<Map<String, Object>> members(long id);

  public List<Map<String, Object>> positions();

  public PageResult<Map<String, Object>> pagedPositionContract(int page, int size, Long departmentId);

  public Map<String, Object> positionContract(long id);

  public Map<String, Object> createPosition(Map<String, Object> req);

  public Map<String, Object> position(long id);

  public Map<String, Object> updatePosition(long id, Map<String, Object> req);

  public void deletePosition(long id);

  public List<Map<String, Object>> roles();

  public PageResult<Map<String, Object>> pagedRoleContract(int page, int size, String sort);

  public Map<String, Object> roleContract(long id);

  public Map<String, Object> role(long id);

  public List<String> permissionCodes();

  public List<Map<String, Object>> permissionGroups();

  public Map<String, Object> createRole(Map<String, Object> req);

  public Map<String, Object> updateRole(long id, Map<String, Object> req);

  public void deleteRole(long id);

  public PageResult<Map<String, Object>> pagedUsers( int page, int size, List<String> statuses, List<Long> departmentIds, List<Long> positionIds, List<Long> roleIds, String q, String sort);

  public List<Map<String, Object>> usersForExport(long actor, Map<String, String> filters);

  public byte[] usersExportXlsx(long actor, Map<String, String> filters);

  public Map<String, Object> user(long id);

  public Map<String, Object> createUser(Map<String, Object> req);

  public Map<String, Object> updateUser(long id, Map<String, Object> req);

  public Map<String, Object> changeUserStatus(long id, String status);

  public Map<String, Object> resetUserPassword(long id, Map<String, Object> req);

  public Map<String, Object> assignRolesBulk(Map<String, Object> req);

  public List<Map<String, Object>> anonymizedUsers();

  public Map<String, Object> assignRole(long userId, long roleId);

  public void removeRole(long userId, long roleId);
}
