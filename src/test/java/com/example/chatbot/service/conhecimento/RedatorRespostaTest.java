package com.example.chatbot.service.conhecimento;

import com.example.chatbot.model.PersonaAssistente;
import com.example.chatbot.service.memoria.ContextoConversa;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.chat.prompt.Prompt;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * US 09: redacao pelo modelo de linguagem. Usa um {@link ChatModel} de teste em
 * vez de Mockito, para nao depender de instrumentacao da JVM.
 */
class RedatorRespostaTest {

    private static final List<TrechoRelevante> TRECHOS = List.of(
            new TrechoRelevante(1L, "Manual de Chamados", "Prazo",
                    "O prazo de atendimento é de 5 dias úteis.", 0.9));

    private static final String SYSTEM = PersonaAssistente.padrao().comoSystemPrompt();

    @Test
    void semModeloConfiguradoNaoRedige() {
        RedatorResposta redator = new RedatorResposta((ChatModel) null);

        assertThat(redator.disponivel()).isFalse();
        assertThat(redator.redigir(SYSTEM, "Qual o prazo?", TRECHOS, ContextoConversa.vazio()))
                .isEmpty();
    }

    @Test
    void redigeComOsTrechosEPerguntaNoPrompt() {
        ModeloFalso modelo = new ModeloFalso("Segundo as diretrizes oficiais, o prazo é de 5 dias úteis.");
        RedatorResposta redator = new RedatorResposta(modelo);

        Optional<String> resposta = redator.redigir(
                SYSTEM, "Qual o prazo?", TRECHOS, ContextoConversa.vazio());

        assertThat(resposta).isPresent();
        assertThat(resposta.orElseThrow()).contains("prazo é de 5 dias úteis");

        List<Message> mensagens = modelo.ultimoPrompt.getInstructions();
        assertThat(mensagens.getFirst().getText()).contains("Lia").contains("assistente virtual");

        String ultima = mensagens.getLast().getText();
        assertThat(ultima)
                .contains("O prazo de atendimento é de 5 dias úteis.")
                .contains("Manual de Chamados")
                .contains("Qual o prazo?");
    }

    @Test
    void respostaEmBrancoViraVazio() {
        RedatorResposta redator = new RedatorResposta(new ModeloFalso("   "));

        assertThat(redator.redigir(SYSTEM, "Qual o prazo?", TRECHOS, ContextoConversa.vazio()))
                .isEmpty();
    }

    @Test
    void falhaDoModeloViraVazioEmVezDeExcecao() {
        RedatorResposta redator = new RedatorResposta(
                new ModeloFalso("irrelevante", new IllegalStateException("401 da Meta")));

        assertThat(redator.redigir(SYSTEM, "Qual o prazo?", TRECHOS, ContextoConversa.vazio()))
                .isEmpty();
    }

    private static final class ModeloFalso implements ChatModel {

        private final String texto;
        private final RuntimeException falha;
        private Prompt ultimoPrompt;

        private ModeloFalso(String texto) {
            this(texto, null);
        }

        private ModeloFalso(String texto, RuntimeException falha) {
            this.texto = texto;
            this.falha = falha;
        }

        @Override
        public ChatResponse call(Prompt prompt) {
            this.ultimoPrompt = prompt;
            if (falha != null) {
                throw falha;
            }
            return new ChatResponse(List.of(new Generation(new AssistantMessage(texto))));
        }

        @Override
        public ChatOptions getDefaultOptions() {
            return ChatOptions.builder().build();
        }
    }
}
