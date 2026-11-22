package com.doan.sflow.org.repository;

import com.doan.sflow.domain.entity.TenantSettings;
import org.springframework.data.repository.Repository;

/**
 * Repository tenant dùng chung. Service chỉ inject interface này; các thao tác CRUD, HQL động và
 * native tối thiểu đều được khai báo rõ trong {@link TenantQueryOperations}. EntityManager nằm ở
 * implementation của fragment, service không inject trực tiếp.
 */
public interface TenantQueryRepository
    extends Repository<TenantSettings, Short>, TenantQueryOperations {}
