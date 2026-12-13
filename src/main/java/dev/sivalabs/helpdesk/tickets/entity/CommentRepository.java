package dev.sivalabs.helpdesk.tickets.entity;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CommentRepository extends JpaRepository<CommentEntity, Long> {
    List<CommentEntity> findByTicketIdOrderByCreatedAtAscIdAsc(Long ticketId);
}
