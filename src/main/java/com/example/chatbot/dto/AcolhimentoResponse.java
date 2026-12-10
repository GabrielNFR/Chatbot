package com.example.chatbot.dto;

import com.example.chatbot.model.enums.TipoIdentificador;

import java.util.List;

/**
 * Conteudo da tela de acolhimento (US 01).
 *
 * <p>A saudacao sai da persona vigente (US 09), entao ajustar o texto do
 * acolhimento e curadoria, nao codigo.
 */
public record AcolhimentoResponse(
        Assistente assistente,
        List<String> mensagens,
        String canal,
        boolean requerIdentificacao,
        List<OpcaoIdentificador> identificadores) {

    public record Assistente(String nome, String papel) {
    }

    public record OpcaoIdentificador(
            TipoIdentificador tipo,
            String rotulo,
            String placeholder,
            String ajuda) {
    }
}
