package com.example.chatbot.dto;

import com.example.chatbot.model.Solicitacao;
import com.example.chatbot.model.enums.StatusSolicitacao;

import java.time.LocalDateTime;

/**
 * Retorno do registro de uma solicitacao (US 06).
 *
 * <p>{@code estimativaRetorno} e o texto que a tela exibe ("ate 5 dias uteis");
 * os campos de data ficam disponiveis para quem precisar do valor exato.
 */
public record SolicitacaoRegistradaResponse(
        Long id,
        String protocolo,
        StatusSolicitacao status,
        LocalDateTime abertoEm,
        LocalDateTime prazoPrevisto,
        String estimativaRetorno) {

    public static SolicitacaoRegistradaResponse de(Solicitacao solicitacao, String estimativaRetorno) {
        return new SolicitacaoRegistradaResponse(
                solicitacao.getId(),
                solicitacao.getProtocolo(),
                solicitacao.getStatus(),
                solicitacao.getAbertoEm(),
                solicitacao.getPrazoPrevisto(),
                estimativaRetorno);
    }
}
