package com.doan.sflow.domain.entity;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "org_levels")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class OrgLevel {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "level_name", nullable = false, unique = true, length = 100)
    private String levelName;

    @Column(name = "level_order", nullable = false, unique = true)
    private Integer levelOrder;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;
}
