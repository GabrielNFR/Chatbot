package com.example.chatbot.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

public record PesquisaSatisfacaoRequest(
        @Min(1) @Max(5) int nota,
        @Size(max = 1000) String comentario) {
}
