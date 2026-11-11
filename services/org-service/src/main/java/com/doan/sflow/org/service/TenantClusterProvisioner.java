package com.doan.sflow.org.service;

import io.fabric8.kubernetes.api.model.GenericKubernetesResource;
import io.fabric8.kubernetes.api.model.NamespaceBuilder;
import io.fabric8.kubernetes.api.model.ObjectMetaBuilder;
import io.fabric8.kubernetes.api.model.SecretBuilder;
import io.fabric8.kubernetes.client.KubernetesClient;
import io.fabric8.kubernetes.client.KubernetesClientBuilder;
import io.fabric8.kubernetes.client.dsl.Resource;
import io.fabric8.kubernetes.client.dsl.base.CustomResourceDefinitionContext;
import java.time.Duration;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * Creates one CNPG cluster per tenant and never mutates the shared master cluster.
 */
@Service
public class TenantClusterProvisioner {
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
    String safeCode = tenantCode.toLowerCase().replaceAll("[^a-z0-9-]", "-");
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

    Map<String, Object> spec = new LinkedHashMap<>();
    spec.put("instances", instances);
    spec.put("imageName", "ghcr.io/cloudnative-pg/postgresql:18");
    spec.put("primaryUpdateStrategy", "unsupervised");
    int physicalStorageGb = Math.max(1, Math.min(storageCapGb, storageGb));
    spec.put("storage", Map.of("size", physicalStorageGb + "Gi"));
    String cpu = Math.max(250, cpuMillicores) + "m";
    String memory = Math.max(256, ramMb) + "Mi";
    spec.put("resources", Map.of("requests", Map.of("cpu", cpu, "memory", memory),
        "limits", Map.of("cpu", cpu, "memory", memory)));
    spec.put("bootstrap", Map.of("initdb", Map.of(
        "database", "tenant", "owner", username, "secret", Map.of("name", secretName))));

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
    waitUntilReady(namespace);
    return new TenantClusterConnection(namespace,
        clusterName + "-rw." + namespace + ".svc.cluster.local", 5432, "tenant", username, effectivePassword);
  }

  public void delete(String tenantCode) {
    String safeCode = tenantCode.toLowerCase().replaceAll("[^a-z0-9-]", "-");
    String namespace = namespacePrefix + safeCode;
    var clusters = client.genericKubernetesResources(CLUSTER_CONTEXT).inNamespace(namespace);
    if (clusters.withName(safeCode).get() != null) clusters.withName(safeCode).delete();
    // Remove clusters created by the previous release, which used the generic name.
    if (!"postgres".equals(safeCode) && clusters.withName("postgres").get() != null)
      clusters.withName("postgres").delete();
    client.namespaces().withName(namespace).delete();
  }

  private void ensureNamespace(String namespace) {
    if (client.namespaces().withName(namespace).get() == null)
      client.namespaces().resource(new NamespaceBuilder()
          .withNewMetadata().withName(namespace).endMetadata().build()).create();
  }

  private void waitUntilReady(String namespace) {
    long deadline = System.nanoTime() + Duration.ofMinutes(5).toNanos();
    while (System.nanoTime() < deadline) {
      GenericKubernetesResource current = client.genericKubernetesResources(CLUSTER_CONTEXT)
          .inNamespace(namespace).withName(findClusterName(namespace)).get();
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

  private String findClusterName(String namespace) {
    String safeCode = namespace.startsWith(namespacePrefix)
        ? namespace.substring(namespacePrefix.length()) : namespace;
    if (client.genericKubernetesResources(CLUSTER_CONTEXT).inNamespace(namespace)
        .withName(safeCode).get() != null) return safeCode;
    return "postgres";
  }

  public record TenantClusterConnection(
      String namespace, String host, int port, String database, String username, String password) {}
}
