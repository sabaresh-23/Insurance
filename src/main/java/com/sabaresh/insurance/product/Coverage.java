package com.sabaresh.insurance.product;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.Instant;

@Entity
@Table(name = "coverage")
public class Coverage {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "coverage_code", nullable = false, unique = true, length = 40)
    private String coverageCode;

    @Column(name = "coverage_name", nullable = false, length = 160)
    private String coverageName;

    @Column(length = 1000)
    private String description;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected Coverage() {
    }

    public Coverage(String coverageCode, String coverageName, String description) {
        this.coverageCode = coverageCode;
        this.coverageName = coverageName;
        this.description = description;
    }

    public Long getId() {
        return id;
    }

    public String getCoverageCode() {
        return coverageCode;
    }

    public String getCoverageName() {
        return coverageName;
    }

    public String getDescription() {
        return description;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
