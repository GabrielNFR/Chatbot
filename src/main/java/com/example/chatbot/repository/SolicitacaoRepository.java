package com.example.chatbot.repository;

import com.example.chatbot.model.Solicitacao;
import com.example.chatbot.model.enums.StatusSolicitacao;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface SolicitacaoRepository
        extends JpaRepository<Solicitacao, Long> {

    Optional<Solicitacao> findByProtocoloAndClienteId(
            String protocolo,
            Long clienteId);

    List<Solicitacao> findByClienteIdOrderByAtualizadoEmDesc(
            Long clienteId);

    List<Solicitacao> findByClienteIdAndStatusInOrderByAtualizadoEmDesc(
            Long clienteId,
            Collection<StatusSolicitacao> status);

    boolean existsByProtocolo(String protocolo);

    long countByProtocoloStartingWith(String prefixo);

    long countByClienteId(Long clienteId);

    long countByClienteIdAndStatusIn(
            Long clienteId,
            Collection<StatusSolicitacao> status);

    List<Solicitacao> findTop5ByClienteIdOrderByAtualizadoEmDesc(Long clienteId);
}