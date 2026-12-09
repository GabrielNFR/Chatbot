package com.example.chatbot.repository;

import com.example.chatbot.model.DocumentoOficial;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface DocumentoOficialRepository extends JpaRepository<DocumentoOficial, Long> {

    List<DocumentoOficial> findByAtivoTrueOrderByIdAsc();
}
