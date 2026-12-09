package com.example.chatbot.service.memoria;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/**
 * Exceção lançada quando uma mensagem chega para uma conversa que já excedeu
 * o limite de inatividade e acaba de ser encerrada automaticamente (US 03).
 *
 * <p>Permite que {@code @Transactional(noRollbackFor = ...)} confirme o
 * encerramento automático e a limpeza da memória antes de retornar HTTP 409.
 */
public class ConversaEncerradaPorInatividadeException extends ResponseStatusException {

    public ConversaEncerradaPorInatividadeException() {
        super(HttpStatus.CONFLICT,
                "A conversa foi encerrada automaticamente por inatividade. Inicie uma nova conversa.");
    }
}
