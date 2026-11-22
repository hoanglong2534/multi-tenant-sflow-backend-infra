package com.doan.sflow.domain.entity;

import com.doan.sflow.domain.type.RawJsonStringJdbcType;
import org.hibernate.annotations.JdbcType;
import jakarta.persistence.*;
import lombok.*;

import java.time.OffsetDateTime;

@Entity
@Table(name = "form_versions")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class FormVersion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "form_id", nullable = false)
    private FormTemplate form;

    @Column(name = "version_number", nullable = false)
    private Integer versionNumber;

    @JdbcType(RawJsonStringJdbcType.class)
    @Column(name = "fields_snapshot", nullable = false, columnDefinition = "jsonb")
    private String fieldsSnapshot;

    @Column(name = "published_at")
    private OffsetDateTime publishedAt;

    @Column(name = "published_by")
    private Long publishedBy;
}
