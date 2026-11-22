package com.doan.sflow.master.repository;

import com.doan.sflow.domain.master.ServicePackage;
import org.springframework.data.jpa.repository.JpaRepository;

/** Repository DB master cho bảng gói dịch vụ. */
public interface ServicePackageRepository extends JpaRepository<ServicePackage, Long> {}
