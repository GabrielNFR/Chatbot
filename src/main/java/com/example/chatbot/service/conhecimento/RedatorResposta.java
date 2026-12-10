package com.example.chatbot.service.conhecimento;

import com.example.chatbot.service.memoria.ContextoConversa;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.MessageType;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Redacao da resposta pelo modelo de linguagem (US 09).
 *
 * <p>So existe um modelo quando {@code spring.ai.model.chat=openai} — a
 * autoconfiguracao do Spring AI cria o bean {@link ChatModel} nesse caso. Sem o
 * bean, {@link #disponivel()} e falso e o {@code AssistenteService} segue na
 * redacao extrativa, sem exigir credencial.
 *
 * <p>O texto recuperado por BM25 entra como contexto do prompt, e o modelo e
 * instruido a responder somente com base nele: e a etapa de geracao do RAG.
 */
@Slf4j
@Component
public class RedatorResposta {

    private static final int MAXIMO_MENSAGENS_DE_HISTORICO = 6;

    private final ChatModel chatModel;

    @Autowired
    public RedatorResposta(ObjectProvider<ChatModel> chatModel) {
        this(chatModel.getIfAvailable());
    }

    RedatorResposta(ChatModel chatModel) {
        this.chatModel = chatModel;
    }

    public boolean disponivel() {
        return chatModel != null;
    }

    /**
     * Redige a resposta. Vazio quando nao ha modelo, quando o texto gerado vem
     * em branco ou quando a chamada falha — casos em que o chamador deve cair
     * na resposta extrativa.
     */
    public Optional<String> redigir(
            String systemPrompt,
            String pergunta,
            List<TrechoRelevante> trechos,
            ContextoConversa contexto) {

        if (!disponivel()) {
            return Optional.empty();
        }

        try {
            ChatResponse resposta = chatModel.call(
                    new Prompt(montarMensagens(systemPrompt, pergunta, trechos, contexto)));

            if (resposta == null
                    || resposta.getResult() == null
                    || resposta.getResult().getOutput() == null) {
                return Optional.empty();
            }

            String texto = resposta.getResult().getOutput().getText();

            if (texto == null || texto.isBlank()) {
                return Optional.empty();
            }

            return Optional.of(texto.strip());

        } catch (RuntimeException e) {
            log.warn("Falha ao redigir a resposta com o modelo de linguagem.", e);
            return Optional.empty();
        }
    }

    private List<Message> montarMensagens(
            String systemPrompt,
            String pergunta,
            List<TrechoRelevante> trechos,
            ContextoConversa contexto) {

        List<Message> mensagens = new ArrayList<>();
        mensagens.add(new SystemMessage(systemPrompt));
        mensagens.addAll(historicoRecente(contexto));
        mensagens.add(new UserMessage(contextoComTrechos(pergunta, trechos)));
        return mensagens;
    }

    private List<Message> historicoRecente(ContextoConversa contexto) {

        if (contexto == null || contexto.historico().isEmpty()) {
            return List.of();
        }

        List<Message> anteriores = contexto.historico().stream()
                .filter(mensagem -> mensagem.getMessageType() == MessageType.USER
                        || mensagem.getMessageType() == MessageType.ASSISTANT)
                .toList();

        int inicio = Math.max(0, anteriores.size() - MAXIMO_MENSAGENS_DE_HISTORICO);

        return List.copyOf(anteriores.subList(inicio, anteriores.size()));
    }

    private String contextoComTrechos(
            String pergunta, List<TrechoRelevante> trechos) {

        StringBuilder texto = new StringBuilder();

        if (trechos != null && !trechos.isEmpty()) {
            texto.append("Trechos das diretrizes oficiais:\n\n");
            int posicao = 1;
            for (TrechoRelevante trecho : trechos) {
                texto.append("[").append(posicao++).append("] Fonte: ")
                        .append(trecho.fonte()).append("\n")
                        .append(trecho.conteudo()).append("\n\n");
            }
        }

        texto.append("Pergunta da usuária: ").append(pergunta);
        return texto.toString();
    }
}
