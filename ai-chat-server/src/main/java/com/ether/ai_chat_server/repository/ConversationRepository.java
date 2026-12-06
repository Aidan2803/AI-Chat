package com.ether.ai_chat_server.repository;

import com.ether.ai_chat_server.model.Conversation;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ConversationRepository extends JpaRepository<Conversation, Long> {
    Optional<Conversation> findByIdAndUserUsername(Long id, String username);
    boolean existsByIdAndUserUsername(Long id, String username);

    List<Conversation> findByUserId(Long userId);
    List<Conversation> findByUserUsername(String username);
    List<Conversation> findByUserUsernameOrderByCreatedAtAsc(String username);
    List<Conversation> findByUserUsernameOrderByCreatedAtDesc(String username);
    List<Conversation> findByUserUsernameOrderByLastUpdatedAtAsc(String name);
    List<Conversation> findByUserUsernameOrderByLastUpdatedAtDesc(String name);
}
