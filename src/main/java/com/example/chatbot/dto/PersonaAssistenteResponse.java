package com.example.chatbot.dto;

import com.example.chatbot.model.PersonaAssistente;

import java.time.LocalDateTime;

public record PersonaAssistenteResponse(
        String nome,
        String papel,
        String tom,
        String instrucoes,
        LocalDateTime atualizadoEm) {

    public static PersonaAssistenteResponse de(PersonaAssistente persona) {
        return new PersonaAssistenteResponse(
                persona.getNome(),
                persona.getPapel(),
                persona.getTom(),
                persona.getInstrucoes(),
                persona.getAtualizadoEm());
    }
}
