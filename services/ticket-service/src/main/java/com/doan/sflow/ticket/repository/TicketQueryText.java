package com.doan.sflow.ticket.repository;

/**
 * Catalog chuỗi truy vấn dùng bởi service. Service chỉ tham chiếu hằng số; mọi câu
 * truy vấn nằm ở tầng repository.
 */
public final class TicketQueryText {

  private TicketQueryText() {}

  public static final String Q_1 = "select coalesce(sum(a.fileSize),0) from TicketAttachment a";
  public static final String Q_2 = "select new map(s.id as id,s.name as name,s.stepType as step_type,";
  public static final String Q_3 = " from WorkflowStep s where s.workflow.id=?1 order by s.stepOrder";
  public static final String Q_4 = "select f.formCode from FormTemplate f where f.id=?1";
  public static final String Q_5 = "select u.fullName from User u where u.id=?1";
  public static final String Q_6 = "select new map(f.fieldKey as field_key,f.fieldType as field_type,f.required as required,";
  public static final String Q_7 = "f.validationRules as validation_rules,f.options as options) from FormField f";
  public static final String Q_8 = " where f.form.id=?1 order by f.sortOrder,f.id";
  public static final String Q_9 = "select count(a) from TicketAttachment a where a.ticketId=?1 and a.fieldKey=?2";
  public static final String Q_10 = "select d.delegateId from Delegation d where d.delegatorId=?1 and d.status='ACTIVE'";
  public static final String Q_11 = " and d.startDate<=?2 and d.endDate>=?2 order by d.id desc";
  public static final String Q_12 = " where (t.submitterId=";
  public static final String Q_13 = " or exists(select 1 from TicketStep s where s.ticketId=t.id and s.assigneeUserId=";
  public static final String Q_14 = "select count(t) from Ticket t";
  public static final String Q_15 = " where ";
  public static final String Q_16 = "select new map(t.id as id,t.ticketCode as ticketCode,t.formId as formId,";
  public static final String Q_17 = " from Ticket t";
  public static final String Q_18 = " order by t.createdAt desc,t.id desc";
  public static final String Q_19 = " where s.status='PENDING' and s.stepOrder=(select min(x.stepOrder) from TicketStep x";
  public static final String Q_20 = " where x.ticketId=t.id and x.status='PENDING')";
  public static final String Q_21 = " from Ticket t join TicketStep s on s.ticketId=t.id";
  public static final String Q_22 = " join User u on u.id=t.submitterId";
  public static final String Q_23 = "select d.id from Department d where d.managerUserId=?1";
  public static final String Q_24 = " where 1=1";
  public static final String Q_25 = " and exists(select 1 from User u where u.id=t.submitterId and u.department.id in ";
  public static final String Q_26 = "select new map(t.id as id,t.ticketCode as ticketCode,t.formId as formId,s.id as stepId,";
  public static final String Q_27 = " from Ticket t, TicketStep s, WorkflowStep ws";
  public static final String Q_28 = " where s.ticketId=t.id and ws.id=s.workflowStepId and s.status='PENDING'";
  public static final String Q_29 = " order by case when t.submittedAt is null then 1 else 0 end,t.submittedAt,t.id";
  public static final String Q_30 = "select s from TicketStep s where s.ticketId=?1 and s.status='PENDING'";
  public static final String Q_31 = " order by s.stepOrder";
  public static final String Q_32 = "select s from TicketStep s where s.ticketId=?1 and s.assigneeUserId=?2";
  public static final String Q_33 = " and s.status='PENDING' order by s.stepOrder";
  public static final String Q_34 = "select new map(f.fieldType as field_type,f.validationRules as validation_rules)";
  public static final String Q_35 = " from FormField f where f.form.id=?1 and f.fieldKey=?2";
  public static final String Q_36 = "select p.rankLevel from User u left join u.position p where u.id=?1";
  public static final String Q_37 = "select s.assigneeUserId from TicketStep s where s.ticketId=?1 and s.actionAt is not null";
  public static final String Q_38 = "select new map(u.id as id,u.fullName as fullName,u.username as username,";
  public static final String Q_39 = "p.rankLevel as rankLevel,(select count(s) from TicketStep s";
  public static final String Q_40 = " where s.assigneeUserId=u.id and s.status='PENDING') as openStepCount)";
  public static final String Q_41 = " from User u left join u.department d left join u.position p";
  public static final String Q_42 = " where u.status='ACTIVE' and u.id<>?1 order by case when p.rankLevel is null then 1 else 0 end,";
  public static final String Q_43 = "select count(s) from TicketStep s where s.ticketId=?1";
  public static final String Q_44 = "select s from TicketStep s where s.ticketId=?1 and s.stepOrder>?2";
  public static final String Q_45 = "select new map(u.id as id,u.fullName as fullName,u.avatarUrl as avatarUrl,";
  public static final String Q_46 = "(select count(s) from TicketStep s where s.assigneeUserId=u.id and s.status='PENDING')";
  public static final String Q_47 = " as openStepCount) from User u left join u.department d left join u.position p";
  public static final String Q_48 = " where u.status='ACTIVE' and u.id<>";
  public static final String Q_49 = " and exists(select 1 from RolePermission rp where rp.id.permissionCode='TICKET_APPROVE'";
  public static final String Q_50 = " and (rp.role.id in (select ur.role.id from UserRole ur where ur.user.id=u.id)";
  public static final String Q_51 = " or rp.role.id in (select pr.role.id from PositionRole pr where pr.position.id=u.position.id)))";
  public static final String Q_52 = " order by (select count(s) from TicketStep s where s.assigneeUserId=u.id";
  public static final String Q_53 = "select s from TicketStep s where s.status='PENDING' order by s.ticketId,s.stepOrder,s.id";
  public static final String Q_54 = "select new map(w.id as id,w.name as name) from WorkflowStep w";
  public static final String Q_55 = "select new map(t.id as ticketId,coalesce(t.ticketCode,'T-'||t.id) as ticketCode,";
  public static final String Q_56 = "t.createdAt as createdAt) from Ticket t";
  public static final String Q_57 = " left join FormTemplate f on f.id=t.formId left join User u on u.id=t.submitterId";
  public static final String Q_58 = " where t.status='PENDING'";
  public static final String Q_59 = "select count(t) from Ticket t where t.submitterId=?1 and t.status in ('PENDING','REVISION_REQUESTED')";
  public static final String Q_60 = "select count(t) from Ticket t where t.submitterId=?1 and t.status='REVISION_REQUESTED'";
  public static final String Q_61 = "select count(t) from Ticket t where t.submitterId=?1 and t.status<>'DRAFT'";
  public static final String Q_62 = "(select w.name from TicketStep s left join WorkflowStep w on w.id=s.workflowStepId";
  public static final String Q_63 = " where s.ticketId=t.id and s.status='PENDING' order by s.stepOrder) as stepName)";
  public static final String Q_64 = " from Ticket t left join FormTemplate f on f.id=t.formId";
  public static final String Q_65 = " where t.submitterId=?1 and t.status<>'DRAFT'";
  public static final String Q_66 = " order by coalesce(t.submittedAt,t.createdAt) desc";
  public static final String Q_67 = "select new map(d.id as id,d.name as name) from Department d where d.managerUserId=?1";
  public static final String Q_68 = " order by d.sortOrder,d.id";
  public static final String Q_69 = "select count(u) from User u where u.department.id in ?1";
  public static final String Q_70 = "select count(t) from Ticket t, User u where u.id=t.submitterId and u.department.id in ?1";
  public static final String Q_71 = " and t.status='PENDING' and exists(select 1 from TicketStep s where s.ticketId=t.id";
  public static final String Q_72 = " and s.status='PENDING' and s.dueDate<?2 and s.stepOrder=(select min(x.stepOrder)";
  public static final String Q_73 = " from TicketStep x where x.ticketId=t.id and x.status='PENDING'))";
  public static final String Q_74 = "a.fullName as assigneeName,s.dueDate as dueDate) from Ticket t, User u, TicketStep s";
  public static final String Q_75 = " left join User a on a.id=s.assigneeUserId";
  public static final String Q_76 = " where u.id=t.submitterId and u.department.id in ?1 and t.status='PENDING'";
  public static final String Q_77 = " and s.stepOrder=(select min(x.stepOrder) from TicketStep x where x.ticketId=t.id";
  public static final String Q_78 = " and x.status='PENDING') order by s.dueDate";
  public static final String Q_79 = "select count(u) from User u where u.status not in ('ANONYMIZED','INACTIVE')";
  public static final String Q_80 = "select count(d) from Department d";
  public static final String Q_81 = "select count(f) from FormTemplate f where f.status='PUBLISHED'";
  public static final String Q_82 = "coalesce(s.stepName,w.name,'') as stepName) from TicketStep s left join WorkflowStep w on w.id=s.workflowStepId";
  public static final String Q_83 = ", Ticket t";
  public static final String Q_84 = " where t.id=s.ticketId and t.status='PENDING' and s.status='PENDING'";
  public static final String Q_85 = " and s.assigneeUserId=?1 and s.createdFrom='ADMIN_FALLBACK' order by t.createdAt";
  public static final String Q_86 = "select distinct new map(w.id as workflowId,w.name as workflowName) from Workflow w, WorkflowStep s";
  public static final String Q_87 = " where s.workflow.id=w.id and w.status='PUBLISHED' and s.stepType='APPROVAL'";
  public static final String Q_88 = " and s.assignmentStrategy is null order by w.name";
  public static final String Q_89 = "select count(l) from OrgLevel l";
  public static final String Q_90 = "select count(p) from Position p";
  public static final String Q_91 = "select count(w) from Workflow w where w.status='PUBLISHED'";
  public static final String Q_92 = "select new map(c.id as id,c.name as name) from FormCategory c order by c.sortOrder,c.name";
  public static final String Q_93 = "select new map(f.formCode as formCode,f.name as formName,f.id as formId,f.category.id as categoryId) from FormTemplate f";
  public static final String Q_94 = " where f.status='PUBLISHED' order by f.name";
  public static final String Q_95 = " where t.status<>'DRAFT'";
  public static final String Q_96 = "select new map(t.id as id,t.ticketCode as ticketCode,t.status as status,";
  public static final String Q_97 = " from Ticket t join User u on u.id=t.submitterId";
  public static final String Q_98 = " left join Department d on d.id=u.department.id";
  public static final String Q_99 = " left join FormTemplate f on f.id=t.formId";
  public static final String Q_100 = " left join FormCategory c on c.id=f.category.id";
  public static final String Q_101 = " order by case when t.submittedAt is null then 1 else 0 end,t.submittedAt desc,t.id desc";
  public static final String Q_102 = "select new map(f.id as id,f.formCode as formCode,f.name as formName,f.description as description,";
  public static final String Q_103 = "(select count(ff) from FormField ff where ff.form.id=f.id) as fieldCount,";
  public static final String Q_104 = "(select coalesce(sum(case ff.fieldType when 'TEXT' then 0.3 when 'TEXTAREA' then 1.0";
  public static final String Q_105 = " when 'NUMBER' then 0.2 when 'DATE' then 0.3 when 'SELECT' then 0.2";
  public static final String Q_106 = " from FormField ff where ff.form.id=f.id) as estimatedMinutes,";
  public static final String Q_107 = "(select count(t) from Ticket t where t.formId=f.id and t.submitterId=";
  public static final String Q_108 = " from FormTemplate f left join FormCategory fc on fc.id=f.category.id";
  public static final String Q_109 = " where f.status='PUBLISHED' and exists(select 1 from Workflow w";
  public static final String Q_110 = " where f.workflow.id=w.id and w.status='PUBLISHED')";
  public static final String Q_111 = " order by f.name,f.id";
  public static final String Q_112 = "select count(t) from Ticket t where t.status<>'DRAFT' and t.submittedAt>=?1";
  public static final String Q_113 = "select new map(f.id as id,f.formCode as formCode,f.name as formName,";
  public static final String Q_114 = " where f.id=?1 and f.status='PUBLISHED' and exists(select 1 from Workflow w";
  public static final String Q_115 = "select new map(f.id as id,f.fieldKey as field_key,f.label as label,";
  public static final String Q_116 = "f.options as options) from FormField f where f.form.id=?1 order by f.sortOrder,f.id";
  public static final String Q_117 = "d.name as departmentName,p.name as positionName) from User u";
  public static final String Q_118 = " left join Department d on d.id=u.department.id";
  public static final String Q_119 = " left join Position p on p.id=u.position.id where u.id=?1";
  public static final String Q_120 = "s.stepOrder as step_order) from WorkflowStep s where s.workflow.id=?1";
  public static final String Q_121 = "select count(s) from TicketStep s where s.ticketId=?1 and s.actionAt is not null";
  public static final String Q_122 = "update TicketStep s set s.status='SKIPPED' where s.ticketId=?1 and s.status='PENDING'";
  public static final String Q_123 = "select t.submissionRound from Ticket t where t.id=?1";
  public static final String Q_124 = "select new map(t.id as id,t.submissionRound as round,t.data as data) from Ticket t where t.id=?1";
  public static final String Q_125 = "select s from TicketStep s where s.ticketId=?1 and s.status in ('WAITING','PENDING')";
  public static final String Q_126 = " order by s.stepOrder,s.id";
  public static final String Q_127 = "update TicketStep s set s.status='SKIPPED' where s.ticketId=?1";
  public static final String Q_128 = "select new map(l.action as action,l.actorId as actor_id,u.fullName as actor_name,";
  public static final String Q_129 = " from TicketApprovalLog l left join User u on u.id=l.actorId";
  public static final String Q_130 = " left join TicketStep s on s.id=l.stepId";
  public static final String Q_131 = " left join User d on d.id=s.delegatedFromUserId";
  public static final String Q_132 = " left join User target on target.id=l.targetId";
  public static final String Q_133 = " where l.ticketId=?1 order by l.createdAt,l.id";
  public static final String Q_134 = "select new map(s.id as id,s.stepName as step_name,s.comment as comment,";
  public static final String Q_135 = " from TicketStep s left join User u on u.id=s.assigneeUserId";
  public static final String Q_136 = " where s.ticketId=?1 and s.actionAt is not null order by s.stepOrder,s.id";
  public static final String Q_137 = "select f.workflow.id from FormTemplate f where f.id=?1";
  public static final String Q_138 = " and f.workflow.status='PUBLISHED' order by f.workflow.id";
  public static final String Q_139 = "select f.currentVersion from FormTemplate f where f.id=?1 and f.status='PUBLISHED'";
  public static final String Q_140 = "select u.status='ACTIVE' and (u.lockedUntil is null or u.lockedUntil<?2)";
  public static final String Q_141 = " and not exists(select 1 from TicketStep s where s.ticketId=?1 and";
  public static final String Q_142 = " s.assigneeUserId=u.id and s.actionAt is not null) from User u where u.id=?3";
  public static final String Q_143 = "select count(s) from TicketStep s where s.assigneeUserId=?1 and s.status='PENDING'";
  public static final String Q_144 = "select u.id from User u where u.department.id=?1";
  public static final String Q_145 = "select u.id from User u join u.position p where p.rankLevel<=?1";
  public static final String Q_146 = "select u.manager.id from User u where u.id=?1 and u.manager is not null";
  public static final String Q_147 = "select u.department.id from User u where u.id=?1 and u.department is not null";
  public static final String Q_148 = "select new map(d.managerUserId as manager, d.parent.id as parent) from Department d where d.id=?1";
  public static final String Q_149 = "select u.id from User u where u.status='ACTIVE' and (exists(select 1 from UserRole ur";
  public static final String Q_150 = " where ur.user.id=u.id and ur.role.id=?1) or exists(select 1 from PositionRole pr";
  public static final String Q_151 = " where pr.position.id=u.position.id and pr.role.id=?1)) order by u.id";
  public static final String Q_152 = "select u.id from User u where u.department.id=?1 and u.status='ACTIVE' order by u.id";
  public static final String Q_153 = "select u.id from User u join u.position p where p.rankLevel<=?1 and u.status='ACTIVE'";
  public static final String Q_154 = " order by p.rankLevel,u.id";
  public static final String Q_155 = "select new map(d.managerUserId as manager,d.parent.id as parent) from Department d where d.id=?1";
  public static final String Q_156 = "select new map(s.id as id,s.workflowStepId as workflow_step_id,";
  public static final String Q_157 = " where s.ticketId=?1 order by s.stepOrder,s.id";
  public static final String Q_158 = "select new map(a.id as id,a.fileName as fileName,a.fileSize as fileSize,";
  public static final String Q_159 = "u.fullName as fullName,u.avatarUrl as avatarUrl) from TicketAttachment a";
  public static final String Q_160 = " left join User u on u.id=a.uploadedBy where a.ticketId=?1 order by a.id";
  public static final String Q_161 = " from Ticket t, FormTemplate f left join f.category fc";
  public static final String Q_162 = " where f.id=?1 and t.id=?2";
  public static final String Q_163 = "select h.submittedValues from TicketSubmissionHistory h";
  public static final String Q_164 = " where h.id.ticketId=?1 and h.id.submissionRound=?2";
  public static final String Q_165 = "select count(s) from TicketStep s where s.ticketId=?1 and s.assigneeUserId=?2";
  public static final String Q_166 = "select u.department.id from User u where u.id=(select t.submitterId from Ticket t where t.id=?1)";
  public static final String Q_167 = " where n.userId=";
  public static final String Q_168 = "select new map(n.id as id,n.type as type,n.title as title,n.body as content,";
  public static final String Q_169 = " from Notification n";
  public static final String Q_170 = " order by n.createdAt desc,n.id desc";
  public static final String Q_171 = "select count(n) from Notification n";
  public static final String Q_172 = "select count(n) from Notification n where n.userId=?1 and n.isRead=false";
  public static final String Q_173 = "update Notification n set n.isRead=true where n.id=?1 and n.userId=?2";
  public static final String Q_174 = "n.isRead as isRead,n.createdAt as createdAt) from Notification n";
  public static final String Q_175 = " where n.id=?1 and n.userId=?2";
  public static final String Q_176 = "update Notification n set n.isRead=true where n.userId=?1 and n.isRead=false";
  public static final String Q_177 = " and exists(select 1 from FormTemplate ff where ff.id=t.formId and ff.category.id in ";
  public static final String Q_178 = " and t.status='PENDING' and exists(select 1 from TicketStep ox where ox.ticketId=t.id";
  public static final String Q_179 = " and ox.stepOrder=(select min(os.stepOrder) from TicketStep os where os.ticketId=t.id";
  public static final String Q_180 = "t.submittedAt as submittedAt,t.createdAt as createdAt) from Ticket t";
  public static final String Q_181 = " order by case when ";
  public static final String Q_182 = "select s.comment from TicketStep s where s.ticketId=?1 and s.comment is not null";
  public static final String Q_183 = " and trim(s.comment)<>'' order by case when s.actionAt is null then 1 else 0 end,";
  public static final String Q_184 = "select count(rp)>0 from RolePermission rp where rp.id.permissionCode=?1";
  public static final String Q_185 = " and (exists(select 1 from UserRole ur where ur.role.id=rp.role.id and ur.user.id=?2)";
  public static final String Q_186 = " or exists(select 1 from PositionRole pr, User u where pr.role.id=rp.role.id";
  public static final String Q_187 = "select count(r)>0 from Role r where (r.roleCode=?1 or r.name=?2)";
  public static final String Q_188 = " and (exists(select 1 from UserRole ur where ur.role.id=r.id and ur.user.id=?3)";
  public static final String Q_189 = " or exists(select 1 from PositionRole pr, User u where pr.role.id=r.id";
  public static final String Q_190 = "select count(r)>0 from Role r where r.isSystem=true";
  public static final String Q_191 = " and (exists(select 1 from UserRole ur where ur.role.id=r.id and ur.user.id=?1)";
  public static final String Q_192 = "select u.status='ACTIVE' from User u where u.id=?1";
  public static final String Q_193 = "select ur.role.id from UserRole ur where ur.user.id=?1";
  public static final String Q_194 = "select pr.role.id from PositionRole pr, User u where pr.position.id=u.position.id and u.id=?1";
  public static final String Q_195 = "select s from TicketStep s where s.ticketId=?1 order by s.stepOrder";
  public static final String Q_196 = "select d.id from Department d where d.parent.id=?1";
  public static final String Q_197 = "select u.department.id from User u where u.id=?1";
  public static final String Q_198 = "select u.manager.id from User u where u.id=?1";
  public static final String Q_199 = "select count(d)>0 from Delegation d where d.id=?1 and d.delegateId=?2 and d.delegatorId=?3";
  public static final String Q_200 = "select ur.user.id from UserRole ur where ur.role.id=?1 order by ur.user.id";
  public static final String Q_201 = "select u.id from User u, PositionRole pr where pr.role.id=?1 and pr.position.id=u.position.id";
  public static final String Q_202 = " order by u.id";
  public static final String Q_203 = "exists(select 1 from RolePermission rp where rp.id.permissionCode='TICKET_APPROVE'";
  public static final String Q_204 = "select new map(d.id as id,d.delegateId as toUserId,u.fullName as toFullName,";
  public static final String Q_205 = " from Delegation d, User u where u.id=d.delegateId and d.delegatorId=?1";
  public static final String Q_206 = " order by d.startDate desc,d.id desc";
  public static final String Q_207 = "select count(s) from TicketStep s, Ticket t where t.id=s.ticketId";
  public static final String Q_208 = "select count(rp) from RolePermission rp where rp.id.permissionCode='DELEGATION_MANAGE'";
  public static final String Q_209 = " and (rp.role.id in (select ur.role.id from UserRole ur where ur.user.id=?1)";
  public static final String Q_210 = " or rp.role.id in (select pr.role.id from PositionRole pr, User u";
  public static final String Q_211 = " where u.position.id=pr.position.id and u.id=?2))";
  public static final String Q_212 = "select new map(d.id as id,d.delegatorId as fromId,owner.fullName as fromName,";
  public static final String Q_213 = " from Delegation d, User owner, User delegate where owner.id=d.delegatorId";
  public static final String Q_214 = " order by d.startDate ";
  public static final String Q_215 = "select count(s) from TicketStep s where s.delegatedFromUserId=?1";
  public static final String Q_216 = "select new map(u.id as id,u.username as username,u.fullName as fullName,u.email as email,";
  public static final String Q_217 = " order by u.fullName,u.id";
  public static final String Q_218 = "update TicketStep s set s.assigneeUserId=s.delegatedFromUserId,";
  public static final String Q_219 = " where s.delegatedFromUserId=?2 and s.assigneeUserId=?3";
  public static final String Q_220 = "select count(s) from TicketStep s where s.delegatedFromUserId=?1 and s.assigneeUserId=?2";
  public static final String Q_221 = "select new map(d.id as id,d.delegatorId as delegatorId,d.delegateId as toUserId,";
  public static final String Q_222 = " from Delegation d, User u where u.id=d.delegateId and d.id=?1";
  public static final String Q_223 = "select count(rp)>0 from RolePermission rp";
  public static final String Q_224 = " where rp.id.permissionCode='TICKET_APPROVE'";
  public static final String Q_225 = " where u.position.id=pr.position.id and u.id=?1))";
  public static final String Q_226 = " and exists(select 1 from User x where x.id=?1 and x.status='ACTIVE')";
  public static final String Q_227 = "select count(d) from Delegation d where d.delegatorId=?1 and d.status='ACTIVE'";
  public static final String Q_228 = "select d.delegateId from Delegation d where d.delegatorId=";

  // BE-99: bước không giải được người thì giao quản trị doanh nghiệp (được bảng điều khiển đếm
  // qua created_from='ADMIN_FALLBACK'); vẫn cho phép ghi đè khi bước chưa có người giữ.
  public static final String Q_229 =
      "select u.id from User u where u.status='ACTIVE' and ("
          + "exists(select 1 from UserRole ur, Role r where ur.user.id=u.id and ur.role.id=r.id"
          + " and (r.roleCode='TENANT_ADMIN' or r.name='TENANT_ADMIN'))"
          + " or exists(select 1 from PositionRole pr, User holder, Role r"
          + " where holder.id=u.id and pr.position.id=holder.position.id and pr.role.id=r.id"
          + " and (r.roleCode='TENANT_ADMIN' or r.name='TENANT_ADMIN'))) order by u.id";
  // BE-118: dòng hàng đợi phải đúng hợp đồng QueueRow của giao diện, không phải bản đồ
  // nội bộ 6 khoá. Join sẵn mẫu đơn/người gửi/phòng ban để tránh N+1 khi dựng dòng.
  public static final String Q_230 =
      "select new map(t.id as id,t.ticketCode as ticketCode,t.currentVersion as version,"
          + "t.formId as formId,f.name as formName,t.submitterId as submitterId,"
          + "u.fullName as creatorName,u.avatarUrl as creatorAvatar,t.submittedAt as submittedAt,"
          + "t.updatedAt as updatedAt,s.startedAt as startedAt,s.dueDate as dueDate,"
          + "t.priority as priority,t.data as data,ws.name as stepName,"
          + "ws.assignmentValue as assignmentValue,ws.handlingDepartment.id as departmentId,"
          + "d.name as departmentName)";
  public static final String Q_231 =
      " from Ticket t, TicketStep s, WorkflowStep ws, FormTemplate f, User u"
          + " left join ws.handlingDepartment d";
  public static final String Q_232 =
      " where s.ticketId=t.id and ws.id=s.workflowStepId and t.formId=f.id and u.id=t.submitterId"
          + " and t.status='PENDING' and s.status='PENDING' and s.assigneeUserId is null"
          + " and ws.assignmentStrategy='QUEUE' and ws.assignmentType='ROLE'";
  public static final String Q_233 =
      " order by case when s.dueDate is null then 1 else 0 end,s.dueDate,"
          + " case t.priority when 'URGENT' then 0 when 'HIGH' then 1 when 'NORMAL' then 2 else 3 end,"
          + " t.submittedAt,t.id";
  public static final String Q_234 =
      "select new map(ws.id as stepId,ws.assignmentValue as assignmentValue,"
          + "ws.handlingDepartment.id as departmentId,d.name as departmentName)"
          + " from WorkflowStep ws left join ws.handlingDepartment d"
          + " where ws.assignmentStrategy='QUEUE' and ws.assignmentType='ROLE'";

  public static final String Q_48_NO_HOLDER = " where u.status='ACTIVE'";
}
