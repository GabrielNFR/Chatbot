package com.example.chatbot.service.conhecimento;

import com.example.chatbot.repository.DocumentoOficialRepository;
import com.example.chatbot.service.memoria.ContextoConversa;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Consulta a base de diretrizes oficiais (US 02).
 *
 * <p>O índice é montado a cada consulta a partir dos documentos <em>ativos</em>
 * no banco. Com o volume de uma base de manuais isso custa poucos
 * milissegundos e garante que um documento revogado ou atualizado (US 09)
 * deixa de ser usado na mesma hora, sem cache para invalidar.
 */
@Service
public class BaseConhecimentoService {

    private final DocumentoOficialRepository documentos;
    private final double coberturaMinima;
    private final int maximoTrechos;

    public BaseConhecimentoService(
            DocumentoOficialRepository documentos,
            @Value("${app.base-conhecimento.cobertura-minima:0.5}") double coberturaMinima,
            @Value("${app.base-conhecimento.max-trechos:3}") int maximoTrechos) {
        this.documentos = documentos;
        this.coberturaMinima = coberturaMinima;
        this.maximoTrechos = maximoTrechos;
    }

    /** Trechos que fundamentam a resposta, do mais para o menos relevante. Vazio = fora da base. */
    @Transactional(readOnly = true)
    public List<TrechoRelevante> buscar(String pergunta) {
        return IndiceBaseConhecimento
                .construir(documentos.findByAtivoTrueOrderByIdAsc())
                .buscar(pergunta, coberturaMinima, maximoTrechos);
    }

    /**
     * Trechos que fundamentam a resposta considerando o contexto imediato da
     * sessão recuperado pela {@code ChatMemory} (US 03).
     */
    @Transactional(readOnly = true)
    public List<TrechoRelevante> buscar(String pergunta, ContextoConversa contexto) {
        if (contexto == null || !contexto.possuiContexto()) {
            return buscar(pergunta);
        }
        return IndiceBaseConhecimento
                .construir(documentos.findByAtivoTrueOrderByIdAsc())
                .buscarComContexto(pergunta, contexto, coberturaMinima, maximoTrechos);
    }
}
