package com.example.chatbot.repository;

import com.example.chatbot.model.MensagemMemoria;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface MensagemMemoriaRepository extends JpaRepository<MensagemMemoria, Long> {

    List<MensagemMemoria> findByConversationIdOrderByIdAsc(String conversationId);

    @Query("select distinct m.conversationId from MensagemMemoria m order by m.conversationId asc")
    List<String> listarConversationIds();

    @Modifying(flushAutomatically = true)
    @Query("delete from MensagemMemoria m where m.conversationId = :conversationId")
    void deleteByConversationId(@Param("conversationId") String conversationId);

    long countByConversationId(String conversationId);
}
