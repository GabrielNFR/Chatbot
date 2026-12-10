package com.example.chatbot.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Persona enviada pela curadoria (US 09). */
public record PersonaAssistenteRequest(
        @NotBlank @Size(max = 80) String nome,
        @NotBlank @Size(max = 160) String papel,
        @NotBlank @Size(max = 40) String tom,
        @NotBlank String instrucoes) {
}
