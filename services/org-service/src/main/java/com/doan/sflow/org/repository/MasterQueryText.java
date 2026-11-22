package com.doan.sflow.org.repository;

/**
 * Câu truy vấn master dùng bởi OrganizationService. Service chỉ gọi repository với hằng số ở đây;
 * không xây dựng câu SQL/HQL trong lớp service. Câu native chỉ dùng cho truy vấn hệ thống, DDL hoặc
 * biểu thức DB không diễn đạt được bằng HQL.
 */
public final class MasterQueryText {

  private MasterQueryText() {}

  public static final String Q_293 =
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
            + " order by t.code";

  public static final String Q_297 =
      "select t.id,t.code as \"tenantCode\",t.display_name as \"tenantName\", "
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
        + "join public.service_packages p on p.id=coalesce(active_sub.id,t.package_id) where t.code=?";

  public static final String Q_303 =
      "update public.tenants set status='EXPIRED',updated_at=now() where id=? and status='ACTIVE'";

  public static final String Q_326 =
      "select coalesce((select p.max_ai_calls_per_month from public.tenant_subscriptions s "
        + "join public.service_packages p on p.id=s.package_id where s.tenant_id=t.id and s.status in ('ACTIVE','PENDING') "
        + "and s.start_date<=current_date and (s.end_date is null or s.end_date>=current_date) "
        + "order by s.start_date desc,s.id desc limit 1),(select p.max_ai_calls_per_month from public.service_packages p where p.id=t.package_id)) "
        + "from public.tenants t where t.id=?";

  public static final String Q_327 =
      "insert into public.tenant_usages(tenant_id,usage_month) values(?,?) on conflict do nothing";

  public static final String Q_328 =
      "update public.tenant_usages set ai_call_count=ai_call_count+1,updated_at=now() "
        + "where tenant_id=? and usage_month=? and (?::integer is null or ai_call_count<?) returning ai_call_count";

  public static final String Q_331 =
      "select ai_call_count from public.tenant_usages where tenant_id=? and usage_month=?";

  public static final String Q_342 =
      "insert into public.tenant_usages(tenant_id,usage_month) values(?,?) on conflict do nothing";

  public static final String Q_343 =
      "update public.tenant_usages set ai_call_count=greatest(0,ai_call_count-1),updated_at=now() "
        + "where tenant_id=? and usage_month=? returning ai_call_count";

  public static final String Q_352 =
      "insert into public.tenant_usages(tenant_id,usage_month,knowledge_chunk_count) values(?,?,?) "
        + "on conflict(tenant_id,usage_month) do update set knowledge_chunk_count=excluded.knowledge_chunk_count,updated_at=now()";

  public static final String Q_360 =
      "select to_char(usage_month,'YYYY-MM') from public.tenant_usages "
        + "where tenant_id=? order by usage_month desc";

  public static final String Q_367 =
      "select ai_call_count as \"aiCallCount\", "
        + "knowledge_chunk_count as \"knowledgeChunkCount\" from public.tenant_usages where tenant_id=? and usage_month=?";

  public static final String Q_368 =
      "select id from public.tenants where code=?";

  public static final String Q_504 =
      "select * from public.service_packages where is_active=true order by price asc,id asc";

  public static final String Q_553 =
      "select exists(select 1 from public.service_packages where id=? and is_active=true)";

  public static final String Q_563 =
      "select count(*) from public.contact_requests "
        + "where ip_address=?::inet and created_at>now()-interval '10 minutes'";

  public static final String Q_566 =
      "insert into public.contact_requests(company_name,contact_name,email,phone,"
        + "package_id,expected_users,message,ip_address) values(?,?,?,?,?,?,?,?::inet) returning id";

  public static final String Q_575 =
      "select count(*) from public.contact_requests cr where "
        + "(?::text is null or cr.status=?) and (?::text is null or cr.company_name ilike ? "
        + "or cr.contact_name ilike ? or cr.email ilike ? or cr.phone ilike ?)";

  public static final String Q_584 =
      "select cr.*,p.package_name,t.code tenant_code,"
        + "t.display_name tenant_name from public.contact_requests cr left join public.service_packages p "
        + "on p.id=cr.package_id left join public.tenants t on t.id=cr.tenant_id where "
        + "(?::text is null or cr.status=?) and (?::text is null or cr.company_name ilike ? "
        + "or cr.contact_name ilike ? or cr.email ilike ? or cr.phone ilike ?) "
        + "order by cr.created_at desc,cr.id desc limit ? offset ?";

  public static final String Q_595 =
      "select cr.*,p.package_name,t.code tenant_code,"
        + "t.display_name tenant_name from public.contact_requests cr left join public.service_packages p "
        + "on p.id=cr.package_id left join public.tenants t on t.id=cr.tenant_id where cr.id=?";

  public static final String Q_598 =
      "update public.contact_requests set status=?,note=?,tenant_id=?,updated_at=now() where id=?";

  public static final String Q_655 =
      "select exists(select 1 from public.system_admins where id=? and status='ACTIVE')";

  public static final String Q_702 =
      "select count(*) from public.service_packages p where (?::boolean is null or"
                + " p.is_active=?) and (?::text is null or p.package_code ilike ? or p.package_name"
                + " ilike ?)";

  public static final String Q_752 =
      "select t.id,t.code,t.display_name from public.tenants t where"
                + " coalesce((select s.package_id from public.tenant_subscriptions s"
                + " where s.tenant_id=t.id and s.status in ('ACTIVE','PENDING')"
                + " and s.start_date<=current_date and (s.end_date is null or s.end_date>=current_date)"
                + " order by s.start_date desc,s.id desc limit 1),t.package_id)=?";

  public static final String Q_802 =
      "select count(*) from public.tenants t left join lateral (select s.package_id,s.end_date from public.tenant_subscriptions s "
                + "where s.tenant_id=t.id and s.status in ('ACTIVE','PENDING') and s.start_date<=current_date"
                + " and (s.end_date is null or s.end_date>=current_date) order by s.start_date desc,s.id desc limit 1) active_subscription on true "
                + "where (?::text is null or t.code ilike ? or"
                + " unaccent(lower(t.display_name)) ilike unaccent(lower(?))) and (?::text is null or t.status=any(string_to_array(?,',')))"
                + " and (?::text is null or coalesce(active_subscription.package_id,t.package_id)=any(string_to_array(?,',')::bigint[]))"
                + " and (?::date is null or coalesce(active_subscription.end_date,t.expire_date)<=?::date)";

  public static final String Q_863 =
      "select exists(select 1 from public.tenants "
                + "where code=? and status<>'PROVISION_FAILED')";

  public static final String Q_920 =
      "select t.*,coalesce(active_subscription.package_id,t.package_id) as effective_package_id,"
                + "coalesce(active_subscription.start_date,t.effective_date) as start_date,"
                + "coalesce(active_subscription.end_date,t.expire_date) as end_date,"
                + "p.package_code,p.package_name,p.max_users from public.tenants t left join lateral"
                + " (select s.package_id,s.start_date,s.end_date from public.tenant_subscriptions s"
                + " where s.tenant_id=t.id and s.status in ('ACTIVE','PENDING')"
                + " and s.start_date<=current_date and (s.end_date is null or s.end_date>=current_date)"
                + " order by s.start_date desc,s.id desc limit 1) active_subscription on true"
                + " left join public.service_packages p on p.id=coalesce(active_subscription.package_id,t.package_id)"
                + " where t.id=?";

  public static final String Q_945 =
      "select version from public.flyway_schema_history where success=true and version is not null order by installed_rank desc limit 1";

  public static final String Q_949 =
      "select exists(select 1 from information_schema.tables where table_schema='public' and table_name='flyway_schema_history')";

  public static final String Q_959 =
      "select db_host,db_port,db_name,db_user from public.tenants where code=?";

  public static final String Q_963 =
      "select exists(select 1 from information_schema.tables where table_schema=? "
            + "and table_name='flyway_schema_history')";

  public static final String Q_1021 =
      "select i.id,i.invoice_number,i.amount,i.due_date,i.paid_at,i.status,i.created_at,"
            + "i.subscription_id,s.start_date,s.end_date,p.package_name from public.invoices i "
            + "left join public.tenant_subscriptions s on s.id=i.subscription_id "
            + "left join public.service_packages p on p.id=s.package_id "
            + "where i.tenant_id=? order by i.created_at desc,i.id desc limit 5";

  public static final String Q_1024 =
      "select exists(select 1 from information_schema.tables"
                + " where table_schema=current_schema() and lower(table_name)=lower(?))";

  public static final String Q_1031 =
      "select exists(select 1 from public.tenants where code=? and status in ('ACTIVE','PROVISIONING','SUSPENDED','EXPIRED')"
              + " and db_name is not null and db_user is not null and db_password_encrypted is not null)";

  public static final String Q_1033 =
      "select exists(select 1 from information_schema.schemata where schema_name=?)";

  public static final String Q_1038 =
      "update public.tenants set"
            + " display_name=coalesce(?,display_name),tax_code=?,admin_email=?,phone=?,address=?,"
            + "default_language=coalesce(?,default_language),updated_at=now()"
            + " where id=?";

  public static final String Q_1071 =
      "insert into public.tenant_provisioning_steps(tenant_id,step_no,step_name,state) "
          + "values(?,?,?,'PENDING') on conflict(tenant_id,step_no) do nothing";

  public static final String Q_1107 =
      "update public.tenants set status=?,terminated_at=case when ?='DELETED' then now() else terminated_at end,updated_at=now() where id=?";

  public static final String Q_1124 =
      "select step_no as no,step_name as name,state,duration_ms as \"durationMs\" "
            + "from public.tenant_provisioning_steps where tenant_id=? order by step_no";

  public static final String Q_1126 =
      "select status,attempts,last_error as \"lastError\",sent_at as \"sentAt\" "
            + "from public.mail_outbox where tenant_id=? order by id desc limit 1";

  public static final String Q_1147 =
      "select step_no as no,step_name as name,state,duration_ms as \"durationMs\" "
        + "from public.tenant_provisioning_steps where tenant_id=? order by step_no";

  public static final String Q_1155 =
      "select current_database()";

  public static final String Q_1177 =
      "select exists(select 1 from information_schema.schemata where schema_name=?)";

  public static final String Q_1186 =
      "select current_database()";

  public static final String Q_1304 =
      "select ai_call_count,knowledge_chunk_count from public.tenant_usages"
            + " where tenant_id=? and usage_month=?";

  public static final String Q_1315 =
      "select count(*) from public.tenant_subscriptions where tenant_id=?";

  public static final String Q_1371 =
      "update public.tenant_subscriptions set status='EXPIRED' where tenant_id=? and id<>? and"
              + " status='ACTIVE'";

  public static final String Q_1373 =
      "update public.tenants set package_id=?,updated_at=now() where id=?";

  public static final String Q_1381 =
      "insert into"
                + " public.tenant_subscriptions(tenant_id,package_id,start_date,end_date,price,status,note)"
                + " values(?,?,?,?,?,?,?) returning id";

  public static final String Q_1401 =
      "select s.*,p.package_name,i.id invoice_id,i.invoice_number,i.status invoice_status "
            + "from public.tenant_subscriptions s join public.service_packages p on p.id=s.package_id "
            + "left join public.invoices i on i.subscription_id=s.id where s.id=?";

  public static final String Q_1538 =
      "select * from public.service_packages where is_active=true order by price asc";

  public static final String Q_1569 =
      "select * from public.tenant_subscriptions where id=?";

  public static final String Q_1588 =
      "insert into public.invoices(tenant_id,subscription_id,invoice_number,amount,due_date,created_at)"
                + " values(?,?,?,?,?,?) returning id";

  public static final String Q_1597 =
      "select code,display_name,admin_email from public.tenants where id=?";

  public static final String Q_1669 =
      "update public.invoices set status=?,paid_at=case when ?='PAID' then now() else paid_at"
            + " end,updated_at=now() where id=? and status in ('PENDING','FAILED')";

  public static final String Q_1681 =
      "select tenant_id,status from public.invoices where id=?";

  public static final String Q_1716 =
      "update public.tenants set db_host=null,db_port=null,db_name=null,db_user=null,"
          + "db_password_encrypted=null,updated_at=now() where id=?";

  public static final String Q_1720 =
      "select i.id,i.invoice_number,i.amount,i.due_date,i.paid_at,i.status,i.created_at,"
                + "i.subscription_id,i.tenant_id,t.code tenant_code,t.display_name,"
                + "s.start_date,s.end_date,p.package_name from public.invoices i join"
                + " public.tenants t on t.id=i.tenant_id left join public.tenant_subscriptions s"
                + " on s.id=i.subscription_id left join public.service_packages p on p.id=s.package_id"
                + " where i.id=?";

  public static final String Q_1731 =
      "select table_name from information_schema.tables where table_schema=? and"
                  + " table_type='BASE TABLE' and table_name <> 'flyway_schema_history' order by table_name";

  public static final String Q_1733 =
      "select id,txn_ref,gateway_txn_no,amount,bank_code,response_code,status,pay_date,created_at,raw_response"
            + " from public.payment_transactions where invoice_id=? order by created_at desc";

  public static final String Q_1789 =
      "insert into"
                  + " public.tenant_backups(tenant_id,status,backup_type,file_key,file_name,file_size_bytes,checksum_sha256,file_content,completed_at,created_by_admin_id,schema_version)"
                  + " values(?,'SUCCESS','FULL',?,?,?,?,?,now(),?,?) returning id";

  public static final String Q_1814 =
      "insert into"
              + " public.restore_uploads(id,tenant_id,file_content,tenant_code,checksum_sha256,expires_at)"
              + " values(?,?,?,?,?,now()+interval '30 minutes')";

  public static final String Q_1843 =
      "update public.tenant_backups set backup_type='PRE_RESTORE' where id=(select max(id) from"
            + " public.tenant_backups where tenant_id=?)";

  public static final String Q_1859 =
      "delete from public.restore_uploads where id=?::uuid";

  public static final String Q_1881 =
      "select file_content,checksum_sha256 from public.restore_uploads where id=?::uuid and"
                  + " tenant_id=? and expires_at>now()";

  public static final String Q_1887 =
      "update public.tenant_backups set backup_type='PRE_RESTORE' where id=(select max(id) from"
            + " public.tenant_backups where tenant_id=?)";

  public static final String Q_1908 =
      "select table_name from information_schema.tables where table_schema=? "
                          + "and table_type='BASE TABLE' and table_name <> 'flyway_schema_history'";

  public static final String Q_1912 =
      "select file_content,tenant_id from public.tenant_backups where id=? and"
                  + " tenant_id=? and status='SUCCESS'";

  public static final String Q_1958 =
      "select code from public.tenants where id=?";

  public static final String Q_2016 =
      "select p.* from public.tenants x join public.service_packages p on p.id=x.package_id where x.id=?";

  public static final String Q_2036 =
      "update public.tenants set schema_version=? where id=? and schema_version is distinct from ?";

  public static final String Q_2066 =
      "insert into public.tenant_schema_upgrades(run_code,tenant_id,from_version,target_version,status,triggered_by_admin_id) "
              + "values(?::uuid,?,?,?,'RUNNING',?)";

  public static final String Q_2121 =
      "select id,code,display_name from public.tenants where status<>'DELETED' "
                + "and (?::text is null or code ilike ? or display_name ilike ?) order by code";

  public static final String Q_2127 =
      "select ai_call_count,knowledge_chunk_count from public.tenant_usages where tenant_id=? and usage_month=?";

  public static final String Q_2167 =
      "select count(*) from public.tenant_backups where tenant_id=?";

  public static final String Q_2178 =
      "select id,code,display_name,status from public.tenants order by id";

  public static final String Q_2183 =
      "select id,run_code as \"runCode\",tenant_id as \"tenantId\",from_version as \"fromVersion\","
              + "target_version as \"targetVersion\",to_version as \"toVersion\",status,failed_script as \"failedScript\","
              + "error_message as \"errorMessage\",started_at as \"startedAt\",finished_at as \"finishedAt\",duration_ms as \"durationMs\" "
              + "from public.tenant_schema_upgrades where tenant_id=? order by started_at desc,id desc limit 1";

  public static final String Q_2208 =
      "select id,code from public.tenants where id=?";

  public static final String Q_2217 =
      "select id from public.tenants where code=?";

  public static final String Q_2219 =
      "select count(*) from public.tenant_subscriptions where tenant_id=?";

  public static final String Q_2228 =
      "select count(*) from public.invoices where tenant_id=? and status in ('PENDING','PROCESSING','FAILED')";

  public static final String Q_2236 =
      "select id from public.tenants where code=?";

  public static final String Q_2249 =
      "select b.id,b.backup_type as \"backupType\",b.status,b.file_name as \"fileName\","
            + "b.file_size_bytes as \"fileSizeBytes\",b.schema_version as \"schemaVersion\","
            + "b.created_at as \"startedAt\",b.created_by_admin_id as \"createdById\","
            + "a.full_name as \"createdByName\" from public.tenant_backups b "
            + "left join public.system_admins a on a.id=b.created_by_admin_id "
            + "where b.tenant_id=? order by b.created_at desc,b.id desc limit ? offset ?";

  public static final String Q_2273 =
      "select pt.invoice_id,i.invoice_number,coalesce(pt.pay_date,pt.created_at) occurred_at"
            + " from public.payment_transactions pt join public.invoices i on i.id=pt.invoice_id"
            + " where pt.status='SUSPICIOUS' and coalesce(pt.pay_date,pt.created_at)>=now()-(? * interval '1 day')";

  public static final String Q_2277 =
      "insert into public.payment_transactions(invoice_id,txn_ref,amount,bank_code,status)"
            + " values(?,?,?,?,'INITIATED')";

  public static final String Q_2278 =
      "update public.invoices set status='PROCESSING',updated_at=now() where id=?";

  public static final String Q_2280 =
      "select id,created_at from public.platform_audit_logs where action='SECURITY_ALERT'"
            + " and created_at>=now()-(? * interval '1 day')";

  public static final String Q_2287 =
      "select b.tenant_id,t.code,b.created_at from public.tenant_backups b"
            + " join public.tenants t on t.id=b.tenant_id where b.status='FAILED'"
            + " and b.created_at>=now()-(? * interval '1 day')";

  public static final String Q_2313 =
      "select s.id,row_number() over(order by s.created_at,s.id) as no,p.package_name as \"packageName\",s.start_date as \"startDate\",s.end_date as \"endDate\",s.price,s.status from public.tenant_subscriptions s join public.service_packages p on p.id=s.package_id where s.tenant_id=? order by s.created_at desc,s.id desc limit ? offset ?";

  public static final String Q_2319 =
      "select p.package_name as \"packageName\",s.end_date as \"expireDate\" from public.tenant_subscriptions s join public.service_packages p on p.id=s.package_id where s.tenant_id=? and s.status in ('ACTIVE','PENDING') and s.start_date<=current_date and (s.end_date is null or s.end_date>=current_date) order by s.start_date desc,s.id desc limit 1";

  public static final String Q_2320 =
      "select p.package_name as \"packageName\",null::date as \"expireDate\" from public.tenants t left join public.service_packages p on p.id=t.package_id where t.id=?";

  public static final String Q_2353 =
      "select i.* from public.invoices i join public.tenants t on t.id=i.tenant_id where"
                + " i.invoice_number=? and t.code=?";

  public static final String Q_2386 =
      "update public.payment_transactions set"
              + " status='SUSPICIOUS',response_code=?,raw_response=?,updated_at=now() where id=?";

  public static final String Q_2390 =
      "update public.payment_transactions set"
            + " gateway_txn_no=?,response_code=?,status=?,raw_response=?,pay_date=now(),updated_at=now()"
            + " where id=?";

  public static final String Q_2391 =
      "update public.invoices set status=?,paid_at=case when ? then coalesce(paid_at,now()) else"
            + " paid_at end,updated_at=now() where id=?";

  public static final String Q_2529 =
      "select pt.id,pt.invoice_id,pt.amount,pt.status from public.payment_transactions pt"
                + " where pt.txn_ref=?";

  public static final String Q_2593 =
      "select pt.status,pt.response_code,i.invoice_number from public.payment_transactions pt"
                + " join public.invoices i on i.id=pt.invoice_id where pt.txn_ref=?";

  public static final String Q_2615 =
      "insert into"
            + " public.bulk_import_jobs(id,tenant_code,file_name,total_rows,created_rows,skipped_rows,status,error_details,created_by)"
            + " values(?::uuid,?,?,?,?,?,'COMPLETED',?::jsonb,?)";

  public static final String Q_2724 =
      "select p.max_users from public.tenants t left join lateral"
                + " (select s.package_id from public.tenant_subscriptions s where s.tenant_id=t.id"
                + " and s.status in ('ACTIVE','PENDING') and s.start_date<=current_date"
                + " and (s.end_date is null or s.end_date>=current_date)"
                + " order by s.start_date desc,s.id desc limit 1) active_subscription on true"
                + " join public.service_packages p on p.id=coalesce(active_subscription.package_id,t.package_id)"
                + " where t.code=?";

  public static final String Q_2841 =
      "select to_char(min(created_at),'YYYY-MM') from public.tenants";

  public static final String Q_2842 =
      "select count(*) from public.tenants where status<>'DELETED'";

  public static final String Q_2843 =
      "select count(*) from public.tenants where created_at::date between ? and ?";

  public static final String Q_2845 =
      "select count(*) count,coalesce(sum(amount),0) amount from public.invoices where status in ('PENDING','PROCESSING','FAILED')";

  public static final String Q_2850 =
      "select count(*) from public.tenants where status in ('TERMINATED','DELETED')";

  public static final String Q_2853 =
      "select count(*) from public.tenants where status=?";

  public static final String Q_2878 =
      "select coalesce(sum(amount) filter(where status='PAID'),0) collected,"
            + "count(*) filter(where status='PAID') paid_count,"
            + "coalesce(sum(amount) filter(where status in ('PENDING','PROCESSING','FAILED')),0) outstanding,"
            + "count(*) filter(where status in ('PENDING','PROCESSING','FAILED') and due_date<current_date) overdue_count,"
            + "count(*) invoice_count from public.invoices where created_at::date between ? and ?";

  public static final String Q_2884 =
      "select coalesce(sum(amount),0) amount,count(*) invoice_count from public.invoices where status='PAID' and paid_at::date between ? and ?";

  public static final String Q_2928 =
      "select coalesce(sum(amount),0) from public.invoices where status='PAID' and paid_at::date between ? and ?";

  public static final String Q_2970 =
      "select p.id package_id,p.package_name,count(t.id) tenant_count from public.service_packages p"
            + " left join public.tenants t on t.status<>'DELETED' and coalesce((select s.package_id"
            + " from public.tenant_subscriptions s where s.tenant_id=t.id"
            + " and s.status in ('ACTIVE','PENDING') and s.start_date<=current_date"
            + " and (s.end_date is null or s.end_date>=current_date)"
            + " order by s.start_date desc,s.id desc limit 1),t.package_id)=p.id"
            + " group by p.id,p.package_name order by p.package_name";

  public static final String Q_2979 =
      "select t.id tenant_id,t.code tenant_code,t.display_name tenant_name,s.end_date expire_date,(s.end_date-current_date) days_left from public.tenants t join public.tenant_subscriptions s on s.tenant_id=t.id and s.status in ('ACTIVE','PENDING') and s.start_date<=current_date and (s.end_date is null or s.end_date>=current_date) where t.status='ACTIVE' and s.end_date between current_date and current_date+30 order by s.end_date";

  public static final String Q_3017 =
      "select p.id package_id,p.package_name,sum(i.amount) amount,count(*) invoice_count from public.invoices i join public.tenant_subscriptions s on s.id=i.subscription_id join public.service_packages p on p.id=s.package_id where i.status='PAID' and i.paid_at::date between ? and ? group by p.id,p.package_name order by sum(i.amount) desc";

  public static final String Q_3024 =
      "select i.id invoice_id,i.invoice_number invoice_no,t.display_name tenant_name,i.amount,i.due_date,"
            + "greatest(current_date-coalesce(i.due_date,current_date),0) overdue_days,i.status from public.invoices i join public.tenants t on t.id=i.tenant_id "
            + "where i.status in ('PENDING','PROCESSING','FAILED') and i.created_at::date between ? and ? order by overdue_days desc,i.due_date";

  public static final String Q_3030 =
      "select id,name from (select id,package_name name from public.service_packages) p order by name";

  public static final String Q_3092 =
      "insert into public.tenant_subscriptions(tenant_id,package_id,start_date,end_date,price,status,note) "
        + "select ?,id,?,?,price,'ACTIVE','Kỳ đầu' from public.service_packages where id=?";

  public static final String Q_3162 =
      "update public.tenants set schema_version=?,updated_at=now() where id=?";

  public static final String Q_3178 =
      "select exists(select 1 from public.service_packages where id=? and"
                    + " is_active=true)";

  public static final String Q_3182 =
      "insert into"
            + " public.tenants(code,display_name,logo_url,primary_color,default_language,status,package_id,"
                + "tax_code,admin_email,phone,address,effective_date,expire_date,admin_username,admin_full_name)"
                + " values(?,?,?,?,?,'PROVISIONING',?,?,?,?,?,?,?,?,?) on conflict (code) do nothing returning id";

  public static final String Q_3186 =
      "select duration_months from public.service_packages where id=?";

  public static final String Q_3199 =
      "update public.tenants set status='ACTIVE',provisioning_error=null,updated_at=now() where id=?";

  public static final String Q_3214 =
      "update public.tenants set status='PROVISION_FAILED',provisioning_error=?,updated_at=now() where id=?";

  public static final String Q_3266 =
      "select id,status from public.tenants where code=? order by id desc limit 1";

  public static final String Q_3297 =
      "update public.tenants set db_host=?,db_port=?,db_name=?,db_user=?,db_password_encrypted=?,updated_at=now() "
            + "where code=?";

  public static final String Q_3308 =
      "update public.tenants set db_host=?,db_port=?,db_name=?,db_user=?,"
            + "db_password_encrypted=?,updated_at=now() where code=?";

  public static final String Q_3354 =
      "select coalesce(p.max_users,10) from public.tenants t "
            + "left join public.service_packages p on p.id=t.package_id where t.code=?";

  public static final String Q_3355 =
      "update public.tenants set db_host=null,db_port=null,db_name=null,db_user=null,"
            + "db_password_encrypted=null,updated_at=now() where id=?";

  public static final String Q_3386 =
      "select coalesce(p.cpu_limit_millicores,250) as cpu_limit_millicores,"
            + "coalesce(p.ram_limit_mb,256) as ram_limit_mb,"
            + "coalesce(p.storage_limit_gb,1) as storage_limit_gb "
            + "from public.tenants t left join public.service_packages p on p.id=t.package_id "
            + "where t.code=?";

  public static final String Q_3452 =
      "update public.tenant_provisioning_steps set state=?,updated_at=now() where tenant_id=? and step_no=?";

  public static final String Q_3479 =
      "update public.tenant_provisioning_steps set state='PENDING',duration_ms=null,updated_at=now() where tenant_id=?";

  public static final String Q_3480 =
      "update public.tenants set status='PROVISIONING',provisioning_error=null,updated_at=now() where id=?";

  public static final String Q_3566 =
      "update public.service_packages set"
            + " package_code=?,package_name=?,description=?,max_users=?,max_departments=?,storage_limit_gb=?,max_form_templates=?,max_tickets_per_month=?,max_ai_calls_per_month=?,max_knowledge_chunks=?,features_json=?,cpu_limit_cores=?,cpu_limit_millicores=?,ram_limit_mb=?,price=?,duration_months=?,is_active=?,updated_at=now()"
            + " where id=?";

  public static final String Q_3579 =
      "update public.service_packages set is_active=?,updated_at=now() where id=?";

  public static final String Q_3589 =
      "select id,code,db_name from public.tenants where status='DELETED' "
            + "and terminated_at is not null and terminated_at < now() - interval '90 days' "
            + "and db_name is not null";

  public static final String Q_3597 =
      "delete from public.service_packages where id=?";

  public static final String Q_3655 =
      "select exists(select 1 from public.service_packages where package_code=?)";

  public static final String Q_3658 =
      "insert into"
                + " public.service_packages(package_code,package_name,description,max_users,max_departments,storage_limit_gb,max_form_templates,max_tickets_per_month,max_ai_calls_per_month,max_knowledge_chunks,features_json,cpu_limit_cores,cpu_limit_millicores,ram_limit_mb,price,duration_months,is_active)"
                + " values(?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?) returning id";

  public static final String Q_3673 =
      "select exists(select 1 from public.service_packages where package_code=? and id<>?)";

  public static final String Q_3731 =
      "select (select count(*) from public.tenant_subscriptions where package_id=?)+(select"
                + " count(*) from public.tenants where package_id=?)";

  public static final String Q_3805 =
      "select count(*) from public.tenant_subscriptions where package_id=?"
                + " and status in ('ACTIVE','PENDING') and start_date<=current_date"
                + " and (end_date is null or end_date>=current_date)";

  public static final String Q_3904 =
      "select p.*, (select count(*) from public.tenant_subscriptions s where"
                + " s.package_id=p.id and s.status in ('ACTIVE','PENDING')"
                + " and s.start_date<=current_date and (s.end_date is null or s.end_date>=current_date))"
                + " as \"activeSubscriptionCount\",(select count(*) from public.tenants t"
                + " where t.status<>'DELETED' and coalesce((select s.package_id from"
                + " public.tenant_subscriptions s where s.tenant_id=t.id"
                + " and s.status in ('ACTIVE','PENDING') and s.start_date<=current_date"
                + " and (s.end_date is null or s.end_date>=current_date)"
                + " order by s.start_date desc,s.id desc limit 1),t.package_id)=p.id) as \"tenantCount\" from"
                + " public.service_packages p where p.id=?";

  public static final String Q_3978 =
      "select t.code from public.tenants t where t.status<>'DELETED' and"
                + " coalesce((select s.package_id from public.tenant_subscriptions s"
                + " where s.tenant_id=t.id and s.status in ('ACTIVE','PENDING')"
                + " and s.start_date<=current_date and (s.end_date is null or s.end_date>=current_date)"
                + " order by s.start_date desc,s.id desc limit 1),t.package_id)=?";

  public static final String Q_4017 =
      "update public.tenants set branding_display_name=?,primary_color=?,updated_at=now() where"
            + " code=?";

  public static final String Q_4028 =
      "update public.tenants set"
            + " branding_display_name=null,logo_url=null,primary_color=null,updated_at=now() where"
            + " code=?";

  public static final String Q_4067 =
      "update public.tenants set logo_url=?,updated_at=now() where code=?";

  public static final String Q_4114 =
      "select code as \"tenantCode\",display_name as"
              + " \"tenantName\",coalesce(branding_display_name,'') as \"displayName\",logo_url as"
              + " \"logoUrl\",primary_color as \"primaryColor\" from public.tenants where code=?";

  public static final String Q_4402 =
      "update public.system_admins set status=? where id=?";

  public static final String Q_4411 =
      "update public.system_admins set failed_login_attempts=0,locked_until=null where id=?";

  public static final String Q_4421 =
      "update public.system_admins set"
            + " password_hash=?,failed_login_attempts=0,locked_until=null,must_change_password=true"
            + " where id=?";

  public static final String Q_4488 =
      "insert into public.platform_audit_logs(actor_admin_id,action,detail)"
              + " values(?,?,?::jsonb)";

  public static final String Q_4501 =
      "select exists(select 1 from public.system_admins where lower(username)=lower(?))";

  public static final String Q_4504 =
      "select exists(select 1 from public.system_admins where lower(email)=lower(?))";

  public static final String Q_4529 =
      "insert into"
                + " public.system_admins(username,password_hash,full_name,email,status,must_change_password)"
                + " values(?,?,?,?,'ACTIVE',true) returning id";

  public static final String Q_4551 =
      "select count(*) from public.system_admins where status='ACTIVE' and id<>?";

  public static final String Q_4579 =
      "select id,username,full_name as \"fullName\",email,status,must_change_password as"
              + " \"mustChangePassword\",failed_login_attempts as"
              + " \"failedLoginAttempts\",locked_until as \"lockedUntil\",last_login_at as"
              + " \"lastLoginAt\",created_at as \"createdAt\" from public.system_admins where id=?";

  public static final String Q_4599 =
      "select count(*) from public.system_admins where id=? and status='ACTIVE'";

  public static final String Q_5755 =
      "select display_name from public.tenants where code=?";

  public static final String Q_5898 =
      "select code from public.tenants where package_id=?";

  public static final String Q_6073 =
      "select code from public.tenants where id=?";
}
