package com.internlog;

import java.nio.file.*;
import java.sql.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class MigrationRehearsalTest {
    @TempDir Path temp;

    @Test void additiveMigrationCanBeReplayedAndBackupRestored() throws Exception {
        Path db = temp.resolve("synthetic");
        String url = "jdbc:h2:file:" + db.toString().replace('\\','/');
        try (Connection c=DriverManager.getConnection(url,"sa","")) {
            try (var fixture = getClass().getResourceAsStream("/legacy-schema.sql")) {
                assertNotNull(fixture);
                org.h2.tools.RunScript.execute(c, new java.io.InputStreamReader(fixture, java.nio.charset.StandardCharsets.UTF_8));
            }
        }
        Path backup=temp.resolve("backup.mv.db");
        Files.copy(temp.resolve("synthetic.mv.db"),backup);
        // Standard Maven working directory is backend; direct runner copies script in its own cwd.
        Path migration=Path.of("migrations","001-p0-p1-h2.sql");
        assertTrue(Files.isRegularFile(migration));
        String sql=Files.readString(migration);
        try(Connection c=DriverManager.getConnection(url,"sa","")) {
            for(int run=0;run<2;run++) org.h2.tools.RunScript.execute(c,new java.io.StringReader(sql));
            try(Statement s=c.createStatement()){
                assertEquals("synthetic-hash", value(s,"SELECT password_hash FROM users WHERE user_id='legacy'"));
                assertEquals("stored-sub", value(s,"SELECT google_id FROM users WHERE user_id='legacy'"));
                assertNull(value(s,"SELECT password_state FROM users WHERE user_id='legacy'"));
                assertNull(value(s,"SELECT email_verified FROM users WHERE user_id='legacy'"));
                assertNotNull(value(s,"SELECT used_at FROM password_reset_tokens"));
                assertEquals("original summary", value(s,"SELECT summary FROM weekly_reports"));
                assertEquals("sent", value(s,"SELECT status FROM notification_logs WHERE notification_id='sent'"));
                assertEquals("unknown", value(s,"SELECT status FROM notification_logs WHERE notification_id='pending'"));
                assertEquals("480", value(s,"SELECT rendered_minutes FROM daily_time_logs"));
                assertEquals("3", value(s,"SELECT COUNT(*) FROM users"));
                assertEquals("3", value(s,"SELECT COUNT(*) FROM users WHERE password_state IS NULL AND email_verified IS NULL"));
                assertEquals("2", value(s,"SELECT token_version FROM users WHERE user_id='legacy'"));
                assertEquals("8.0", value(s,"SELECT rendered_hours FROM ojt_profiles"));
                assertEquals("failed", value(s,"SELECT status FROM notification_logs WHERE notification_id='failed'"));
                assertEquals("1", value(s,"SELECT COUNT(*) FROM revoked_tokens"));
                assertEquals("1", value(s,"SELECT COUNT(*) FROM scheduler_locks"));
                assertThrows(SQLException.class, () -> s.execute("DELETE FROM users WHERE user_id='legacy'"));
                assertEquals("original notes", value(s,"SELECT raw_notes FROM journal_entries"));
            }
        }
        // Validate the migrated representative schema against every current JPA entity; no DDL writes.
        var cfg = new org.hibernate.cfg.Configuration()
                .setProperty("hibernate.connection.url", url)
                .setProperty("hibernate.connection.username", "sa")
                .setProperty("hibernate.connection.password", "")
                .setProperty("hibernate.hbm2ddl.auto", "validate")
                .setProperty("hibernate.connection.pool_size", "1");
        for (Class<?> type : new Class<?>[] {
                com.internlog.domain.User.class, com.internlog.domain.OjtProfile.class,
                com.internlog.domain.DailyTimeLog.class, com.internlog.domain.JournalEntry.class,
                com.internlog.domain.WeeklyReport.class, com.internlog.domain.PasswordResetToken.class,
                com.internlog.domain.NotificationLog.class, com.internlog.domain.RevokedToken.class,
                com.internlog.domain.SchedulerLock.class }) cfg.addAnnotatedClass(type);
        try (var factory = cfg.buildSessionFactory()) { assertTrue(factory.isOpen()); }
        Files.copy(backup,temp.resolve("restored.mv.db"));
        try(Connection c=DriverManager.getConnection("jdbc:h2:file:"+temp.resolve("restored").toString().replace('\\','/'),"sa",""); Statement s=c.createStatement()){
            assertEquals("synthetic-hash",value(s,"SELECT password_hash FROM users WHERE user_id='legacy'"));
            assertNull(value(s,"SELECT used_at FROM password_reset_tokens"));
            assertEquals("pending",value(s,"SELECT status FROM notification_logs WHERE notification_id='pending'"));
            assertEquals("original summary",value(s,"SELECT summary FROM weekly_reports"));
            assertEquals("3",value(s,"SELECT COUNT(*) FROM users"));
            assertEquals("480",value(s,"SELECT rendered_minutes FROM daily_time_logs"));
            assertEquals("original notes",value(s,"SELECT raw_notes FROM journal_entries"));
            assertThrows(SQLException.class, () -> s.executeQuery("SELECT password_state FROM users"));
        }
    }
    private String value(Statement s,String sql)throws SQLException{
        try(ResultSet r=s.executeQuery(sql)){assertTrue(r.next()); return r.getString(1);}
    }
}