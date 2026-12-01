package com.doan.sflow.org.repository;

/** Câu HQL thay thế MasterQueryText (SQL thuần) cho OrganizationService. */
public final class MasterJpaQueryText {

  private MasterJpaQueryText() {}

  /**
   * `features_json` là VARCHAR trong CSDL master: PG chỉ render json_value sang
   * jsonb_path_query_first khi expression có kiểu JSON, nên phải cast rõ ràng (H2 tự coerces nên
   * test H2 không bắt được lỗi này). Áp dụng cho mọi chỗ đọc khoá `ai` của gói dịch vụ.
   */
  public static final String Q_293 =
      "select t.code as tenantCode from Tenant t join ServicePackage p on p.id=coalesce((select s.packageId from TenantSubscription s where s.tenantId=t.id and s.status in ('ACTIVE','PENDING') and s.startDate<=current_date and (s.endDate is null or s.endDate>=current_date) order by s.startDate desc,s.id desc limit 1),t.packageId)"
          + " where t.status='ACTIVE'"
          + " and (coalesce((select s.startDate from TenantSubscription s where s.tenantId=t.id and s.status in ('ACTIVE','PENDING') and s.startDate<=current_date and (s.endDate is null or s.endDate>=current_date) order by s.startDate desc,s.id desc limit 1),t.effectiveDate) is null or coalesce((select s.startDate from TenantSubscription s where s.tenantId=t.id and s.status in ('ACTIVE','PENDING') and s.startDate<=current_date and (s.endDate is null or s.endDate>=current_date) order by s.startDate desc,s.id desc limit 1),t.effectiveDate)<=current_date)"
          + " and (coalesce((select s.endDate from TenantSubscription s where s.tenantId=t.id and s.status in ('ACTIVE','PENDING') and s.startDate<=current_date and (s.endDate is null or s.endDate>=current_date) order by s.startDate desc,s.id desc limit 1),t.expireDate) is null or coalesce((select s.endDate from TenantSubscription s where s.tenantId=t.id and s.status in ('ACTIVE','PENDING') and s.startDate<=current_date and (s.endDate is null or s.endDate>=current_date) order by s.startDate desc,s.id desc limit 1),t.expireDate)>=current_date)"
          + " and coalesce(json_value(cast(p.featuresJson as Json), '$.ai' returning boolean), false)"
          + " order by t.code";

  public static final String Q_297 =
      "select t.id as id,t.code as tenantCode,t.displayName as tenantName,"
          + " t.status as status,coalesce((select s.startDate from TenantSubscription s where s.tenantId=t.id and s.status in ('ACTIVE','PENDING') and s.startDate<=current_date and (s.endDate is null or s.endDate>=current_date) order by s.startDate desc,s.id desc limit 1),t.effectiveDate) as effectiveDate,"
          + " coalesce((select s.endDate from TenantSubscription s where s.tenantId=t.id and s.status in ('ACTIVE','PENDING') and s.startDate<=current_date and (s.endDate is null or s.endDate>=current_date) order by s.startDate desc,s.id desc limit 1),t.expireDate) as expireDate,t.dbHost as host,t.dbPort as port,"
          + " t.dbName as dbName,t.dbUser as dbUser,t.dbPasswordEncrypted as dbPasswordEncrypted,"
          + " p.packageCode as packageCode,p.packageName as packageName,"
          + " coalesce(json_value(cast(p.featuresJson as Json), '$.ai' returning boolean), false) as aiEnabled,"
          + " p.maxAiCallsPerMonth as maxAiCallsPerMonth,p.maxKnowledgeChunks as maxKnowledgeChunks,"
          + " p.storageLimitGb as storageLimitGb from Tenant t join ServicePackage p on p.id=coalesce((select s.packageId from TenantSubscription s where s.tenantId=t.id and s.status in ('ACTIVE','PENDING') and s.startDate<=current_date and (s.endDate is null or s.endDate>=current_date) order by s.startDate desc,s.id desc limit 1),t.packageId)"
          + " where t.code=?1";

  public static final String Q_303 = "update Tenant t set t.status='EXPIRED',t.updatedAt=offset datetime where t.id=?1 and t.status='ACTIVE'";

  public static final String Q_326 = "select coalesce((select p.maxAiCallsPerMonth from TenantSubscription s "
          + "join ServicePackage p on p.id=s.packageId where s.tenantId=t.id and s.status in ('ACTIVE','PENDING') "
          + "and s.startDate<=current_date and (s.endDate is null or s.endDate>=current_date) "
          + "order by s.startDate desc,s.id desc limit 1),"
          + "(select p.maxAiCallsPerMonth from ServicePackage p where p.id=t.packageId)) "
          + "from Tenant t where t.id=?1";

  /** Bảo đảm có dòng usage tháng; tương đương insert ... on conflict do nothing. */
  public static final String Q_327 =
      "insert into TenantUsage (tenantId,usageMonth) values (?1,?2) on conflict do nothing";

  public static final String Q_342 =
      "insert into TenantUsage (tenantId,usageMonth) values (?1,?2) on conflict do nothing";

  /** Upsert số knowledge chunk; giữ nguyên ai_call_count của dòng đã có (như excluded cũ). */
  public static final String Q_352 =
      "insert into TenantUsage (tenantId,usageMonth,knowledgeChunkCount) values (?1,?2,?3)"
          + " on conflict (tenantId,usageMonth) do update set knowledgeChunkCount=?3,updatedAt=offset datetime";

  /** Bước cấp phát mặc định PENDING; tương đương insert ... on conflict do nothing. */
  public static final String Q_1071 =
      "insert into TenantProvisioningStep (tenantId,stepNo,stepName,state)"
          + " values (?1,?2,?3,'PENDING') on conflict do nothing";

  public static final String Q_367 = "select u.aiCallCount as aiCallCount, "
          + "u.knowledgeChunkCount as knowledgeChunkCount from TenantUsage u where u.tenantId=?1 and u.usageMonth=?2";

  public static final String Q_368 = "select t.id from Tenant t where t.code=?1";

  public static final String Q_504 = "select p.id as id,p.packageCode as package_code,p.packageName as package_name,"
          + "p.description as description,p.maxUsers as max_users,p.maxDepartments as max_departments,"
          + "p.storageLimitGb as storage_limit_gb,p.maxFormTemplates as max_form_templates,"
          + "p.maxTicketsPerMonth as max_tickets_per_month,"
          + "p.maxAiCallsPerMonth as max_ai_calls_per_month,p.maxKnowledgeChunks as max_knowledge_chunks,"
          + "p.featuresJson as features_json,p.cpuLimitCores as cpu_limit_cores,"
          + "p.cpuLimitMillicores as cpu_limit_millicores,p.ramLimitMb as ram_limit_mb,"
          + "p.price as price,p.durationMonths as duration_months,p.active as is_active,"
          + "p.createdAt as created_at,p.updatedAt as updated_at "
          + "from ServicePackage p where p.active=true order by p.price asc,p.id asc";

  public static final String Q_553 = "select exists(select 1 from ServicePackage p where p.id=?1 and p.active=true)";

  public static final String Q_563 = "select count(cr) from ContactRequest cr where cr.ipAddress=?1 and cr.createdAt>offset datetime - 10 minute";

  public static final String Q_595 = "select cr.id as id,cr.companyName as company_name,cr.contactName as contact_name,"
          + "cr.email as email,cr.phone as phone,cr.packageId as package_id,"
          + "cr.expectedUsers as expected_users,cr.message as message,cr.status as status,"
          + "cr.note as note,cr.tenantId as tenant_id,cr.ipAddress as ip_address,"
          + "cr.createdAt as created_at,cr.updatedAt as updated_at,"
          + "p.packageName as package_name,t.code as tenant_code,t.displayName as tenant_name "
          + "from ContactRequest cr left join ServicePackage p on p.id=cr.packageId "
          + "left join Tenant t on t.id=cr.tenantId where cr.id=?1";

  public static final String Q_598 = "update ContactRequest cr set cr.status=?1,cr.note=?2,cr.tenantId=?3,cr.updatedAt=offset datetime where cr.id=?4";

  public static final String Q_655 = "select exists(select 1 from SystemAdmin a where a.id=?1 and a.status='ACTIVE')";

  public static final String Q_752 = "select t.id as id,t.code as code,t.displayName as display_name from Tenant t where "
          + "coalesce((select s.packageId from TenantSubscription s "
          + "where s.tenantId=t.id and s.status in ('ACTIVE','PENDING') "
          + "and s.startDate<=current_date and (s.endDate is null or s.endDate>=current_date) "
          + "order by s.startDate desc,s.id desc limit 1),t.packageId)=?1";

  public static final String Q_863 = "select exists(select 1 from Tenant t where t.code=?1 and t.status<>'PROVISION_FAILED')";

  public static final String Q_920 =
      "select t.id as id,t.code as code,t.displayName as display_name,t.packageId as package_id,t.brandingDisplayName as branding_display_name,t.logoUrl as logo_url,t.primaryColor as primary_color,t.defaultLanguage as default_language,t.status as status,t.expireDate as expire_date,t.effectiveDate as effective_date,t.taxCode as tax_code,t.adminEmail as admin_email,t.adminFullName as admin_full_name,t.adminUsername as admin_username,t.phone as phone,t.address as address,t.dbHost as db_host,t.dbPort as db_port,t.dbName as db_name,t.dbUser as db_user,t.dbPasswordEncrypted as db_password_encrypted,t.provisioningError as provisioning_error,t.schemaVersion as schema_version,t.terminatedAt as terminated_at,t.createdAt as created_at,t.updatedAt as updated_at,coalesce((select s.packageId from TenantSubscription s where s.tenantId=t.id and s.status in ('ACTIVE','PENDING') and s.startDate<=current_date and (s.endDate is null or s.endDate>=current_date) order by s.startDate desc,s.id desc limit 1),t.packageId) as effective_package_id,"
          + " coalesce((select s.startDate from TenantSubscription s where s.tenantId=t.id and s.status in ('ACTIVE','PENDING') and s.startDate<=current_date and (s.endDate is null or s.endDate>=current_date) order by s.startDate desc,s.id desc limit 1),t.effectiveDate) as start_date,"
          + " coalesce((select s.endDate from TenantSubscription s where s.tenantId=t.id and s.status in ('ACTIVE','PENDING') and s.startDate<=current_date and (s.endDate is null or s.endDate>=current_date) order by s.startDate desc,s.id desc limit 1),t.expireDate) as end_date,"
          + " p.packageCode as package_code,p.packageName as package_name,p.maxUsers as max_users"
          + " from Tenant t left join ServicePackage p on p.id=coalesce((select s.packageId from TenantSubscription s where s.tenantId=t.id and s.status in ('ACTIVE','PENDING') and s.startDate<=current_date and (s.endDate is null or s.endDate>=current_date) order by s.startDate desc,s.id desc limit 1),t.packageId)"
          + " where t.id=?1";

  public static final String Q_959 = "select t.dbHost as db_host,t.dbPort as db_port,t.dbName as db_name,t.dbUser as db_user "
          + "from Tenant t where t.code=?1";

  public static final String Q_1021 = "select i.id as id,i.invoiceNumber as invoice_number,i.amount as amount,i.dueDate as due_date,"
          + "i.paidAt as paid_at,i.status as status,i.createdAt as created_at,"
          + "i.subscriptionId as subscription_id,s.startDate as start_date,s.endDate as end_date,"
          + "p.packageName as package_name from Invoice i "
          + "left join TenantSubscription s on s.id=i.subscriptionId "
          + "left join ServicePackage p on p.id=s.packageId "
          + "where i.tenantId=?1 order by i.createdAt desc,i.id desc limit 5";

  public static final String Q_1031 = "select exists(select 1 from Tenant t where t.code=?1 "
          + "and t.status in ('ACTIVE','PROVISIONING','SUSPENDED','EXPIRED') "
          + "and t.dbName is not null and t.dbUser is not null and t.dbPasswordEncrypted is not null)";

  public static final String Q_1038 = "update Tenant t set t.displayName=coalesce(?1,t.displayName),t.taxCode=?2,"
          + "t.adminEmail=?3,t.phone=?4,t.address=?5,"
          + "t.defaultLanguage=coalesce(?6,t.defaultLanguage),t.updatedAt=offset datetime "
          + "where t.id=?7";

  public static final String Q_1107 = "update Tenant t set t.status=?1,"
          + "t.terminatedAt=case when ?2='DELETED' then offset datetime else t.terminatedAt end,"
          + "t.updatedAt=offset datetime where t.id=?3";

  public static final String Q_1124 = "select p.stepNo as no,p.stepName as name,p.state as state,p.durationMs as durationMs "
          + "from TenantProvisioningStep p where p.tenantId=?1 order by p.stepNo";

  public static final String Q_1126 = "select m.status as status,m.attempts as attempts,m.lastError as lastError,m.sentAt as sentAt "
          + "from MailOutbox m where m.tenantId=?1 order by m.id desc limit 1";

  public static final String Q_1147 = "select p.stepNo as no,p.stepName as name,p.state as state,p.durationMs as durationMs "
          + "from TenantProvisioningStep p where p.tenantId=?1 order by p.stepNo";

  public static final String Q_1304 = "select u.aiCallCount as ai_call_count,u.knowledgeChunkCount as knowledge_chunk_count "
          + "from TenantUsage u where u.tenantId=?1 and u.usageMonth=?2";

  public static final String Q_1315 = "select count(s) from TenantSubscription s where s.tenantId=?1";

  public static final String Q_1371 = "update TenantSubscription s set s.status='EXPIRED' "
          + "where s.tenantId=?1 and s.id<>?2 and s.status='ACTIVE'";

  public static final String Q_1373 = "update Tenant t set t.packageId=?1,t.updatedAt=offset datetime where t.id=?2";

  public static final String Q_1401 = "select s.id as id,s.tenantId as tenant_id,s.packageId as package_id,"
          + "s.startDate as start_date,s.endDate as end_date,s.price as price,"
          + "s.status as status,s.note as note,s.createdAt as created_at,s.updatedAt as updated_at,"
          + "p.packageName as package_name,i.id as invoice_id,"
          + "i.invoiceNumber as invoice_number,i.status as invoice_status "
          + "from TenantSubscription s join ServicePackage p on p.id=s.packageId "
          + "left join Invoice i on i.subscriptionId=s.id where s.id=?1";

  public static final String Q_1538 = "select p.id as id,p.packageCode as package_code,p.packageName as package_name,"
          + "p.description as description,p.maxUsers as max_users,p.maxDepartments as max_departments,"
          + "p.storageLimitGb as storage_limit_gb,p.maxFormTemplates as max_form_templates,"
          + "p.maxTicketsPerMonth as max_tickets_per_month,"
          + "p.maxAiCallsPerMonth as max_ai_calls_per_month,p.maxKnowledgeChunks as max_knowledge_chunks,"
          + "p.featuresJson as features_json,p.cpuLimitCores as cpu_limit_cores,"
          + "p.cpuLimitMillicores as cpu_limit_millicores,p.ramLimitMb as ram_limit_mb,"
          + "p.price as price,p.durationMonths as duration_months,p.active as is_active,"
          + "p.createdAt as created_at,p.updatedAt as updated_at "
          + "from ServicePackage p where p.active=true order by p.price asc";

  public static final String Q_1569 = "select s.id as id,s.tenantId as tenant_id,s.packageId as package_id,"
          + "s.startDate as start_date,s.endDate as end_date,s.price as price,s.status as status,"
          + "s.note as note,s.createdAt as created_at,s.updatedAt as updated_at "
          + "from TenantSubscription s where s.id=?1";

  public static final String Q_1597 = "select t.code as code,t.displayName as display_name,t.adminEmail as admin_email "
          + "from Tenant t where t.id=?1";

  public static final String Q_1669 = "update Invoice i set i.status=?1,"
          + "i.paidAt=case when ?2='PAID' then offset datetime else i.paidAt end,"
          + "i.updatedAt=offset datetime where i.id=?3 and (i.status in ('PENDING','FAILED')"
          // BE-116: huỷ chỉ khi PROCESSING đã quá 900 giây mà không có lần thử mới.
          // BE-128: đánh dấu đã thu (?5=true) nhận PROCESSING bất kể mốc 900 giây.
          + " or (i.status='PROCESSING' and (?5=true or not exists "
          + "(select 1 from PaymentTransaction p where p.invoiceId=i.id and p.createdAt>=?4))))";

  public static final String Q_1681 = "select i.tenantId as tenant_id,i.status as status from Invoice i where i.id=?1";

  public static final String Q_1716 = "update Tenant t set t.dbHost=null,t.dbPort=null,t.dbName=null,t.dbUser=null,"
          + "t.dbPasswordEncrypted=null,t.updatedAt=offset datetime where t.id=?1";

  public static final String Q_1720 = "select i.id as id,i.invoiceNumber as invoice_number,i.amount as amount,i.dueDate as due_date,"
          + "i.paidAt as paid_at,i.status as status,i.createdAt as created_at,"
          + "i.subscriptionId as subscription_id,i.tenantId as tenant_id,"
          + "t.code as tenant_code,t.displayName as display_name,"
          + "s.startDate as start_date,s.endDate as end_date,p.packageName as package_name "
          + "from Invoice i join Tenant t on t.id=i.tenantId "
          + "left join TenantSubscription s on s.id=i.subscriptionId "
          + "left join ServicePackage p on p.id=s.packageId where i.id=?1";

  public static final String Q_1733 = "select p.id as id,p.txnRef as txn_ref,p.gatewayTxnNo as gateway_txn_no,p.amount as amount,"
          + "p.bankCode as bank_code,p.responseCode as response_code,p.status as status,"
          + "p.payDate as pay_date,p.createdAt as created_at,p.rawResponse as raw_response "
          + "from PaymentTransaction p where p.invoiceId=?1 order by p.createdAt desc";

  public static final String Q_1814 = "insert into RestoreUpload (id,tenantId,fileContent,tenantCode,checksumSha256,expiresAt) "
          + "values (?1,?2,?3,?4,?5,offset datetime + 30 minute)";

  public static final String Q_1843 = "update TenantBackup b set b.backupType='PRE_RESTORE' "
          + "where b.id=(select max(b2.id) from TenantBackup b2 where b2.tenantId=?1)";

  public static final String Q_1887 = "update TenantBackup b set b.backupType='PRE_RESTORE' "
          + "where b.id=(select max(b2.id) from TenantBackup b2 where b2.tenantId=?1)";

  public static final String Q_1912 = "select b.fileContent as file_content,b.tenantId as tenant_id from TenantBackup b "
          + "where b.id=?1 and b.tenantId=?2 and b.status='SUCCESS'";

  public static final String Q_1958 = "select t.code from Tenant t where t.id=?1";

  public static final String Q_2016 = "select p.id as id,p.packageCode as package_code,p.packageName as package_name,"
          + "p.description as description,p.maxUsers as max_users,p.maxDepartments as max_departments,"
          + "p.storageLimitGb as storage_limit_gb,p.maxFormTemplates as max_form_templates,"
          + "p.maxTicketsPerMonth as max_tickets_per_month,"
          + "p.maxAiCallsPerMonth as max_ai_calls_per_month,p.maxKnowledgeChunks as max_knowledge_chunks,"
          + "p.featuresJson as features_json,p.cpuLimitCores as cpu_limit_cores,"
          + "p.cpuLimitMillicores as cpu_limit_millicores,p.ramLimitMb as ram_limit_mb,"
          + "p.price as price,p.durationMonths as duration_months,p.active as is_active,"
          + "p.createdAt as created_at,p.updatedAt as updated_at "
          + "from Tenant x join ServicePackage p on p.id=x.packageId where x.id=?1";

  public static final String Q_2036 = "update Tenant t set t.schemaVersion=?1 "
          + "where t.id=?2 and t.schemaVersion is distinct from ?3";

  public static final String Q_2127 = "select u.aiCallCount as ai_call_count,u.knowledgeChunkCount as knowledge_chunk_count "
          + "from TenantUsage u where u.tenantId=?1 and u.usageMonth=?2";

  public static final String Q_2167 = "select count(b) from TenantBackup b where b.tenantId=?1";

  public static final String Q_2178 = "select t.id as id,t.code as code,t.displayName as display_name,t.status as status from Tenant t order by t.id";

  public static final String Q_2183 = "select u.id as id,u.runCode as runCode,u.tenantId as tenantId,"
          + "u.fromVersion as fromVersion,u.targetVersion as targetVersion,"
          + "u.toVersion as toVersion,u.status as status,u.failedScript as failedScript,"
          + "u.errorMessage as errorMessage,u.startedAt as startedAt,"
          + "u.finishedAt as finishedAt,u.durationMs as durationMs "
          + "from TenantSchemaUpgrade u where u.tenantId=?1 "
          + "order by u.startedAt desc,u.id desc limit 1";

  public static final String Q_2208 = "select t.id as id,t.code as code from Tenant t where t.id=?1";

  public static final String Q_2217 = "select t.id from Tenant t where t.code=?1";

  public static final String Q_2219 = "select count(s) from TenantSubscription s where s.tenantId=?1";

  public static final String Q_2228 = "select count(i) from Invoice i "
          + "where i.tenantId=?1 and i.status in ('PENDING','PROCESSING','FAILED')";

  public static final String Q_2236 = "select t.id from Tenant t where t.code=?1";

  public static final String Q_2249 = "select b.id as id,b.backupType as backupType,b.status as status,b.fileName as fileName,"
          + "b.fileSizeBytes as fileSizeBytes,b.schemaVersion as schemaVersion,"
          + "b.createdAt as startedAt,b.createdByAdminId as createdById,"
          + "a.fullName as createdByName from TenantBackup b "
          + "left join SystemAdmin a on a.id=b.createdByAdminId "
          + "where b.tenantId=?1 order by b.createdAt desc,b.id desc limit ?2 offset ?3";

  public static final String Q_2273 = "select pt.invoiceId as invoice_id,i.invoiceNumber as invoice_number,"
          + "coalesce(pt.payDate,pt.createdAt) as occurred_at from PaymentTransaction pt "
          + "join Invoice i on i.id=pt.invoiceId "
          + "where pt.status='SUSPICIOUS' "
          + "and coalesce(pt.payDate,pt.createdAt)>=offset datetime - ?1 day";

  public static final String Q_2277 = "insert into PaymentTransaction (invoiceId,txnRef,amount,bankCode,status) "
          + "values (?1,?2,?3,?4,'INITIATED')";

  public static final String Q_2278 = "update Invoice i set i.status='PROCESSING',i.updatedAt=offset datetime where i.id=?1";

  public static final String Q_2280 = "select l.id as id,l.createdAt as created_at from PlatformAuditLog l "
          + "where l.action='SECURITY_ALERT' "
          + "and l.createdAt>=offset datetime - ?1 day";

  public static final String Q_2287 = "select b.tenantId as tenant_id,t.code as code,b.createdAt as created_at from TenantBackup b "
          + "join Tenant t on t.id=b.tenantId where b.status='FAILED' "
          + "and b.createdAt>=offset datetime - ?1 day";

  public static final String Q_2313 = "select s.id as id,row_number() over(order by s.createdAt,s.id) as no,"
          + "p.packageName as packageName,s.startDate as startDate,"
          + "s.endDate as endDate,s.price as price,s.status as status from TenantSubscription s "
          + "join ServicePackage p on p.id=s.packageId where s.tenantId=?1 "
          + "order by s.createdAt desc,s.id desc limit ?2 offset ?3";

  public static final String Q_2319 = "select p.packageName as packageName,s.endDate as expireDate "
          + "from TenantSubscription s join ServicePackage p on p.id=s.packageId "
          + "where s.tenantId=?1 and s.status in ('ACTIVE','PENDING') "
          + "and s.startDate<=current_date and (s.endDate is null or s.endDate>=current_date) "
          + "order by s.startDate desc,s.id desc limit 1";

  public static final String Q_2353 = "select i.id as id,i.tenantId as tenant_id,i.subscriptionId as subscription_id,"
          + "i.invoiceNumber as invoice_number,i.amount as amount,i.currency as currency,"
          + "i.status as status,i.dueDate as due_date,i.paidAt as paid_at,"
          + "i.createdAt as created_at,i.updatedAt as updated_at "
          + "from Invoice i join Tenant t on t.id=i.tenantId "
          + "where i.invoiceNumber=?1 and t.code=?2";

  public static final String Q_2386 = "update PaymentTransaction p set p.status='SUSPICIOUS',p.responseCode=?1,"
          + "p.rawResponse=?2,p.updatedAt=offset datetime where p.id=?3";

  public static final String Q_2390 = "update PaymentTransaction p set p.gatewayTxnNo=?1,p.responseCode=?2,p.status=?3,"
          + "p.rawResponse=?4,p.payDate=offset datetime,p.updatedAt=offset datetime "
          + "where p.id=?5";

  public static final String Q_2391 = "update Invoice i set i.status=?1,"
          + "i.paidAt=case when cast(?2 as boolean) then coalesce(i.paidAt,offset datetime) else i.paidAt end,"
          + "i.updatedAt=offset datetime where i.id=?3";

  public static final String Q_2529 = "select pt.id as id,pt.invoiceId as invoice_id,pt.amount as amount,pt.status as status "
          + "from PaymentTransaction pt where pt.txnRef=?1";

  public static final String Q_2593 = "select pt.status as status,pt.responseCode as response_code,i.invoiceNumber as invoice_number "
          + "from PaymentTransaction pt join Invoice i on i.id=pt.invoiceId "
          + "where pt.txnRef=?1";

  public static final String Q_2724 =
      "select p.maxUsers from Tenant t join ServicePackage p on p.id=coalesce((select s.packageId from TenantSubscription s where s.tenantId=t.id and s.status in ('ACTIVE','PENDING') and s.startDate<=current_date and (s.endDate is null or s.endDate>=current_date) order by s.startDate desc,s.id desc limit 1),t.packageId)"
          + " where t.code=?1";

  public static final String Q_2842 = "select count(t) from Tenant t where t.status<>'DELETED'";

  public static final String Q_2845 = "select count(i) as count,coalesce(sum(i.amount),0) as amount from Invoice i"
          + " where i.status in ('PENDING','PROCESSING','FAILED')";

  public static final String Q_2850 = "select count(t) from Tenant t where t.status in ('TERMINATED','DELETED')";

  public static final String Q_2853 = "select count(t) from Tenant t where t.status=?1";

  public static final String Q_2970 = "select p.id as package_id,p.packageName as package_name,count(t.id) as tenant_count from ServicePackage p"
          + " left join Tenant t on t.status<>'DELETED' and coalesce((select s.packageId"
          + " from TenantSubscription s where s.tenantId=t.id"
          + " and s.status in ('ACTIVE','PENDING') and s.startDate<=current_date"
          + " and (s.endDate is null or s.endDate>=current_date)"
          + " order by s.startDate desc,s.id desc limit 1),t.packageId)=p.id"
          + " group by p.id,p.packageName order by p.packageName";

  public static final String Q_2979 = "select t.id as tenant_id,t.code as tenant_code,t.displayName as tenant_name,"
          + "s.endDate as expire_date,timestampdiff(day, current_date, s.endDate) as days_left from Tenant t"
          + " join TenantSubscription s on s.tenantId=t.id and s.status in ('ACTIVE','PENDING')"
          + " and s.startDate<=current_date and (s.endDate is null or s.endDate>=current_date)"
          + " where t.status='ACTIVE' and s.endDate between current_date and current_date + 30 day order by s.endDate";

  public static final String Q_3030 = "select p.id as id,p.name as name from (select p0.id as id,p0.packageName as name from ServicePackage p0) p"
          + " order by p.name";

  public static final String Q_3092 = "insert into TenantSubscription (tenantId,packageId,startDate,endDate,price,status,note)"
          + " select ?1,p.id,?2,?3,p.price,'ACTIVE','Kỳ đầu' from ServicePackage p where p.id=?4";

  public static final String Q_3162 = "update Tenant t set t.schemaVersion=?1,t.updatedAt=offset datetime where t.id=?2";

  public static final String Q_3178 = "select exists(select 1 from ServicePackage p where p.id=?1 and p.active=true)";

  public static final String Q_3186 = "select p.durationMonths from ServicePackage p where p.id=?1";

  public static final String Q_3199 = "update Tenant t set t.status='ACTIVE',t.provisioningError=null,t.updatedAt=offset datetime where t.id=?1";

  public static final String Q_3214 = "update Tenant t set t.status='PROVISION_FAILED',t.provisioningError=?1,t.updatedAt=offset datetime where t.id=?2";

  public static final String Q_3266 = "select t.id as id,t.status as status from Tenant t where t.code=?1 order by t.id desc limit 1";

  public static final String Q_3297 = "update Tenant t set t.dbHost=?1,t.dbPort=?2,t.dbName=?3,t.dbUser=?4,t.dbPasswordEncrypted=?5,"
          + "t.updatedAt=offset datetime where t.code=?6";

  public static final String Q_3308 = "update Tenant t set t.dbHost=?1,t.dbPort=?2,t.dbName=?3,t.dbUser=?4,"
          + "t.dbPasswordEncrypted=?5,t.updatedAt=offset datetime where t.code=?6";

  public static final String Q_3354 = "select coalesce(p.maxUsers,10) from Tenant t left join ServicePackage p on p.id=t.packageId where t.code=?1";

  public static final String Q_3355 = "update Tenant t set t.dbHost=null,t.dbPort=null,t.dbName=null,t.dbUser=null,"
          + "t.dbPasswordEncrypted=null,t.updatedAt=offset datetime where t.id=?1";

  public static final String Q_3386 = "select coalesce(p.cpuLimitMillicores,250) as cpu_limit_millicores,"
          + "coalesce(p.ramLimitMb,256) as ram_limit_mb,"
          + "coalesce(p.storageLimitGb,1) as storage_limit_gb "
          + "from Tenant t left join ServicePackage p on p.id=t.packageId where t.code=?1";

  public static final String Q_3452 = "update TenantProvisioningStep s set s.state=?1,s.updatedAt=offset datetime"
          + " where s.tenantId=?2 and s.stepNo=?3";

  public static final String Q_3479 = "update TenantProvisioningStep s set s.state='PENDING',s.durationMs=null,s.updatedAt=offset datetime"
          + " where s.tenantId=?1";

  public static final String Q_3480 = "update Tenant t set t.status='PROVISIONING',t.provisioningError=null,t.updatedAt=offset datetime where t.id=?1";

  public static final String Q_3566 = "update ServicePackage p set p.packageCode=?1,p.packageName=?2,p.description=?3,p.maxUsers=?4,"
          + "p.maxDepartments=?5,p.storageLimitGb=?6,p.maxFormTemplates=?7,p.maxTicketsPerMonth=?8,"
          + "p.maxAiCallsPerMonth=?9,p.maxKnowledgeChunks=?10,p.featuresJson=?11,p.cpuLimitCores=?12,"
          + "p.cpuLimitMillicores=?13,p.ramLimitMb=?14,p.price=?15,p.durationMonths=?16,p.active=?17,"
          + "p.updatedAt=offset datetime where p.id=?18";

  public static final String Q_3579 = "update ServicePackage p set p.active=?1,p.updatedAt=offset datetime where p.id=?2";

  public static final String Q_3589 = "select t.id as id,t.code as code,t.dbName as db_name from Tenant t where t.status='DELETED'"
          + " and t.terminatedAt is not null"
          + " and t.terminatedAt < offset datetime - 90 day"
          + " and t.dbName is not null";

  public static final String Q_3597 = "delete from ServicePackage p where p.id=?1";

  public static final String Q_3655 = "select exists(select 1 from ServicePackage p where p.packageCode=?1)";

  public static final String Q_3673 = "select exists(select 1 from ServicePackage p where p.packageCode=?1 and p.id<>?2)";

  public static final String Q_3731 = "select (select count(s) from TenantSubscription s where s.packageId=?1)"
          + "+(select count(t) from Tenant t where t.packageId=?2)";

  public static final String Q_3805 = "select count(s) from TenantSubscription s where s.packageId=?1"
          + " and s.status in ('ACTIVE','PENDING') and s.startDate<=current_date"
          + " and (s.endDate is null or s.endDate>=current_date)";

  public static final String Q_3904 = "select p.id as id,p.packageCode as packageCode,p.packageName as packageName,p.description as description,"
          + "p.maxUsers as maxUsers,p.maxDepartments as maxDepartments,p.storageLimitGb as storageLimitGb,"
          + "p.maxFormTemplates as maxFormTemplates,p.maxTicketsPerMonth as maxTicketsPerMonth,"
          + "p.maxAiCallsPerMonth as maxAiCallsPerMonth,p.maxKnowledgeChunks as maxKnowledgeChunks,"
          + "p.featuresJson as features_json,p.cpuLimitCores as cpuLimitCores,"
          + "p.cpuLimitMillicores as cpuLimitMillicores,p.ramLimitMb as ramLimitMb,p.price as price,"
          + "p.durationMonths as durationMonths,p.active as is_active,p.createdAt as createdAt,p.updatedAt as updatedAt,"
          + "(select count(s) from TenantSubscription s where s.packageId=p.id and s.status in ('ACTIVE','PENDING')"
          + " and s.startDate<=current_date and (s.endDate is null or s.endDate>=current_date)) as activeSubscriptionCount,"
          + "(select count(t) from Tenant t where t.status<>'DELETED' and coalesce((select s.packageId from"
          + " TenantSubscription s where s.tenantId=t.id"
          + " and s.status in ('ACTIVE','PENDING') and s.startDate<=current_date"
          + " and (s.endDate is null or s.endDate>=current_date)"
          + " order by s.startDate desc,s.id desc limit 1),t.packageId)=p.id) as tenantCount from"
          + " ServicePackage p where p.id=?1";

  public static final String Q_3978 = "select t.code as code from Tenant t where t.status<>'DELETED' and coalesce((select s.packageId from"
          + " TenantSubscription s where s.tenantId=t.id and s.status in ('ACTIVE','PENDING')"
          + " and s.startDate<=current_date and (s.endDate is null or s.endDate>=current_date)"
          + " order by s.startDate desc,s.id desc limit 1),t.packageId)=?1";

  public static final String Q_4017 = "update Tenant t set t.brandingDisplayName=?1,t.primaryColor=?2,t.updatedAt=offset datetime where t.code=?3";

  public static final String Q_4028 = "update Tenant t set t.brandingDisplayName=null,t.logoUrl=null,t.primaryColor=null,"
          + "t.updatedAt=offset datetime where t.code=?1";

  public static final String Q_4067 = "update Tenant t set t.logoUrl=?1,t.updatedAt=offset datetime where t.code=?2";

  public static final String Q_4114 = "select t.code as tenantCode,t.displayName as tenantName,"
          + "coalesce(t.brandingDisplayName,'') as displayName,t.logoUrl as logoUrl,"
          + "t.primaryColor as primaryColor from Tenant t where t.code=?1";

  public static final String Q_4402 = "update SystemAdmin a set a.status=?1 where a.id=?2";

  public static final String Q_4411 = "update SystemAdmin a set a.failedLoginAttempts=0,a.lockedUntil=null where a.id=?1";

  public static final String Q_4421 = "update SystemAdmin a set a.passwordHash=?1,a.failedLoginAttempts=0,a.lockedUntil=null,"
          + "a.mustChangePassword=true where a.id=?2";

  public static final String Q_4488 = "insert into PlatformAuditLog (actorAdminId,action,detail) values (?1,?2,?3)";

  public static final String Q_4501 = "select exists(select 1 from SystemAdmin a where lower(a.username)=lower(?1))";

  public static final String Q_4504 = "select exists(select 1 from SystemAdmin a where lower(a.email)=lower(?1))";

  public static final String Q_4551 = "select count(a) from SystemAdmin a where a.status='ACTIVE' and a.id<>?1";

  public static final String Q_4579 = "select a.id as id,a.username as username,a.fullName as fullName,a.email as email,a.status as status,"
          + "a.mustChangePassword as mustChangePassword,"
          + "a.failedLoginAttempts as failedLoginAttempts,a.lockedUntil as lockedUntil,"
          + "a.lastLoginAt as lastLoginAt,a.createdAt as createdAt"
          + " from SystemAdmin a where a.id=?1";

  public static final String Q_4599 = "select count(a) from SystemAdmin a where a.id=?1 and a.status='ACTIVE'";

  public static final String Q_5755 = "select t.displayName from Tenant t where t.code=?1";

  public static final String Q_5898 = "select t.code from Tenant t where t.packageId=?1";

  public static final String Q_6073 = "select t.code from Tenant t where t.id=?1";


  public static final String Q_360 = "select function('to_char', u.usageMonth, 'YYYY-MM') from TenantUsage u where u.tenantId=?1 order by u.usageMonth desc";

  public static final String Q_575 = "select count(cr) from ContactRequest cr where (?1 is null or cr.status=?2) and (?3 is null or lower(cr.companyName) like lower(?4) or lower(cr.contactName) like lower(?5) or lower(cr.email) like lower(?6) or lower(cr.phone) like lower(?7))";

  public static final String Q_584 = "select cr.id as id,cr.companyName as company_name,cr.contactName as contact_name,cr.email as email,cr.phone as phone,cr.packageId as package_id,cr.expectedUsers as expected_users,cr.message as message,cr.status as status,cr.note as note,cr.tenantId as tenant_id,cr.ipAddress as ip_address,cr.createdAt as created_at,cr.updatedAt as updated_at,p.packageName as package_name,t.code as tenant_code,t.displayName as tenant_name from ContactRequest cr left join ServicePackage p on p.id=cr.packageId left join Tenant t on t.id=cr.tenantId where (?1 is null or cr.status=?2) and (?3 is null or lower(cr.companyName) like lower(?4) or lower(cr.contactName) like lower(?5) or lower(cr.email) like lower(?6) or lower(cr.phone) like lower(?7)) order by cr.createdAt desc,cr.id desc limit ?8 offset ?9";

  public static final String Q_702 = "select count(p) from ServicePackage p where (?1 is null or p.active=?2) and (?3 is null or lower(p.packageCode) like lower(?4) or lower(p.packageName) like lower(?5))";

  public static final String Q_2121 = "select t.id as id,t.code as code,t.displayName as display_name,t.status as status from Tenant t where t.status<>'DELETED' and (?1 is null or lower(t.code) like lower(?2) or lower(t.displayName) like lower(?3)) order by t.code";

  public static final String Q_2320 = "select p.packageName as packageName,cast(null as LocalDate) as expireDate from Tenant t left join ServicePackage p on p.id=t.packageId where t.id=?1";

  public static final String Q_2841 = "select function('to_char', min(t.createdAt), 'YYYY-MM') from Tenant t";

  public static final String Q_2843 = "select count(t) from Tenant t where cast(t.createdAt as LocalDate) between ?1 and ?2";

  public static final String Q_2878 = "select coalesce(sum(case when i.status='PAID' then i.amount else 0 end),0) as collected,coalesce(sum(case when i.status='PAID' then 1 else 0 end),0) as paid_count,coalesce(sum(case when i.status in ('PENDING','PROCESSING','FAILED') then i.amount else 0 end),0) as outstanding,coalesce(sum(case when i.status in ('PENDING','PROCESSING','FAILED') and i.dueDate<current_date then 1 else 0 end),0) as overdue_count,count(i) as invoice_count from Invoice i where cast(i.createdAt as LocalDate) between ?1 and ?2";

  public static final String Q_2884 = "select coalesce(sum(i.amount),0) as amount,count(i) as invoice_count from Invoice i where i.status='PAID' and cast(i.paidAt as LocalDate) between ?1 and ?2";

  public static final String Q_2928 = "select coalesce(sum(i.amount),0) from Invoice i where i.status='PAID' and cast(i.paidAt as LocalDate) between ?1 and ?2";

  public static final String Q_3017 = "select p.id as package_id,p.packageName as package_name,sum(i.amount) as amount,count(i) as invoice_count from Invoice i join TenantSubscription s on s.id=i.subscriptionId join ServicePackage p on p.id=s.packageId where i.status='PAID' and cast(i.paidAt as LocalDate) between ?1 and ?2 group by p.id,p.packageName order by sum(i.amount) desc";

  public static final String Q_3024 = "select i.id as invoice_id,i.invoiceNumber as invoice_no,t.displayName as tenant_name,i.amount as amount,i.dueDate as due_date,case when current_date>coalesce(i.dueDate,current_date) then timestampdiff(day, coalesce(i.dueDate,current_date), current_date) else 0 end as overdue_days,i.status as status from Invoice i join Tenant t on t.id=i.tenantId where i.status in ('PENDING','PROCESSING','FAILED') and cast(i.createdAt as LocalDate) between ?1 and ?2 order by overdue_days desc,i.dueDate";

  public static final String Q_1881 = "select r.fileContent as file_content,r.checksumSha256 as checksum_sha256 from RestoreUpload r where r.id=?1 and r.tenantId=?2 and r.expiresAt>offset datetime";

  public static final String Q_1859 = "delete from RestoreUpload r where r.id=?1";

  // ---- Các danh sách master còn lại: thay SQL thuần bằng HQL, giữ nguyên alias khoá JSON ----

  /**
   * Danh sách gói dịch vụ. Scalar subquery tương quan thay cho hai câu count lồng nhau của SQL cũ;
   * service nối thêm " order by p.&lt;col&gt; &lt;dir&gt; limit ?6 offset ?7".
   */
  public static final String Q_17 =
      "select p.id as id,p.packageCode as package_code,p.packageName as package_name,"
          + "p.description as description,p.maxUsers as max_users,p.maxDepartments as max_departments,"
          + "p.storageLimitGb as storage_limit_gb,p.maxFormTemplates as max_form_templates,"
          + "p.maxTicketsPerMonth as max_tickets_per_month,p.maxAiCallsPerMonth as max_ai_calls_per_month,"
          + "p.maxKnowledgeChunks as max_knowledge_chunks,p.featuresJson as features_json,"
          + "p.cpuLimitCores as cpu_limit_cores,p.cpuLimitMillicores as cpu_limit_millicores,"
          + "p.ramLimitMb as ram_limit_mb,p.price as price,p.durationMonths as duration_months,"
          + "p.active as is_active,p.createdAt as created_at,p.updatedAt as updated_at,"
          + "(select count(s) from TenantSubscription s where s.packageId=p.id"
          + " and s.status in ('ACTIVE','PENDING') and s.startDate<=current_date"
          + " and (s.endDate is null or s.endDate>=current_date)) as active_subscription_count,"
          + "(select count(t) from Tenant t where t.status<>'DELETED' and coalesce((select s.packageId"
          + " from TenantSubscription s where s.tenantId=t.id and s.status in ('ACTIVE','PENDING')"
          + " and s.startDate<=current_date and (s.endDate is null or s.endDate>=current_date)"
          + " order by s.startDate desc,s.id desc limit 1),t.packageId)=p.id) as tenant_count"
          + " from ServicePackage p where (?1=false or p.active=?2)"
          + " and (?3=false or lower(p.packageCode) like lower(?4)"
          + " or lower(p.packageName) like lower(?5))";

  /** Một kỳ hợp đồng + hoá đơn hiện hành; thay LEFT JOIN LATERAL bằng scalar subquery. */
  public static final String Q_44 =
      "select s.id as id,row_number() over (order by s.createdAt,s.id) as period_no,"
          + "s.packageId as package_id,p.packageName as package_name,"
          + "s.startDate as start_date,s.endDate as end_date,s.price as price,"
          + "s.status as status,s.note as note,"
          + "(select i2.id from Invoice i2 where i2.subscriptionId=s.id and i2.status<>'CANCELLED'"
          + " order by case when i2.status='PAID' then 0 else 1 end,i2.createdAt desc,i2.id desc limit 1) as invoice_id,"
          + "(select i2.invoiceNumber from Invoice i2 where i2.subscriptionId=s.id and i2.status<>'CANCELLED'"
          + " order by case when i2.status='PAID' then 0 else 1 end,i2.createdAt desc,i2.id desc limit 1) as invoice_number,"
          + "(select i2.status from Invoice i2 where i2.subscriptionId=s.id and i2.status<>'CANCELLED'"
          + " order by case when i2.status='PAID' then 0 else 1 end,i2.createdAt desc,i2.id desc limit 1) as invoice_status"
          + " from TenantSubscription s join ServicePackage p on p.id=s.packageId"
          + " where s.tenantId=?1 order by s.createdAt desc,s.id desc limit ?2 offset ?3";

  /**
   * Bộ lọc chung của danh sách hoá đơn: ?1 cờ lọc status + ?2 danh sách status, ?3 cờ quá hạn
   * (status=OVERDUE hoặc overdueOnly=true), ?4 cờ tenant + ?5 tenantId, ?6/?8/?10 cờ lọc ngày
   * kèm ?7/?9 ngày dummy, ?11 cờ tìm kiếm + ?12–?14 like. Dùng cờ boolean vì PG/H2 không resolve
   * được kiểu của null trong so sánh với scalar subquery.
   */
  private static final String INVOICE_FROM =
      " from Invoice i join Tenant t on t.id=i.tenantId"
          + " left join TenantSubscription s on s.id=i.subscriptionId"
          + " left join ServicePackage p on p.id=s.packageId";

  private static final String INVOICE_WHERE =
      " where (?1=false or i.status in ?2)"
          + " and (?3=false or (i.status in ('PENDING','PROCESSING') and i.dueDate<current_date))"
          + " and (?4=false or i.tenantId=?5)"
          + " and (?6=false or cast(i.createdAt as LocalDate)>=?7)"
          + " and (?8=false or cast(i.createdAt as LocalDate)<=?9)"
          + " and (?10=false or lower(i.invoiceNumber) like lower(?11)"
          + " or lower(t.code) like lower(?12) or lower(t.displayName) like lower(?13))";

  public static final String Q_56 =
      "select i.id as id,i.invoiceNumber as invoice_number,i.amount as amount,i.dueDate as due_date,"
          + "i.paidAt as paid_at,i.status as status,i.createdAt as created_at,"
          + "i.subscriptionId as subscription_id,i.tenantId as tenant_id,"
          + "t.code as tenant_code,t.displayName as display_name,"
          + "s.startDate as start_date,s.endDate as end_date,p.packageName as package_name"
          + INVOICE_FROM
          + INVOICE_WHERE
          + " order by i.createdAt desc,i.id desc limit ?14 offset ?15";

  public static final String Q_61 = "select count(i)" + INVOICE_FROM + INVOICE_WHERE;

  public static final String Q_62 =
      "select coalesce(sum(case when i.status='PAID' then i.amount else 0 end),0) as paid_amount,"
          + "coalesce(sum(case when i.status in ('PENDING','PROCESSING','FAILED') then i.amount else 0 end),0) as unpaid_amount,"
          + "coalesce(sum(case when i.status in ('PENDING','PROCESSING','FAILED') and i.dueDate<current_date then 1 else 0 end),0) as overdue_count,"
          + "coalesce(sum(case when i.status='FAILED' then 1 else 0 end),0) as failed_count"
          + INVOICE_FROM
          + INVOICE_WHERE;

  public static final String Q_68 =
      "select u.id as id,u.runCode as runCode,u.tenantId as tenantId,"
          + "u.fromVersion as fromVersion,u.targetVersion as targetVersion,u.toVersion as toVersion,"
          + "u.status as status,u.failedScript as failedScript,u.errorMessage as errorMessage,"
          + "u.startedAt as startedAt,u.finishedAt as finishedAt,u.durationMs as durationMs"
          + " from TenantSchemaUpgrade u where (?1=false or u.runCode=?2)"
          + " and (?3=false or u.tenantId=?4) and (?5=false or u.status=?6)";

  public static final String Q_69 = Q_68 + " order by u.id limit ?7 offset ?8";

  public static final String Q_72 = "select count(u) from TenantSchemaUpgrade u"
      + " where (?1=false or u.runCode=?2) and (?3=false or u.tenantId=?4)"
      + " and (?5=false or u.status=?6)";

  public static final String Q_73 =
      "select i.id as id,i.invoiceNumber as invoiceNo,i.amount as amount,"
          + "cast(i.createdAt as LocalDate) as issueDate,i.dueDate as dueDate,i.status as status,"
          + "i.paidAt as paidAt,s.id as subscriptionId,s.startDate as startDate,"
          + "s.endDate as endDate,p.packageName as packageName"
          + " from Invoice i left join TenantSubscription s on s.id=i.subscriptionId"
          + " left join ServicePackage p on p.id=s.packageId"
          + " where i.tenantId=?1 and (?2=false or i.status in ?3)";

  public static final String Q_74 = Q_73 + " order by i.createdAt desc,i.id desc limit ?4 offset ?5";

  public static final String Q_75 =
      "select count(i) from Invoice i where i.tenantId=?1 and (?2=false or i.status in ?3)";

  /** Nhật ký kiểm toán nền tảng; detail JSON được đọc bằng json_value thay cho ->> / regex của PG. */
  private static final String AUDIT_FROM =
      " from PlatformAuditLog l left join SystemAdmin a on a.id=l.actorAdminId"
          + " left join Tenant t on t.id=json_value(l.detail,'$.tenantId' returning Long)";

  private static final String AUDIT_WHERE =
      " where (?1=false or cast(l.createdAt as LocalDate)>=?2)"
          + " and (?3=false or cast(l.createdAt as LocalDate)<=?4)"
          + " and (?5=false or l.action in ?6)"
          + " and (?7=false or json_value(l.detail,'$.tenantId' returning Long)=?8)";

  public static final String Q_80 =
      "select l.id as id,l.createdAt as created_at,l.actorAdminId as actor_admin_id,"
          + "a.fullName as actor_name,l.action as action,l.detail as detail,"
          + "t.id as tenant_id,t.code as tenant_code,t.displayName as tenant_name"
          + AUDIT_FROM
          + AUDIT_WHERE
          + " order by l.createdAt desc,l.id desc limit ?9 offset ?10";

  public static final String Q_84 = "select count(l)" + AUDIT_FROM + AUDIT_WHERE;

  public static final String Q_112 =
      "select a.id as id,a.username as username,a.fullName as fullName,a.email as email,"
          + "a.status as status,a.lastLoginAt as lastLoginAt,a.lockedUntil as lockedUntil,"
          + "a.createdAt as createdAt"
          + " from SystemAdmin a"
          + " where (?1=false or a.status=?2)"
          + " and (?3=false or lower(a.username) like lower(?4)"
          + " or lower(coalesce(a.fullName,'')) like lower(?5)"
          + " or lower(coalesce(a.email,'')) like lower(?6))";

  public static final String Q_113 = Q_112 + " order by a.createdAt desc,a.id desc limit ?7 offset ?8";

  public static final String Q_115 = "select count(a) from SystemAdmin a"
      + " where (?1=false or a.status=?2)"
      + " and (?3=false or lower(a.username) like lower(?4)"
      + " or lower(coalesce(a.fullName,'')) like lower(?5)"
      + " or lower(coalesce(a.email,'')) like lower(?6))";

  // ---- Danh sách tenant (sysadmin): scalar subquery tương quan thay lateral active_subscription ----

  /** Gói ACTIVE/PENDING gần nhất của tenant; fragment dùng chung cho select/filter/sort. */
  private static final String ACTIVE_SUB_FILTER =
      " where s.tenantId=t.id and s.status in ('ACTIVE','PENDING') and s.startDate<=current_date"
          + " and (s.endDate is null or s.endDate>=current_date) order by s.startDate desc,s.id desc limit 1";

  private static final String SUB_PACKAGE_ID =
      "(select s.packageId from TenantSubscription s" + ACTIVE_SUB_FILTER + ")";
  private static final String SUB_START_DATE =
      "(select s.startDate from TenantSubscription s" + ACTIVE_SUB_FILTER + ")";
  private static final String SUB_END_DATE =
      "(select s.endDate from TenantSubscription s" + ACTIVE_SUB_FILTER + ")";
  private static final String SUB_PACKAGE_NAME =
      "(select p0.packageName from TenantSubscription s join ServicePackage p0 on p0.id=s.packageId"
          + ACTIVE_SUB_FILTER + ")";
  private static final String SUB_MAX_USERS =
      "(select p0.maxUsers from TenantSubscription s join ServicePackage p0 on p0.id=s.packageId"
          + ACTIVE_SUB_FILTER + ")";
  private static final String EFFECTIVE_PACKAGE_ID = "coalesce(" + SUB_PACKAGE_ID + ",t.packageId)";
  private static final String EFFECTIVE_END_DATE = "coalesce(" + SUB_END_DATE + ",t.expireDate)";

  /**
   * Bộ lọc danh sách tenant: ?1 like (null = bỏ qua), ?2 cờ có lọc status + ?3 danh sách status,
   * ?4 cờ có lọc gói + ?5 danh sách packageId, ?6 cờ có lọc hạn + ?7 expireBefore (luôn non-null;
   * cờ false thì truyền ngày bất kỳ). Cờ boolean + list rỗng/ngày dummy thay cho `?::text is null`
   * vì Hibernate/PG không resolution được kiểu null trong coalition của scalar subquery.
   */
  private static final String TENANT_LIST_WHERE =
      " where (cast(?1 as String) is null or lower(t.code) like lower(cast(?1 as String))"
          + " or cast(function('unaccent',lower(t.displayName)) as String)"
          + " like cast(function('unaccent',lower(cast(?1 as String))) as String))"
          + " and (?2=false or t.status in ?3)"
          + " and (?4=false or " + EFFECTIVE_PACKAGE_ID + " in ?5)"
          + " and (?6=false or " + EFFECTIVE_END_DATE + "<=?7)";

  /** Trang danh sách tenant; service nối thêm " order by ... limit ?7 offset ?8". */
  public static final String Q_26 =
      "select t.id as id,t.code as code,t.displayName as display_name,t.status as status,"
          + "t.packageId as package_id," + EFFECTIVE_PACKAGE_ID + " as effective_package_id,"
          + "coalesce(" + SUB_PACKAGE_NAME + ",p.packageName) as package_name,"
          + "coalesce(" + SUB_MAX_USERS + ",p.maxUsers) as max_users,"
          + SUB_START_DATE + " as start_date," + SUB_END_DATE + " as end_date,"
          + "t.effectiveDate as effective_date,t.expireDate as expire_date,"
          + "t.schemaVersion as schema_version,t.provisioningError as provisioning_error"
          + " from Tenant t left join ServicePackage p on p.id=t.packageId" + TENANT_LIST_WHERE;

  public static final String Q_802 = "select count(t) from Tenant t" + TENANT_LIST_WHERE;

  /** Các biểu thức sort (fragment HQL, không phải truy vấn độc lập). */
  public static final String TENANT_ORDER_PRIORITY =
      "case when t.status='PROVISION_FAILED' then 0 when t.status='EXPIRED' then 1"
          + " when t.status='SUSPENDED' then 2 when " + EFFECTIVE_END_DATE
          + "<current_date + 30 day then 3 else 4 end, t.createdAt desc";

  public static final String TENANT_SORT_EXPIRE_DATE = EFFECTIVE_END_DATE;
  public static final String TENANT_SORT_PACKAGE_NAME =
      "coalesce(" + SUB_PACKAGE_NAME + ",p.packageName)";

  /** BE-125: các bước khởi tạo kẹt RUNNING quá hạn sau khi org-service khởi động lại. */
  public static final String Q_6074 =
      "select s.tenantId as tenant_id,s.stepNo as step_no,s.stepName as step_name,"
          + "t.status as tenant_status from TenantProvisioningStep s "
          + "join Tenant t on t.id=s.tenantId where s.state='RUNNING' and s.updatedAt<?1";

  /** BE-125: đánh dấu bước khởi tạo quá hạn đã hỏng (chỉ khi còn RUNNING để không đè DONE). */
  public static final String Q_6075 =
      "update TenantProvisioningStep s set s.state='FAILED',s.updatedAt=offset datetime"
          + " where s.tenantId=?1 and s.stepNo=?2 and s.state='RUNNING'";

  /** BE-125: ghi lý do bước khởi tạo hỏng lên tenant đang PROVISIONING để quản trị thấy. */
  public static final String Q_6076 =
      "update Tenant t set t.status='PROVISION_FAILED',t.provisioningError=?1,"
          + "t.updatedAt=offset datetime where t.id=?2 and t.status='PROVISIONING'";

}
