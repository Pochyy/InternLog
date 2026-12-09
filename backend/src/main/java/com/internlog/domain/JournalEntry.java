package com.internlog.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

@Entity
@Table(name = "journal_entries", uniqueConstraints = @UniqueConstraint(name = "uk_journals_user_date", columnNames = {"user_id", "entry_date"}))
@Getter
@Setter
@NoArgsConstructor
public class JournalEntry {
    @Id
    @Column(name = "journal_id", length = 36)
    private String journalId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private User user;

    @Column(name = "entry_date", nullable = false, length = 10)
    private String entryDate;

    @Column(name = "raw_notes", nullable = false, length = 10000)
    private String rawNotes;

    @Column(name = "polished_content", length = 15000)
    private String polishedContent;

    @Column(name = "skills_learned", length = 3000)
    private String skillsLearned;

    @Column(name = "challenges_encountered", length = 3000)
    private String challengesEncountered;

    @Column(name = "ai_assisted", nullable = false)
    private boolean aiAssisted = false;

    @Column(name = "created_at", nullable = false, length = 40)
    private String createdAt;

    @Column(name = "updated_at", nullable = false, length = 40)
    private String updatedAt;
}
