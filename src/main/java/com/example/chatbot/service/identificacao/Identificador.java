package com.example.chatbot.service.identificacao;

import com.example.chatbot.model.enums.TipoIdentificador;

import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Regras de normalizacao, validacao e mascara dos identificadores do
 * acolhimento (US 01). Espelham as do front ({@code lib/identificacao.ts}):
 * o cliente valida primeiro para dar retorno imediato, e o servidor revalida
 * porque a tela nao e confiavel.
 */
public final class Identificador {

    private static final Pattern EMAIL = Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]{2,}$");
    private static final Pattern CODIGO = Pattern.compile("^[A-Z0-9-]{6,20}$");

    private Identificador() {
    }

    public static String normalizar(TipoIdentificador tipo, String valor) {
        if (valor == null) {
            return "";
        }
        return switch (tipo) {
            case CPF -> valor.replaceAll("\\D", "");
            case EMAIL -> valor.trim().toLowerCase(Locale.ROOT);
            case CODIGO -> valor.trim().toUpperCase(Locale.ROOT);
        };
    }

    /**
     * Motivo da recusa de formato, ou {@code null} quando o valor e aceitavel.
     * Os codigos nao sao mensagens: o chamador decide se expoe o texto.
     */
    public static String validarFormato(TipoIdentificador tipo, String normalizado) {
        if (normalizado == null || normalizado.isBlank()) {
            return "OBRIGATORIO";
        }
        return switch (tipo) {
            case CPF -> cpfValido(normalizado) ? null : "CPF_INVALIDO";
            case EMAIL -> normalizado.length() <= 254 && EMAIL.matcher(normalizado).matches()
                    ? null
                    : "EMAIL_INVALIDO";
            case CODIGO -> CODIGO.matcher(normalizado).matches() ? null : "CODIGO_INVALIDO";
        };
    }

    /** Valor exibido na tela: nunca devolve o identificador completo. */
    public static String mascarar(TipoIdentificador tipo, String normalizado) {
        return switch (tipo) {
            case CPF -> "***.***.***-" + ultimosDoisDigitos(normalizado);
            case EMAIL -> mascararEmail(normalizado);
            case CODIGO -> "••••••";
        };
    }

    /** Mensagem em portugues do erro de formato, para o 400 do endpoint. */
    public static String mensagemDoErro(String motivo, TipoIdentificador tipo) {
        return switch (motivo) {
            case "OBRIGATORIO" -> switch (tipo) {
                case CPF -> "Informe seu CPF para continuar.";
                case EMAIL -> "Informe seu e-mail para continuar.";
                case CODIGO -> "Informe seu codigo de acesso para continuar.";
            };
            case "CPF_INVALIDO" -> "Esse CPF nao parece valido. Confira os 11 digitos e tente novamente.";
            case "EMAIL_INVALIDO" -> "Digite um e-mail valido, como nome@empresa.com.";
            default -> "O codigo deve ter entre 6 e 20 letras, numeros ou hifens.";
        };
    }

    private static boolean cpfValido(String cpf) {

        if (cpf.length() != 11 || cpf.chars().distinct().count() == 1) {
            return false;
        }

        return digitoVerificador(cpf, 10, 9) == Character.getNumericValue(cpf.charAt(9))
                && digitoVerificador(cpf, 11, 10) == Character.getNumericValue(cpf.charAt(10));
    }

    private static int digitoVerificador(String cpf, int fatorInicial, int quantidade) {
        int soma = 0;
        for (int i = 0; i < quantidade; i++) {
            soma += Character.getNumericValue(cpf.charAt(i)) * (fatorInicial - i);
        }
        int resto = (soma * 10) % 11;
        return resto == 10 ? 0 : resto;
    }

    private static String ultimosDoisDigitos(String cpf) {
        return cpf.length() < 11 ? "**" : cpf.substring(9);
    }

    private static String mascararEmail(String email) {
        int arroba = email.indexOf('@');
        if (arroba <= 0) {
            return "***";
        }
        return email.charAt(0) + "***" + email.substring(arroba);
    }
}
