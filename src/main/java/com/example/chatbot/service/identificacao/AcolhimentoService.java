package com.example.chatbot.service.identificacao;

import com.example.chatbot.dto.AcolhimentoResponse;
import com.example.chatbot.dto.AcolhimentoResponse.Assistente;
import com.example.chatbot.dto.AcolhimentoResponse.OpcaoIdentificador;
import com.example.chatbot.dto.ClienteIdentificadoResponse;
import com.example.chatbot.dto.ClienteIdentificadoResponse.IdentificadorUsado;
import com.example.chatbot.dto.IdentificacaoRequest;
import com.example.chatbot.model.Cliente;
import com.example.chatbot.model.PersonaAssistente;
import com.example.chatbot.model.enums.TipoIdentificador;
import com.example.chatbot.repository.ClienteRepository;
import com.example.chatbot.service.PersonaAssistenteService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Optional;

/**
 * Acolhimento e identificacao da usuaria (US 01).
 *
 * <p>A saudacao vem da persona da US 09. A identificacao aceita CPF, e-mail ou
 * codigo de acesso; o valor e normalizado e revalidado aqui, porque a validacao
 * do front e conveniencia de interface, nao garantia.
 */
@Service
@Transactional(readOnly = true)
public class AcolhimentoService {

    private static final String CANAL_PADRAO = "WEB";

    private final ClienteRepository clientes;
    private final PersonaAssistenteService personas;
    private final boolean requerIdentificacao;

    public AcolhimentoService(
            ClienteRepository clientes,
            PersonaAssistenteService personas,
            @Value("${app.acolhimento.requer-identificacao:true}") boolean requerIdentificacao) {

        this.clientes = clientes;
        this.personas = personas;
        this.requerIdentificacao = requerIdentificacao;
    }

    public AcolhimentoResponse acolhimento() {

        PersonaAssistente persona = personas.obter();

        List<String> mensagens = requerIdentificacao
                ? List.of(
                        "Olá! Eu sou " + persona.getNome() + ", " + persona.getPapel() + ".",
                        "Para começar, me diga quem você é. Posso validar seu CPF, "
                                + "seu e-mail ou seu código de acesso.")
                : List.of(
                        "Olá! Eu sou " + persona.getNome() + ", " + persona.getPapel() + ".",
                        "Pode falar direto comigo: vou te ajudar com a sua solicitação.");

        return new AcolhimentoResponse(
                new Assistente(persona.getNome(), persona.getPapel()),
                mensagens,
                CANAL_PADRAO,
                requerIdentificacao,
                requerIdentificacao ? opcoesDeIdentificacao() : List.of());
    }

    public ClienteIdentificadoResponse identificar(IdentificacaoRequest request) {

        TipoIdentificador tipo = request.tipo();
        String normalizado = Identificador.normalizar(tipo, request.valor());

        String motivo = Identificador.validarFormato(tipo, normalizado);

        if (motivo != null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    Identificador.mensagemDoErro(motivo, tipo));
        }

        Cliente cliente = buscar(tipo, normalizado)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, mensagemNaoEncontrado(tipo)));

        return new ClienteIdentificadoResponse(
                cliente.getId(),
                cliente.getNome(),
                cliente.getCpfMascarado(),
                new IdentificadorUsado(tipo, Identificador.mascarar(tipo, normalizado)));
    }

    private Optional<Cliente> buscar(TipoIdentificador tipo, String valorNormalizado) {
        return switch (tipo) {
            case CPF -> clientes.findByCpf(valorNormalizado);
            case EMAIL -> clientes.findByEmailIgnoreCase(valorNormalizado).stream().findFirst();
            case CODIGO -> clientes.findByCodigoAcesso(valorNormalizado);
        };
    }

    private static String mensagemNaoEncontrado(TipoIdentificador tipo) {
        return switch (tipo) {
            case CPF -> "Não encontrei um cadastro com esse CPF. "
                    + "Confira os números ou tente outro identificador.";
            case EMAIL -> "Não encontrei um cadastro com esse e-mail. "
                    + "Confira o endereço ou tente outro identificador.";
            case CODIGO -> "Esse código de acesso não foi reconhecido. "
                    + "Confira o código ou tente outro identificador.";
        };
    }

    private static List<OpcaoIdentificador> opcoesDeIdentificacao() {
        return List.of(
                new OpcaoIdentificador(TipoIdentificador.CPF, "CPF",
                        "000.000.000-00", "Informe os 11 dígitos do seu CPF."),
                new OpcaoIdentificador(TipoIdentificador.EMAIL, "E-mail",
                        "nome@empresa.com", "Use o e-mail cadastrado no portal."),
                new OpcaoIdentificador(TipoIdentificador.CODIGO, "Código de acesso",
                        "ex.: MARIANA2026", "Código de 6 a 20 letras ou números."));
    }
}
