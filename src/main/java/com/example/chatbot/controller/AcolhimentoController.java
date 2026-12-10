package com.example.chatbot.controller;

import com.example.chatbot.dto.AcolhimentoResponse;
import com.example.chatbot.dto.ClienteIdentificadoResponse;
import com.example.chatbot.dto.IdentificacaoRequest;
import com.example.chatbot.service.identificacao.AcolhimentoService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Acolhimento e identificacao da usuaria (US 01). */
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class AcolhimentoController {

    private final AcolhimentoService service;

    @GetMapping("/acolhimento")
    public AcolhimentoResponse acolhimento() {
        return service.acolhimento();
    }

    @PostMapping("/identificacao")
    public ClienteIdentificadoResponse identificar(
            @Valid @RequestBody IdentificacaoRequest request) {
        return service.identificar(request);
    }
}
