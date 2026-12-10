package com.example.chatbot.dto;

import com.example.chatbot.model.Solicitacao;
import com.example.chatbot.model.enums.StatusSolicitacao;

import java.time.LocalDateTime;

/** Solicitação do cliente na ficha do atendente (US 08). */
public record SolicitacaoHistoricoResumo(
        Long id,
        String protocolo,
        String descricao,
        StatusSolicitacao status,
        LocalDateTime abertoEm,
        LocalDateTime prazoPrevisto) {

    public static SolicitacaoHistoricoResumo de(Solicitacao solicitacao) {
        return new SolicitacaoHistoricoResumo(
                solicitacao.getId(),
                solicitacao.getProtocolo(),
                solicitacao.getDescricao(),
                solicitacao.getStatus(),
                solicitacao.getAbertoEm(),
                solicitacao.getPrazoPrevisto());
    }
}
