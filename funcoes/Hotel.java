package funcoes;

import java.io.Serializable;
import java.time.format.DateTimeFormatter;
import arquivo.Arquivo;
import java.util.Collections;
import java.util.List;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Objects;

/**
 * guarda a lista de quartos e a lista de reservas do hotel.
 *
 * As regras (cadastrar, reservar, cancelar) ficam em métodos que não leem
 * o teclado nem escrevem na tela: recebem os dados prontos e lançam
 * IllegalArgumentException quando algo não é permitido. Assim, o menu de
 * console e o site usam exatamente as mesmas regras.
 *
 * Os métodos de console (cadastrarQuarto, fazerReserva, ...) apenas leem os
 * dados com a classe Leitura, chamam essas regras e mostram o resultado.
 */

public class Hotel implements Serializable {

    // versão fixa: permite mudar a classe sem perder o hotel.dat já salvo
    private static final long serialVersionUID = 7503141381181878996L;

    private static final DateTimeFormatter FORMATO_DATA = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter FORMATO_DATA_HORA = DateTimeFormatter
            .ofPattern("dd/MM/yyyy HH:mm:ss");

    private String nome;
    private List<Quarto> quartos;
    private List<Reserva> reservas;

    public Hotel(String nome) {
        this.nome = nome;
        this.quartos = new ArrayList<>();
        this.reservas = new ArrayList<>();
    }

    public String getNome() {
        return nome;
    }

    // ===================================================================
    // REGRAS (sem teclado e sem tela)
    // ===================================================================

    // lista dos quartos, somente leitura
    public List<Quarto> getQuartos() {
        return Collections.unmodifiableList(quartos);
    }

    // quarto com o número informado, ou null se não existir
    public Quarto buscarQuarto(int numero) {
        for (Quarto quarto : quartos) {
            if (quarto.getNumero() == numero) {
                return quarto;
            }
        }
        return null;
    }

    // todas as reservas de um quarto
    public List<Reserva> reservasDoQuarto(Quarto quarto) {
        List<Reserva> lista = new ArrayList<>();

        for (Reserva reserva : reservas) {
            if (reserva.getQuarto().equals(quarto)) {
                lista.add(reserva);
            }
        }
        return lista;
    }

    /**
     * garante que os 6 quartos padrão da pousada existam (3 comuns e 3 de
     * luxo). É chamado sempre que os dados são carregados: os que faltarem
     * são criados, e os que já existem com esse número não são alterados.
     */
    public void garantirQuartosPadrao() {
        Quarto[] padrao = {
                new Quarto(101, 2, 180.00),
                new Quarto(102, 3, 220.00),
                new Quarto(103, 4, 260.00),
                new QuartoLuxo(201, 2, 420.00, 2),
                new QuartoLuxo(202, 4, 580.00, 4),
                new QuartoLuxo(203, 6, 750.00, 4),
        };

        for (Quarto quarto : padrao) {
            if (!quartos.contains(quarto)) {
                quartos.add(quarto);
            }
        }
        ordenarQuartos();
    }

    // adiciona um quarto (comum ou luxo), recusando números que já existem
    public void adicionarQuarto(Quarto novoQuarto) {
        if (quartos.contains(novoQuarto)) {
            throw new IllegalArgumentException("Quarto já cadastrado!");
        }
        quartos.add(novoQuarto);
        ordenarQuartos();
    }

    // deixa os quartos comuns juntos primeiro e os de luxo depois,
    // cada grupo em ordem de número
    private void ordenarQuartos() {
        quartos.sort((a, b) -> {
            boolean luxoA = a instanceof QuartoLuxo;
            boolean luxoB = b instanceof QuartoLuxo;

            if (luxoA != luxoB) {
                return luxoA ? 1 : -1;
            }
            return Integer.compare(a.getNumero(), b.getNumero());
        });
    }

    /**
     * confere se a reserva é possível (quarto existe, datas válidas, sem
     * conflito) e devolve a reserva com um código único, mas ainda NÃO a
     * guarda: isso permite mostrar o valor e pedir confirmação antes.
     */
    public Reserva prepararReserva(String cpfCliente, int numeroQuarto,
            LocalDate entrada, LocalDate saida) {

        Quarto quarto = buscarQuarto(numeroQuarto);

        if (quarto == null) {
            throw new IllegalArgumentException("Quarto não encontrado!");
        }
        if (entrada.isBefore(LocalDate.now())) {
            throw new IllegalArgumentException("Não é possível fazer reservas no passado!");
        }
        if (!entrada.isBefore(saida)) {
            throw new IllegalArgumentException("A data de saída deve ser posterior à entrada!");
        }

        verificarDisponibilidade(quarto, entrada, saida);

        // gera um código e repete enquanto ele já existir
        Reserva novaReserva;
        do {
            novaReserva = new Reserva(quarto, entrada, saida, cpfCliente);
        } while (codigoExiste(novaReserva.getCodigoReserva()));

        return novaReserva;
    }

    /**
     * guarda a reserva preparada e grava o registro em reservas.txt.
     * A disponibilidade é conferida de novo, porque no site outra pessoa
     * pode ter reservado o quarto entre a simulação e a confirmação.
     */
    public void confirmarReserva(Reserva reserva) {

        verificarDisponibilidade(reserva.getQuarto(), reserva.getDataEntrada(), reserva.getDataSaida());

        if (codigoExiste(reserva.getCodigoReserva())) {
            throw new IllegalArgumentException("Código de reserva repetido. Tente novamente.");
        }

        reservas.add(reserva);

        Quarto quarto = reserva.getQuarto();

        Arquivo.salvar("========================================\n" +
                "       POUSADA DO SOL E MAR\n" +
                "          REGISTRO DE RESERVA\n" +
                "========================================\n\n" +
                "CPF do cliente: " + reserva.getCpfCliente() + "\n" +
                "Código da reserva: " + reserva.getCodigoReserva() + "\n"
                + (quarto instanceof QuartoLuxo ? "Quarto Luxo: " : "Quarto: ") +
                quarto.getNumero() + "\n" +
                "Data de entrada: " + reserva.getDataEntrada().format(FORMATO_DATA) + "\n" +
                "Data de saída: " + reserva.getDataSaida().format(FORMATO_DATA) + "\n" +
                "Valor a pagar: " + reserva.descreverValor() + "\n" +
                "Reserva realizada em: " +
                LocalDateTime.now().format(FORMATO_DATA_HORA) + "\n" +
                "----------------------------------------");
    }

    /**
     * encontra a reserva pelo código e pelo CPF. A mesma mensagem é usada nos
     * dois casos de erro, para não revelar se o código existe.
     */
    public Reserva buscarReserva(String codigoReserva, String cpfCliente) {
        String codigo = codigoReserva == null ? "" : codigoReserva.trim();

        for (Reserva reserva : reservas) {
            if (reserva.getCodigoReserva().equals(codigo)
                    && reserva.getCpfCliente().equals(cpfCliente)) {
                return reserva;
            }
        }
        throw new IllegalArgumentException("Reserva não encontrada ou CPF não confere!");
    }

    // apaga a reserva, grava o cancelamento em reservas.txt e devolve a taxa
    public double removerReserva(Reserva reserva) {

        double taxa = reserva.calcularTaxaCancelamento();

        reservas.remove(reserva);

        Arquivo.salvar("========================================\n" +
                "       POUSADA DO SOL E MAR\n" +
                "        CANCELAMENTO DE RESERVA\n" +
                "========================================\n\n" +
                "CPF do cliente: " + reserva.getCpfCliente() + "\n" +
                "Código da reserva: " + reserva.getCodigoReserva() + "\n" +
                "Valor da reserva cancelada: " + reserva.descreverValor() + "\n" +
                "Taxa de cancelamento: R$ " + String.format("%.2f", taxa) + "\n" +
                "Cancelada em: " + LocalDateTime.now().format(FORMATO_DATA_HORA) + "\n" +
                "----------------------------------------");

        return taxa;
    }

    // a saída de um hóspede e a entrada de outro podem ser no mesmo dia
    private void verificarDisponibilidade(Quarto quarto, LocalDate entrada, LocalDate saida) {
        for (Reserva existente : reservas) {
            if (existente.getQuarto().equals(quarto)
                    && entrada.isBefore(existente.getDataSaida())
                    && saida.isAfter(existente.getDataEntrada())) {
                throw new IllegalArgumentException("Quarto já reservado nesse período!");
            }
        }
    }

    private boolean codigoExiste(String codigo) {
        for (Reserva reserva : reservas) {
            if (reserva.getCodigoReserva().equals(codigo)) {
                return true;
            }
        }
        return false;
    }

    // ===================================================================
    // MENU DE CONSOLE (lê com Leitura, chama as regras e mostra na tela)
    // ===================================================================

    // cadastra luxo, recusando números que já existem
    public void cadastrarQuartoLuxo() {

        System.out.println("\n--- Cadastrar Quarto ---");
        int numero = Leitura.lerInteiro("Número do quarto: ", 1);
        int capacidade = Leitura.lerInteiro("Capacidade do quarto: ", 1);
        double valorDiaria = Leitura.lerDouble("Valor da diária: R$ ", 0.01);
        int capacidadeJacuzzi = Leitura.lerInteiro("Capacidade da jacuzzi (pessoas): ", 1);

        cadastrarNoConsole(new QuartoLuxo(numero, capacidade, valorDiaria, capacidadeJacuzzi));
    }

    // cadastro de quarto recusando números que já existem
    public void cadastrarQuarto() {

        System.out.println("\n--- Cadastrar Quarto ---");
        int numero = Leitura.lerInteiro("Número do quarto: ", 1);
        int capacidade = Leitura.lerInteiro("Capacidade do quarto: ", 1);
        double valorDiaria = Leitura.lerDouble("Valor da diária: R$ ", 0.01);

        cadastrarNoConsole(new Quarto(numero, capacidade, valorDiaria));
    }

    private void cadastrarNoConsole(Quarto novoQuarto) {
        try {
            adicionarQuarto(novoQuarto);
        } catch (IllegalArgumentException e) {
            System.out.println("\n" + e.getMessage());
            return;
        }

        System.out.println("\nQuarto cadastrado com sucesso!");
        System.out.println(novoQuarto);
    }

    /**
     * mostra todos os quartos com os períodos já reservados (ou "sem reservas").
     * mostrarCodigos = true para funcionários; para clientes é false, assim um
     * cliente não vê o código da reserva de outra pessoa
     */
    public void listarQuartos(boolean mostrarCodigos) {

        System.out.println("\n--- Lista de Quartos ---");

        if (quartos.isEmpty()) {
            System.out.println("Nenhum quarto cadastrado.");
            return;
        }

        for (Quarto quarto : quartos) {

            System.out.println("\n" + quarto);

            List<Reserva> doQuarto = reservasDoQuarto(quarto);

            for (Reserva reserva : doQuarto) {
                System.out.println("  Reservado de "
                        + reserva.getDataEntrada().format(FORMATO_DATA)
                        + " até "
                        + reserva.getDataSaida().format(FORMATO_DATA)
                        + (mostrarCodigos
                                ? "  |  Código da reserva: " + reserva.getCodigoReserva()
                                : "")
                        + "\n--------------------------------------");
            }

            if (doQuarto.isEmpty()) {
                System.out.println("  Sem reservas cadastradas." +
                        "\n--------------------------------------");
            }
        }
    }

    /**
     * pede CPF, quarto e datas, confere se o período é válido e se o quarto
     * está livre, mostra o valor, pede confirmação e grava a reserva
     */
    public void fazerReserva() {

        System.out.println("\n--- Fazer Reserva ---");

        String cpfCliente = Leitura.lerCPF("CPF do cliente: ");
        int numero = Leitura.lerInteiro("Número do quarto: ", 1);

        if (buscarQuarto(numero) == null) {
            System.out.println("Quarto não encontrado!");
            return;
        }

        LocalDate entrada = Leitura.lerData("Data de entrada (dd/MM/yyyy): ");
        LocalDate saida = Leitura.lerData("Data de saída (dd/MM/yyyy): ");

        Reserva novaReserva;
        try {
            novaReserva = prepararReserva(cpfCliente, numero, entrada, saida);
        } catch (IllegalArgumentException e) {
            System.out.println(e.getMessage());
            return;
        }

        // mostra o valor a pagar e pede confirmação antes de reservar
        System.out.println("\nValor a pagar: " + novaReserva.descreverValor());
        System.out.println("Cancelamentos com menos de " + Reserva.HORAS_MINIMAS_CANCELAMENTO
                + "h de antecedência do check-in (" + Reserva.HORA_CHECKIN
                + "h do dia da entrada) pagam taxa de 1 diária.");

        if (!Leitura.lerBoolean("Confirmar reserva? (S/N): ")) {
            System.out.println("Reserva não realizada.");
            return;
        }

        try {
            confirmarReserva(novaReserva);
        } catch (IllegalArgumentException e) {
            System.out.println(e.getMessage());
            return;
        }

        System.out.println("\nReserva realizada com sucesso!");
        System.out.println("==================================");
        System.out.println("CÓDIGO DA RESERVA: " + novaReserva.getCodigoReserva());
        System.out.println("VALOR A PAGAR: R$ "
                + String.format("%.2f", novaReserva.calcularValorTotal()));
        System.out.println("==================================");
    }

    // Mostra os dados de um quarto e todas as reservas dele, usando o número do
    // quarto
    public void consultarQuartos() {

        System.out.println("\n--- Consultar Quarto ---");

        int quartoNumero = Leitura.lerInteiro("\nDigite o número do quarto que deseja consultar: ", 1);

        Quarto quartoEncontrado = buscarQuarto(quartoNumero);

        if (quartoEncontrado == null) {
            System.out.println("Quarto não encontrado!");
            return;
        }

        System.out.println(quartoEncontrado);

        List<Reserva> doQuarto = reservasDoQuarto(quartoEncontrado);

        for (Reserva reserva : doQuarto) {
            System.out.println("\n" + reserva);
        }

        if (doQuarto.isEmpty()) {
            System.out.println("  Sem reservas cadastradas.");
        }
    }

    /**
     * Apaga uma reserva da lista. Pede o código da reserva e o CPF do cliente,
     * e só cancela se o CPF for o mesmo usado na reserva. Assim ninguém consegue
     * cancelar a reserva de outra pessoa só sabendo (ou adivinhando) o código.
     */
    public void cancelarReserva() {

        System.out.println("\n--- Cancelar Reserva ---");

        String codigoReserva = Leitura.lerString("Digite o código da reserva: ");
        String cpfCliente = Leitura.lerCPF("CPF do cliente: ");

        Reserva reserva;
        try {
            reserva = buscarReserva(codigoReserva, cpfCliente);
        } catch (IllegalArgumentException e) {
            System.out.println(e.getMessage());
            return;
        }

        double taxaPrevista = reserva.calcularTaxaCancelamento();

        // com menos de 48h de antecedência há taxa: avisa e pede confirmação
        if (taxaPrevista > 0) {
            System.out.println("\nAtenção: faltam menos de "
                    + Reserva.HORAS_MINIMAS_CANCELAMENTO
                    + "h para o check-in (" + Reserva.HORA_CHECKIN + "h do dia da entrada).");
            System.out.println("Taxa de cancelamento (1 diária): R$ "
                    + String.format("%.2f", taxaPrevista));

            if (!Leitura.lerBoolean("Deseja cancelar mesmo assim? (S/N): ")) {
                System.out.println("A reserva foi mantida.");
                return;
            }
        }

        double taxa = removerReserva(reserva);

        System.out.println("Reserva cancelada com sucesso!");

        if (taxa > 0) {
            System.out.println("Taxa de cancelamento a pagar: R$ "
                    + String.format("%.2f", taxa));
        } else {
            System.out.println("Cancelamento sem taxa.");
        }
    }

    // monta o texto do arquivo quartos.txt com todos os quartos cadastrados
    public String gerarRelatorioQuartos() {

        StringBuilder texto = new StringBuilder();

        texto.append("========================================\n")
                .append("       POUSADA DO SOL E MAR\n")
                .append("         QUARTOS CADASTRADOS\n")
                .append("========================================\n")
                .append("Atualizado em: ")
                .append(LocalDateTime.now().format(FORMATO_DATA_HORA))
                .append("\nTotal de quartos: ").append(quartos.size()).append("\n\n");

        for (Quarto quarto : quartos) {

            texto.append(quarto instanceof QuartoLuxo ? "Tipo: Luxo\n" : "Tipo: Comum\n")
                    .append("Número: ").append(quarto.getNumero()).append("\n")
                    .append("Capacidade: ").append(quarto.getCapacidade()).append(" pessoas\n");

            if (quarto instanceof QuartoLuxo) {
                texto.append("Capacidade da jacuzzi: ")
                        .append(((QuartoLuxo) quarto).getCapacidadeJacuzzi())
                        .append(" pessoas\n");
            }

            texto.append("Valor da diária: R$ ")
                    .append(String.format("%.2f", quarto.getValorDiaria()))
                    .append("\n----------------------------------------\n");
        }

        return texto.toString();
    }

    // Uso obrigatório do equals e toString
    // Comparar hotéis pelo nome

    @Override
    public boolean equals(Object obj) {

        if (this == obj) {
            return true;
        }

        if (obj == null || getClass() != obj.getClass()) {
            return false;
        }

        Hotel outro = (Hotel) obj;

        return Objects.equals(nome, outro.nome);
    }

    @Override
    public int hashCode() {
        return Objects.hash(nome);
    }

    @Override
    public String toString() {
        return "Hotel " + nome + " | Quartos: " + quartos.size()
                + " | Reservas: " + reservas.size();
    }
}
