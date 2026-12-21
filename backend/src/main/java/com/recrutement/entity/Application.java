package com.recrutement.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "applications",
        uniqueConstraints = @UniqueConstraint(columnNames = {"job_offer_id", "candidate_id"}))
@Getter
@Setter
@NoArgsConstructor
public class Application {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "job_offer_id")
    private JobOffer jobOffer;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "candidate_id")
    private User candidate;

    @Column(nullable = false)
    private String resumePath;

    @Column(nullable = false)
    private String resumeOriginalName;

    @Column(columnDefinition = "TEXT")
    private String coverLetter;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ApplicationStatus status = ApplicationStatus.PENDING;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private AiStatus aiStatus = AiStatus.NOT_ANALYZED;

    private Double matchScore;

    @Column(columnDefinition = "TEXT")
    private String matchExplanation;

    /** Réponse JSON complète du service IA (sous-scores, compétences, preuves). */
    @Column(columnDefinition = "TEXT")
    private String matchDetails;

    @Column(nullable = false, updatable = false)
    private Instant appliedAt = Instant.now();

    @Column(nullable = false)
    private Instant updatedAt = Instant.now();

    /** Renseigné quand la candidature passe à ACCEPTED ou REJECTED. */
    private Instant decidedAt;

    @OneToMany(mappedBy = "application", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("changedAt ASC")
    private List<StatusHistory> history = new ArrayList<>();

    @PreUpdate
    void touch() {
        this.updatedAt = Instant.now();
    }

    public void addHistory(ApplicationStatus newStatus, String comment) {
        StatusHistory h = new StatusHistory();
        h.setApplication(this);
        h.setStatus(newStatus);
        h.setComment(comment);
        h.setChangedAt(Instant.now());
        this.history.add(h);
    }
}
