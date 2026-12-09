package com.internlog.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

@Entity
@Table(name = "ojt_profiles", uniqueConstraints = @UniqueConstraint(name = "uk_profiles_user", columnNames = "user_id"))
@Getter
@Setter
@NoArgsConstructor
public class OjtProfile {
    @Id
    @Column(name = "profile_id", length = 36)
    private String profileId;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false, unique = true)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private User user;

    @Column(name = "company_name", nullable = false, length = 200)
    private String companyName;

    @Column(name = "required_hours", nullable = false)
    private double requiredHours = 300;

    @Column(name = "rendered_hours", nullable = false)
    private double renderedHours = 0;

    @Column(name = "start_date", nullable = false, length = 10)
    private String startDate;

    @Column(name = "working_days", nullable = false, length = 200)
    private String workingDays;

    @Column(name = "estimated_completion_date", length = 10)
    private String estimatedCompletionDate;

    @Column(name = "updated_at", nullable = false, length = 40)
    private String updatedAt;
}
