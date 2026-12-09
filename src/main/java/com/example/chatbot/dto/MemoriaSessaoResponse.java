package com.example.chatbot.dto;

import com.example.chatbot.model.Conversa;
import com.example.chatbot.model.enums.StatusConversa;
import com.example.chatbot.service.memoria.ContextoConversa;

import java.time.Duration;
import java.time.LocalDateTime;

/**
 * Visão resumida do estado da memória de sessão ({@code ChatMemory}) e do
 * prazo de inatividade de uma conversa (US 03).
 */
public record MemoriaSessaoResponse(
        Long conversaId,
        StatusConversa statusConversa,
        boolean memoriaAtiva,
        String ultimoDocumento,
        String ultimaSecao,
        String ultimaPergunta,
        int quantidadeMensagensNaMemoria,
        long tempoMaximoInatividadeMinutos,
        LocalDateTime ultimaInteracaoEm,
        LocalDateTime expiraPorInatividadeEm) {

    public static MemoriaSessaoResponse de(
            Conversa conversa,
            ContextoConversa contexto,
            Duration tempoMaximoInatividade) {
        LocalDateTime expiraEm = conversa.estaAtiva()
                ? conversa.getUltimaInteracaoEm().plus(tempoMaximoInatividade)
                : null;
        return new MemoriaSessaoResponse(
                conversa.getId(),
                conversa.getStatus(),
                !contexto.historico().isEmpty(),
                contexto.ultimoDocumento(),
                contexto.ultimaSecao(),
                contexto.ultimaPergunta(),
                contexto.historico().size(),
                tempoMaximoInatividade.toMinutes(),
                conversa.getUltimaInteracaoEm(),
                expiraEm);
    }
}
