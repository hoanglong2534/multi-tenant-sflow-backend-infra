package com.doan.sflow.master.repository;

import com.doan.sflow.domain.master.TenantSubscription;
import java.time.LocalDate;
import java.util.List;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.JpaRepository;

/** Repository DB master cho subscription đang hiệu lực của tenant. */
public interface TenantSubscriptionRepository extends JpaRepository<TenantSubscription, Long> {

  @Query(
      "select s from TenantSubscription s where s.tenantId = :tenantId"
          + " and s.status in :statuses and s.startDate <= :today"
          + " and (s.endDate is null or s.endDate >= :today)"
          + " order by s.startDate desc, s.id desc")
  List<TenantSubscription> findCurrent(
      @Param("tenantId") Long tenantId,
      @Param("statuses") List<String> statuses,
      @Param("today") LocalDate today);
}
