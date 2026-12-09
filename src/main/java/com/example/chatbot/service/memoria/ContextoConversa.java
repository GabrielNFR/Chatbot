package com.example.chatbot.service.memoria;

import org.springframework.ai.chat.messages.Message;

import java.util.List;

/**
 * Snapshot imutável do contexto imediato recuperado da memória de sessão
 * ({@code ChatMemory}) de uma conversa (US 03).
 *
 * @param ultimoDocumento título do último documento oficial usado na sessão
 * @param ultimaSecao título da última seção oficial usada na sessão (pode ser {@code null})
 * @param ultimaPergunta última pergunta substantiva feita pela usuária na sessão
 * @param historico mensagens mantidas na janela ativa da {@code ChatMemory}
 */
public record ContextoConversa(
        String ultimoDocumento,
        String ultimaSecao,
        String ultimaPergunta,
        List<Message> historico) {

    public ContextoConversa {
        historico = historico == null ? List.of() : List.copyOf(historico);
    }

    public static ContextoConversa vazio() {
        return new ContextoConversa(null, null, null, List.of());
    }

    public boolean possuiAssuntoAtivo() {
        return ultimoDocumento != null && !ultimoDocumento.isBlank();
    }

    public boolean possuiContexto() {
        return possuiAssuntoAtivo() || (ultimaPergunta != null && !ultimaPergunta.isBlank());
    }
}
