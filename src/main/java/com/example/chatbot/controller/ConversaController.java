package com.example.chatbot.controller;

import com.example.chatbot.dto.ConversaResumo;
import com.example.chatbot.dto.CicloConversaResponse;
import com.example.chatbot.dto.ContextoAtendimentoResponse;
import com.example.chatbot.dto.MemoriaSessaoResponse;
import com.example.chatbot.dto.MensagemAtendenteRequest;
import com.example.chatbot.dto.MensagemResumo;
import com.example.chatbot.dto.NovaConversaRequest;
import com.example.chatbot.dto.NovaMensagemRequest;
import com.example.chatbot.dto.NovaSolicitacaoRequest;
import com.example.chatbot.dto.PaginaResponse;
import com.example.chatbot.dto.PesquisaSatisfacaoRequest;
import com.example.chatbot.dto.SolicitacaoRegistradaResponse;
import com.example.chatbot.service.ConversaService;
import com.example.chatbot.service.AtendimentoService;
import com.example.chatbot.dto.TransferenciaRequest;
import com.example.chatbot.dto.AssumirAtendimentoRequest;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;


@RestController
@RequestMapping("/api/conversas")
@RequiredArgsConstructor
public class ConversaController {

    private final ConversaService service;
    private final AtendimentoService atendimento;

    @GetMapping
    public PaginaResponse<ConversaResumo> listar(
            @PageableDefault(size = 20, sort = {"ultimaInteracaoEm", "id"}, direction = Sort.Direction.DESC)
            Pageable pageable) {
        return service.listar(pageable);
    }

    @GetMapping("/cliente/{clienteId}")
    public PaginaResponse<ConversaResumo> listarPorCliente(
            @PathVariable Long clienteId,
            @PageableDefault(size = 20, sort = {"ultimaInteracaoEm", "id"}, direction = Sort.Direction.DESC)
            Pageable pageable) {
        return service.listarPorCliente(clienteId, pageable);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ConversaResumo criar(@RequestBody NovaConversaRequest request) {
        return service.criarConversa(request.clienteId(), request.canal());
    }

    @GetMapping("/fila")
    public List<ConversaResumo> listarFila() {
        return service.listarFila();
    }

    @PostMapping("/{id}/assumir")
    public ConversaResumo assumir(
            @PathVariable Long id,
            @Valid @RequestBody AssumirAtendimentoRequest request) {
        return service.assumirAtendimento(id, request.atendenteId());
    }

    @PostMapping("/{id}/transferencia")
    public ConversaResumo transferir(@PathVariable Long id, @Valid @RequestBody TransferenciaRequest request) {
        return service.transferirParaAtendente(id, request.motivo());
    }

    @PostMapping("/{id}/solicitacoes")
    @ResponseStatus(HttpStatus.CREATED)
    public SolicitacaoRegistradaResponse registrarSolicitacao(
            @PathVariable Long id,
            @Valid @RequestBody NovaSolicitacaoRequest request) {
        return service.registrarSolicitacao(id, request);
    }

    @GetMapping("/{id}/mensagens")
    public PaginaResponse<MensagemResumo> listarMensagens(
            @PathVariable Long id,
            @PageableDefault(size = 50) Pageable pageable) {
        return service.listarMensagens(id, pageable);
    }

    @PostMapping("/{id}/mensagens")
    @ResponseStatus(HttpStatus.CREATED)
    public MensagemResumo registrarMensagem(
            @PathVariable Long id,
            @Valid @RequestBody NovaMensagemRequest request) {
        return service.registrarMensagem(id, request.conteudo());
    }

    @PostMapping("/{id}/mensagens/atendente")
    @ResponseStatus(HttpStatus.CREATED)
    public MensagemResumo registrarMensagemAtendente(
            @PathVariable Long id,
            @Valid @RequestBody MensagemAtendenteRequest request) {
        return service.registrarMensagemAtendente(
            id, request.atendenteId(), request.conteudo());
    }

    @PostMapping("/{id}/encerrar")
    public CicloConversaResponse encerrar(@PathVariable Long id) {
        return service.encerrar(id);
    }

    @GetMapping("/{id}/ciclo")
    public CicloConversaResponse consultarCiclo(@PathVariable Long id) {
        return service.consultarCiclo(id);
    }

    /** Ficha consolidada e sintese para o atendente (US 08). */
    @GetMapping("/{id}/contexto")
    public ContextoAtendimentoResponse contexto(@PathVariable Long id) {
        return atendimento.contexto(id);
    }

    @GetMapping("/{id}/memoria")
    public MemoriaSessaoResponse consultarMemoria(@PathVariable Long id) {
        return service.consultarMemoria(id);
    }

    @PostMapping("/{id}/pesquisa-satisfacao")
    public CicloConversaResponse registrarSatisfacao(
            @PathVariable Long id,
            @Valid @RequestBody PesquisaSatisfacaoRequest request) {
        return service.registrarSatisfacao(id, request);
    }
}
