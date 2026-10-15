package vn.edu.iuh.musicstore.controller;

import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.web.server.ResponseStatusException;
import vn.edu.iuh.musicstore.model.ChatMessage;
import vn.edu.iuh.musicstore.model.User;
import vn.edu.iuh.musicstore.repository.ChatMessageRepository;
import vn.edu.iuh.musicstore.repository.UserRepository;
import vn.edu.iuh.musicstore.service.CurrentUser;
import vn.edu.iuh.musicstore.service.SupportChatEvents;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** Controller-level permission/round tests; real concurrency requires MariaDB integration tests. */
class SupportChatWorkflowTest {
    private final CurrentUser current = mock(CurrentUser.class);
    private final ChatMessageRepository messages = mock(ChatMessageRepository.class);
    private final UserRepository users = mock(UserRepository.class);
    private final SupportChatEvents events = mock(SupportChatEvents.class);
    private final FakeJdbc db = new FakeJdbc();
    private final ChatController controller = new ChatController(messages, users, current, db, events);

    private static final class FakeJdbc extends JdbcTemplate {
        Long staff = 10L;
        String status = "ACTIVE";
        long round = 1;
        boolean alreadyAssigned;

        @Override
        public <T> List<T> query(String sql, RowMapper<T> mapper, Object... args) {
            try {
                ResultSet row = mock(ResultSet.class);
                when(row.getLong("customer_id")).thenReturn(2L);
                when(row.getObject("assigned_staff_id", Long.class)).thenReturn(staff);
                when(row.getString("status")).thenReturn(status);
                when(row.getLong("round_no")).thenReturn(round);
                return List.of(mapper.mapRow(row, 0));
            } catch (SQLException error) {
                throw new AssertionError(error);
            }
        }

        @Override
        @SuppressWarnings("unchecked")
        public <T> T queryForObject(String sql, Class<T> requiredType, Object... args) {
            return (T) Long.valueOf(alreadyAssigned ? 1 : 0);
        }

        @Override
        public int update(String sql, Object... args) {
            if (sql.contains("status='RESOLVED'")) {
                staff = null;
                status = "RESOLVED";
            } else if (sql.contains("round_no=round_no+1")) {
                staff = null;
                status = "WAITING";
                round++;
            } else if (sql.contains("status='ACTIVE'")) {
                staff = (Long) args[0];
                status = "ACTIVE";
            }
            return 1;
        }
    }

    private void actor(long id, String role) {
        User user = new User();
        user.setId(id);
        user.setRole(role);
        user.setFullName("Test");
        user.setIsActive(true);
        when(current.get()).thenReturn(user);
        when(users.findById(id)).thenReturn(Optional.of(user));
    }

    @Test
    void otherStaffCannotReadSendOrClaimActiveThread() {
        actor(11L, "STAFF_LEADER");
        assertThrows(ResponseStatusException.class, () -> controller.conversation(2L));
        assertThrows(ResponseStatusException.class, () -> controller.send(new ChatController.Message(2L, null, "Xin chào", 1L)));
        assertThrows(ResponseStatusException.class, () -> controller.claim(2L, new ChatController.Round(1L)));
        verifyNoInteractions(messages);
    }

    @Test
    void assignedStaffCanSendAndCannotClaimSecondCustomer() {
        actor(10L, "STAFF");
        when(messages.save(any(ChatMessage.class))).thenAnswer(invocation -> invocation.getArgument(0));
        ChatMessage message = controller.send(new ChatController.Message(2L, null, "Xin chào", 1L));
        assertEquals(10L, message.getSenderId());
        assertEquals(1L, message.getRoundNo());
        db.status = "WAITING";
        db.staff = null;
        db.alreadyAssigned = true;
        assertThrows(ResponseStatusException.class, () -> controller.claim(2L, new ChatController.Round(1L)));
    }

    @Test
    void customerResolvesThenReopensAndOldRoundCannotSend() {
        actor(2L, "CUSTOMER");
        controller.resolve(new ChatController.Round(1L));
        assertEquals("RESOLVED", db.status);
        assertNull(db.staff);
        assertThrows(ResponseStatusException.class, () -> controller.send(new ChatController.Message(null, null, "Tin cũ", 1L)));
        controller.reopen(new ChatController.Round(1L));
        assertEquals("WAITING", db.status);
        assertEquals(2L, db.round);
        actor(11L, "STAFF_LEADER");
        controller.claim(2L, new ChatController.Round(2L));
        assertEquals(11L, db.staff);
        assertThrows(ResponseStatusException.class, () -> controller.send(new ChatController.Message(2L, null, "Tin cũ", 1L)));
    }
}
