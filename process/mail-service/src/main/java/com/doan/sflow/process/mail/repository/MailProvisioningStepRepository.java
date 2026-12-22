package com.doan.sflow.process.mail.repository;

import com.doan.sflow.domain.master.TenantProvisioningStep;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.repository.Repository;

public interface MailProvisioningStepRepository
    extends Repository<TenantProvisioningStep, TenantProvisioningStep.Key> {
  @Lock(LockModeType.PESSIMISTIC_WRITE)
  Optional<TenantProvisioningStep> findById(TenantProvisioningStep.Key key);
}
