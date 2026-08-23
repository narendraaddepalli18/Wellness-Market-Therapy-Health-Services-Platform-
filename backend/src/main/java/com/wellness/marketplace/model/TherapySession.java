package com.wellness.marketplace.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Table(name = "therapy_sessions")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class TherapySession {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "practitioner_id", nullable = false)
    private Long practitionerId;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    /*
     * Existing database column is date_time.
     * Do not let Hibernate create a new "date" column.
     */
    @Column(name = "date_time", nullable = false)
    private LocalDateTime date;

    @Column(nullable = false)
    private String status = "booked";

    @Column(columnDefinition = "TEXT")
    private String notes;

    @PrePersist
    protected void onCreate() {

        if (this.status == null || this.status.trim().isEmpty()) {
            this.status = "booked";
        }

        if (this.date == null) {
            this.date = LocalDateTime.now();
        }
    }
}