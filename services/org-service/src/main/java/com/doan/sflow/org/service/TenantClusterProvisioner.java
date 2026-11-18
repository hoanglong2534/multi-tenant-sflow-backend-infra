package com.doan.sflow.org.service;

import io.fabric8.kubernetes.api.model.GenericKubernetesResource;
import io.fabric8.kubernetes.api.model.NamespaceBuilder;
import io.fabric8.kubernetes.api.model.ObjectMetaBuilder;
import io.fabric8.kubernetes.api.model.SecretBuilder;
import io.fabric8.kubernetes.client.KubernetesClient;
import io.fabric8.kubernetes.client.KubernetesClientBuilder;
import io.fabric8.kubernetes.client.dsl.Resource;
import io.fabric8.kubernetes.client.dsl.base.CustomResourceDefinitionContext;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Duration;
import java.util.Base64;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import javax.sql.DataSource;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.stereotype.Service;

/**
 * Creates one CNPG cluster per tenant and never mutates the shared master cluster.
 */
@Service
public class TenantClusterProvisioner {
  private static final String SUPERUSER_SECRET_NAME = "tenant-db-superuser";
  private static final SecureRandom SECURE_RANDOM = new SecureRandom();
  private static final Set<String> REQUIRED_EXTENSIONS = Set.of("vector", "unaccent");
  private static final CustomResourceDefinitionContext CLUSTER_CONTEXT =
      new CustomResourceDefinitionContext.Builder()
          .withGroup("postgresql.cnpg.io").withVersion("v1").withPlural("clusters")
          .withScope("Namespaced").build();

  private final KubernetesClient client;
  private final String namespacePrefix;
  private final int instances;
  private final int storageCapGb;

  public TenantClusterProvisioner(
      @Value("${sflow.tenant-cluster.namespace-prefix:tenant-}") String namespacePrefix,
      @Value("${sflow.tenant-cluster.instances:2}") int instances,
      @Value("${sflow.tenant-cluster.storage-cap-gb:2}") int storageCapGb) {
    this.client = new KubernetesClientBuilder().build();
    this.namespacePrefix = namespacePrefix;
    this.instances = Math.max(1, Math.min(2, instances));
    this.storageCapGb = Math.max(1, Math.min(20, storageCapGb));
  }

  public TenantClusterConnection provision(
      String tenantCode, String username, String password,
      int cpuMillicores, int ramMb, int storageGb) {
    String safeCode = safeTenantCode(tenantCode);
    String namespace = namespacePrefix + safeCode;
    String clusterName = safeCode;
    String secretName = "tenant-db-credentials";
    ensureNamespace(namespace);
    var existingSecret = client.secrets().inNamespace(namespace).withName(secretName).get();
    String effectivePassword = password;
    if (existingSecret == null) {
      client.secrets().inNamespace(namespace).resource(new SecretBuilder()
          .withNewMetadata().withName(secretName).endMetadata()
          .withType("kubernetes.io/basic-auth")
          .addToStringData("username", username)
          .addToStringData("password", password).build()).serverSideApply();
    } else {
      String encodedPassword = existingSecret.getData() == null
          ? null : existingSecret.getData().get("password");
      if (encodedPassword == null || encodedPassword.isBlank())
        throw new IllegalStateException("Tenant database credential secret has no password: " + namespace);
      effectivePassword = new String(Base64.getDecoder().decode(encodedPassword),
          java.nio.charset.StandardCharsets.UTF_8);
    }
    String superuserPassword = ensureSuperuserSecret(namespace);

    Map<String, Object> spec = new LinkedHashMap<>();
    spec.put("instances", instances);
    spec.put("imageName", "ghcr.io/cloudnative-pg/postgresql:18.6-system-trixie");
    spec.put("primaryUpdateStrategy", "unsupervised");
    int physicalStorageGb = Math.max(1, Math.min(storageCapGb, storageGb));
    spec.put("storage", Map.of("size", physicalStorageGb + "Gi"));
    String cpu = Math.max(250, cpuMillicores) + "m";
    String memory = Math.max(256, ramMb) + "Mi";
    spec.put("resources", Map.of("requests", Map.of("cpu", cpu, "memory", memory),
        "limits", Map.of("cpu", cpu, "memory", memory)));
    spec.put("enableSuperuserAccess", true);
    spec.put("superuserSecret", Map.of("name", SUPERUSER_SECRET_NAME));
    // rag-service cần `vector` và `unaccent` sẵn trong CSDL doanh nghiệp (rag-service-contract §7,
    // RBE-20): post-init covers new databases; the explicit check below also repairs existing ones.
    spec.put("bootstrap", Map.of("initdb", Map.of(
        "database", "tenant",
        "owner", username,
        "secret", Map.of("name", secretName),
        "postInitApplicationSQL", List.of(
            "CREATE EXTENSION IF NOT EXISTS vector",
            "CREATE EXTENSION IF NOT EXISTS unaccent"))));

    Map<String, Object> resource = new LinkedHashMap<>();
    resource.put("apiVersion", "postgresql.cnpg.io/v1");
    resource.put("kind", "Cluster");
    resource.put("spec", spec);
    GenericKubernetesResource customResource = new GenericKubernetesResource();
    customResource.setApiVersion("postgresql.cnpg.io/v1");
    customResource.setKind("Cluster");
    customResource.setMetadata(new ObjectMetaBuilder().withName(clusterName).withNamespace(namespace)
        .addToLabels("sflow.io/tenant", safeCode).build());
    customResource.setAdditionalProperties(resource);
    Resource<GenericKubernetesResource> cluster =
        client.genericKubernetesResources(CLUSTER_CONTEXT).inNamespace(namespace).resource(customResource);
    cluster.serverSideApply();
    waitUntilReady(namespace, clusterName);
    ensureTenantExtensions(
        new DriverManagerDataSource(
            "jdbc:postgresql://" + clusterName + "-rw." + namespace + ".svc.cluster.local:5432/tenant",
            "postgres",
            superuserPassword));
    return new TenantClusterConnection(namespace,
        clusterName + "-rw." + namespace + ".svc.cluster.local", 5432, "tenant", username, effectivePassword);
  }

  public void delete(String tenantCode) {
    String safeCode = safeTenantCode(tenantCode);
    String namespace = namespacePrefix + safeCode;
    if (client.namespaces().withName(namespace).get() == null) return;
    var clusters = client.genericKubernetesResources(CLUSTER_CONTEXT).inNamespace(namespace);
    GenericKubernetesResource tenantCluster = clusters.withName(safeCode).get();
    String clusterName = safeCode;
    if (tenantCluster == null && !"postgres".equals(safeCode)) {
      tenantCluster = clusters.withName("postgres").get();
      clusterName = "postgres";
    }
    if (tenantCluster == null)
      throw new IllegalStateException("Tenant PostgreSQL cluster not found: " + namespace);
    Object rawLabels = tenantCluster.getMetadata() == null
        ? null : tenantCluster.getMetadata().getLabels();
    if (!(rawLabels instanceof Map<?, ?> labels)
        || !safeCode.equals(labels.get("sflow.io/tenant")))
      throw new IllegalStateException("Refusing to delete an unverified tenant cluster: " + namespace);
    clusters.withName(clusterName).delete();
    client.namespaces().withName(namespace).delete();
  }

  public boolean hasTenantCluster(String tenantCode) {
    String safeCode = safeTenantCode(tenantCode);
    String namespace = namespacePrefix + safeCode;
    if (client.namespaces().withName(namespace).get() == null) return false;
    var clusters = client.genericKubernetesResources(CLUSTER_CONTEXT).inNamespace(namespace);
    GenericKubernetesResource cluster = clusters.withName(safeCode).get();
    if (cluster != null) return true;
    if ("postgres".equals(safeCode)) return false;
    // Older releases used the generic cluster name. Treat it as present unless its tenant
    // label proves that it belongs to a different tenant.
    GenericKubernetesResource legacyCluster = clusters.withName("postgres").get();
    if (legacyCluster == null) return false;
    Map<String, String> labels = legacyCluster.getMetadata() == null
        ? null : legacyCluster.getMetadata().getLabels();
    return labels == null || safeCode.equals(labels.get("sflow.io/tenant"));
  }

  private String ensureSuperuserSecret(String namespace) {
    var secret = client.secrets().inNamespace(namespace).withName(SUPERUSER_SECRET_NAME).get();
    if (secret == null) {
      byte[] randomPassword = new byte[32];
      SECURE_RANDOM.nextBytes(randomPassword);
      String password = Base64.getUrlEncoder().withoutPadding().encodeToString(randomPassword);
      client.secrets().inNamespace(namespace).resource(new SecretBuilder()
          .withNewMetadata().withName(SUPERUSER_SECRET_NAME).endMetadata()
          .withType("kubernetes.io/basic-auth")
          .addToData("username", Base64.getEncoder().encodeToString(
              "postgres".getBytes(StandardCharsets.UTF_8)))
          .addToData("password", Base64.getEncoder().encodeToString(
              password.getBytes(StandardCharsets.UTF_8))).build()).serverSideApply();
      return password;
    }

    Map<String, String> data = secret.getData();
    String encodedUsername = data == null ? null : data.get("username");
    String encodedPassword = data == null ? null : data.get("password");
    if (encodedUsername == null || encodedUsername.isBlank()
        || encodedPassword == null || encodedPassword.isBlank())
      throw new IllegalStateException("Tenant PostgreSQL superuser secret is incomplete: " + namespace);
    String username = new String(Base64.getDecoder().decode(encodedUsername),
        StandardCharsets.UTF_8);
    if (!"postgres".equals(username))
      throw new IllegalStateException("Tenant PostgreSQL superuser secret has an unexpected username: " + namespace);
    return new String(Base64.getDecoder().decode(encodedPassword),
        StandardCharsets.UTF_8);
  }

  static void ensureTenantExtensions(DataSource dataSource) {
    try (Connection connection = dataSource.getConnection();
        Statement statement = connection.createStatement();
        ResultSet extensions = statement.executeQuery(
            "select name from pg_available_extensions where name in ('vector', 'unaccent')")) {
      Set<String> available = new HashSet<>();
      while (extensions.next()) available.add(extensions.getString("name"));
      if (!available.containsAll(REQUIRED_EXTENSIONS))
        throw new IllegalStateException(
            "Tenant PostgreSQL image does not provide required extensions: "
                + difference(REQUIRED_EXTENSIONS, available));
      statement.execute("CREATE EXTENSION IF NOT EXISTS vector");
      statement.execute("CREATE EXTENSION IF NOT EXISTS unaccent");
    } catch (SQLException exception) {
      throw new IllegalStateException(
          "Could not ensure required extensions in the tenant database", exception);
    }
  }

  private static Set<String> difference(Set<String> required, Set<String> available) {
    Set<String> missing = new HashSet<>(required);
    missing.removeAll(available);
    return missing;
  }

  private static String safeTenantCode(String tenantCode) {
    if (tenantCode == null || tenantCode.isBlank())
      throw new IllegalArgumentException("Tenant code is required");
    String safeCode = tenantCode.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9-]", "-");
    if (safeCode.isBlank() || safeCode.length() > 63)
      throw new IllegalArgumentException("Invalid tenant code");
    return safeCode;
  }

  private void ensureNamespace(String namespace) {
    if (client.namespaces().withName(namespace).get() == null)
      client.namespaces().resource(new NamespaceBuilder()
          .withNewMetadata().withName(namespace).endMetadata().build()).create();
  }

  private void waitUntilReady(String namespace, String clusterName) {
    long deadline = System.nanoTime() + Duration.ofMinutes(5).toNanos();
    while (System.nanoTime() < deadline) {
      GenericKubernetesResource current = client.genericKubernetesResources(CLUSTER_CONTEXT)
          .inNamespace(namespace).withName(clusterName).get();
      Object rawStatus = current == null ? null : current.getAdditionalProperties().get("status");
      if (rawStatus instanceof Map<?, ?> status
          && Integer.parseInt(String.valueOf(status.containsKey("readyInstances")
              ? status.get("readyInstances") : 0)) >= instances)
        return;
      try {
        Thread.sleep(2000);
      } catch (InterruptedException interrupted) {
        Thread.currentThread().interrupt();
        throw new IllegalStateException("Interrupted waiting for tenant PostgreSQL cluster", interrupted);
      }

    }
    throw new IllegalStateException("Tenant PostgreSQL cluster did not become ready: " + namespace);
  }

  public record TenantClusterConnection(
      String namespace, String host, int port, String database, String username, String password) {}
}
