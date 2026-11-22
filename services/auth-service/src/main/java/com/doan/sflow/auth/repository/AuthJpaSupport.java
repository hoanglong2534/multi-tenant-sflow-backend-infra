package com.doan.sflow.auth.repository;

import com.doan.sflow.domain.entity.User;
import org.springframework.data.repository.Repository;

/**
 * Repository auth dùng chung. Service chỉ inject interface này; HQL tenant nằm trong fragment
 * {@link AuthQueryOperations}, EntityManager do implementation giữ.
 */
public interface AuthJpaSupport extends Repository<User, Long>, AuthQueryOperations {}
