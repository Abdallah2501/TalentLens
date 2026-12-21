package com.recrutement.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;
import java.time.Instant;

@Entity
@Table(name = "companies")
@Getter @Setter @NoArgsConstructor
public class Company {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false, length = 200) private String name;
    @Column(columnDefinition = "TEXT") private String description;
    @Column(length = 200) private String sector;
    @Column(length = 300) private String address;
    @Column(length = 120) private String city;
    @Column(length = 120) private String country;
    @Column(length = 500) private String website;
    @Column(columnDefinition = "TEXT") private String logo;
    @Column(name = "contact_email", length = 254) private String contactEmail;
    @Column(length = 60) private String phone;
    @Column(nullable = false) private boolean archived = false;
    @Column(nullable = false, updatable = false) private Instant createdAt = Instant.now();
}

