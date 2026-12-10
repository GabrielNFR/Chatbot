package com.example.chatbot.service;

import com.example.chatbot.model.Cliente;
import com.example.chatbot.model.Solicitacao;
import com.example.chatbot.model.enums.StatusSolicitacao;
import com.example.chatbot.repository.SolicitacaoRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Service
@Transactional(readOnly = true)
public class SolicitacaoService {

    private final SolicitacaoRepository solicitacoes;
    private final int prazoDias;

    public SolicitacaoService(
            SolicitacaoRepository solicitacoes,
            @Value("${app.solicitacao.prazo-dias:5}") int prazoDias) {

        if (prazoDias < 1) {
            throw new IllegalArgumentException(
                    "app.solicitacao.prazo-dias deve ser ao menos 1.");
        }

        this.solicitacoes = solicitacoes;
        this.prazoDias = prazoDias;
    }

    private static final List<StatusSolicitacao> STATUS_PENDENTES =
            List.of(
                    StatusSolicitacao.ABERTA,
                    StatusSolicitacao.EM_ANALISE,
                    StatusSolicitacao.EM_ANDAMENTO
            );

    /**
     * Abre uma solicitacao para o cliente (US 06): gera o protocolo, define o
     * prazo previsto e persiste no estado {@code ABERTA}.
     */
    @Transactional
    public Solicitacao abrir(Cliente cliente, String descricao) {

        if (cliente == null) {
            throw new IllegalArgumentException("O cliente e obrigatorio.");
        }

        LocalDateTime prazoPrevisto =
                LocalDateTime.now().plusDays(prazoDias);

        return solicitacoes.save(
                new Solicitacao(
                        gerarProtocolo(),
                        cliente,
                        descricao,
                        prazoPrevisto));
    }

    /** Texto exibido na tela ao lado do protocolo. */
    public String estimativaRetorno() {
        return prazoDias == 1
                ? "até 1 dia útil"
                : "até " + prazoDias + " dias úteis";
    }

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

    /**
     * Protocolo no formato {@code AAAA-NNNNN}, sequencial por ano. O laco cobre
     * protocolos revogados ou semeados manualmente que ja ocupem a sequencia.
     */
    private String gerarProtocolo() {

        String prefixo = LocalDate.now().getYear() + "-";

        long sequencia =
                solicitacoes.countByProtocoloStartingWith(prefixo) + 1;

        String candidato =
                prefixo + String.format("%05d", sequencia);

        while (solicitacoes.existsByProtocolo(candidato)) {
            sequencia++;
            candidato = prefixo + String.format("%05d", sequencia);
        }

        return candidato;
    }

    private void validarClienteId(Long clienteId) {
        if (clienteId == null || clienteId <= 0) {
            throw new IllegalArgumentException(
                    "O identificador do cliente e invalido.");
        }
    }
}
