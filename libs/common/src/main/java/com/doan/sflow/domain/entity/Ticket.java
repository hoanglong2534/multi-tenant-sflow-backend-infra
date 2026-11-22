package com.doan.sflow.domain.entity;

import com.doan.sflow.domain.type.RawJsonStringJdbcType;
import org.hibernate.annotations.JdbcType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "tickets")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Ticket {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "ticket_code", length = 80)
  private String ticketCode;

  @Column(name = "form_id", nullable = false)
  private Long formId;

  @Column(name = "form_version_id", nullable = false)
  private Long formVersionId;

  @Column(name = "submitter_id", nullable = false)
  private Long submitterId;

  @Column(name = "status", nullable = false)
  @Builder.Default
  private String status = "DRAFT";

  @JdbcType(RawJsonStringJdbcType.class)
  @Column(name = "data", nullable = false, columnDefinition = "jsonb")
  @Builder.Default
  private String data = "{}";

  @Column(name = "submitted_at")
  private OffsetDateTime submittedAt;

  @Column(name = "created_at", nullable = false)
  @Builder.Default
  private OffsetDateTime createdAt = OffsetDateTime.now();

  @Column(name = "updated_at", nullable = false)
  @Builder.Default
  private OffsetDateTime updatedAt = OffsetDateTime.now();

  @Column(name = "priority", nullable = false, length = 20)
  @Builder.Default
  private String priority = "NORMAL";

  @Column(name = "completed_at")
  private OffsetDateTime completedAt;

  @Column(name = "revision_count", nullable = false)
  @Builder.Default
  private Integer revisionCount = 0;

  @Column(name = "submission_round", nullable = false)
  @Builder.Default
  private Integer submissionRound = 0;

  @Column(name = "current_version", nullable = false)
  @Builder.Default
  private Integer currentVersion = 1;

  /** Quan hệ chỉ để đọc/phục vụ JOIN FETCH; cột khóa ngoại do {@code ticketId} quản lý. */
  @OneToMany(mappedBy = "ticket", fetch = FetchType.LAZY)
  @Builder.Default
  private List<TicketStep> steps = new ArrayList<>();
}
