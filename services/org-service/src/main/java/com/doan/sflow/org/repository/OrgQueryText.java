package com.doan.sflow.org.repository;

/**
 * Catalog chuỗi truy vấn dùng bởi service. Service chỉ tham chiếu hằng số; mọi câu
 * truy vấn nằm ở tầng repository.
 */
public final class OrgQueryText {

  private OrgQueryText() {}

  public static final String Q_1 = "select u.id as id,u.fullName as full_name,u.status as status,";
  public static final String Q_2 = "u.department.id as department_id,u.position.id as position_id from User u where u.id=?1";
  public static final String Q_3 = "select ur.role.id from UserRole ur where ur.user.id=?1";
  public static final String Q_4 = "select pr.role.id from PositionRole pr where pr.position.id=?1";
  public static final String Q_5 = "select distinct rp.id.permissionCode from RolePermission rp where rp.id.roleId in ?1";
  public static final String Q_6 = " order by rp.id.permissionCode";
  public static final String Q_7 = "select d.id from Department d where d.managerUserId=?1 order by d.id";
  public static final String Q_8 = "select id,name,parent_id as \"parentId\" from departments";
  public static final String Q_9 = "select id,name from roles";
  public static final String Q_10 = "select id,full_name as \"fullName\" from users";
  public static final String Q_11 = "select d.id as id,d.name as name,d.parent.id as parentId from Department d";
  public static final String Q_12 = " where d.id in ?1 order by d.id";
  public static final String Q_13 = "select r.id as id,r.name as name from Role r where r.id in ?1 order by r.id";
  public static final String Q_14 = "select u.id as id,u.fullName as fullName from User u where u.id in ?1 order by u.id";
  public static final String Q_15 = "select count(r) from Role r where (r.roleCode=?1 or r.name=?2) and r.id in ?3";
  public static final String Q_16 = "select u.position.id from User u where u.id=?1";
  public static final String Q_17 = "select p.*, (select count(*) from public.tenant_subscriptions s where";
  public static final String Q_18 = " (select count(*) from public.tenants t where t.status<>'DELETED' and";
  public static final String Q_19 = " coalesce((select s.package_id from public.tenant_subscriptions s where";
  public static final String Q_20 = " and (s.end_date is null or s.end_date>=current_date) order by s.start_date desc,s.id desc";
  public static final String Q_21 = " limit 1),t.package_id)=p.id) as \"tenantCount\" from";
  public static final String Q_22 = " public.service_packages p where (?::boolean is null or p.is_active=?) and";
  public static final String Q_23 = " (?::text is null or p.package_code ilike ? or p.package_name ilike ?) order by";
  public static final String Q_24 = "select count(u) from User u where u.status not in ('ANONYMIZED','INACTIVE')";
  public static final String Q_25 = "select count(d) from Department d";
  public static final String Q_32 = " order by ";
  public static final String Q_33 = "select count(u) from User u where u.status not in ('ANONYMIZED','INACTIVE')";
  public static final String Q_34 = "select version from \"";
  public static final String Q_35 = "\".flyway_schema_history where success=true and version is not null ";
  public static final String Q_36 = "order by installed_rank desc limit 1";
  public static final String Q_37 = "select count(u) from User u";
  public static final String Q_38 = "select count(t) from Ticket t";
  /** HQL đếm tài liệu RAG qua entity chỉ-đọc (bảng do rag-service tạo lazy). */
  public static final String Q_39 = "select count(k) from KnowledgeDocument k";
  public static final String Q_40 = "update User u set u.email=?1,u.updatedAt=?2 where u.username=?3";
  public static final String Q_41 = "select count(f) from FormTemplate f";
  /** HQL tính tổng dung lượng tệp RAG qua entity chỉ-đọc (bảng do rag-service tạo lazy). */
  public static final String Q_42 = "select coalesce(sum(k.fileSize),0) from KnowledgeFile k";
  public static final String Q_43 = "select count(t) from Ticket t where t.createdAt>=?1 and t.createdAt<?2";
  public static final String Q_44 = "select * from (";
  public static final String Q_45 = "select s.*,p.package_name,";
  public static final String Q_46 = " row_number() over (order by s.created_at,s.id) as period_no,";
  public static final String Q_47 = " from public.tenant_subscriptions s";
  public static final String Q_48 = " join public.service_packages p on p.id=s.package_id";
  public static final String Q_49 = " left join lateral (";
  public static final String Q_50 = "  select i2.id,i2.invoice_number,i2.status from public.invoices i2";
  public static final String Q_51 = "  where i2.subscription_id=s.id and i2.status<>'CANCELLED'";
  public static final String Q_52 = "  order by case when i2.status='PAID' then 0 else 1 end,i2.created_at desc,i2.id desc limit 1";
  public static final String Q_53 = " where s.tenant_id=?";
  public static final String Q_54 = ") x order by created_at desc,id desc limit ? offset ?";
  public static final String Q_55 = " where (?::text is null or (case when ?='OVERDUE' then i.status in ('PENDING','PROCESSING') and i.due_date<current_date else i.status=any(string_to_array(?,',')) end))";
  public static final String Q_56 = "select i.id,i.invoice_number,i.amount,i.due_date,i.paid_at,i.status,i.created_at,";
  public static final String Q_57 = "s.start_date,s.end_date,p.package_name from public.invoices i join";
  public static final String Q_58 = " public.tenants t on t.id=i.tenant_id left join public.tenant_subscriptions s";
  public static final String Q_59 = " on s.id=i.subscription_id left join public.service_packages p on p.id=s.package_id";
  public static final String Q_60 = " order by i.created_at desc limit ? offset ?";
  public static final String Q_61 = "select count(*) from public.invoices i join public.tenants t on t.id=i.tenant_id";
  public static final String Q_62 = "select coalesce(sum(i.amount) filter(where i.status='PAID'),0) paid_amount,";
  public static final String Q_63 = "coalesce(sum(i.amount) filter(where i.status in ('PENDING','PROCESSING','FAILED')),0) unpaid_amount,";
  public static final String Q_64 = "count(*) filter(where i.status in ('PENDING','PROCESSING','FAILED') and i.due_date<current_date) overdue_count,";
  public static final String Q_65 = "count(*) filter(where i.status='FAILED') failed_count from public.invoices i join";
  public static final String Q_66 = "select * from ";
  public static final String Q_67 = "insert into ";
  public static final String Q_68 = " where (?::uuid is null or run_code=?::uuid) and (?::bigint is null or tenant_id=?::bigint) and (?::text is null or status=?)";
  public static final String Q_69 = "select id,run_code as \"runCode\",tenant_id as \"tenantId\",from_version as \"fromVersion\",";
  public static final String Q_70 = "from public.tenant_schema_upgrades";
  public static final String Q_71 = " order by id limit ? offset ?";
  public static final String Q_72 = "select count(*) from public.tenant_schema_upgrades";
  public static final String Q_73 = "select i.id,i.invoice_number as \"invoiceNo\",i.amount,i.created_at::date as \"issueDate\",i.due_date as \"dueDate\",i.status,i.paid_at as \"paidAt\",s.id as \"subscriptionId\",s.start_date as \"startDate\",s.end_date as \"endDate\",p.package_name as \"packageName\" from public.invoices i left join public.tenant_subscriptions s on s.id=i.subscription_id left join public.service_packages p on p.id=s.package_id where i.tenant_id=?";
  public static final String Q_74 = " order by i.created_at desc,i.id desc limit ? offset ?";
  public static final String Q_75 = "select count(*) from public.invoices i where i.tenant_id=?";
  public static final String Q_76 = "select d.code from Department d where d.code is not null order by d.code";
  public static final String Q_77 = "select r.roleCode from Role r order by r.roleCode";
  public static final String Q_78 = "select count(u) from User u where u.status not in ('ANONYMIZED','INACTIVE')";
  public static final String Q_79 = " where (?::date is null or l.created_at::date>=?::date)";
  public static final String Q_80 = "select l.id,l.actor_admin_id,l.action,l.detail,l.created_at,";
  public static final String Q_81 = "from public.platform_audit_logs l left join public.system_admins a on a.id=l.actor_admin_id ";
  public static final String Q_82 = "left join public.tenants t on t.id=case when l.detail->>'tenantId' ~ '^[0-9]+$' then (l.detail->>'tenantId')::bigint end";
  public static final String Q_83 = " order by l.created_at desc,l.id desc limit ? offset ?";
  public static final String Q_84 = "select count(*) from public.platform_audit_logs l";
  public static final String Q_85 = "select duration_months from public.service_packages where id=?";
  public static final String Q_86 = "select count(u) from User u where u.status not in ('ANONYMIZED','INACTIVE')";
  public static final String Q_87 = "(l.actorUserId in (select u.id from User u where lower(u.fullName) like lower(?";
  public static final String Q_88 = " where ";
  public static final String Q_89 = "select l.id as id,l.actorUserId as actorUserId,l.action as action,";
  public static final String Q_90 = " from TenantAuditLog l";
  public static final String Q_91 = " order by l.createdAt desc,l.id desc";
  public static final String Q_92 = "select count(l) from TenantAuditLog l";
  public static final String Q_93 = "select u.id as id,u.fullName as fullName from User u where u.id in ?1";
  public static final String Q_94 = "select count(rp) from RolePermission rp where rp.id.permissionCode=?1 and rp.id.roleId in ?2";
  public static final String Q_95 = "update Delegation d set d.status='CANCELLED' where d.status='ACTIVE'";
  public static final String Q_96 = "select t.ticketCode as ticketCode,f.name as title,t.submittedAt as submittedAt";
  public static final String Q_97 = " from Ticket t left join FormTemplate f on f.id=t.formId";
  public static final String Q_98 = " where t.submitterId=?1 order by t.submittedAt desc nulls last,t.id desc";
  public static final String Q_99 = "select count(ts) from TicketStep ts where ts.assigneeUserId=?1 and ts.actionAt is not null";
  public static final String Q_100 = "select d.id as id,d.status as status,d.startDate as startDate,d.endDate as endDate,";
  public static final String Q_101 = " target.fullName as delegateName from Delegation d left join User target";
  public static final String Q_102 = " on target.id=d.delegateId where d.delegatorId=?1";
  public static final String Q_103 = " order by d.startDate desc,d.id desc";
  public static final String Q_104 = "select n.id as id,n.type as type,n.title as title,n.createdAt as createdAt";
  public static final String Q_105 = " from Notification n where n.userId=?1 order by n.createdAt desc";
  public static final String Q_106 = "select count(r) from Role r where r.isSystem=true and r.id in ?1";
  public static final String Q_107 = "select count(distinct u) from User u where u.status='ACTIVE' and u.id<>?1";
  public static final String Q_108 = " and (u.id in (select ur.user.id from UserRole ur join ur.role r where r.isSystem=true)";
  public static final String Q_109 = " or u.position.id in (select pr.position.id from PositionRole pr join pr.role r";
  public static final String Q_110 = " where r.isSystem=true))";
  public static final String Q_111 = " where (?::text is null or a.status=?) and (?::text is null or lower(a.username) like";
  public static final String Q_112 = "select a.id,a.username,a.full_name as \"fullName\",a.email,a.status,a.last_login_at as";
  public static final String Q_113 = " from public.system_admins a";
  public static final String Q_114 = " order by a.created_at desc,a.id desc limit ? offset ?";
  public static final String Q_115 = "select count(*) from public.system_admins a";
  public static final String Q_116 = "select l.id as id,l.levelName as levelName,l.levelOrder as levelOrder,";
  public static final String Q_117 = "l.description as description,(select count(d) from Department d where";
  public static final String Q_118 = " d.orgLevel.id=l.id) as departmentCount from OrgLevel l order by l.levelOrder";
  public static final String Q_119 = "select l.id from OrgLevel l order by l.levelOrder";
  public static final String Q_120 = "l.description as description from OrgLevel l where l.id=?1";
  public static final String Q_121 = "select d.id as id,d.code as deptCode,d.name as deptName,d.description as description,";
  public static final String Q_122 = "(select count(u) from User u where u.department.id=d.id";
  public static final String Q_123 = "(select count(c) from Department c where c.parent.id=d.id) as childCount,";
  public static final String Q_124 = "d.sortOrder as sortOrder from Department d";
  public static final String Q_125 = " left join d.orgLevel l left join d.parent p";
  public static final String Q_126 = " left join User m on m.id=d.managerUserId";
  public static final String Q_127 = " left join User dm on dm.id=d.deputyManagerUserId";
  public static final String Q_128 = " order by d.name,d.id";
  public static final String Q_129 = " from Department d left join d.orgLevel l left join d.parent p";
  public static final String Q_130 = "(select count(u) from User u where u.department.id=d.id and (u.status is null or u.status<>'ANONYMIZED')) as memberCount,";
  public static final String Q_131 = "(select count(c) from Department c where c.parent.id=d.id) as childCount";
  public static final String Q_132 = "select count(d)";
  public static final String Q_133 = " from Department d left join d.orgLevel l where d.id=?1";
  public static final String Q_134 = "select count(u) from User u where u.department.id=?1 and (u.status is null or u.status<>'ANONYMIZED')";
  public static final String Q_135 = "update User u set u.department=null where u.department.id=?1 and u.status='ANONYMIZED'";
  public static final String Q_136 = "select u.id as id,u.username as username,u.fullName as full_name,u.email as email,";
  public static final String Q_137 = "u.status as status from User u where u.department.id=?1 order by u.fullName,u.id";
  public static final String Q_138 = "select p.id as id,p.name as name,p.description as description from Position p order by p.name,p.id";
  public static final String Q_139 = " where p.department.id=?1 or p.department is null";
  public static final String Q_140 = " order by p.rankLevel,p.name,p.id";
  public static final String Q_141 = "select p.id from Position p";
  public static final String Q_142 = "select count(p) from Position p";
  public static final String Q_143 = "select p.id as id,p.positionCode as positionCode,p.name as positionName,";
  public static final String Q_144 = "(select count(u) from User u where u.position.id=p.id and (u.status is null or u.status<>'ANONYMIZED')) as holderCount";
  public static final String Q_145 = " from Position p left join p.department d where p.id=?1";
  public static final String Q_146 = "select r.id as id,r.name as roleName from PositionRole pr join pr.role r";
  public static final String Q_147 = " where pr.position.id=?1 order by r.name,r.id";
  public static final String Q_148 = "select p.id as id,p.name as name,p.description as description from Position p where p.id=?1";
  public static final String Q_149 = "delete from PositionRole pr where pr.position.id=?1";
  public static final String Q_151 = "select count(pr) from PositionRole pr where pr.id.positionId=?1 and pr.id.roleId=?2";
  public static final String Q_152 = "select u.id from User u where u.position.id=?1";
  public static final String Q_153 = "select count(u) from User u where u.position.id=?1 and (u.status is null or u.status<>'ANONYMIZED')";
  public static final String Q_154 = "update User u set u.position=null where u.position.id=?1 and u.status='ANONYMIZED'";
  public static final String Q_155 = "select r.id as id,r.name as name,r.description as description,r.isSystem as is_system from Role r order by r.name";
  public static final String Q_156 = "select r.id from Role r order by ";
  public static final String Q_157 = "select count(r) from Role r";
  public static final String Q_158 = "select r.id as id,r.roleCode as roleCode,r.name as roleName,r.description as description,";
  public static final String Q_159 = "r.isSystem as isSystem,r.createdAt as createdAt from Role r where r.id=?1";
  public static final String Q_160 = "select count(rp) from RolePermission rp where rp.id.roleId=?1";
  public static final String Q_161 = "select ur.id.userId from UserRole ur where ur.role.id=?1 and (ur.user.status is null or ur.user.status<>'ANONYMIZED')";
  public static final String Q_162 = "select u.id from User u, PositionRole pr where pr.role.id=?1 and pr.position.id=u.position.id and (u.status is null or u.status<>'ANONYMIZED')";
  public static final String Q_163 = "select r.id as id,r.name as name,r.description as description,r.isSystem as is_system from Role r where r.id=?1";
  public static final String Q_164 = "select rp.id.permissionCode from RolePermission rp where rp.id.roleId=?1 order by rp.id.permissionCode";
  public static final String Q_165 = "select ur from UserRole ur join ur.user u where ur.role.id=?1 and u.status='ANONYMIZED'";
  public static final String Q_166 = "delete from PositionRole pr where pr.role.id=?1";
  public static final String Q_167 = " where u.status in ";
  public static final String Q_168 = " and (u.id in (select ur.id.userId from UserRole ur where ur.role.id in ";
  public static final String Q_169 = ") or u.id in (select x.id from User x, PositionRole pr where pr.role.id in ";
  public static final String Q_170 = "select u.id as id,u.username as username,u.fullName as fullName,u.email as email,";
  public static final String Q_171 = " from User u left join u.department d left join u.position p";
  public static final String Q_172 = "select ur.id.userId as userId,r.id as roleId,r.name as roleName from UserRole ur";
  public static final String Q_173 = " join ur.role r where ur.id.userId in ";
  public static final String Q_174 = "select u.id as userId,r.id as roleId,r.name as roleName from User u, PositionRole pr, Role r";
  public static final String Q_175 = " where r.id=pr.role.id and pr.position.id=u.position.id and u.id in ";
  public static final String Q_176 = " from User u left join u.department d left join u.position p where u.id=?1";
  public static final String Q_177 = "select pr.id.roleId from PositionRole pr where pr.position.id =";
  public static final String Q_178 = " (select u.position.id from User u where u.id=?2)";
  public static final String Q_179 = "select r.id as id,r.name as roleName from Role r";
  public static final String Q_180 = " where r.id in (select ur.id.roleId from UserRole ur where ur.id.userId=?1)";
  public static final String Q_181 = ") order by r.id";
  public static final String Q_182 = "select distinct rp.id.permissionCode from RolePermission rp";
  public static final String Q_183 = " where rp.id.roleId in (select ur.id.roleId from UserRole ur where ur.id.userId=?1)";
  public static final String Q_184 = "select d.id as id,d.name as deptName,";
  public static final String Q_185 = "(select count(m) from User m where m.department.id=d.id";
  public static final String Q_186 = " from Department d where d.managerUserId=?1 order by d.id";
  public static final String Q_187 = "select count(t) from Ticket t where t.submitterId=?1 and t.status<>'DRAFT'";
  public static final String Q_188 = "select count(s) from TicketStep s where s.assigneeUserId=?1";
  public static final String Q_189 = "select count(u) from User u where lower(u.username)=lower(?1) and u.status<>'ANONYMIZED'";
  public static final String Q_190 = "select count(u) from User u where lower(u.email)=lower(?1) and u.status<>'ANONYMIZED'";
  public static final String Q_191 = "delete from UserRole ur where ur.id.userId=?1";
  public static final String Q_192 = "select u.id as id,u.username as username,u.fullName as fullName,u.status as status,";
  public static final String Q_193 = "u.updatedAt as updatedAt from User u where u.status='ANONYMIZED'";
  public static final String Q_194 = " order by u.updatedAt desc,u.id desc";
  public static final String Q_195 = "delete from UserRole ur where ur.id.userId=?1 and ur.id.roleId=?2";
  public static final String Q_197 = "select count(ur) from UserRole ur where ur.id.userId=?1 and ur.id.roleId=?2";
  public static final String Q_198 = "delete from RolePermission rp where rp.id.roleId=?1";
  public static final String Q_199 = "select ur.id.userId from UserRole ur where ur.role.id=?1";
  public static final String Q_200 = "select u.id from User u, PositionRole pr where pr.role.id=?1 and pr.position.id=u.position.id";
  public static final String Q_201 = "select pg_advisory_xact_lock(hashtext('sflow.department-code'), hashtext(lower(?1)))";
  // Upsert nguyên tử (check-then-insert có thể đụng khoá trùng khi chạy đồng thời).
  public static final String Q_150 =
      "insert into position_roles(position_id,role_id) values(?1,?2) on conflict do nothing";
  public static final String Q_196 =
      "insert into user_roles(user_id,role_id) values(?1,?2) on conflict do nothing";

  // Metadata/chạy trên CSDL do TenantContext định tuyến — không được gọi qua master EM.
  public static final String Q_TENANT_TABLE_EXISTS =
      "select exists(select 1 from information_schema.tables"
          + " where table_schema=current_schema() and lower(table_name)=lower(?1))";
  public static final String Q_TENANT_FLYWAY_TABLE_EXISTS =
      "select exists(select 1 from information_schema.tables"
          + " where table_schema=?1 and table_name='flyway_schema_history')";
  public static final String Q_TENANT_FLYWAY_LATEST_PREFIX = "select version from \"";
  public static final String Q_TENANT_FLYWAY_LATEST_SUFFIX =
      "\".flyway_schema_history where success=true and version is not null"
          + " order by installed_rank desc limit 1";
  public static final String Q_TENANT_BASE_TABLES_ORDERED =
      "select table_name from information_schema.tables where table_schema=?1"
          + " and table_type='BASE TABLE' and table_name not in ('flyway_schema_history','rag_schema_version') order by table_name";
  public static final String Q_TENANT_BASE_TABLES =
      "select table_name from information_schema.tables where table_schema=?1"
          + " and table_type='BASE TABLE' and table_name not in ('flyway_schema_history','rag_schema_version')";

  public static final String Q_CLUSTER_AVAILABLE_EXTENSIONS =
      "select name from pg_available_extensions where name in ('vector', 'unaccent')";
  public static final String Q_CLUSTER_CREATE_EXTENSION_VECTOR =
      "CREATE EXTENSION IF NOT EXISTS vector";
  public static final String Q_CLUSTER_CREATE_EXTENSION_UNACCENT =
      "CREATE EXTENSION IF NOT EXISTS unaccent";
}
