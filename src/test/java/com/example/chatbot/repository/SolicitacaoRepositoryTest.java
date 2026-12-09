package com.example.chatbot.repository;

import com.example.chatbot.model.Cliente;
import com.example.chatbot.model.Solicitacao;
import com.example.chatbot.model.enums.StatusSolicitacao;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.dao.DataIntegrityViolationException;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

@DataJpaTest
class SolicitacaoRepositoryTest {

    @Autowired
    private SolicitacaoRepository solicitacoes;

    @Autowired
    private TestEntityManager em;

    private Cliente clienteA;
    private Cliente clienteB;
    private Cliente clienteC;

    @BeforeEach
    void prepararDados() {
        clienteA = em.persist(new Cliente(
                "Ana Silva",
                "12345678900",
                "ana@example.com",
                null));

        clienteB = em.persist(new Cliente(
                "Bruno Souza",
                "98765432100",
                "bruno@example.com",
                null));

        clienteC = em.persist(new Cliente(
                "Carla Lima",
                "11122233344",
                "carla@example.com",
                null));

        criarSolicitacao("1001", clienteA, StatusSolicitacao.ABERTA);
        criarSolicitacao("1002", clienteA, StatusSolicitacao.EM_ANALISE);
        criarSolicitacao("1003", clienteA, StatusSolicitacao.EM_ANDAMENTO);
        criarSolicitacao("1004", clienteA, StatusSolicitacao.RESOLVIDA);
        criarSolicitacao("1005", clienteA, StatusSolicitacao.CANCELADA);
        criarSolicitacao("2001", clienteB, StatusSolicitacao.ABERTA);

        em.flush();
        em.clear();
    }

    private void criarSolicitacao(
            String protocolo,
            Cliente cliente,
            StatusSolicitacao status) {

        Solicitacao solicitacao = new Solicitacao(
                protocolo, cliente, "Solicitação de teste", null);

        solicitacao.atualizarStatus(status);

        em.persist(solicitacao);
    }

    @Test
    void permiteConsultarProtocoloDoProprioCliente() {
        Optional<Solicitacao> resultado =
                solicitacoes.findByProtocoloAndClienteId(
                        "1001", clienteA.getId());

        assertTrue(resultado.isPresent());
        assertEquals("1001", resultado.get().getProtocolo());
        assertEquals(StatusSolicitacao.ABERTA,
                resultado.get().getStatus());
    }

    @Test
    void naoRetornaProtocoloDeOutroCliente() {
        Optional<Solicitacao> resultado =
                solicitacoes.findByProtocoloAndClienteId(
                        "2001", clienteA.getId());

        assertTrue(resultado.isEmpty());
    }

    @Test
    void naoRetornaProtocoloInexistente() {
        Optional<Solicitacao> resultado =
                solicitacoes.findByProtocoloAndClienteId(
                        "9999", clienteA.getId());

        assertTrue(resultado.isEmpty());
    }

    @Test
    void listaSomenteSolicitacoesDoCliente() {
        List<Solicitacao> resultado =
                solicitacoes.findByClienteIdOrderByAtualizadoEmDesc(
                        clienteA.getId());

        assertEquals(5, resultado.size());

        assertTrue(resultado.stream().allMatch(
                s -> s.getCliente().getId().equals(clienteA.getId())));
    }

    @Test
    void listaSomenteSolicitacoesPendentesDoCliente() {
        List<StatusSolicitacao> statusPendentes = List.of(
                StatusSolicitacao.ABERTA,
                StatusSolicitacao.EM_ANALISE,
                StatusSolicitacao.EM_ANDAMENTO);

        List<Solicitacao> resultado =
                solicitacoes.findByClienteIdAndStatusInOrderByAtualizadoEmDesc(
                        clienteA.getId(), statusPendentes);

        assertEquals(3, resultado.size());

        assertTrue(resultado.stream().allMatch(
                Solicitacao::estaPendente));

        assertTrue(resultado.stream().allMatch(
                s -> s.getCliente().getId().equals(clienteA.getId())));
    }

    @Test
    void retornaListaVaziaParaClienteSemSolicitacoes() {
        List<Solicitacao> resultado =
                solicitacoes.findByClienteIdOrderByAtualizadoEmDesc(
                        clienteC.getId());

        assertTrue(resultado.isEmpty());
    }

    @Test
    void naoPermiteProtocolosDuplicados() {
        Cliente cliente = em.find(Cliente.class, clienteB.getId());

        Solicitacao duplicada = new Solicitacao(
                "1001", cliente, "Protocolo duplicado", null);

        assertThrows(DataIntegrityViolationException.class,
                () -> solicitacoes.saveAndFlush(duplicada));
    }
}