package com.doan.sflow.domain.entity;

import com.doan.sflow.domain.type.RawJsonStringJdbcType;
import org.hibernate.annotations.JdbcType;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.time.OffsetDateTime;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "ticket_submission_history")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TicketSubmissionHistory {

  @EmbeddedId private TicketSubmissionHistoryId id;

  @JdbcType(RawJsonStringJdbcType.class)
  @Column(name = "submitted_values", nullable = false, columnDefinition = "jsonb")
  private String submittedValues;

  @Column(name = "created_at", nullable = false)
  private OffsetDateTime createdAt;

  @Embeddable
  @Getter
  @Setter
  @NoArgsConstructor
  @AllArgsConstructor
  @EqualsAndHashCode
  public static class TicketSubmissionHistoryId implements Serializable {

    @Column(name = "ticket_id")
    private Long ticketId;

    @Column(name = "submission_round")
    private Integer submissionRound;
  }
}
