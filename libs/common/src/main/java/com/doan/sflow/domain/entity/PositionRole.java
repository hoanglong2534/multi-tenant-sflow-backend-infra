package com.doan.sflow.domain.entity;

import jakarta.persistence.*;
import lombok.*;

import java.io.Serializable;

@Entity
@Table(name = "position_roles")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PositionRole {

    @EmbeddedId
    private PositionRoleId id;

    @ManyToOne(fetch = FetchType.LAZY)
    @MapsId("positionId")
    @JoinColumn(name = "position_id")
    private Position position;

    @ManyToOne(fetch = FetchType.LAZY)
    @MapsId("roleId")
    @JoinColumn(name = "role_id")
    private Role role;

    @Embeddable
    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @EqualsAndHashCode
    public static class PositionRoleId implements Serializable {

        @Column(name = "position_id")
        private Long positionId;

        @Column(name = "role_id")
        private Long roleId;
    }
}
