package com.internlog;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

import com.internlog.domain.NotificationLog;
import com.internlog.domain.User;
import com.internlog.service.EmailService;
import com.internlog.service.ReminderService;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Map;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

class ReminderFailureTest extends IntegrationTestSupport {
    @MockitoBean
    private EmailService emailService;

    @Autowired
    private ReminderService reminderService;

    @Test
    void emailFailureIsRecordedAndDoesNotThrow() throws Exception {
        String email = uniqueEmail("reminder");
        String token = register(email);
        String today = LocalDate.now(ZoneId.of("Asia/Manila")).toString();
        String dayName = LocalDate.parse(today).getDayOfWeek()
                .getDisplayName(java.time.format.TextStyle.FULL, java.util.Locale.ENGLISH);
        configureProfile(token, LocalDate.parse(today).minusDays(30).toString(), dayName);

        User user = users.findByEmailIgnoreCase(email).orElseThrow();
        when(emailService.sendEmail(anyString(), anyString(), anyString(), anyString()))
                .thenReturn(new EmailService.EmailResult(false, 502, null, "provider down"));

        Map<String, Object> result = reminderService.runUnloggedDayReminders(today, user.getUserId());

        Assertions.assertEquals(1, result.get("failed"));
        NotificationLog record = notifications
                .findByUserUserIdAndNotificationTypeAndReferenceDate(
                        user.getUserId(), "unlogged_day", today)
                .orElseThrow();
        Assertions.assertEquals("unknown", record.getStatus());
        Assertions.assertNotNull(record.getErrorMessage());
    }
}
