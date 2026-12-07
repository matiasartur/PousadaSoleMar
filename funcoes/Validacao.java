package funcoes;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;

/**
 * Regras de validação das entradas, sem ler nada do teclado.
 * Cada método recebe o texto digitado e devolve o valor convertido,
 * ou lança IllegalArgumentException com a mensagem de erro.
 * É usada tanto pela Leitura (console) quanto pelo servidor web,
 * para que as duas interfaces sigam exatamente as mesmas regras.
 */

public class Validacao {

    // data digitada no console: 25/12/2030
    public static final DateTimeFormatter FORMATO_BR = DateTimeFormatter.ofPattern("dd/MM/uuuu")
            .withResolverStyle(ResolverStyle.STRICT);

    // data enviada pelo navegador (campo <input type="date">): 2030-12-25
    public static final DateTimeFormatter FORMATO_ISO = DateTimeFormatter.ofPattern("uuuu-MM-dd")
            .withResolverStyle(ResolverStyle.STRICT);

    // texto que não pode ficar vazio (login, senha)
    public static String textoObrigatorio(String texto) {
        if (texto == null || texto.trim().isEmpty()) {
            throw new IllegalArgumentException("Este campo não pode ficar vazio!");
        }
        return texto.trim();
    }

    // CPF com ou sem pontos e traço; devolve só os 11 números
    public static String cpf(String texto) {
        String cpf = texto == null ? "" : texto.replaceAll("[^0-9]", "");

        if (!cpf.matches("\\d{11}")) {
            throw new IllegalArgumentException("CPF inválido! Digite os 11 números do CPF.");
        }
        return cpf;
    }

    // número inteiro maior ou igual ao mínimo
    public static int inteiro(String texto, int minimo) {
        int numero;

        try {
            numero = Integer.parseInt(texto == null ? "" : texto.trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Digite um número inteiro válido!");
        }

        if (numero < minimo) {
            throw new IllegalArgumentException("Número abaixo do mínimo permitido!");
        }
        return numero;
    }

    /**
     * valor em dinheiro como 150, 150,5 ou 150,50: até 7 dígitos antes da
     * vírgula e até 2 casas decimais. O formato é conferido antes da conversão
     * porque o Double.parseDouble aceitaria "Infinity", "NaN", "1e5" etc.
     */
    public static double dinheiro(String texto, double minimo) {
        String valor = texto == null ? "" : texto.trim();

        if (!valor.matches("\\d{1,7}([.,]\\d{1,2})?")) {
            throw new IllegalArgumentException("Digite um valor válido! (ex: 150 ou 150,50 - "
                    + "até 7 dígitos e 2 casas decimais)");
        }

        double numero = Double.parseDouble(valor.replace(",", "."));

        if (numero < minimo) {
            throw new IllegalArgumentException("Valor abaixo do mínimo permitido!");
        }
        return numero;
    }

    // data no formato informado, recusando datas inexistentes como 31/02
    public static LocalDate data(String texto, DateTimeFormatter formato) {
        try {
            return LocalDate.parse(texto == null ? "" : texto.trim(), formato);
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("Data inválida! Use o formato dd/MM/aaaa (ex: 25/12/2030).");
        }
    }

    /*
     * equals e toString exigidos pelo trabalho. Esta classe só tem métodos
     * estáticos, então dois objetos Validacao são sempre iguais entre si.
     */
    @Override
    public boolean equals(Object obj) {
        return obj != null && getClass() == obj.getClass();
    }

    @Override
    public int hashCode() {
        return Validacao.class.hashCode();
    }

    @Override
    public String toString() {
        return "Validacao: regras de validação de CPF, datas, números e valores";
    }
}
