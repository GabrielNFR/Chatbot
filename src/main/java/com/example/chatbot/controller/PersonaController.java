package com.example.chatbot.controller;

import com.example.chatbot.dto.PersonaAssistenteRequest;
import com.example.chatbot.dto.PersonaAssistenteResponse;
import com.example.chatbot.service.PersonaAssistenteService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Curadoria da persona do assistente (US 09). */
@RestController
@RequestMapping("/api/persona")
@RequiredArgsConstructor
public class PersonaController {

    private final PersonaAssistenteService service;

    @GetMapping
    public PersonaAssistenteResponse consultar() {
        return PersonaAssistenteResponse.de(service.obter());
    }

    @PutMapping
    public PersonaAssistenteResponse atualizar(
            @Valid @RequestBody PersonaAssistenteRequest request) {
        return PersonaAssistenteResponse.de(service.atualizar(request));
    }
}
