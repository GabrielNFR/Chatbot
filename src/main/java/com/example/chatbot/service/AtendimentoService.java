package com.example.chatbot.service;

import com.example.chatbot.dto.ContextoAtendimentoResponse;
import com.example.chatbot.dto.ContextoAtendimentoResponse.SinteseConversa;
import com.example.chatbot.dto.ConversaHistoricoResumo;
import com.example.chatbot.dto.ConversaResumo;
import com.example.chatbot.dto.FichaClienteResponse;
import com.example.chatbot.dto.SolicitacaoHistoricoResumo;
import com.example.chatbot.model.Cliente;
import com.example.chatbot.model.Conversa;
import com.example.chatbot.model.Mensagem;
import com.example.chatbot.model.enums.RemetenteMensagem;
import com.example.chatbot.model.enums.StatusSolicitacao;
import com.example.chatbot.repository.ConversaRepository;
import com.example.chatbot.repository.MensagemRepository;
import com.example.chatbot.repository.SolicitacaoRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Contextualizacao e sintese para o atendente (US 08).
 *
 * <p>Quando o operador assume a conversa, ele precisa do quadro do cliente e do
 * que aconteceu ate ali — sem abrir outra tela. A transcricao completa continua
 * disponivel em {@code GET /api/conversas/{id}/mensagens}, paginada; aqui vai o
 * resumo que permite decidir o atendimento.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AtendimentoService {

    private static final List<StatusSolicitacao> STATUS_PENDENTES = List.of(
            StatusSolicitacao.ABERTA,
            StatusSolicitacao.EM_ANALISE,
            StatusSolicitacao.EM_ANDAMENTO);

    private static final int TAMANHO_MAXIMO_TRECHO = 280;

    private final ConversaRepository conversas;
    private final SolicitacaoRepository solicitacoes;
    private final MensagemRepository mensagens;

    public ContextoAtendimentoResponse contexto(Long conversaId) {

        Conversa conversa = conversas.findById(conversaId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Conversa nao encontrada: " + conversaId));

        Cliente cliente = conversa.getCliente();

        return new ContextoAtendimentoResponse(
                ConversaResumo.de(conversa),
                conversa.getMotivoTransferencia(),
                sintese(conversa),
                ficha(cliente));
    }

    private SinteseConversa sintese(Conversa conversa) {

        Long conversaId = conversa.getId();

        long total = mensagens.countByConversaId(conversaId);

        LocalDateTime primeira = mensagens
                .findFirstByConversaIdOrderByEnviadaEmAscIdAsc(conversaId)
                .map(Mensagem::getEnviadaEm)
                .orElse(null);

        String ultimaDaCliente = mensagens
                .findFirstByConversaIdAndRemetenteOrderByEnviadaEmDescIdDesc(
                        conversaId, RemetenteMensagem.CLIENTE)
                .map(Mensagem::getConteudo)
                .map(AtendimentoService::trecho)
                .orElse(null);

        return new SinteseConversa(
                total,
                primeira,
                total == 0 ? null : conversa.getUltimaInteracaoEm(),
                ultimaDaCliente);
    }

    private FichaClienteResponse ficha(Cliente cliente) {

        Long clienteId = cliente.getId();

        long totalConversas = conversas.countByClienteId(clienteId);
        long totalSolicitacoes = solicitacoes.countByClienteId(clienteId);
        long pendentes = solicitacoes.countByClienteIdAndStatusIn(clienteId, STATUS_PENDENTES);

        List<ConversaHistoricoResumo> ultimasConversas = conversas
                .findTop5ByClienteIdOrderByIniciadaEmDesc(clienteId)
                .stream()
                .map(ConversaHistoricoResumo::de)
                .toList();

        List<SolicitacaoHistoricoResumo> ultimasSolicitacoes = solicitacoes
                .findTop5ByClienteIdOrderByAtualizadoEmDesc(clienteId)
                .stream()
                .map(SolicitacaoHistoricoResumo::de)
                .toList();

        return new FichaClienteResponse(
                cliente.getId(),
                cliente.getNome(),
                cliente.getCpfMascarado(),
                cliente.getEmail(),
                cliente.getTelefone(),
                cliente.getCriadoEm(),
                totalConversas,
                Math.max(0, totalConversas - 1),
                totalSolicitacoes,
                pendentes,
                ultimasConversas,
                ultimasSolicitacoes);
    }

    /** Mantem o resumo legivel no painel sem cortar no meio de uma palavra inteira. */
    private static String trecho(String conteudo) {
        if (conteudo == null || conteudo.isBlank()) {
            return null;
        }
        String limpo = conteudo.strip();
        if (limpo.length() <= TAMANHO_MAXIMO_TRECHO) {
            return limpo;
        }
        return limpo.substring(0, TAMANHO_MAXIMO_TRECHO - 1).stripTrailing() + "…";
    }
}
