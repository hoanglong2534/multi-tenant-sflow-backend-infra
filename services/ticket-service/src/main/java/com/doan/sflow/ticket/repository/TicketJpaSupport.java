package com.doan.sflow.ticket.repository;

import com.doan.sflow.domain.entity.Ticket;
import java.util.ArrayList;
import java.util.List;
import org.springframework.data.repository.Repository;

/**
 * Repository ticket dùng chung. Service chỉ inject interface này; các thao tác CRUD, HQL động,
 * projection và native tối thiểu đều được khai báo rõ ở đây hoặc trong fragment
 * {@link TicketQueryOperations}. EntityManager nằm ở implementation, service không đụng tới.
 */
public interface TicketJpaSupport extends Repository<Ticket, Long>, TicketQueryOperations {

  /** Mutable positional-argument builder để giữ dynamic HQL dễ đọc và injection free. */
  final class HqlParams {
    private final List<Object> values = new ArrayList<>();

    public String p(Object value) {
      values.add(value);
      return "?" + values.size();
    }

    public Object[] values() {
      return values.toArray();
    }
  }
}
