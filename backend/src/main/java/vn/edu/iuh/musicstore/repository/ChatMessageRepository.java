package vn.edu.iuh.musicstore.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import vn.edu.iuh.musicstore.model.ChatMessage;
import java.util.List;
import java.util.Optional;

public interface ChatMessageRepository extends JpaRepository<ChatMessage, Long> {
    List<ChatMessage> findByCustomerIdOrderBySentAtAscIdAsc(Long customerId);

    List<ChatMessage> findByCustomerIdAndRoundNoOrderBySentAtAscIdAsc(Long customerId, Long roundNo);

    Optional<ChatMessage> findTopByCustomerIdAndRoundNoOrderByIdDesc(Long customerId, Long roundNo);

    @Query("SELECT m FROM ChatMessage m WHERE m.customerId=:customerId AND (:round IS NULL OR m.roundNo=:round) AND m.id<:before ORDER BY m.id DESC")
    List<ChatMessage> page(@Param("customerId") Long customerId, @Param("round") Long round,
        @Param("before") Long before, org.springframework.data.domain.Pageable pageable);

    // Mark only messages the employee actually received, not messages arriving later.
    @Modifying
    @Query("""
        UPDATE ChatMessage m SET m.isRead = true
        WHERE m.customerId = :customerId
          AND m.senderId = :customerId
          AND m.roundNo = :round
          AND (m.isRead = false OR m.isRead IS NULL)
          AND m.id <= :upToId
        """)
    int markCustomerMessagesRead(@Param("customerId") Long customerId,
    @Param("upToId") Long upToId, @Param("round") Long round);

    @Modifying
    @Query("""
        UPDATE ChatMessage m SET m.isRead = true
        WHERE m.customerId = :customerId AND m.senderId <> :customerId
          AND (m.isRead = false OR m.isRead IS NULL)
          AND m.id <= :upToId
        """)
    int markStaffMessagesRead(@Param("customerId") Long customerId,
    @Param("upToId") Long upToId);
}
