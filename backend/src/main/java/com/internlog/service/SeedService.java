package com.internlog.service;

import com.internlog.common.DateTimeUtils;
import com.internlog.config.AppProperties;
import com.internlog.domain.DailyTimeLog;
import com.internlog.domain.JournalEntry;
import com.internlog.domain.OjtProfile;
import com.internlog.domain.User;
import com.internlog.repo.DailyTimeLogRepository;
import com.internlog.repo.JournalEntryRepository;
import com.internlog.repo.OjtProfileRepository;
import com.internlog.repo.UserRepository;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class SeedService implements CommandLineRunner {
    private static final Logger log = LoggerFactory.getLogger(SeedService.class);
    private static final String DEMO_EMAIL = "student.demo@internlog.edu.ph";
    private static final String DEMO_PASSWORD = "InternLog2026!";

    private final AppProperties properties;
    private final UserRepository users;
    private final OjtProfileRepository profiles;
    private final DailyTimeLogRepository logs;
    private final JournalEntryRepository journals;
    private final PasswordEncoder passwordEncoder;
    private final MetricsService metricsService;

    public SeedService(AppProperties properties, UserRepository users, OjtProfileRepository profiles,
                       DailyTimeLogRepository logs, JournalEntryRepository journals,
                       PasswordEncoder passwordEncoder, MetricsService metricsService) {
        this.properties = properties;
        this.users = users;
        this.profiles = profiles;
        this.logs = logs;
        this.journals = journals;
        this.passwordEncoder = passwordEncoder;
        this.metricsService = metricsService;
    }

    @Override
    @Transactional
    public void run(String... args) {
        if (!properties.isSeedDemo()) return;

        String now = DateTimeUtils.nowIso();
        User demo = users.findByEmailIgnoreCase(DEMO_EMAIL).orElseGet(() -> {
            User created = new User();
            created.setUserId(UUID.randomUUID().toString());
            created.setEmail(DEMO_EMAIL);
            created.setFullName("Vinzent Emmanuel M. Lariosa");
            created.setPasswordHash(passwordEncoder.encode(DEMO_PASSWORD));
            created.setRole("student");
            created.setProfilePictureUrl("https://ui-avatars.com/api/?name=Vinzent+Lariosa&background=0D9488&color=fff");
            created.setStudentIdNumber("22-4518-892");
            created.setContactNumber("+63 917 555 0192");
            created.setAcademicProgram("BS in Information Technology");
            created.setCreatedAt(now);
            created.setUpdatedAt(now);
            created.setLastLoginAt(now);
            created.setTokenVersion(0);
            return users.save(created);
        });

        OjtProfile profile = profiles.findByUserUserId(demo.getUserId()).orElseGet(() -> {
            OjtProfile created = new OjtProfile();
            created.setProfileId(UUID.randomUUID().toString());
            created.setUser(demo);
            created.setCompanyName("Accenture Technology Solutions PH");
            created.setRequiredHours(486);
            created.setRenderedHours(120);
            created.setStartDate("2026-11-03");
            created.setWorkingDays("Monday,Tuesday,Wednesday,Thursday,Friday");
            created.setUpdatedAt(now);
            return profiles.save(created);
        });

        if (logs.countByUserUserIdAndStatus(demo.getUserId(), "completed") == 0) {
            LocalDate cursor = LocalDate.parse("2026-11-03");
            LocalDate end = LocalDate.parse("2026-11-23");
            while (!cursor.isAfter(end)) {
                if (cursor.getDayOfWeek() != DayOfWeek.SATURDAY
                        && cursor.getDayOfWeek() != DayOfWeek.SUNDAY) {
                    DailyTimeLog log = new DailyTimeLog();
                    log.setLogId(UUID.randomUUID().toString());
                    log.setUser(demo);
                    log.setLogDate(cursor.toString());
                    log.setTimeIn("08:00");
                    log.setTimeOut("17:00");
                    log.setBreakMinutes(60);
                    log.setRenderedMinutes(480);
                    log.setStatus("completed");
                    log.setCreatedAt(now);
                    log.setUpdatedAt(now);
                    logs.save(log);
                }
                cursor = cursor.plusDays(1);
            }
        }

        if (journals.countByUserUserIdAndEntryDateBetween(demo.getUserId(), "2026-11-03", "2026-11-05") == 0) {
            createJournal(demo, now, "2026-11-03",
                    "First day orientation. Met the team, reviewed the onboarding checklist, and set up my development environment.",
                    "On my first day, I completed the company orientation and met the project team. I reviewed the onboarding checklist, configured my development environment, and documented the access requirements needed for the coming week.",
                    "Company onboarding and environment setup",
                    "Learning the project structure and tooling");
            createJournal(demo, now, "2026-11-04",
                    "Read the codebase, traced the login flow, and fixed a small validation issue in the registration form.",
                    "I explored the codebase and traced the authentication flow from the client form to the API. I then corrected a validation issue in the registration form and verified the fix with a manual test.",
                    "Code tracing and form validation",
                    "Understanding the existing authentication structure");
            createJournal(demo, now, "2026-11-05",
                    "Worked on API documentation and tested error handling for invalid login attempts.",
                    "I updated the API documentation for the authentication endpoints and tested the error handling for invalid login attempts. I confirmed that the client displays clear messages for rejected credentials.",
                    "API documentation and error handling",
                    "Keeping documentation aligned with the implemented responses");
        }

        metricsService.recalculateProfileCache(demo.getUserId());
        log.info("Demo data ready for {}", DEMO_EMAIL);
    }

    private void createJournal(User user, String now, String date, String raw, String polished,
                               String skills, String challenges) {
        JournalEntry journal = new JournalEntry();
        journal.setJournalId(UUID.randomUUID().toString());
        journal.setUser(user);
        journal.setEntryDate(date);
        journal.setRawNotes(raw);
        journal.setPolishedContent(polished);
        journal.setSkillsLearned(skills);
        journal.setChallengesEncountered(challenges);
        journal.setAiAssisted(false);
        journal.setCreatedAt(now);
        journal.setUpdatedAt(now);
        journals.save(journal);
    }
}
