package com.recrutement.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "diplomas")
@Getter
@Setter
@NoArgsConstructor
public class Diploma {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "profile_id", nullable = false)
    private CandidateProfile profile;

    @Column(nullable = false, length = 240)
    private String title;

    @Column(length = 240)
    private String institution;

    @Column(length = 160)
    private String field;

    @Column(length = 120)
    private String level;

    private Integer graduationYear;
}
