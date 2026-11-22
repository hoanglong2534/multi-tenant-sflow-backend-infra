package com.doan.sflow.domain.entity;

import com.doan.sflow.domain.type.RawJsonStringJdbcType;
import org.hibernate.annotations.JdbcType;
import jakarta.persistence.*;
import lombok.*;

import java.time.OffsetDateTime;

@Entity
@Table(name = "workflow_steps")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class WorkflowStep {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "workflow_id", nullable = false)
    private Workflow workflow;

    @Column(name = "name", nullable = false, length = 200)
    private String name;

    @Column(name = "step_type", nullable = false, columnDefinition = "TEXT")
    private String stepType;

    @Column(name = "assignment_type", columnDefinition = "TEXT")
    private String assignmentType;

    @JdbcType(RawJsonStringJdbcType.class)
    @Column(name = "assignment_value", columnDefinition = "jsonb")
    private String assignmentValue;

    @Column(name = "step_order", nullable = false)
    private Integer stepOrder;

    @JdbcType(RawJsonStringJdbcType.class)
    @Column(name = "conditions", columnDefinition = "jsonb")
    private String conditions;

    @Column(name = "can_delegate", nullable = false)
    private Boolean canDelegate;

    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;

    @Column(name = "step_code", nullable = false, unique = true, length = 30)
    private String stepCode;

    @Column(name = "approver_rank_level")
    private Integer approverRankLevel;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "approver_user_id")
    private User approverUser;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "approver_role_id")
    private Role approverRole;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "handling_department_id")
    private Department handlingDepartment;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "fallback_user_id")
    private User fallbackUser;

    @Column(name = "sla_hours")
    private Integer slaHours;

    @Column(name = "approver_type", length = 40)
    private String approverType;

    @Column(name = "assignment_strategy", columnDefinition = "TEXT")
    private String assignmentStrategy;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "last_assigned_user_id")
    private User lastAssignedUser;
}
