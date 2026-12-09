package com.example.chatbot.dto;

import com.example.chatbot.model.Conversa;
import com.example.chatbot.model.enums.DesfechoOperacional;
import com.example.chatbot.model.enums.StatusPesquisaSatisfacao;

import java.time.LocalDateTime;

public record CicloConversaResponse(
        Long conversaId,
        DesfechoOperacional desfechoOperacional,
        LocalDateTime encerradaEm,
        StatusPesquisaSatisfacao statusPesquisaSatisfacao,
        LocalDateTime pesquisaDisparadaEm,
        Integer notaSatisfacao,
        String comentarioSatisfacao) {

    public static CicloConversaResponse de(Conversa conversa) {
        return new CicloConversaResponse(
                conversa.getId(),
                conversa.getDesfechoOperacional(),
                conversa.getEncerradaEm(),
                conversa.getStatusPesquisaSatisfacao(),
                conversa.getPesquisaDisparadaEm(),
                conversa.getNotaSatisfacao(),
                conversa.getComentarioSatisfacao());
    }
}
