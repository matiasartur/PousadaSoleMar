package funcoes;

import java.util.Scanner;
import java.time.LocalDate;

/**
 * Lê os dados digitados no teclado e testa cada entrada.
 * Se o usuário digitar algo inválido, a pergunta é repetida
 * e o programa não quebra. As regras de validação ficam na classe
 * Validacao, que também é usada pelo servidor web.
 */

public class Leitura {

    private static Scanner scanner = new Scanner(System.in);

    /**
     * Lê uma linha do teclado. Todos os outros métodos usam este.
     * Se a entrada for encerrada (Ctrl+Z no Windows, Ctrl+D no Linux/Mac),
     * não há mais o que ler: em vez de o programa quebrar com
     * NoSuchElementException, ele avisa e encerra normalmente.
     * Os dados já estão salvos, porque o sistema grava após cada alteração.
     */
    private static String lerLinha() {

        if (!scanner.hasNextLine()) {
            System.out.println("\n\nEntrada encerrada. Saindo do programa...");
            System.exit(0);
        }

        return scanner.nextLine();
    }

    // LÊ UM TEXTO QUALQUER (pode ficar vazio)
    public static String lerString(String mensagem) {
        System.out.print(mensagem);
        return lerLinha();
    }

    // LÊ UM TEXTO QUE NÃO PODE FICAR VAZIO (login, senha)
    public static String lerTextoObrigatorio(String mensagem) {

        while (true) {
            System.out.print(mensagem);

            try {
                return Validacao.textoObrigatorio(lerLinha());
            } catch (IllegalArgumentException e) {
                System.out.println(e.getMessage());
            }
        }
    }

    // FORMATAÇÃO DATA (dd/MM/aaaa; datas inexistentes como 31/02 são recusadas)
    public static LocalDate lerData(String mensagem) {

        while (true) {
            System.out.print(mensagem);

            try {
                return Validacao.data(lerLinha(), Validacao.FORMATO_BR);
            } catch (IllegalArgumentException e) {
                System.out.println(e.getMessage());
            }
        }
    }

    // FORMATAÇÃO CPF (com ou sem pontos e traço; devolve só os 11 números)
    public static String lerCPF(String mensagem) {

        while (true) {
            System.out.print(mensagem);

            try {
                return Validacao.cpf(lerLinha());
            } catch (IllegalArgumentException e) {
                System.out.println(e.getMessage());
            }
        }
    }

    // CONFERIR NUMERO DIGITADO PELO USUARIO
    public static int lerInteiro(String mensagem, int minimo) {

        while (true) {
            System.out.print(mensagem);

            try {
                return Validacao.inteiro(lerLinha(), minimo);
            } catch (IllegalArgumentException e) {
                System.out.println(e.getMessage());
            }
        }
    }

    // CONFERIR VALOR DO QUARTO (formato conferido na classe Validacao)
    public static double lerDouble(String mensagem, double minimo) {

        while (true) {
            System.out.print(mensagem);

            try {
                return Validacao.dinheiro(lerLinha(), minimo);
            } catch (IllegalArgumentException e) {
                System.out.println(e.getMessage());
            }
        }
    }

    // CONFERIR ENTRADA QUARTO DE LUXO (S == TRUE E N == FALSE)
    public static boolean lerBoolean(String mensagem) {

        while (true) {
            System.out.print(mensagem);

            String resposta = lerLinha().trim().toUpperCase();

            if (resposta.equals("S")) {
                return true;
            } else if (resposta.equals("N")) {
                return false;
            } else {
                System.out.println("Resposta inválida! Digite S para Sim ou N para Não.");
            }
        }
    }

    public static void fechar() {
        scanner.close();
    }

    /*
     * equals e toString exigidos pelo trabalho (requisito 5). Esta classe só tem
     * métodos estáticos e não guarda dados próprios, então dois objetos Leitura
     * são sempre iguais entre si.
     */
    @Override
    public boolean equals(Object obj) {
        return obj != null && getClass() == obj.getClass();
    }

    @Override
    public int hashCode() {
        return Leitura.class.hashCode();
    }

    @Override
    public String toString() {
        return "Leitura: lê e valida os dados digitados no teclado";
    }
}
