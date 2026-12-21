package com.recrutement.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import java.time.Instant;

@Entity
@Table(name = "interviews")
@Getter @Setter @NoArgsConstructor
public class Interview {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "application_id", nullable = false)
    private Application application;
    @Column(nullable = false)
    private Instant scheduledAt;
    @Enumerated(EnumType.STRING) @Column(nullable = false)
    private InterviewType type;
    @Column(name = "location_or_link", nullable = false, length = 500)
    private String locationOrLink;
    @Column(nullable = false)
    private boolean cancelled = false;
}
