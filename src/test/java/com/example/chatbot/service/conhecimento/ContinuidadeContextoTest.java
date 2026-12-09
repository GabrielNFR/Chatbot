package com.example.chatbot.service.conhecimento;

import com.example.chatbot.model.DocumentoOficial;
import com.example.chatbot.service.memoria.ContextoConversa;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ContinuidadeContextoTest {

    private static final double COBERTURA = 0.5;

    private final DocumentoOficial chamados = new DocumentoOficial("Manual de Chamados", """
            # Manual de Chamados

            ## Como abrir um chamado

            Para abrir um chamado, informe o tipo de solicitação, o sistema envolvido e a descrição do problema.

            ## Prazo de retorno dos chamados

            O prazo de retorno, ou seja, de resposta ao chamado, é de até 2 dias úteis a partir do registro.

            ## Cancelar um chamado

            Um chamado pode ser cancelado enquanto ainda não estiver em atendimento.
            """);

    private final DocumentoOficial privacidade = new DocumentoOficial("Política de Privacidade", """
            # Política de Privacidade

            ## Direitos do titular dos dados

            De acordo com a LGPD, você pode solicitar consulta, correção ou exclusão dos seus dados pessoais.
            Para exercer esses direitos, abra um chamado do tipo "Privacidade de dados". O prazo de resposta é de até 15 dias.
            """);

    private final DocumentoOficial acesso = new DocumentoOficial("Política de Acesso", """
            # Política de Acesso

            ## Recuperação de senha

            Use a opção "Esqueci minha senha" na tela de login. O link chega em até 15 minutos e vale por 24 horas.

            ## Bloqueio de acesso

            O acesso é bloqueado automaticamente após 5 tentativas de login com senha incorreta.
            """);

    private final IndiceBaseConhecimento indice =
            IndiceBaseConhecimento.construir(List.of(chamados, privacidade, acesso));

    @Test
    @DisplayName("detecta pronomes anafóricos e conectivos de continuação em português")
    void detectaReferenciasContextuais() {
        assertThat(IndiceBaseConhecimento.possuiReferenciaContextual("E qual o prazo disso?")).isTrue();
        assertThat(IndiceBaseConhecimento.possuiReferenciaContextual("Como cancelar ele?")).isTrue();
        assertThat(IndiceBaseConhecimento.possuiReferenciaContextual("Posso cancelá-lo?")).isTrue();
        assertThat(IndiceBaseConhecimento.possuiReferenciaContextual("Qual o prazo dele?")).isTrue();
        assertThat(IndiceBaseConhecimento.possuiReferenciaContextual("E se bloquear?")).isTrue();
        assertThat(IndiceBaseConhecimento.possuiReferenciaContextual("Qual o horário de atendimento?")).isFalse();
        assertThat(IndiceBaseConhecimento.possuiReferenciaContextual("Como abrir um chamado?")).isFalse();
    }

    @Test
    @DisplayName("pronome 'disso' e menção curta 'qual o prazo?' desambiguam para o assunto ativo (LGPD)")
    void desambiguaPrazoParaLgpdQuandoContextoEhPrivacidade() {
        ContextoConversa contextoLgpd = new ContextoConversa(
                "Política de Privacidade",
                "Direitos do titular dos dados",
                "Quais são os meus direitos pela LGPD?",
                List.of());

        List<TrechoRelevante> comPronome =
                indice.buscarComContexto("E qual o prazo disso?", contextoLgpd, COBERTURA, 3);
        List<TrechoRelevante> mencaoCurta =
                indice.buscarComContexto("Qual o prazo?", contextoLgpd, COBERTURA, 3);

        assertThat(comPronome).isNotEmpty();
        assertThat(comPronome.getFirst().documento()).isEqualTo("Política de Privacidade");
        assertThat(comPronome.getFirst().conteudo()).contains("15 dias");

        assertThat(mencaoCurta).isNotEmpty();
        assertThat(mencaoCurta.getFirst().documento()).isEqualTo("Política de Privacidade");
        assertThat(mencaoCurta.getFirst().conteudo()).contains("15 dias");
    }

    @Test
    @DisplayName("pronome 'dele' após abrir chamado resolve para prazo de retorno dos chamados")
    void resolvePronomeDeleParaChamados() {
        ContextoConversa contextoChamado = new ContextoConversa(
                "Manual de Chamados",
                "Como abrir um chamado",
                "Como abrir um chamado?",
                List.of());

        List<TrechoRelevante> prazo =
                indice.buscarComContexto("E qual o prazo dele?", contextoChamado, COBERTURA, 3);
        List<TrechoRelevante> cancelar =
                indice.buscarComContexto("Como cancelar ele?", contextoChamado, COBERTURA, 3);

        assertThat(prazo).isNotEmpty();
        assertThat(prazo.getFirst().secao()).isEqualTo("Prazo de retorno dos chamados");

        assertThat(cancelar).isNotEmpty();
        assertThat(cancelar.getFirst().secao()).isEqualTo("Cancelar um chamado");
    }

    @Test
    @DisplayName("pergunta puramente anafórica ('como faço isso?') resgata o tópico ativo")
    void perguntaPuramenteAnaforicaResgataTopicoAtivo() {
        ContextoConversa contextoSenha = new ContextoConversa(
                "Política de Acesso",
                "Recuperação de senha",
                "Esqueci minha senha",
                List.of());

        List<TrechoRelevante> trechos =
                indice.buscarComContexto("Como faço isso?", contextoSenha, COBERTURA, 3);

        assertThat(trechos).isNotEmpty();
        assertThat(trechos.getFirst().secao()).isEqualTo("Recuperação de senha");
    }

    @Test
    @DisplayName("mudança explícita de assunto não fica presa ao contexto anterior")
    void mudancaExplicitaDeAssuntoTrocaDeTopico() {
        ContextoConversa contextoLgpd = new ContextoConversa(
                "Política de Privacidade",
                "Direitos do titular dos dados",
                "Quais são os meus direitos pela LGPD?",
                List.of());

        List<TrechoRelevante> trechos =
                indice.buscarComContexto("Qual o prazo dos chamados?", contextoLgpd, COBERTURA, 3);

        assertThat(trechos).isNotEmpty();
        assertThat(trechos.getFirst().documento()).isEqualTo("Manual de Chamados");
        assertThat(trechos.getFirst().secao()).isEqualTo("Prazo de retorno dos chamados");
    }

    @Test
    @DisplayName("pergunta fora da base continua sem correspondência mesmo com contexto ativo e pronome")
    void naoAlucinaComContextoAtivo() {
        ContextoConversa contextoChamado = new ContextoConversa(
                "Manual de Chamados",
                "Como abrir um chamado",
                "Como abrir um chamado?",
                List.of());

        assertThat(indice.buscarComContexto("Qual a previsão do tempo em Recife?", contextoChamado, COBERTURA, 3))
                .isEmpty();
        assertThat(indice.buscarComContexto("Qual o preço da pizza dele?", contextoChamado, COBERTURA, 3))
                .isEmpty();
    }

    @Test
    @DisplayName("documento revogado não é resgatado pela memória nem por referência anafórica")
    void documentoRevogadoNaoVazaDaMemoria() {
        privacidade.revogar();
        IndiceBaseConhecimento semPrivacidade =
                IndiceBaseConhecimento.construir(List.of(chamados, privacidade, acesso));

        ContextoConversa contextoLgpd = new ContextoConversa(
                "Política de Privacidade",
                "Direitos do titular dos dados",
                "Quais são os direitos pela LGPD?",
                List.of());

        assertThat(semPrivacidade.buscarComContexto("Como faço isso?", contextoLgpd, COBERTURA, 3))
                .isEmpty();
    }
}
