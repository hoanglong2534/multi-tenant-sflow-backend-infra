package com.doan.sflow.domain.entity;

import com.doan.sflow.domain.type.RawJsonStringJdbcType;
import org.hibernate.annotations.JdbcType;
import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "form_fields")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class FormField {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "form_id", nullable = false)
    private FormTemplate form;

    @Column(name = "field_key", nullable = false, length = 100)
    private String fieldKey;

    @Column(name = "field_type", nullable = false, columnDefinition = "TEXT")
    private String fieldType;

    @Column(name = "label", nullable = false, length = 200)
    private String label;

    @Column(name = "required", nullable = false)
    private Boolean required;

    @Column(name = "sort_order", nullable = false)
    private Integer sortOrder;

    @JdbcType(RawJsonStringJdbcType.class)
    @Column(name = "validation_rules", columnDefinition = "jsonb")
    private String validationRules;

    @JdbcType(RawJsonStringJdbcType.class)
    @Column(name = "options", columnDefinition = "jsonb")
    private String options;

    @Column(name = "placeholder", length = 200)
    private String placeholder;

    @Column(name = "help_text", length = 500)
    private String helpText;

    @Column(name = "default_value", columnDefinition = "TEXT")
    private String defaultValue;
}
