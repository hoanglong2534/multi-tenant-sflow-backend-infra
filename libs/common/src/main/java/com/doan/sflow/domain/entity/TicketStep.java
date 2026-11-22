package com.doan.sflow.domain.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "ticket_steps")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TicketStep {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "ticket_id", nullable = false)
  private Long ticketId;

  /** Ánh xạ chỉ đọc để {@code Ticket.steps} có thể JOIN FETCH. */
  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "ticket_id", insertable = false, updatable = false)
  private Ticket ticket;

  @Column(name = "workflow_step_id")
  private Long workflowStepId;

  @Column(name = "assignee_user_id")
  private Long assigneeUserId;

  @Column(name = "status")
  @Builder.Default
  private String status = "PENDING";

  @Column(name = "comment", columnDefinition = "TEXT")
  private String comment;

  @Column(name = "action_at")
  private OffsetDateTime actionAt;

  @Column(name = "step_order", nullable = false)
  private Integer stepOrder;

  @Column(name = "delegated_from_user_id")
  private Long delegatedFromUserId;

  @Column(name = "started_at")
  private OffsetDateTime startedAt;

  @Column(name = "completed_at")
  private OffsetDateTime completedAt;

  @Column(name = "step_name", length = 200)
  private String stepName;

  @Column(name = "step_type", length = 20)
  private String stepType;

  @Column(name = "due_date")
  private OffsetDateTime dueDate;

  @Column(name = "assigned_by_rule", length = 30)
  private String assignedByRule;

  @Column(name = "created_from", nullable = false, length = 30)
  @Builder.Default
  private String createdFrom = "WORKFLOW";
}
