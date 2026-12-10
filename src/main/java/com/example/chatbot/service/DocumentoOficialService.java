package com.example.chatbot.service;

import com.example.chatbot.dto.DocumentoOficialRequest;
import com.example.chatbot.model.DocumentoOficial;
import com.example.chatbot.repository.DocumentoOficialRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

/**
 * Curadoria dos documentos oficiais (US 09).
 *
 * <p>Nao ha cache: {@code BaseConhecimentoService} reconstroi o indice a cada
 * consulta a partir dos documentos ativos, entao revogar um documento o retira
 * das respostas imediatamente.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class DocumentoOficialService {

    private final DocumentoOficialRepository documentos;

    public List<DocumentoOficial> listar() {
        return documentos.findAll();
    }

    public DocumentoOficial buscar(Long id) {
        return documentos.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Documento nao encontrado: " + id));
    }

    @Transactional
    public DocumentoOficial criar(DocumentoOficialRequest request) {
        try {
            return documentos.save(
                    new DocumentoOficial(request.titulo(), request.conteudo()));
        } catch (IllegalArgumentException e) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, e.getMessage(), e);
        }
    }

    @Transactional
    public DocumentoOficial atualizar(Long id, DocumentoOficialRequest request) {
        DocumentoOficial documento = buscar(id);
        try {
            documento.atualizar(request.titulo(), request.conteudo());
        } catch (IllegalArgumentException e) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, e.getMessage(), e);
        }
        return documento;
    }

    @Transactional
    public DocumentoOficial revogar(Long id) {
        DocumentoOficial documento = buscar(id);
        documento.revogar();
        return documento;
    }

    @Transactional
    public DocumentoOficial reativar(Long id) {
        DocumentoOficial documento = buscar(id);
        documento.reativar();
        return documento;
    }
}
