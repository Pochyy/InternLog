package com.internlog.service;

import com.internlog.common.ApiException;
import com.internlog.common.DateTimeUtils;
import com.internlog.config.AppProperties;
import com.internlog.domain.JournalEntry;
import com.internlog.domain.User;
import com.internlog.dto.Dtos;
import com.internlog.repo.JournalEntryRepository;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class JournalService {
    private final com.internlog.repo.UserRepository users;
    private final JournalEntryRepository journals;
    private final GeminiService geminiService;
    private final AppProperties properties;

    public JournalService(com.internlog.repo.UserRepository users, JournalEntryRepository journals, GeminiService geminiService, AppProperties properties) {
        this.users = users; this.journals = journals;
        this.geminiService = geminiService;
        this.properties = properties;
    }

    public Dtos.JournalsResponse list(User user, String query, String from, String to, int page, int limit) {
        if (from != null && !from.isBlank() && !DateTimeUtils.isValidDate(from)) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "The from filter must be a valid date in YYYY-MM-DD format.");
        }
        if (to != null && !to.isBlank() && !DateTimeUtils.isValidDate(to)) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "The to filter must be a valid date in YYYY-MM-DD format.");
        }
        if (from != null && to != null && !from.isBlank() && !to.isBlank() && from.compareTo(to) > 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "The from date cannot be later than the to date.");
        }
        String search = query == null ? "" : query.trim();
        if (search.length() > 100) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "Journal search keywords must be 100 characters or fewer.");
        }

        PageRequest pageable = PageRequest.of(page - 1, limit);
        Page<JournalEntry> result;
        if (search.isEmpty() && (from == null || from.isBlank()) && (to == null || to.isBlank())) {
            result = journals.findByUserUserIdOrderByEntryDateDescUpdatedAtDesc(user.getUserId(), pageable);
        } else {
            result = journals.search(user.getUserId(),
                    search.isEmpty() ? null : "%" + search.toLowerCase() + "%",
                    from == null || from.isBlank() ? null : from,
                    to == null || to.isBlank() ? null : to,
                    PageRequest.of(page - 1, limit,
                            Sort.by(Sort.Order.desc("entryDate"), Sort.Order.desc("updatedAt"))));
        }

        List<Dtos.JournalDto> items = result.getContent().stream().map(this::serialize).toList();
        return new Dtos.JournalsResponse(items,
                Dtos.Pagination.of(page, limit, result.getTotalElements()));
    }

    public Dtos.JournalResponse get(User user, String journalId) {
        return new Dtos.JournalResponse(serialize(owned(user, journalId)));
    }

    @Transactional
    public Dtos.JournalResponse create(User user, Dtos.JournalRequest request) {
        users.lockById(user.getUserId()).orElseThrow();
        if (!DateTimeUtils.isValidDate(request.entryDate())) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "Journal date must be a valid calendar date in YYYY-MM-DD format.");
        }
        String today = DateTimeUtils.today(properties.getTimezone());
        if (request.entryDate().compareTo(today) > 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Journal entries cannot be dated in the future.");
        }
        if (journals.findByUserUserIdAndEntryDate(user.getUserId(), request.entryDate()).isPresent()) {
            throw new ApiException(HttpStatus.CONFLICT,
                    "A journal entry already exists for this date. Edit the existing entry instead.");
        }

        String now = DateTimeUtils.nowIso();
        JournalEntry journal = new JournalEntry();
        journal.setJournalId(UUID.randomUUID().toString());
        journal.setUser(user);
        journal.setEntryDate(request.entryDate());
        journal.setRawNotes(request.rawNotes().trim());
        journal.setPolishedContent(trimToNull(request.polishedContent()));
        journal.setSkillsLearned(trimToNull(request.skillsLearned()));
        journal.setChallengesEncountered(trimToNull(request.challengesEncountered()));
        journal.setAiAssisted(Boolean.TRUE.equals(request.aiAssisted()));
        journal.setCreatedAt(now);
        journal.setUpdatedAt(now);
        journals.save(journal);
        return new Dtos.JournalResponse(serialize(journal));
    }

    @Transactional
    public Dtos.JournalResponse update(User user, String journalId, Dtos.JournalRequest request) {
        users.lockById(user.getUserId()).orElseThrow();
        JournalEntry journal = owned(user, journalId);
        if (!DateTimeUtils.isValidDate(request.entryDate())) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "Journal date must be a valid calendar date in YYYY-MM-DD format.");
        }
        String today = DateTimeUtils.today(properties.getTimezone());
        if (request.entryDate().compareTo(today) > 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Journal entries cannot be dated in the future.");
        }
        if (!request.entryDate().equals(journal.getEntryDate())
                && journals.findByUserUserIdAndEntryDate(user.getUserId(), request.entryDate()).isPresent()) {
            throw new ApiException(HttpStatus.CONFLICT,
                    "A journal entry already exists for this date. Edit the existing entry instead.");
        }

        journal.setEntryDate(request.entryDate());
        journal.setRawNotes(request.rawNotes().trim());
        journal.setPolishedContent(trimToNull(request.polishedContent()));
        journal.setSkillsLearned(trimToNull(request.skillsLearned()));
        journal.setChallengesEncountered(trimToNull(request.challengesEncountered()));
        if (request.aiAssisted() != null) {
            journal.setAiAssisted(request.aiAssisted());
        }
        journal.setUpdatedAt(DateTimeUtils.nowIso());
        journals.save(journal);
        return new Dtos.JournalResponse(serialize(journal));
    }

    @Transactional
    public void delete(User user, String journalId) {
        users.lockById(user.getUserId()).orElseThrow();
        journals.delete(owned(user, journalId));
    }

    public Dtos.AiPolishResponse aiPolish(User user, Dtos.AiPolishRequest request) {
        String entryDate = null;
        if (request.entryDate() != null && !request.entryDate().isBlank()) {
            if (!DateTimeUtils.isValidDate(request.entryDate())) {
                throw new ApiException(HttpStatus.BAD_REQUEST,
                        "Journal date must be a valid calendar date in YYYY-MM-DD format.");
            }
            String today = DateTimeUtils.today(properties.getTimezone());
            if (request.entryDate().compareTo(today) > 0) {
                throw new ApiException(HttpStatus.BAD_REQUEST,
                        "Journal entries cannot be dated in the future.");
            }
            entryDate = request.entryDate();
        }

        GeminiService.GeminiResult result = geminiService.polishJournal(
                user.getUserId(), request.rawNotes(), request.skillsLearned(),
                request.challengesEncountered(), entryDate);
        return new Dtos.AiPolishResponse(result.draft(), result.model(), false);
    }

    private JournalEntry owned(User user, String journalId) {
        return journals.findByJournalIdAndUserUserId(journalId, user.getUserId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Journal entry not found."));
    }

    public Dtos.JournalDto serialize(JournalEntry journal) {
        return new Dtos.JournalDto(
                journal.getJournalId(),
                journal.getEntryDate(),
                journal.getRawNotes(),
                journal.getPolishedContent(),
                journal.getSkillsLearned(),
                journal.getChallengesEncountered(),
                journal.isAiAssisted(),
                journal.getCreatedAt(),
                journal.getUpdatedAt());
    }

    private String trimToNull(String value) {
        if (value == null) return null;
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
