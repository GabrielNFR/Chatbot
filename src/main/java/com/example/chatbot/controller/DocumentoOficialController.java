package com.example.chatbot.controller;

import com.example.chatbot.dto.DocumentoOficialDetalhe;
import com.example.chatbot.dto.DocumentoOficialRequest;
import com.example.chatbot.dto.DocumentoOficialResumo;
import com.example.chatbot.service.DocumentoOficialService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Curadoria de conteudo (US 09): gestores mantem a base oficial sem alterar
 * codigo nem reiniciar a aplicacao.
 */
@RestController
@RequestMapping("/api/documentos")
@RequiredArgsConstructor
public class DocumentoOficialController {

    private final DocumentoOficialService service;

    @GetMapping
    public List<DocumentoOficialResumo> listar() {
        return service.listar().stream()
                .map(DocumentoOficialResumo::de)
                .toList();
    }

    @GetMapping("/{id}")
    public DocumentoOficialDetalhe buscar(@PathVariable Long id) {
        return DocumentoOficialDetalhe.de(service.buscar(id));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public DocumentoOficialDetalhe criar(
            @Valid @RequestBody DocumentoOficialRequest request) {
        return DocumentoOficialDetalhe.de(service.criar(request));
    }

    @PutMapping("/{id}")
    public DocumentoOficialDetalhe atualizar(
            @PathVariable Long id,
            @Valid @RequestBody DocumentoOficialRequest request) {
        return DocumentoOficialDetalhe.de(service.atualizar(id, request));
    }

    @PostMapping("/{id}/revogar")
    public DocumentoOficialDetalhe revogar(@PathVariable Long id) {
        return DocumentoOficialDetalhe.de(service.revogar(id));
    }

    @PostMapping("/{id}/reativar")
    public DocumentoOficialDetalhe reativar(@PathVariable Long id) {
        return DocumentoOficialDetalhe.de(service.reativar(id));
    }
}
