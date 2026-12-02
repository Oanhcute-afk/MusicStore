package vn.edu.iuh.musicstore.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionOperations;
import org.springframework.transaction.support.TransactionTemplate;
import vn.edu.iuh.musicstore.model.ChatMessage;
import vn.edu.iuh.musicstore.repository.ChatMessageRepository;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

/**
 * Automatically ends an active staff support session when the customer does not reply
 * to the staff member's latest message within 5 minutes, preserving the round in history.
 */
@Service
public class SupportChatTimeoutService {
    private static final Logger log = LoggerFactory.getLogger(SupportChatTimeoutService.class);

    public static final long INACTIVITY_TIMEOUT_MINUTES = 5L;
    public static final String AUTO_CLOSE_MESSAGE =
        "[Hệ thống] Phiên trò chuyện đã tự động kết thúc do khách hàng không phản hồi quá 5 phút.";

    private final JdbcTemplate db;
    private final ChatMessageRepository messages;
    private final SupportChatEvents events;
    private final TransactionOperations tx;
    private final Clock clock;

    @Autowired
    public SupportChatTimeoutService(JdbcTemplate db, ChatMessageRepository messages,
                                     SupportChatEvents events, PlatformTransactionManager txManager) {
        this(db, messages, events, new TransactionTemplate(txManager), Clock.systemDefaultZone());
    }

    SupportChatTimeoutService(JdbcTemplate db, ChatMessageRepository messages,
                              SupportChatEvents events, TransactionOperations tx, Clock clock) {
        this.db = db;
        this.messages = messages;
        this.events = events;
        this.tx = tx;
        this.clock = clock;
    }

    private record ThreadRow(Long customerId, Long staffId, String status, long round) {}

    @Scheduled(fixedDelay = 15_000L)
    public void closeInactiveConversations() {
        LocalDateTime now = LocalDateTime.now(clock);
        LocalDateTime cutoff = now.minusMinutes(INACTIVITY_TIMEOUT_MINUTES);
        List<Long> candidates;
        try {
            candidates = db.queryForList("""
                SELECT c.customer_id
                FROM support_conversations c
                JOIN users s ON s.id = c.assigned_staff_id
                WHERE c.status = 'ACTIVE'
                  AND c.assigned_staff_id IS NOT NULL
                  AND s.role IN ('STAFF', 'STAFF_LEADER')
                  AND EXISTS (
                      SELECT 1 FROM chat_messages m
                      WHERE m.id = (
                          SELECT m2.id FROM chat_messages m2
                          WHERE m2.customer_id = c.customer_id AND m2.round_no = c.round_no
                          ORDER BY m2.id DESC LIMIT 1
                      )
                      AND m.sender_id <> c.customer_id
                      AND m.sent_at <= ?
                  )
                """, Long.class, cutoff);
        } catch (Exception ex) {
            log.warn("Failed to scan inactive support conversations", ex);
            return;
        }
        for (Long customerId : candidates) {
            try {
                closeIfInactive(customerId, cutoff, now);
            } catch (Exception ex) {
                log.warn("Failed to auto-close inactive support conversation for customer {}", customerId, ex);
            }
        }
    }

    public boolean closeIfInactive(Long customerId) {
        LocalDateTime now = LocalDateTime.now(clock);
        return closeIfInactive(customerId, now.minusMinutes(INACTIVITY_TIMEOUT_MINUTES), now);
    }

    boolean closeIfInactive(Long customerId, LocalDateTime cutoff, LocalDateTime now) {
        Boolean closed = tx.execute(status -> {
            List<ThreadRow> rows = db.query("""
                SELECT customer_id, assigned_staff_id, status, round_no
                FROM support_conversations WHERE customer_id=? FOR UPDATE
                """, (rs, n) -> new ThreadRow(
                rs.getLong("customer_id"),
                rs.getObject("assigned_staff_id", Long.class),
                rs.getString("status"),
                rs.getLong("round_no")
            ), customerId);
            if (rows.isEmpty()) {
                return false;
            }
            ThreadRow thread = rows.get(0);
            if (!"ACTIVE".equals(thread.status()) || thread.staffId() == null) {
                return false;
            }
            ChatMessage latest = messages
                .findTopByCustomerIdAndRoundNoOrderByIdDesc(customerId, thread.round())
                .orElse(null);
            if (latest == null
                || Objects.equals(latest.getSenderId(), customerId)
                || latest.getSentAt() == null
                || latest.getSentAt().isAfter(cutoff)) {
                return false;
            }

            ChatMessage closingNotice = new ChatMessage();
            closingNotice.setCustomerId(customerId);
            closingNotice.setStaffId(thread.staffId());
            closingNotice.setSenderId(thread.staffId());
            closingNotice.setRoundNo(thread.round());
            closingNotice.setHasImage(false);
            closingNotice.setContent(AUTO_CLOSE_MESSAGE);
            closingNotice.setIsRead(false);
            closingNotice.setSentAt(now);
            messages.save(closingNotice);

            db.update("""
                INSERT IGNORE INTO support_round_resolutions(customer_id, round_no, staff_id)
                VALUES (?, ?, ?)
                """, customerId, thread.round(), thread.staffId());

            db.update("""
                UPDATE support_conversations
                SET status='RESOLVED', assigned_staff_id=NULL, resolved_at=NOW(6),
                    updated_at=NOW(6), staff_typing_until=NULL, customer_typing_until=NULL
                WHERE customer_id=?
                """, customerId);

            events.changed(customerId);
            return true;
        });
        return Boolean.TRUE.equals(closed);
    }
}
