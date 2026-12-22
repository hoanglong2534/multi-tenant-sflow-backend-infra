package com.doan.sflow.org.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.doan.sflow.org.repository.MasterJpaQueryText;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** BE-101: package detail must expose the same `features` / `isActive` contract as the list. */
class PackageApiMappingTest {

  private static final String FEATURES = "{\"tickets\":true,\"report\":true,\"ai\":true}";

  @Test
  void detailAndListAliasesProduceTheSameContract() {
    Map<String, Object> detail =
        OrganizationServiceImpl.mapPackageApiItem(
            Map.of("id", 901L, "features_json", FEATURES, "is_active", true));
    Map<String, Object> list =
        OrganizationServiceImpl.mapPackageApiItem(
            Map.of("id", 901L, "featuresJson", FEATURES, "is_active", true));

    assertThat(detail)
        .containsEntry("features", Map.of("tickets", true, "report", true, "ai", true))
        .containsEntry("isActive", true)
        .doesNotContainKeys("featuresJson", "active", "features_json", "is_active");
    assertThat(list)
        .containsEntry("features", Map.of("tickets", true, "report", true, "ai", true))
        .containsEntry("isActive", true)
        .doesNotContainKeys("featuresJson", "active", "features_json", "is_active");
    assertThat(detail).isEqualTo(list);
  }

  @Test
  void detailHqlUsesTheContractAliases() {
    assertThat(MasterJpaQueryText.Q_3904)
        .contains("features_json")
        .contains("is_active")
        .doesNotContain("p.featuresJson as featuresJson")
        .doesNotContain("p.active as active");
  }
}
