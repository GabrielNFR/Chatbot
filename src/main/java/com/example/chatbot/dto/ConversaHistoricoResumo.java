package com.example.chatbot.dto;

import com.example.chatbot.model.Conversa;
import com.example.chatbot.model.enums.StatusConversa;

import java.time.LocalDateTime;

/** Linha do histórico de conversas do cliente na ficha do atendente (US 08). */
public record ConversaHistoricoResumo(
        Long id,
        String canal,
        StatusConversa status,
        LocalDateTime iniciadaEm,
        LocalDateTime encerradaEm,
        LocalDateTime ultimaInteracaoEm) {

    public static ConversaHistoricoResumo de(Conversa conversa) {
        return new ConversaHistoricoResumo(
                conversa.getId(),
                conversa.getCanal(),
                conversa.getStatus(),
                conversa.getIniciadaEm(),
                conversa.getEncerradaEm(),
                conversa.getUltimaInteracaoEm());
    }
}
