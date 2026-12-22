package com.doan.sflow.ticket.repository;

import com.doan.sflow.domain.entity.Notification;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface NotificationContractRepository
    extends JpaRepository<Notification, Long>, JpaSpecificationExecutor<Notification> {
  long countByUserIdAndIsReadFalse(long userId);

  Optional<Notification> findByIdAndUserId(long id, long userId);

  @Modifying
  @Query("update Notification n set n.isRead = true where n.userId = :userId and n.isRead = false")
  int markAllRead(@Param("userId") long userId);

  static Specification<Notification> forUser(long userId, List<String> types, Boolean read) {
    return (root, query, builder) -> {
      var filter = builder.equal(root.get("userId"), userId);
      if (read != null) filter = builder.and(filter, builder.equal(root.get("isRead"), read));
      if (types != null && !types.isEmpty()) filter = builder.and(filter, root.get("type").in(types));
      return filter;
    };
  }
}
