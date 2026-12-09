package com.internlog.repo;

import com.internlog.domain.JournalEntry;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface JournalEntryRepository extends JpaRepository<JournalEntry, String> {
    Optional<JournalEntry> findByJournalIdAndUserUserId(String journalId, String userId);
    Optional<JournalEntry> findByUserUserIdAndEntryDate(String userId, String entryDate);
    boolean existsByUserUserIdAndEntryDate(String userId, String entryDate);
    Page<JournalEntry> findByUserUserIdOrderByEntryDateDescUpdatedAtDesc(String userId, Pageable pageable);
    long countByUserUserIdAndEntryDateBetween(String userId, String from, String to);

    @Query("""
            select j from JournalEntry j
            where j.user.userId = :userId
              and (:from is null or j.entryDate >= :from)
              and (:to is null or j.entryDate <= :to)
              and (:q is null
                   or lower(j.rawNotes) like :q
                   or lower(j.polishedContent) like :q
                   or lower(j.skillsLearned) like :q
                   or lower(j.challengesEncountered) like :q)
            """)
    Page<JournalEntry> search(
            @Param("userId") String userId,
            @Param("q") String q,
            @Param("from") String from,
            @Param("to") String to,
            Pageable pageable);
}
