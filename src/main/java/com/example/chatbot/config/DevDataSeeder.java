package com.example.chatbot.config;

import com.example.chatbot.model.Cliente;
import com.example.chatbot.model.Chatbot;
import com.example.chatbot.repository.ChatbotRepository;
import com.example.chatbot.model.Conversa;
import com.example.chatbot.model.enums.RemetenteMensagem;
import com.example.chatbot.repository.ClienteRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import com.example.chatbot.model.Solicitacao;
import com.example.chatbot.model.enums.StatusSolicitacao;
import com.example.chatbot.repository.SolicitacaoRepository;
import java.time.LocalDateTime;

import java.util.List;

/**
 * Cria dados de exemplo para desenvolvimento.
 */
@Slf4j
@Component
@Profile("dev")
@RequiredArgsConstructor
public class DevDataSeeder implements ApplicationRunner {

    private final ClienteRepository clientes;
    private final ChatbotRepository chatbots;
    private final SolicitacaoRepository solicitacoes;

    @Override
        public void run(ApplicationArguments args) {
                if (chatbots.count() == 0) {
                        chatbots.save(new Chatbot("Assistente", null));
                }

                if (clientes.count() == 0) {
                        List<Cliente> semeados = List.of(
                                marianaComConversaAtiva(),
                                rafaelAguardandoAtendimentoHumano(),
                                camilaComConversaEncerrada(),
                                brunoComConversaSemMensagens());

                        clientes.saveAll(semeados);

                        log.info(
                                "Seeder criou {} clientes com conversas de exemplo.",
                                semeados.size());
                } else {
                        log.info("O banco ja possui clientes cadastrados.");
                }

                semearSolicitacoes();
        }

    /** Conversa ativa com histórico completo: o caso mais comum da fila. */
    private Cliente marianaComConversaAtiva() {
        Cliente mariana = new Cliente(
                "Mariana Souza", "12345678909", "mariana.souza@exemplo.com", "(11) 99999-8888");
        mariana.alterarCodigoAcesso("MARIANA2026");

        Conversa conversa = mariana.iniciarConversa("WEB");
        conversa.registrarMensagem(RemetenteMensagem.CLIENTE,
                "Oi, preciso de ajuda com o meu pedido.");
        conversa.registrarMensagem(RemetenteMensagem.CHATBOT,
                "Olá, Mariana! Claro, pode me informar o número do pedido?");
        conversa.registrarMensagem(RemetenteMensagem.CLIENTE, "É o pedido 4821.");
        conversa.registrarMensagem(RemetenteMensagem.CHATBOT,
                "O pedido 4821 saiu para entrega e chega em até 2 dias úteis.");

        return mariana;
    }

    /** Caso que o atendente precisa ver: cliente pediu transferência. */
    private Cliente rafaelAguardandoAtendimentoHumano() {
        Cliente rafael = new Cliente(
                "Rafael Lima", "98765432100", "rafael.lima@exemplo.com", "(21) 98888-7777");
        rafael.alterarCodigoAcesso("RAFAEL2026");

        Conversa conversa = rafael.iniciarConversa("WHATSAPP");
        conversa.registrarMensagem(RemetenteMensagem.CLIENTE,
                "O chatbot não resolveu, quero falar com uma pessoa.");
        conversa.registrarMensagem(RemetenteMensagem.SISTEMA,
                "Conversa encaminhada para a fila de atendimento humano.");
        conversa.transferirParaAtendimentoHumano("Cliente solicitou falar com uma pessoa.");

        return rafael;
    }

    /** Conversa encerrada: exercita o filtro de status e a ordenação. */
    private Cliente camilaComConversaEncerrada() {
        Cliente camila = new Cliente(
                "Camila Ferreira", "52998224725", "camila.ferreira@exemplo.com", null);
        camila.alterarCodigoAcesso("CAMILA2026");

        Conversa conversa = camila.iniciarConversa("WEB");
        conversa.registrarMensagem(RemetenteMensagem.CLIENTE,
                "Qual é o horário de funcionamento?");
        conversa.registrarMensagem(RemetenteMensagem.CHATBOT,
                "Atendemos de segunda a sexta, das 8h às 18h.");
        conversa.encerrar();

        return camila;
    }

    /** Conversa recém-aberta: exercita o estado de histórico vazio no front. */
    private Cliente brunoComConversaSemMensagens() {
        Cliente bruno = new Cliente(
                "Bruno Alves", "11144477735", "bruno.alves@exemplo.com", "(31) 97777-6666");
        bruno.alterarCodigoAcesso("BRUNO2026");

        bruno.iniciarConversa("APP");

        return bruno;
    }

    private void semearSolicitacoes() {

    for (Cliente cliente : clientes.findAll()) {

        switch (cliente.getEmail()) {

            case "mariana.souza@exemplo.com" -> {
                criarSolicitacao(
                        cliente,
                        "1001",
                        "Solicitação de acesso ao sistema",
                        StatusSolicitacao.EM_ANDAMENTO,
                        LocalDateTime.now().plusDays(3));

                criarSolicitacao(
                        cliente,
                        "1002",
                        "Atualização cadastral",
                        StatusSolicitacao.RESOLVIDA,
                        LocalDateTime.now());
            }

            case "rafael.lima@exemplo.com" ->
                criarSolicitacao(
                        cliente,
                        "1003",
                        "Recuperação de acesso",
                        StatusSolicitacao.EM_ANALISE,
                        LocalDateTime.now().plusDays(5));

            case "camila.ferreira@exemplo.com" ->
                criarSolicitacao(
                        cliente,
                        "1004",
                        "Correção de cadastro",
                        StatusSolicitacao.RESOLVIDA,
                        LocalDateTime.now());

            default -> {
                // Nenhuma solicitacao de exemplo.
            }
        }
    }
}

        private void criarSolicitacao(
                Cliente cliente,
                String protocolo,
                String descricao,
                StatusSolicitacao status,
                LocalDateTime prazoPrevisto) {

        if (solicitacoes.findByProtocoloAndClienteId(
                protocolo, cliente.getId()).isPresent()) {
                return;
        }

        Solicitacao solicitacao = new Solicitacao(
                protocolo,
                cliente,
                descricao,
                prazoPrevisto);

        solicitacao.atualizarStatus(status);

        solicitacoes.save(solicitacao);

        log.info("Seeder criou solicitacao de exemplo: {}", protocolo);
        }

}
