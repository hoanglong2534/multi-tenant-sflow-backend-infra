package com.doan.sflow.domain.entity;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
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

  @JdbcTypeCode(SqlTypes.JSON)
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
