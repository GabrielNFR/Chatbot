package com.example.chatbot.model;

import com.example.chatbot.model.enums.StatusSolicitacao;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

class SolicitacaoTest {

    private Cliente criarCliente() {
        return new Cliente(
                "Ana Silva",
                "123.456.789-00",
                "ana@example.com",
                null);
    }

    @Test
    void solicitacaoIniciaComStatusAberta() {
        Cliente cliente = criarCliente();
        LocalDateTime prazo = LocalDateTime.now().plusDays(3);

        Solicitacao solicitacao = new Solicitacao(
                "1001", cliente, "Solicitação de acesso", prazo);

        assertEquals("1001", solicitacao.getProtocolo());
        assertEquals(cliente, solicitacao.getCliente());
        assertEquals("Solicitação de acesso", solicitacao.getDescricao());
        assertEquals(StatusSolicitacao.ABERTA, solicitacao.getStatus());
        assertEquals(prazo, solicitacao.getPrazoPrevisto());
        assertNotNull(solicitacao.getAbertoEm());
        assertNotNull(solicitacao.getAtualizadoEm());
        assertTrue(solicitacao.estaPendente());
    }

    @Test
    void permiteAtualizarStatusDeSolicitacaoPendente() {
        Solicitacao solicitacao = new Solicitacao(
                "1001", criarCliente(), "Solicitação de acesso", null);

        solicitacao.atualizarStatus(StatusSolicitacao.EM_ANALISE);

        assertEquals(StatusSolicitacao.EM_ANALISE, solicitacao.getStatus());
        assertTrue(solicitacao.estaPendente());

        solicitacao.atualizarStatus(StatusSolicitacao.EM_ANDAMENTO);

        assertEquals(StatusSolicitacao.EM_ANDAMENTO, solicitacao.getStatus());
        assertTrue(solicitacao.estaPendente());
    }

    @Test
    void solicitacaoResolvidaNaoEstaPendente() {
        Solicitacao solicitacao = new Solicitacao(
                "1001", criarCliente(), "Solicitação de acesso", null);

        solicitacao.atualizarStatus(StatusSolicitacao.RESOLVIDA);

        assertEquals(StatusSolicitacao.RESOLVIDA, solicitacao.getStatus());
        assertFalse(solicitacao.estaPendente());
    }

    @Test
    void solicitacaoCanceladaNaoEstaPendente() {
        Solicitacao solicitacao = new Solicitacao(
                "1001", criarCliente(), "Solicitação de acesso", null);

        solicitacao.atualizarStatus(StatusSolicitacao.CANCELADA);

        assertEquals(StatusSolicitacao.CANCELADA, solicitacao.getStatus());
        assertFalse(solicitacao.estaPendente());
    }

    @Test
    void naoPermiteAlterarSolicitacaoFinalizada() {
        Solicitacao solicitacao = new Solicitacao(
                "1001", criarCliente(), "Solicitação de acesso", null);

        solicitacao.atualizarStatus(StatusSolicitacao.RESOLVIDA);

        assertThrows(IllegalStateException.class,
                () -> solicitacao.atualizarStatus(StatusSolicitacao.ABERTA));

        assertEquals(StatusSolicitacao.RESOLVIDA, solicitacao.getStatus());
    }

    @Test
    void naoPermiteProtocoloInvalido() {
        Cliente cliente = criarCliente();

        assertThrows(IllegalArgumentException.class,
                () -> new Solicitacao(null, cliente, "Descrição", null));

        assertThrows(IllegalArgumentException.class,
                () -> new Solicitacao(" ", cliente, "Descrição", null));
    }

    @Test
    void naoPermiteSolicitacaoSemCliente() {
        assertThrows(IllegalArgumentException.class,
                () -> new Solicitacao("1001", null, "Descrição", null));
    }

    @Test
    void naoPermiteDescricaoInvalida() {
        Cliente cliente = criarCliente();

        assertThrows(IllegalArgumentException.class,
                () -> new Solicitacao("1001", cliente, null, null));

        assertThrows(IllegalArgumentException.class,
                () -> new Solicitacao("1001", cliente, " ", null));
    }

    @Test
    void naoPermiteAtualizarParaStatusNulo() {
        Solicitacao solicitacao = new Solicitacao(
                "1001", criarCliente(), "Solicitação de acesso", null);

        assertThrows(IllegalArgumentException.class,
                () -> solicitacao.atualizarStatus(null));

        assertEquals(StatusSolicitacao.ABERTA, solicitacao.getStatus());
    }
}