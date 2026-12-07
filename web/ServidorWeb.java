package web;

import arquivo.Arquivo;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import funcoes.Equipe;
import funcoes.Funcionario;
import funcoes.Hotel;
import funcoes.Quarto;
import funcoes.QuartoLuxo;
import funcoes.Reserva;
import funcoes.Validacao;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.SecureRandom;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Servidor web da Pousada do Sol e Mar. Substitui o menu de console por um
 * site: entrega as páginas da pasta "frontend" e responde às ações do site
 * (listar quartos, reservar, cancelar, login, cadastros) em JSON.
 *
 * Usa as mesmas classes do console (Hotel, Equipe, Arquivo), então as regras
 * de negócio e os arquivos .dat / .txt são exatamente os mesmos.
 *
 * Executar a partir da pasta do projeto:
 *   java -cp out web.ServidorWeb        (porta 8080)
 *   java -cp out web.ServidorWeb 9000   (outra porta)
 * e abrir http://localhost:8080 no navegador.
 */

public class ServidorWeb {

    private static final Path PASTA_FRONTEND = Paths.get("frontend");

    // únicos arquivos do site que podem ser baixados, e o tipo de cada um
    private static final Map<String, String> ARQUIVOS_DO_SITE = new HashMap<>();

    static {
        ARQUIVOS_DO_SITE.put("/index.html", "text/html; charset=utf-8");
        ARQUIVOS_DO_SITE.put("/style.css", "text/css; charset=utf-8");
        ARQUIVOS_DO_SITE.put("/app.js", "text/javascript; charset=utf-8");
        ARQUIVOS_DO_SITE.put("/demo.js", "text/javascript; charset=utf-8");
    }

    private final Hotel hotel;
    private final Equipe equipe;

    // funcionários logados: token da sessão -> login do funcionário
    private final Map<String, String> sessoes = new HashMap<>();
    private final SecureRandom aleatorio = new SecureRandom();

    public ServidorWeb(Hotel hotel, Equipe equipe) {
        this.hotel = hotel;
        this.equipe = equipe;
    }

    public static void main(String[] args) throws IOException {

        int porta = args.length > 0 ? Integer.parseInt(args[0]) : 8080;

        if (!Files.isDirectory(PASTA_FRONTEND)) {
            System.out.println("Pasta \"frontend\" não encontrada. Execute o servidor a partir "
                    + "da pasta do projeto.");
            return;
        }

        Hotel hotel = Arquivo.carregarHotel("Pousada do Sol e Mar");
        Equipe equipe = Arquivo.carregarEquipe();
        Arquivo.salvarHotel(hotel);
        Arquivo.salvarEquipe(equipe);

        ServidorWeb servidor = new ServidorWeb(hotel, equipe);

        // só aceita conexões deste computador (localhost)
        HttpServer http = HttpServer.create(new InetSocketAddress("127.0.0.1", porta), 0);
        http.createContext("/", servidor::atender);
        http.start();

        System.out.println("Pousada do Sol e Mar no ar: http://localhost:" + porta);
        System.out.println("Pressione Ctrl+C para encerrar.");
    }

    // ===================================================================
    // ATENDIMENTO DAS REQUISIÇÕES
    // ===================================================================

    /**
     * recebe cada requisição do navegador. Uma de cada vez (synchronized),
     * para duas pessoas não reservarem o mesmo quarto ao mesmo tempo.
     */
    private synchronized void atender(HttpExchange troca) throws IOException {
        try {
            String caminho = troca.getRequestURI().getPath();

            if (caminho.startsWith("/api/")) {
                Object resposta = rotearApi(troca, caminho);
                enviarJson(troca, 200, resposta);
            } else {
                enviarArquivo(troca, caminho);
            }

        } catch (IllegalArgumentException e) {
            // regra de negócio recusada: a mensagem é mostrada no site
            enviarJson(troca, 400, mapa("erro", e.getMessage()));

        } catch (AcessoNegado e) {
            enviarJson(troca, 401, mapa("erro", e.getMessage()));

        } catch (RotaInexistente e) {
            enviarJson(troca, 404, mapa("erro", "Endereço não encontrado."));

        } catch (Exception e) {
            e.printStackTrace();
            enviarJson(troca, 500, mapa("erro", "Erro interno no servidor."));

        } finally {
            troca.close();
        }
    }

    private Object rotearApi(HttpExchange troca, String caminho) throws IOException {

        String metodo = troca.getRequestMethod();
        String rota = metodo + " " + caminho;
        Map<String, String> dados = "POST".equals(metodo) ? lerFormulario(troca) : new HashMap<>();

        switch (rota) {

            // ---------- área do cliente (sem login) ----------
            case "GET /api/quartos":
                return listarQuartos(false);

            case "POST /api/reservas/simular":
                return descreverReserva(prepararReserva(dados));

            case "POST /api/reservas":
                return fazerReserva(dados);

            case "POST /api/cancelamentos/simular":
                return simularCancelamento(dados);

            case "POST /api/cancelamentos":
                return cancelarReserva(dados);

            // ---------- login ----------
            case "POST /api/login":
                return fazerLogin(dados);

            case "POST /api/logout":
                sessoes.remove(lerToken(troca));
                return mapa("ok", true);

            // ---------- área do funcionário (com login) ----------
            case "GET /api/admin/quartos":
                exigirLogin(troca);
                return listarQuartos(true);

            case "POST /api/admin/quartos":
                exigirLogin(troca);
                return cadastrarQuarto(dados);

            case "GET /api/admin/funcionarios":
                return listarFuncionarios(exigirLogin(troca));

            case "POST /api/admin/funcionarios":
                exigirLogin(troca);
                return cadastrarFuncionario(dados);

            case "POST /api/admin/funcionarios/excluir":
                return excluirFuncionario(dados, exigirLogin(troca));

            case "POST /api/admin/senha":
                return alterarSenha(dados, exigirLogin(troca), lerToken(troca));

            default:
                throw new RotaInexistente();
        }
    }

    // ===================================================================
    // AÇÕES DO SITE (cada uma usa as regras do Hotel ou da Equipe)
    // ===================================================================

    /**
     * lista os quartos com os períodos reservados. Para funcionários
     * (completo = true) também mostra código, CPF e valor de cada reserva;
     * para clientes, só as datas, como no console.
     */
    private List<Object> listarQuartos(boolean completo) {

        List<Object> lista = new ArrayList<>();

        for (Quarto quarto : hotel.getQuartos()) {

            Map<String, Object> item = descreverQuarto(quarto);
            List<Object> reservas = new ArrayList<>();

            for (Reserva reserva : hotel.reservasDoQuarto(quarto)) {
                Map<String, Object> r = mapa(
                        "entrada", reserva.getDataEntrada().toString(),
                        "saida", reserva.getDataSaida().toString());

                if (completo) {
                    r.put("codigo", reserva.getCodigoReserva());
                    r.put("cpf", reserva.getCpfCliente());
                    r.put("diarias", reserva.getQuantidadeDiarias());
                    r.put("valorTotal", reserva.calcularValorTotal());
                }
                reservas.add(r);
            }

            item.put("reservas", reservas);
            lista.add(item);
        }
        return lista;
    }

    private Map<String, Object> descreverQuarto(Quarto quarto) {
        boolean luxo = quarto instanceof QuartoLuxo;

        return mapa(
                "numero", quarto.getNumero(),
                "tipo", luxo ? "Luxo" : "Comum",
                "capacidade", quarto.getCapacidade(),
                "valorDiaria", quarto.getValorDiaria(),
                "capacidadeJacuzzi", luxo ? ((QuartoLuxo) quarto).getCapacidadeJacuzzi() : null);
    }

    private Reserva prepararReserva(Map<String, String> dados) {
        String cpf = Validacao.cpf(dados.get("cpf"));
        int numero = Validacao.inteiro(dados.get("quarto"), 1);
        LocalDate entrada = Validacao.data(dados.get("entrada"), Validacao.FORMATO_ISO);
        LocalDate saida = Validacao.data(dados.get("saida"), Validacao.FORMATO_ISO);

        return hotel.prepararReserva(cpf, numero, entrada, saida);
    }

    private Map<String, Object> descreverReserva(Reserva reserva) {
        return mapa(
                "quarto", descreverQuarto(reserva.getQuarto()),
                "entrada", reserva.getDataEntrada().toString(),
                "saida", reserva.getDataSaida().toString(),
                "diarias", reserva.getQuantidadeDiarias(),
                "valorTotal", reserva.calcularValorTotal(),
                "horasMinimasCancelamento", Reserva.HORAS_MINIMAS_CANCELAMENTO,
                "horaCheckin", Reserva.HORA_CHECKIN);
    }

    private Map<String, Object> fazerReserva(Map<String, String> dados) {
        Reserva reserva = prepararReserva(dados);
        hotel.confirmarReserva(reserva);
        Arquivo.salvarHotel(hotel);

        Map<String, Object> resposta = descreverReserva(reserva);
        resposta.put("codigo", reserva.getCodigoReserva());
        return resposta;
    }

    private Reserva buscarReserva(Map<String, String> dados) {
        String codigo = Validacao.textoObrigatorio(dados.get("codigo"));
        String cpf = Validacao.cpf(dados.get("cpf"));
        return hotel.buscarReserva(codigo, cpf);
    }

    private Map<String, Object> simularCancelamento(Map<String, String> dados) {
        Reserva reserva = buscarReserva(dados);

        Map<String, Object> resposta = descreverReserva(reserva);
        resposta.put("taxa", reserva.calcularTaxaCancelamento());
        return resposta;
    }

    private Map<String, Object> cancelarReserva(Map<String, String> dados) {
        double taxa = hotel.removerReserva(buscarReserva(dados));
        Arquivo.salvarHotel(hotel);
        return mapa("taxa", taxa);
    }

    private Map<String, Object> fazerLogin(Map<String, String> dados) {
        Funcionario funcionario = equipe.autenticar(
                Validacao.textoObrigatorio(dados.get("login")),
                Validacao.textoObrigatorio(dados.get("senha")));

        if (funcionario == null) {
            throw new AcessoNegado("Login ou senha incorretos!");
        }

        byte[] bytes = new byte[24];
        aleatorio.nextBytes(bytes);
        StringBuilder token = new StringBuilder();
        for (byte b : bytes) {
            token.append(String.format("%02x", b));
        }

        sessoes.put(token.toString(), funcionario.getLogin());
        return mapa("token", token.toString(), "login", funcionario.getLogin());
    }

    private Map<String, Object> cadastrarQuarto(Map<String, String> dados) {
        int numero = Validacao.inteiro(dados.get("numero"), 1);
        int capacidade = Validacao.inteiro(dados.get("capacidade"), 1);
        double valorDiaria = Validacao.dinheiro(dados.get("valorDiaria"), 0.01);

        Quarto novoQuarto;
        if ("true".equals(dados.get("luxo"))) {
            int jacuzzi = Validacao.inteiro(dados.get("capacidadeJacuzzi"), 1);
            novoQuarto = new QuartoLuxo(numero, capacidade, valorDiaria, jacuzzi);
        } else {
            novoQuarto = new Quarto(numero, capacidade, valorDiaria);
        }

        hotel.adicionarQuarto(novoQuarto);
        Arquivo.salvarHotel(hotel);
        return descreverQuarto(novoQuarto);
    }

    private List<Object> listarFuncionarios(Funcionario logado) {
        List<Object> lista = new ArrayList<>();

        for (Funcionario funcionario : equipe.getFuncionarios()) {
            boolean podeExcluir = !funcionario.getLogin().equalsIgnoreCase("ADMIN")
                    && !funcionario.equals(logado);
            lista.add(mapa("login", funcionario.getLogin(), "podeExcluir", podeExcluir));
        }
        return lista;
    }

    private Map<String, Object> cadastrarFuncionario(Map<String, String> dados) {
        Funcionario novo = equipe.adicionarFuncionario(dados.get("login"), dados.get("senha"));
        Arquivo.salvarEquipe(equipe);
        return mapa("login", novo.getLogin());
    }

    private Map<String, Object> excluirFuncionario(Map<String, String> dados, Funcionario logado) {
        Funcionario excluido = equipe.buscarParaExcluir(dados.get("login"), logado);
        equipe.removerFuncionario(excluido);
        Arquivo.salvarEquipe(equipe);

        // quem foi excluído perde as sessões abertas
        sessoes.values().removeIf(login -> login.equalsIgnoreCase(excluido.getLogin()));
        return mapa("ok", true);
    }

    /**
     * troca a senha do funcionário logado. Encerra as outras sessões dele
     * (outros navegadores), mantendo só a atual.
     */
    private Map<String, Object> alterarSenha(Map<String, String> dados, Funcionario logado, String tokenAtual) {
        equipe.alterarSenha(logado, dados.get("senhaAtual"), dados.get("novaSenha"));
        Arquivo.salvarEquipe(equipe);

        sessoes.entrySet().removeIf(sessao -> !sessao.getKey().equals(tokenAtual)
                && sessao.getValue().equalsIgnoreCase(logado.getLogin()));
        return mapa("ok", true);
    }

    // ===================================================================
    // LOGIN DOS FUNCIONÁRIOS
    // ===================================================================

    // o site envia o token no cabeçalho "Authorization: Bearer <token>"
    private String lerToken(HttpExchange troca) {
        String cabecalho = troca.getRequestHeaders().getFirst("Authorization");

        if (cabecalho == null || !cabecalho.startsWith("Bearer ")) {
            return "";
        }
        return cabecalho.substring("Bearer ".length()).trim();
    }

    // devolve o funcionário logado ou recusa a requisição
    private Funcionario exigirLogin(HttpExchange troca) {
        String login = sessoes.get(lerToken(troca));

        if (login != null) {
            for (Funcionario funcionario : equipe.getFuncionarios()) {
                if (funcionario.getLogin().equalsIgnoreCase(login)) {
                    return funcionario;
                }
            }
        }
        throw new AcessoNegado("Sessão expirada. Faça login novamente.");
    }

    // ===================================================================
    // FERRAMENTAS HTTP
    // ===================================================================

    // lê o corpo de um formulário (campo1=valor1&campo2=valor2)
    private Map<String, String> lerFormulario(HttpExchange troca) throws IOException {

        Map<String, String> dados = new HashMap<>();
        String corpo;

        try (InputStream entrada = troca.getRequestBody()) {
            byte[] bytes = entrada.readNBytes(64 * 1024);
            corpo = new String(bytes, StandardCharsets.UTF_8);
        }

        if (corpo.isEmpty()) {
            return dados;
        }

        for (String par : corpo.split("&")) {
            int igual = par.indexOf('=');
            String chave = igual >= 0 ? par.substring(0, igual) : par;
            String valor = igual >= 0 ? par.substring(igual + 1) : "";

            dados.put(URLDecoder.decode(chave, StandardCharsets.UTF_8),
                    URLDecoder.decode(valor, StandardCharsets.UTF_8));
        }
        return dados;
    }

    private void enviarJson(HttpExchange troca, int status, Object conteudo) throws IOException {
        byte[] bytes = Json.converter(conteudo).getBytes(StandardCharsets.UTF_8);

        troca.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        troca.getResponseHeaders().set("Cache-Control", "no-store");
        enviar(troca, status, bytes);
    }

    // entrega index.html, style.css ou app.js; qualquer outro endereço dá 404
    private void enviarArquivo(HttpExchange troca, String caminho) throws IOException {

        if (caminho.equals("/")) {
            caminho = "/index.html";
        }

        String tipo = ARQUIVOS_DO_SITE.get(caminho);

        if (tipo == null || !"GET".equals(troca.getRequestMethod())) {
            troca.getResponseHeaders().set("Content-Type", "text/plain; charset=utf-8");
            enviar(troca, 404, "Página não encontrada.".getBytes(StandardCharsets.UTF_8));
            return;
        }

        byte[] bytes = Files.readAllBytes(PASTA_FRONTEND.resolve(caminho.substring(1)));

        troca.getResponseHeaders().set("Content-Type", tipo);
        enviar(troca, 200, bytes);
    }

    private void enviar(HttpExchange troca, int status, byte[] bytes) throws IOException {
        troca.getResponseHeaders().set("X-Content-Type-Options", "nosniff");
        troca.sendResponseHeaders(status, bytes.length);

        try (OutputStream saida = troca.getResponseBody()) {
            saida.write(bytes);
        }
    }

    // monta um mapa a partir de pares chave, valor, chave, valor...
    private static Map<String, Object> mapa(Object... pares) {
        Map<String, Object> mapa = new LinkedHashMap<>();
        for (int i = 0; i < pares.length; i += 2) {
            mapa.put((String) pares[i], pares[i + 1]);
        }
        return mapa;
    }

    // requisição de funcionário sem login válido (resposta 401)
    private static class AcessoNegado extends RuntimeException {
        private static final long serialVersionUID = 1L;

        AcessoNegado(String mensagem) {
            super(mensagem);
        }
    }

    // endereço da API que não existe (resposta 404)
    private static class RotaInexistente extends RuntimeException {
        private static final long serialVersionUID = 1L;
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }
        if (obj == null || getClass() != obj.getClass()) {
            return false;
        }
        ServidorWeb outro = (ServidorWeb) obj;
        return hotel.equals(outro.hotel);
    }

    @Override
    public int hashCode() {
        return hotel.hashCode();
    }

    @Override
    public String toString() {
        return "ServidorWeb do " + hotel + " | sessões abertas: " + sessoes.size();
    }
}
