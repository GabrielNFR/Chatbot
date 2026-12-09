package com.example.chatbot.service.memoria;

import com.example.chatbot.service.conhecimento.IndiceBaseConhecimento;
import com.example.chatbot.service.conhecimento.TrechoRelevante;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.MessageType;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Gerencia a memória de sessão de cada conversa sobre o {@link ChatMemory} do
 * Spring AI com persistência em Spring Data JPA (US 03).
 *
 * <p>Cada conversa tem sua própria chave isolada ({@code conversationId}),
 * evitando vazamento de contexto entre sessões ou clientes distintos.
 */
@Service
@RequiredArgsConstructor
public class MemoriaConversaService {

    private static final String PREFIXO_FONTE = "Fonte: ";
    private static final String SEPARADOR_FONTE = " › ";

    private final ChatMemory chatMemory;

    public static String chave(Long conversaId) {
        if (conversaId == null) {
            throw new IllegalArgumentException("O identificador da conversa e obrigatorio.");
        }
        return String.valueOf(conversaId);
    }

    /**
     * Registra uma interação (pergunta da usuária + resposta da assistente) na
     * memória da sessão, anexando os metadados da fonte oficial quando houver.
     */
    public void registrarInteracao(
            Long conversaId,
            String perguntaCliente,
            String respostaAssistente,
            TrechoRelevante trechoPrincipal) {
        if (conversaId == null) {
            return;
        }
        UserMessage mensagemCliente = new UserMessage(perguntaCliente.strip());

        Map<String, Object> metadados = new LinkedHashMap<>();
        if (trechoPrincipal != null) {
            metadados.put(JpaChatMemoryRepository.METADATA_DOCUMENTO, trechoPrincipal.documento());
            if (trechoPrincipal.secao() != null && !trechoPrincipal.secao().isBlank()) {
                metadados.put(JpaChatMemoryRepository.METADATA_SECAO, trechoPrincipal.secao());
            }
        }

        AssistantMessage mensagemAssistente = AssistantMessage.builder()
                .content(respostaAssistente.strip())
                .properties(metadados)
                .build();

        chatMemory.add(chave(conversaId), List.of(mensagemCliente, mensagemAssistente));
    }

    /**
     * Recupera o contexto imediato da sessão a partir da janela de mensagens
     * persistida na {@link ChatMemory}.
     */
    public ContextoConversa obterContexto(Long conversaId) {
        if (conversaId == null) {
            return ContextoConversa.vazio();
        }
        List<Message> historico = chatMemory.get(chave(conversaId));
        if (historico.isEmpty()) {
            return ContextoConversa.vazio();
        }

        String ultimoDocumento = null;
        String ultimaSecao = null;
        String ultimaPergunta = null;

        for (int i = historico.size() - 1; i >= 0; i--) {
            Message mensagem = historico.get(i);
            if (ultimoDocumento == null && mensagem.getMessageType() == MessageType.ASSISTANT) {
                FonteExtraida fonte = extrairFonte(mensagem);
                if (fonte != null) {
                    ultimoDocumento = fonte.documento();
                    ultimaSecao = fonte.secao();
                }
            }
            if (ultimaPergunta == null && mensagem.getMessageType() == MessageType.USER) {
                String texto = mensagem.getText();
                if (texto != null && IndiceBaseConhecimento.possuiTermosDeBusca(texto)) {
                    ultimaPergunta = texto;
                }
            }
            if (ultimoDocumento != null && ultimaPergunta != null) {
                break;
            }
        }

        return new ContextoConversa(ultimoDocumento, ultimaSecao, ultimaPergunta, historico);
    }

    public List<Message> obterHistorico(Long conversaId) {
        if (conversaId == null) {
            return List.of();
        }
        return List.copyOf(chatMemory.get(chave(conversaId)));
    }

    public void limpar(Long conversaId) {
        if (conversaId == null) {
            return;
        }
        chatMemory.clear(chave(conversaId));
    }

    private static FonteExtraida extrairFonte(Message mensagem) {
        Map<String, Object> metadata = mensagem.getMetadata();
        if (metadata != null) {
            Object doc = metadata.get(JpaChatMemoryRepository.METADATA_DOCUMENTO);
            if (doc instanceof String documento && !documento.isBlank()) {
                Object sec = metadata.get(JpaChatMemoryRepository.METADATA_SECAO);
                String secao = sec instanceof String texto && !texto.isBlank() ? texto : null;
                return new FonteExtraida(documento, secao);
            }
        }

        String texto = mensagem.getText();
        if (texto == null || texto.isBlank()) {
            return null;
        }
        List<String> linhas = texto.lines().toList();
        for (int i = linhas.size() - 1; i >= 0; i--) {
            String linha = linhas.get(i).strip();
            if (linha.startsWith(PREFIXO_FONTE)) {
                String referencia = linha.substring(PREFIXO_FONTE.length()).strip();
                if (referencia.isEmpty()) {
                    return null;
                }
                int separador = referencia.indexOf(SEPARADOR_FONTE);
                if (separador < 0) {
                    return new FonteExtraida(referencia, null);
                }
                String documento = referencia.substring(0, separador).strip();
                String secao = referencia.substring(separador + SEPARADOR_FONTE.length()).strip();
                return new FonteExtraida(documento, secao.isEmpty() ? null : secao);
            }
        }
        return null;
    }

    private record FonteExtraida(String documento, String secao) {
    }
}
