package com.example.chatbot.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

/**
 * Persona (system prompt) do assistente, editavel pela curadoria (US 09).
 *
 * <p>Existe no maximo um registro: a curadoria ajusta nome, papel, tom e as
 * instrucoes sem alterar codigo Java. Enquanto nada for gravado, o assistente
 * usa {@link #padrao()}, que nao e persistido.
 */
@Entity
@Table(name = "tb_persona_assistente")
public class PersonaAssistente {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 80)
    private String nome;

    @Column(nullable = false, length = 160)
    private String papel;

    @Column(nullable = false, length = 40)
    private String tom;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String instrucoes;

    @Column(nullable = false)
    private LocalDateTime atualizadoEm;

    protected PersonaAssistente() {
    }

    public PersonaAssistente(String nome, String papel, String tom, String instrucoes) {
        atualizar(nome, papel, tom, instrucoes);
    }

    /** Persona inicial, usada enquanto a curadoria nao gravar a definitiva. */
    public static PersonaAssistente padrao() {
        return new PersonaAssistente(
                "Lia",
                "assistente virtual do Portal de Serviços",
                "acolhedor e objetivo",
                "Responda em português do Brasil, com linguagem simples e direta. "
                        + "Use somente as diretrizes oficiais fornecidas como contexto. "
                        + "Se a informação não estiver nelas, diga que não encontrou e ofereça "
                        + "reformular a pergunta ou solicitar atendimento humano. "
                        + "Nunca invente prazos, valores ou procedimentos. "
                        + "Responda em no máximo três parágrafos e cite a fonte ao final.");
    }

    public void atualizar(String nome, String papel, String tom, String instrucoes) {
        if (nome == null || nome.isBlank() || nome.strip().length() > 80) {
            throw new IllegalArgumentException("O nome da persona deve ter de 1 a 80 caracteres.");
        }
        if (papel == null || papel.isBlank() || papel.strip().length() > 160) {
            throw new IllegalArgumentException("O papel deve ter de 1 a 160 caracteres.");
        }
        if (tom == null || tom.isBlank() || tom.strip().length() > 40) {
            throw new IllegalArgumentException("O tom deve ter de 1 a 40 caracteres.");
        }
        if (instrucoes == null || instrucoes.isBlank()) {
            throw new IllegalArgumentException("As instrucoes sao obrigatorias.");
        }
        this.nome = nome.strip();
        this.papel = papel.strip();
        this.tom = tom.strip();
        this.instrucoes = instrucoes.strip();
        this.atualizadoEm = LocalDateTime.now();
    }

    /** Texto entregue ao modelo como mensagem de sistema. */
    public String comoSystemPrompt() {
        return "Você é " + nome + ", " + papel + ". Tom: " + tom + ".\n\n" + instrucoes;
    }

    public Long getId() {
        return id;
    }

    public String getNome() {
        return nome;
    }

    public String getPapel() {
        return papel;
    }

    public String getTom() {
        return tom;
    }

    public String getInstrucoes() {
        return instrucoes;
    }

    public LocalDateTime getAtualizadoEm() {
        return atualizadoEm;
    }
}
