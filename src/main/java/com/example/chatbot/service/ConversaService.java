
package com.example.chatbot.service;

import com.example.chatbot.dto.ConversaResumo;
import com.example.chatbot.dto.CicloConversaResponse;
import com.example.chatbot.dto.MemoriaSessaoResponse;
import com.example.chatbot.dto.MensagemResumo;
import com.example.chatbot.dto.NovaSolicitacaoRequest;
import com.example.chatbot.dto.PaginaResponse;
import com.example.chatbot.dto.PesquisaSatisfacaoRequest;
import com.example.chatbot.dto.SolicitacaoRegistradaResponse;
import com.example.chatbot.model.Atendente;
import com.example.chatbot.model.Atendimento;
import com.example.chatbot.model.Chatbot;
import com.example.chatbot.model.Cliente;
import com.example.chatbot.model.Conversa;
import com.example.chatbot.model.Mensagem;
import com.example.chatbot.model.Solicitacao;
import com.example.chatbot.model.enums.RemetenteMensagem;
import com.example.chatbot.model.enums.StatusAtendimento;
import com.example.chatbot.model.enums.StatusConversa;
import com.example.chatbot.repository.AtendenteRepository;
import com.example.chatbot.repository.ChatbotRepository;
import com.example.chatbot.repository.ClienteRepository;
import com.example.chatbot.repository.ConversaRepository;
import com.example.chatbot.repository.MensagemRepository;
import com.example.chatbot.service.conhecimento.AssistenteService;
import com.example.chatbot.service.memoria.ContextoConversa;
import com.example.chatbot.service.memoria.ConversaEncerradaPorInatividadeException;
import com.example.chatbot.service.memoria.MemoriaConversaService;
import com.example.chatbot.service.memoria.SessaoInatividadeService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Function;

@Slf4j
@Service
@RequiredArgsConstructor
public class ConversaService {

    private static final int TAMANHO_MAXIMO_DA_PAGINA = 100;

    private static final DateTimeFormatter FORMATO_PRAZO =
            DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final ConversaRepository conversas;
    private final ClienteRepository clientes;
    private final ChatbotRepository chatbots;
    private final AtendenteRepository atendentes;
    private final MensagemRepository mensagens;
    private final AssistenteService assistente;
    private final MemoriaConversaService memoriaConversa;
    private final SessaoInatividadeService sessaoInatividade;
    private final SolicitacaoService solicitacaoService;
    private final ConsultaSolicitacaoService consultaSolicitacao;

    @Value("${app.atendimento.horario:de segunda a sexta, das 8h às 18h}")
    private String horarioAtendimento;

    @Transactional(readOnly = true)
    public PaginaResponse<ConversaResumo> listar(Pageable pageable) {
        Page<ConversaResumo> pagina = conversas.listarResumos(pageable);
        return PaginaResponse.de(pagina, Function.identity());
    }
    @Transactional(readOnly = true)
    public PaginaResponse<ConversaResumo> listarPorCliente(
        Long clienteId,
        Pageable pageable
    ){
        if (!clientes.existsById(clienteId)) {
            throw new ResponseStatusException(
                HttpStatus.NOT_FOUND, "Cliente nao encontrado: " + clienteId);
            }

        Page<ConversaResumo> pagina =
            conversas.findByClienteIdOrderByUltimaInteracaoEmDesc(
                    clienteId, pageable);

        return PaginaResponse.de(pagina, Function.identity());
    }

    @Transactional(readOnly = true)
    public PaginaResponse<MensagemResumo> listarMensagens(Long conversaId, Pageable pageable) {
        Pageable consulta = PageRequest.of(
                pageable.getPageNumber(),
                Math.min(pageable.getPageSize(), TAMANHO_MAXIMO_DA_PAGINA),
                Sort.by(Sort.Order.desc("enviadaEm"), Sort.Order.desc("id")));

        Page<MensagemResumo> pagina = mensagens.listarResumosPorConversa(conversaId, consulta);

        if (pagina.getTotalElements() == 0 && !conversas.existsById(conversaId)) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND, "Conversa nao encontrada: " + conversaId);
        }

        List<MensagemResumo> conteudo = new ArrayList<>(pagina.getContent());
        Collections.reverse(conteudo);

        return new PaginaResponse<>(
                conteudo,
                pagina.getNumber(),
                pagina.getSize(),
                pagina.getTotalElements(),
                pagina.getTotalPages());
    }

    @Transactional(noRollbackFor = ConversaEncerradaPorInatividadeException.class)
    public MensagemResumo registrarMensagem(Long conversaId, String conteudo) {
        if (conteudo == null || conteudo.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "O conteudo da mensagem e obrigatorio.");
        }

        Conversa conversa = buscar(conversaId);

        // US 03: impede reativacao de sessao ja expirada por inatividade,
        // efetivando o encerramento automatico e limpando a ChatMemory.
        if (sessaoInatividade.encerrarSeInativa(conversa, LocalDateTime.now())) {
            throw new ConversaEncerradaPorInatividadeException();
        }

        MensagemResumo mensagemCliente;
        try {
            Mensagem mensagem = conversa.registrarMensagem(RemetenteMensagem.CLIENTE, conteudo);
            mensagemCliente = MensagemResumo.de(mensagens.save(mensagem));
        } catch (IllegalStateException e) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, e.getMessage(), e);
        }
    
        // US 02 + US 03 + US 05: com a conversa ativa, o chatbot
        // consulta solicitacoes ou responde com base nas diretrizes
        // oficiais e na memoria de sessao.
        // Na fila ou em atendimento humano permanece em silencio (US 07).
        // A resposta entra no historico; o contrato do POST
        // continua devolvendo a mensagem da cliente.
        if (conversa.estaAtiva()) {
    String resposta = consultaSolicitacao
        .responder(
                conversa.getId(),
                conversa.getCliente().getId(),
                conteudo)
            .map(respostaConsulta -> {
                memoriaConversa.registrarInteracao(
                        conversa.getId(),
                        conteudo,
                        respostaConsulta,
                        null);

                return respostaConsulta;
            })
            .orElseGet(() -> assistente.responder(
                    conversa.getId(), conteudo));

    mensagens.save(conversa.registrarMensagem(
            RemetenteMensagem.CHATBOT, resposta));
}

return mensagemCliente;
}


    @Transactional
    public MensagemResumo registrarMensagemAtendente(
        Long conversaId,
        Long atendenteId,
        String conteudo) {

    if (conteudo == null || conteudo.isBlank()) {
        throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST, "O conteudo da mensagem e obrigatorio.");
    }

    Conversa conversa = buscar(conversaId);

    Atendimento atendimento = conversa.getAtendimento();

    if (atendimento == null || !atendimento.getAtendente().getId().equals(atendenteId) || atendimento.getStatus() != StatusAtendimento.EM_ANDAMENTO) {
        throw new ResponseStatusException(
                HttpStatus.FORBIDDEN,
                "O atendente nao possui um atendimento em andamento nesta conversa.");
    }

    try {
        Mensagem mensagem = conversa.registrarMensagem(
                RemetenteMensagem.ATENDENTE, conteudo);

        return MensagemResumo.de(mensagens.save(mensagem));

    } catch (IllegalStateException e) {
        throw new ResponseStatusException(
                HttpStatus.CONFLICT, e.getMessage(), e);
    }
}

    @Transactional
    public ConversaResumo criarConversa(Long clienteId, String canal) {
        if (clienteId == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "O clienteId e obrigatorio.");
        }

        Cliente cliente = clientes.findById(clienteId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Cliente nao encontrado: " + clienteId));

        String canalFinal = (canal == null || canal.isBlank()) ? "WEB" : canal;
        Chatbot chatbot = chatbots.findFirstByAtivoTrueOrderByIdAsc()
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.CONFLICT, "Nenhum chatbot ativo."));

        Conversa conversa = conversas.save(chatbot.iniciarConversa(cliente, canalFinal));

        String boasVindas = chatbot.getMensagemBoasVindas();

        if (boasVindas != null && !boasVindas.isBlank()) {
            Mensagem mensagemInicial = conversa.registrarMensagem(
                    RemetenteMensagem.CHATBOT,
                    boasVindas
            );

            mensagens.save(mensagemInicial);
        }

        return ConversaResumo.de(conversa);
    }

    @Transactional
    public ConversaResumo transferirParaAtendente(Long conversaId, String motivo) {
        Conversa conversa = buscar(conversaId);

        try {
            conversa.transferirParaAtendimentoHumano(motivo);
        } catch (IllegalStateException e) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, e.getMessage(), e);
        } catch (IllegalArgumentException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, e.getMessage(), e);
        }

        Mensagem mensagemSistema = conversa.registrarMensagem(
                RemetenteMensagem.SISTEMA,
                "Sua conversa está na fila de atendimento humano. Nosso horário é "
                        + horarioAtendimento + ".");
        mensagens.save(mensagemSistema);

        return ConversaResumo.de(conversa);
    }

    @Transactional(readOnly = true)
    public List<ConversaResumo> listarFila() {
        return conversas.findByStatusOrderByIniciadaEmAscIdAsc(
                        StatusConversa.AGUARDANDO_ATENDIMENTO_HUMANO)
                .stream()
                .map(ConversaResumo::de)
                .toList();
    }

    @Transactional
    public ConversaResumo assumirAtendimento(Long conversaId, Long atendenteId) {
        Conversa conversa = buscar(conversaId);

        Atendente atendente = atendentes.findById(atendenteId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Atendente nao encontrado: " + atendenteId));

        try {
            atendente.assumir(conversa);
        } catch (IllegalStateException e) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, e.getMessage(), e);
        } catch (IllegalArgumentException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, e.getMessage(), e);
        }

        return ConversaResumo.de(conversa);
    }

    @Transactional
    public CicloConversaResponse encerrar(Long conversaId) {
        Conversa conversa = buscar(conversaId);
        try {
            conversa.encerrar();
        } catch (IllegalStateException e) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, e.getMessage(), e);
        }
        memoriaConversa.limpar(conversaId);
        return CicloConversaResponse.de(conversa);
    }

    @Transactional(readOnly = true)
    public MemoriaSessaoResponse consultarMemoria(Long conversaId) {
        Conversa conversa = conversas.findById(conversaId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Conversa nao encontrada: " + conversaId));
        ContextoConversa contexto = memoriaConversa.obterContexto(conversaId);
        return MemoriaSessaoResponse.de(
                conversa, contexto, sessaoInatividade.getTempoMaximoInatividade());
    }

    @Transactional(readOnly = true)
    public CicloConversaResponse consultarCiclo(Long conversaId) {
        return CicloConversaResponse.de(conversas.findById(conversaId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Conversa nao encontrada: " + conversaId)));
    }

    @Transactional
    public CicloConversaResponse registrarSatisfacao(
            Long conversaId,
            PesquisaSatisfacaoRequest request) {
        Conversa conversa = buscar(conversaId);
        try {
            conversa.registrarSatisfacao(request.nota(), request.comentario());
        } catch (IllegalStateException e) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, e.getMessage(), e);
        } catch (IllegalArgumentException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, e.getMessage(), e);
        }
        return CicloConversaResponse.de(conversa);
    }

    /**
     * US 06: registra uma solicitacao para o cliente da conversa e devolve o
     * protocolo gerado.
     *
     * <p>Com a conversa ainda com o assistente, a confirmacao entra no historico
     * como mensagem {@code CHATBOT} e na memoria de sessao (US 03) — assim a
     * consulta de acompanhamento da US 05 reconhece o protocolo recem-criado em
     * perguntas curtas como "e qual o prazo disso?".
     */
    @Transactional
    public SolicitacaoRegistradaResponse registrarSolicitacao(
            Long conversaId,
            NovaSolicitacaoRequest request) {

        Conversa conversa = buscar(conversaId);

        if (conversa.encerrada()) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "A conversa ja foi encerrada.");
        }

        Solicitacao solicitacao;
        try {
            solicitacao = solicitacaoService.abrir(
                    conversa.getCliente(),
                    request == null ? null : request.descricao());
        } catch (IllegalArgumentException e) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, e.getMessage(), e);
        }

        if (conversa.estaAtiva()) {
            confirmarSolicitacao(conversa, solicitacao);
        }

        return SolicitacaoRegistradaResponse.de(
                solicitacao, solicitacaoService.estimativaRetorno());
    }

    private void confirmarSolicitacao(
            Conversa conversa, Solicitacao solicitacao) {

        String confirmacao = "Protocolo: " + solicitacao.getProtocolo()
                + "\nSua solicitação foi registrada com sucesso."
                + "\nPrazo previsto: "
                + solicitacao.getPrazoPrevisto().format(FORMATO_PRAZO)
                + " (" + solicitacaoService.estimativaRetorno() + ").";

        mensagens.save(conversa.registrarMensagem(
                RemetenteMensagem.CHATBOT, confirmacao));

        try {
            memoriaConversa.registrarInteracao(
                    conversa.getId(),
                    "Abertura de solicitação: " + solicitacao.getDescricao(),
                    confirmacao,
                    null);
        } catch (RuntimeException e) {
            log.warn("Falha ao registrar a confirmacao da solicitacao {} na memoria da conversa {}.",
                    solicitacao.getProtocolo(), conversa.getId(), e);
        }
    }

    private Conversa buscar(Long conversaId) {
        return conversas.buscarParaAtualizar(conversaId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Conversa nao encontrada: " + conversaId));
    }
}

