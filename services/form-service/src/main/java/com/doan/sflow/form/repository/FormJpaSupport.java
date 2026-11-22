package com.doan.sflow.form.repository;

import com.doan.sflow.domain.entity.FormTemplate;
import org.springframework.data.repository.Repository;

/**
 * Repository form dùng chung. Service chỉ inject interface này; HQL động và projection nằm trong
 * fragment {@link FormQueryOperations}, EntityManager do implementation giữ.
 */
public interface FormJpaSupport extends Repository<FormTemplate, Long>, FormQueryOperations {}
