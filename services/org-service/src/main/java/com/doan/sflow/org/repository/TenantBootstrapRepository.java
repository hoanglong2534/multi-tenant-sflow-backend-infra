package com.doan.sflow.org.repository;

import com.doan.sflow.domain.entity.Department;
import com.doan.sflow.domain.entity.OrgLevel;
import com.doan.sflow.domain.entity.Role;
import com.doan.sflow.domain.entity.RolePermission;
import com.doan.sflow.domain.entity.User;
import com.doan.sflow.domain.entity.UserRole;
import com.doan.sflow.tenancy.TenantDatasource;
import com.doan.sflow.tenancy.TenantDatasourceProvider;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import javax.sql.DataSource;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.orm.jpa.JpaTransactionManager;
import org.springframework.orm.jpa.LocalContainerEntityManagerFactoryBean;
import org.springframework.orm.jpa.SharedEntityManagerCreator;
import org.springframework.orm.jpa.vendor.HibernateJpaVendorAdapter;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Cấp phát dữ liệu khởi tạo trên CSDL tenant vừa tạo bằng JPA. EntityManagerFactory dùng riêng cho
 * từng tenant được dựng từ thông tin kết nối mới nhất, rồi đóng ngay để không giữ mật khẩu cũ.
 */
@Repository
public class TenantBootstrapRepository {

  private final DataSource tenantPool;
  private final boolean databasePerTenant;
  private final ObjectProvider<TenantDatasourceProvider> datasourceProvider;
  private final long bootstrapTimeoutSeconds;

  public TenantBootstrapRepository(
      @Qualifier("tenantPool") DataSource tenantPool,
      @Value("${sflow.tenancy.database-per-tenant:false}") boolean databasePerTenant,
      ObjectProvider<TenantDatasourceProvider> datasourceProvider,
      @Value("${sflow.tenant.bootstrap-timeout-seconds:30}") long bootstrapTimeoutSeconds) {
    this.tenantPool = tenantPool;
    this.databasePerTenant = databasePerTenant;
    this.datasourceProvider = datasourceProvider;
    this.bootstrapTimeoutSeconds = bootstrapTimeoutSeconds;
  }

  public void seedCatalog(String code, String tenantName, List<String> adminPermissions,
      List<String> managerPermissions, List<String> staffPermissions) {
    inTenant(
        code,
        em -> {
          long admin = ensureRole(em, "TENANT_ADMIN", "Quản trị doanh nghiệp", true);
          long manager = ensureRole(em, "MANAGER", "Quản lý", false);
          long staff = ensureRole(em, "STAFF", "Nhân viên", false);
          replacePermissions(em, admin, adminPermissions);
          replacePermissions(em, manager, managerPermissions);
          replacePermissions(em, staff, staffPermissions);
          Long roots =
              em.createQuery(
                      "select d.id from Department d where d.parent is null order by d.id",
                      Long.class)
                  .setMaxResults(1)
                  .getResultStream()
                  .findFirst()
                  .orElse(null);
          if (roots == null) {
            OrgLevel level =
                em.createQuery(
                        "select l from OrgLevel l where l.levelOrder=1", OrgLevel.class)
                    .setMaxResults(1)
                    .getResultStream()
                    .findFirst()
                    .orElseThrow(() -> new IllegalStateException("Missing root org level"));
            Department root = new Department();
            root.setName(tenantName);
            root.setCode("ROOT");
            root.setLevel(1);
            root.setSortOrder(0);
            root.setOrgLevel(level);
            root.setCreatedAt(OffsetDateTime.now());
            em.persist(root);
          }
          return null;
        });
  }

  public Long adminRoleId(String code) {
    return inTenant(
        code,
        em ->
            em.createQuery(
                    "select r.id from Role r where r.roleCode='TENANT_ADMIN' and r.isSystem=true"
                        + " order by r.id",
                    Long.class)
                .setMaxResults(1)
                .getResultStream()
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("Tenant admin role is missing")));
  }

  public Long rootDepartmentId(String code) {
    return inTenant(
        code,
        em ->
            em.createQuery(
                    "select d.id from Department d where d.parent is null order by d.id",
                    Long.class)
                .setMaxResults(1)
                .getResultStream()
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("Root department is missing")));
  }

  public long createAdmin(String code, String username, String passwordHash, String fullName,
      String email, String language, long departmentId, long roleId) {
    return inTenant(
        code,
        em -> {
          List<Long> existing =
              em.createQuery("select u.id from User u where u.username=?1", Long.class)
                  .setParameter(1, username)
                  .getResultList();
          User user;
          if (existing.isEmpty()) {
            user = new User();
            user.setUsername(username);
            user.setDepartment(em.getReference(Department.class, departmentId));
            user.setCreatedAt(OffsetDateTime.now());
          } else {
            user = em.find(User.class, existing.getFirst());
          }
          user.setPasswordHash(passwordHash);
          user.setFullName(fullName);
          user.setEmail(email);
          user.setLanguage(language == null || language.isBlank() ? "vi" : language);
          user.setMustChangePassword(true);
          user.setStatus("ACTIVE");
          user.setUpdatedAt(OffsetDateTime.now());
          if (existing.isEmpty()) em.persist(user);
          Long linked =
              em.createQuery(
                      "select ur.id.userId from UserRole ur where ur.id.userId=?1 and ur.id.roleId=?2",
                      Long.class)
                  .setParameter(1, user.getId())
                  .setParameter(2, roleId)
                  .setMaxResults(1)
                  .getResultStream()
                  .findFirst()
                  .orElse(null);
          if (linked == null) {
            // @MapsId cần association, không chỉ embedded id; giữ idempotent như câu insert ... on conflict do nothing cũ.
            em.persist(
                UserRole.builder()
                    .id(new UserRole.UserRoleId(user.getId(), roleId))
                    .user(user)
                    .role(em.getReference(Role.class, roleId))
                    .build());
          }
          return user.getId();
        });
  }

  private long ensureRole(EntityManager em, String name, String description, boolean system) {
    List<Long> ids =
        em.createQuery("select r.id from Role r where r.name=?1 order by r.id", Long.class)
            .setParameter(1, name)
            .getResultList();
    if (!ids.isEmpty()) {
      em.createQuery("update Role r set r.description=?1, r.isSystem=?2 where r.id=?3")
          .setParameter(1, description)
          .setParameter(2, system)
          .setParameter(3, ids.getFirst())
          .executeUpdate();
      return ids.getFirst();
    }
    Role role = new Role();
    role.setName(name);
    role.setRoleCode(name);
    role.setDescription(description);
    role.setIsSystem(system);
    role.setCreatedAt(OffsetDateTime.now());
    em.persist(role);
    em.flush();
    return role.getId();
  }

  private void replacePermissions(EntityManager em, long roleId, List<String> permissions) {
    em.createQuery("delete from RolePermission rp where rp.id.roleId=?1")
        .setParameter(1, roleId)
        .executeUpdate();
    for (String permission : permissions)
      em.persist(
          RolePermission.builder()
              .id(new RolePermission.RolePermissionId(roleId, permission))
              // BE-111: RolePermission.role dùng @MapsId("roleId"); thiếu association thì
              // Hibernate ghi null vào cột khóa và seed quyền bị lỗi.
              .role(em.getReference(Role.class, roleId))
              .build());
  }

  /**
   * BE-111: EMF creation, metadata scanning and the transaction all run on a daemon worker with a
   * hard deadline. A hung JDBC connection or Hibernate bootstrap can no longer leave a provisioning
   * step in RUNNING forever; the caller gets a RuntimeException that is recorded as PROVISION_FAILED.
   */
  private <T> T inTenant(String code, java.util.function.Function<EntityManager, T> work) {
    ExecutorService executor = Executors.newSingleThreadExecutor(runnable -> {
      Thread thread = new Thread(runnable, "tenant-bootstrap-" + code);
      thread.setDaemon(true);
      return thread;
    });
    Future<T> future = executor.submit(() -> {
      LocalContainerEntityManagerFactoryBean factory = entityManagerFactory(code);
      try {
        EntityManagerFactory emf = factory.getObject();
        if (emf == null) throw new IllegalStateException("Tenant EntityManagerFactory is unavailable");
        EntityManager em = SharedEntityManagerCreator.createSharedEntityManager(emf);
        TransactionTemplate transaction = new TransactionTemplate(new JpaTransactionManager(emf));
        return transaction.execute(status -> work.apply(em));
      } finally {
        factory.destroy();
      }
    });
    try {
      return future.get(bootstrapTimeoutSeconds, TimeUnit.SECONDS);
    } catch (TimeoutException ex) {
      future.cancel(true);
      throw new IllegalStateException(
          "Tenant bootstrap timed out for " + code + " after " + bootstrapTimeoutSeconds + "s", ex);
    } catch (java.util.concurrent.ExecutionException ex) {
      Throwable cause = ex.getCause();
      if (cause instanceof RuntimeException runtime) throw runtime;
      if (cause instanceof Error error) throw error;
      throw new IllegalStateException("Tenant bootstrap failed for " + code, cause);
    } catch (InterruptedException ex) {
      Thread.currentThread().interrupt();
      future.cancel(true);
      throw new IllegalStateException("Tenant bootstrap interrupted for " + code, ex);
    } finally {
      executor.shutdownNow();
    }
  }

  private LocalContainerEntityManagerFactoryBean entityManagerFactory(String code) {
    DataSource dataSource = tenantPool;
    if (databasePerTenant) {
      TenantDatasourceProvider provider = datasourceProvider.getIfAvailable();
      TenantDatasource datasource = provider == null ? null : provider.datasource(code);
      if (datasource == null)
        throw new IllegalStateException("Tenant datasource is not configured: " + code);
      dataSource =
          new DriverManagerDataSource(
              datasource.getJdbcUrl(), datasource.getDbUser(), datasource.getDbPassword());
    }
    var factory = new LocalContainerEntityManagerFactoryBean();
    factory.setPersistenceUnitName("tenant-bootstrap-" + code);
    factory.setDataSource(dataSource);
    factory.setPackagesToScan("com.doan.sflow.domain.entity");
    var adapter = new HibernateJpaVendorAdapter();
    adapter.setGenerateDdl(false);
    factory.setJpaVendorAdapter(adapter);
    factory.setJpaPropertyMap(
        Map.of(
            "hibernate.hbm2ddl.auto", "none",
            "hibernate.physical_naming_strategy",
                "org.hibernate.boot.model.naming.CamelCaseToUnderscoresNamingStrategy"));
    factory.afterPropertiesSet();
    return factory;
  }
}
