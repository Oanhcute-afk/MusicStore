package vn.edu.iuh.musicstore.service;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.transaction.support.TransactionOperations;
import vn.edu.iuh.musicstore.model.ChatMessage;
import vn.edu.iuh.musicstore.repository.ChatMessageRepository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class SupportChatTimeoutServiceTest {
    private static final ZoneId ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final Instant FIXED_INSTANT = Instant.parse("2026-12-02T06:35:00Z");
    private static final Clock FIXED_CLOCK = Clock.fixed(FIXED_INSTANT, ZONE);

    private final ChatMessageRepository messages = mock(ChatMessageRepository.class);
    private final SupportChatEvents events = mock(SupportChatEvents.class);
    private final FakeJdbc db = new FakeJdbc();
    private final SupportChatTimeoutService service =
        new SupportChatTimeoutService(db, messages, events, TransactionOperations.withoutTransaction(), FIXED_CLOCK);

    private static final class FakeJdbc extends JdbcTemplate {
        Long staff = 10L;
        String status = "ACTIVE";
        long round = 1L;
        boolean resolutionInserted;

        @Override
        public <T> List<T> query(String sql, RowMapper<T> mapper, Object... args) {
            try {
                ResultSet row = mock(ResultSet.class);
                when(row.getLong("customer_id")).thenReturn(2L);
                when(row.getObject("assigned_staff_id", Long.class)).thenReturn(staff);
                when(row.getString("status")).thenReturn(status);
                when(row.getLong("round_no")).thenReturn(round);
                return List.of(mapper.mapRow(row, 0));
            } catch (SQLException ex) {
                throw new AssertionError(ex);
            }
        }

        @Override
        public int update(String sql, Object... args) {
            if (sql.contains("INSERT IGNORE INTO support_round_resolutions")) {
                resolutionInserted = true;
            } else if (sql.contains("status='RESOLVED'")) {
                status = "RESOLVED";
                staff = null;
            }
            return 1;
        }
    }

    @Test
    void closesActiveThreadWhenCustomerDoesNotReplyAfterFiveMinutes() {
        ChatMessage lastStaffMsg = new ChatMessage();
        lastStaffMsg.setCustomerId(2L);
        lastStaffMsg.setStaffId(10L);
        lastStaffMsg.setSenderId(10L);
        lastStaffMsg.setRoundNo(1L);
        lastStaffMsg.setSentAt(LocalDateTime.now(FIXED_CLOCK).minusMinutes(5).minusSeconds(1));
        when(messages.findTopByCustomerIdAndRoundNoOrderByIdDesc(2L, 1L)).thenReturn(Optional.of(lastStaffMsg));

        boolean closed = service.closeIfInactive(2L);

        assertTrue(closed);
        assertEquals("RESOLVED", db.status);
        assertNull(db.staff);
        assertTrue(db.resolutionInserted);
        ArgumentCaptor<ChatMessage> savedCaptor = ArgumentCaptor.forClass(ChatMessage.class);
        verify(messages).save(savedCaptor.capture());
        ChatMessage saved = savedCaptor.getValue();
        assertEquals(2L, saved.getCustomerId());
        assertEquals(10L, saved.getStaffId());
        assertEquals(10L, saved.getSenderId());
        assertEquals(1L, saved.getRoundNo());
        assertEquals(SupportChatTimeoutService.AUTO_CLOSE_MESSAGE, saved.getContent());
        verify(events).changed(2L);
    }

    @Test
    void doesNotCloseWhenStaffMessageIsWithinFiveMinutes() {
        ChatMessage lastStaffMsg = new ChatMessage();
        lastStaffMsg.setCustomerId(2L);
        lastStaffMsg.setStaffId(10L);
        lastStaffMsg.setSenderId(10L);
        lastStaffMsg.setRoundNo(1L);
        lastStaffMsg.setSentAt(LocalDateTime.now(FIXED_CLOCK).minusMinutes(4).minusSeconds(59));
        when(messages.findTopByCustomerIdAndRoundNoOrderByIdDesc(2L, 1L)).thenReturn(Optional.of(lastStaffMsg));

        boolean closed = service.closeIfInactive(2L);

        assertFalse(closed);
        assertEquals("ACTIVE", db.status);
        assertEquals(10L, db.staff);
        assertFalse(db.resolutionInserted);
        verify(messages, never()).save(any());
        verifyNoInteractions(events);
    }

    @Test
    void doesNotCloseWhenCustomerSentLatestMessage() {
        ChatMessage lastCustomerMsg = new ChatMessage();
        lastCustomerMsg.setCustomerId(2L);
        lastCustomerMsg.setStaffId(10L);
        lastCustomerMsg.setSenderId(2L);
        lastCustomerMsg.setRoundNo(1L);
        lastCustomerMsg.setSentAt(LocalDateTime.now(FIXED_CLOCK).minusMinutes(10));
        when(messages.findTopByCustomerIdAndRoundNoOrderByIdDesc(2L, 1L)).thenReturn(Optional.of(lastCustomerMsg));

        boolean closed = service.closeIfInactive(2L);

        assertFalse(closed);
        assertEquals("ACTIVE", db.status);
        assertEquals(10L, db.staff);
        verify(messages, never()).save(any());
        verifyNoInteractions(events);
    }

    @Test
    void doesNotCloseWhenThreadIsAlreadyResolvedOrWaiting() {
        db.status = "WAITING";
        db.staff = null;

        boolean closed = service.closeIfInactive(2L);

        assertFalse(closed);
        verifyNoInteractions(messages, events);
    }
}
