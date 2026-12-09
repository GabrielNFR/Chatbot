package com.example.chatbot.service.conhecimento;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AssistenteServiceTest {

    private final BaseConhecimentoService base = mock(BaseConhecimentoService.class);
    private final AssistenteService assistente = new AssistenteService(base);

    @Test
    @DisplayName("responde com o trecho oficial e cita a fonte")
    void respondeComFonte() {
        when(base.buscar(anyString())).thenReturn(List.of(new TrechoRelevante(
                1L, "Manual de Chamados", "Prazo de retorno", "O prazo é de até 2 dias úteis.", 3.2)));

        String resposta = assistente.responder("Qual o prazo do chamado?");

        assertThat(resposta)
                .contains("O prazo é de até 2 dias úteis.")
                .endsWith("Fonte: Manual de Chamados › Prazo de retorno");
    }

    @Test
    @DisplayName("sem correspondência, declara a ausência e oferece alternativas")
    void foraDaBase() {
        when(base.buscar(anyString())).thenReturn(List.of());

        String resposta = assistente.responder("Qual a cotação do dólar?");

        assertThat(resposta).isEqualTo(AssistenteService.RESPOSTA_FORA_DA_BASE)
                .contains("reformular")
                .contains("atendimento humano");
    }

    @Test
    @DisplayName("saudação pede a dúvida sem consultar a base")
    void saudacao() {
        assertThat(assistente.responder("Olá, bom dia!")).isEqualTo(AssistenteService.RESPOSTA_SEM_PERGUNTA);
        verify(base, never()).buscar(anyString());
    }

    @Test
    @DisplayName("falha na base vira mensagem de contingência, sem derrubar o atendimento")
    void falhaNaBase() {
        when(base.buscar(anyString())).thenThrow(new IllegalStateException("banco fora"));

        assertThat(assistente.responder("Qual o horário de atendimento?"))
                .isEqualTo(AssistenteService.RESPOSTA_INDISPONIVEL);
    }

    @Test
    @DisplayName("trecho longo é resumido em fim de parágrafo")
    void resumeTrechoLongo() {
        String paragrafo = "Frase longa de orientação oficial. ".repeat(15).strip();
        String conteudo = String.join("\n\n", paragrafo, paragrafo, paragrafo);
        when(base.buscar(anyString())).thenReturn(List.of(
                new TrechoRelevante(1L, "Manual", "Seção", conteudo, 1.0)));

        String resposta = assistente.responder("orientação oficial");

        assertThat(resposta).contains(paragrafo).doesNotContain(conteudo);
    }
}
