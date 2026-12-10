package com.example.chatbot.repository;

import com.example.chatbot.model.PersonaAssistente;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface PersonaAssistenteRepository
        extends JpaRepository<PersonaAssistente, Long> {

    Optional<PersonaAssistente> findFirstByOrderByIdAsc();
}
