package com.example.chatbot.service;

import com.example.chatbot.dto.PersonaAssistenteRequest;
import com.example.chatbot.model.PersonaAssistente;
import com.example.chatbot.repository.PersonaAssistenteRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/**
 * Persona do assistente (US 09): a curadoria ajusta o system prompt sem mexer
 * no codigo Java.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PersonaAssistenteService {

    private final PersonaAssistenteRepository personas;

    /** Persona vigente; a padrao nao e persistida enquanto ninguem gravar. */
    public PersonaAssistente obter() {
        return personas.findFirstByOrderByIdAsc()
                .orElseGet(PersonaAssistente::padrao);
    }

    @Transactional
    public PersonaAssistente atualizar(PersonaAssistenteRequest request) {

        PersonaAssistente persona = personas.findFirstByOrderByIdAsc()
                .orElse(null);

        try {
            if (persona == null) {
                persona = new PersonaAssistente(
                        request.nome(),
                        request.papel(),
                        request.tom(),
                        request.instrucoes());
            } else {
                persona.atualizar(
                        request.nome(),
                        request.papel(),
                        request.tom(),
                        request.instrucoes());
            }
        } catch (IllegalArgumentException e) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, e.getMessage(), e);
        }

        return personas.save(persona);
    }
}
