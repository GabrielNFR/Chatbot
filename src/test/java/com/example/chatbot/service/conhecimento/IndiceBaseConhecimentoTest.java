package com.example.chatbot.service.conhecimento;

import com.example.chatbot.model.DocumentoOficial;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class IndiceBaseConhecimentoTest {

    private static final double COBERTURA = 0.5;

    private final DocumentoOficial atendimento = new DocumentoOficial("Diretrizes de Atendimento", """
            # Diretrizes de Atendimento

            ## Horário de atendimento

            O atendimento humano funciona de segunda a sexta-feira, das 8h às 18h.

            ## Canais de atendimento

            Os canais oficiais são o Portal de Serviços, o aplicativo e o WhatsApp.
            """);

    private final DocumentoOficial acesso = new DocumentoOficial("Política de Acesso", """
            # Política de Acesso

            ## Recuperação de senha

            Use a opção "Esqueci minha senha" na tela de login e informe o e-mail cadastrado.

            ## Bloqueio de acesso

            O acesso é bloqueado após 5 tentativas de login com senha incorreta.
            """);

    private final IndiceBaseConhecimento indice =
            IndiceBaseConhecimento.construir(List.of(atendimento, acesso));

    @Test
    @DisplayName("encontra a seção que responde à pergunta, ignorando acentos e maiúsculas")
    void encontraSecaoRelevante() {
        List<TrechoRelevante> trechos = indice.buscar("QUAL O HORARIO DE ATENDIMENTO?", COBERTURA, 3);

        assertThat(trechos).isNotEmpty();
        assertThat(trechos.getFirst().secao()).isEqualTo("Horário de atendimento");
        assertThat(trechos.getFirst().conteudo()).contains("das 8h às 18h");
        assertThat(trechos.getFirst().fonte()).isEqualTo("Diretrizes de Atendimento › Horário de atendimento");
    }

    @Test
    @DisplayName("plural e singular levam ao mesmo trecho")
    void tratamentoDePlural() {
        List<TrechoRelevante> trechos = indice.buscar("Esqueci as senhas, como recupero?", COBERTURA, 3);

        assertThat(trechos).isNotEmpty();
        assertThat(trechos.getFirst().secao()).isEqualTo("Recuperação de senha");
    }

    @Test
    @DisplayName("pergunta fora da base não devolve trecho (sem especular)")
    void foraDaBase() {
        assertThat(indice.buscar("Qual a capital da França?", COBERTURA, 3)).isEmpty();
    }

    @Test
    @DisplayName("uma única palavra em comum não basta para responder")
    void coberturaMinimaEvitaFalsoPositivo() {
        assertThat(indice.buscar("Qual o horário do jogo do campeonato?", COBERTURA, 3)).isEmpty();
    }

    @Test
    @DisplayName("documento revogado deixa de ser usado")
    void documentoRevogadoNaoEhConsultado() {
        atendimento.revogar();

        IndiceBaseConhecimento semAtendimento =
                IndiceBaseConhecimento.construir(List.of(atendimento, acesso));

        assertThat(semAtendimento.buscar("horário de atendimento", COBERTURA, 3)).isEmpty();
    }

    @Test
    @DisplayName("saudações não são termos de busca")
    void saudacaoSemTermos() {
        assertThat(IndiceBaseConhecimento.possuiTermosDeBusca("Oi, bom dia!")).isFalse();
        assertThat(IndiceBaseConhecimento.possuiTermosDeBusca("Oi, esqueci a senha")).isTrue();
    }

    @Test
    @DisplayName("respeita o limite de trechos")
    void limiteDeTrechos() {
        assertThat(indice.buscar("acesso login senha bloqueio", 0.25, 1)).hasSize(1);
    }
}
