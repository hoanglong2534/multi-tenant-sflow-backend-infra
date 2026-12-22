package com.doan.sflow.workflow.repository;

import com.doan.sflow.domain.entity.Department;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DepartmentRepository extends JpaRepository<Department, Long> {}
