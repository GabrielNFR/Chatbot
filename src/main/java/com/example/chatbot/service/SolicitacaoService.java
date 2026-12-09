package com.example.chatbot.service;

import com.example.chatbot.model.Solicitacao;
import com.example.chatbot.model.enums.StatusSolicitacao;
import com.example.chatbot.repository.SolicitacaoRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class SolicitacaoService {

    private final SolicitacaoRepository solicitacoes;

    private static final List<StatusSolicitacao> STATUS_PENDENTES =
            List.of(
                    StatusSolicitacao.ABERTA,
                    StatusSolicitacao.EM_ANALISE,
                    StatusSolicitacao.EM_ANDAMENTO
            );

    public Optional<Solicitacao> consultarProtocolo(
            Long clienteId, String protocolo) {

        validarClienteId(clienteId);

        if (protocolo == null || protocolo.isBlank()) {
            throw new IllegalArgumentException(
                    "O protocolo e obrigatorio.");
        }

        return solicitacoes.findByProtocoloAndClienteId(
                protocolo.trim(), clienteId);
    }

    public List<Solicitacao> listarSolicitacoes(Long clienteId) {
        validarClienteId(clienteId);

        return solicitacoes
                .findByClienteIdOrderByAtualizadoEmDesc(clienteId);
    }

    public List<Solicitacao> listarPendentes(Long clienteId) {
        validarClienteId(clienteId);

        return solicitacoes
                .findByClienteIdAndStatusInOrderByAtualizadoEmDesc(
                        clienteId, STATUS_PENDENTES);
    }

    private void validarClienteId(Long clienteId) {
        if (clienteId == null || clienteId <= 0) {
            throw new IllegalArgumentException(
                    "O identificador do cliente e invalido.");
        }
    }
}