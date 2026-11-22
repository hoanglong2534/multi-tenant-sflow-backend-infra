package com.doan.sflow.domain.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;
import java.util.UUID;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "ticket_approval_logs")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TicketApprovalLog {

  @Id
  @Column(name = "id")
  private UUID id;

  @Column(name = "ticket_id", nullable = false)
  private Long ticketId;

  @Column(name = "step_id")
  private Long stepId;

  @Column(name = "step_code", length = 64)
  private String stepCode;

  @Column(name = "action", nullable = false, length = 32)
  private String action;

  @Column(name = "actor_id")
  private Long actorId;

  @Column(name = "actor_name", length = 255)
  private String actorName;

  @Column(name = "target_id")
  private Long targetId;

  @Column(name = "from_status", length = 32)
  private String fromStatus;

  @Column(name = "to_status", length = 32)
  private String toStatus;

  @Column(name = "comment", columnDefinition = "TEXT")
  private String comment;

  @Column(name = "created_at", nullable = false)
  private OffsetDateTime createdAt;
}
