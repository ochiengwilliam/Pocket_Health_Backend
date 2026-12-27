package com.Pocket_Health.Pocket_Health.entity;

import jakarta.persistence.*;
import lombok.*;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "appointment")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class Appointment {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "appointment_id", updatable = false, nullable = false)
    private UUID appointmentId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "patient_profile_id", nullable = false)
    private Profile patientProfile;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "provider_id", nullable = false)
    private Provider provider;

    @Column(name = "scheduled_at", nullable = false)
    private OffsetDateTime scheduledAt;

    @Column(name = "duration_slot")
    private Integer durationSlot;

    @Column(nullable = false)
    private String status = "pending";

    @Column(nullable = false)
    private Boolean attended = false;

    /** "regular" (new concern) or "review" (follow-up). */
    @Column(name = "visit_type", nullable = false, length = 20)
    private String visitType = "regular";

    /** Fee after discount, fixed when booked so later rate changes do not alter it. */
    @Column(name = "agreed_fee", precision = 12, scale = 2)
    private BigDecimal agreedFee;
}
