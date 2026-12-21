package com.recrutement.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;
import java.time.Instant;

@Entity
@Table(name = "company_documents")
@Getter @Setter @NoArgsConstructor
public class CompanyDocument {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "company_id")
    private Company company;
    @Column(nullable = false, length = 255) private String name;
    @Column(nullable = false, length = 10) private String fileType;
    @Column(nullable = false, length = 255) private String filePath;
    @Column(nullable = false) private long sizeBytes;
    @Column(nullable = false, length = 64) private String sha256;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 20) private DocumentStatus status = DocumentStatus.EN_ATTENTE;
    @Column(nullable = false) private boolean publicAccess;
    @Column(nullable = false) private int version = 1;
    @Column(nullable = false) private Instant importedAt = Instant.now();
    @Column(nullable = false) private Instant updatedAt = Instant.now();
    @Column(length = 500) private String errorMessage;
}

