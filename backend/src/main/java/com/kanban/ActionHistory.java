package com.kanban;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

@Entity
@Getter @Setter @NoArgsConstructor
public class ActionHistory {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String action;
    @Column(name = "entity_type")
    private String entity;
    private Long entityId;
    @Column(length = 500)
    private String details;
    private Instant createdAt = Instant.now();
}
