package com.doan.sflow.org.repository;

import com.doan.sflow.domain.entity.OrgLevel;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TenantOrgLevelRepository extends JpaRepository<OrgLevel, Long> {

  Optional<OrgLevel> findByLevelOrder(Integer levelOrder);

  boolean existsByLevelNameIgnoreCase(String levelName);

  boolean existsByLevelNameIgnoreCaseAndIdNot(String levelName, Long id);

  List<OrgLevel> findAllByOrderByLevelOrderAsc();

  OrgLevel findFirstByOrderByLevelOrderDesc();
}
