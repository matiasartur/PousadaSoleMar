// =====================================================================
// Pousada do Sol e Mar: MODO DEMONSTRAÇÃO
//
// Usado quando o site está sem o servidor Java (por exemplo no GitHub
// Pages). Responde aos mesmos endereços /api/... que o ServidorWeb,
// seguindo as mesmas regras das classes Hotel, Equipe, Reserva e
// Validacao, mas guarda os dados no localStorage do navegador.
// Cada visitante tem os seus próprios dados.
// =====================================================================

"use strict";

const DemoApi = (() => {
    const CHAVE = "pousada-sol-e-mar-demo";
    const HORA_CHECKIN = 14;
    const HORAS_MINIMAS_CANCELAMENTO = 48;

    // mesmos 6 quartos padrão do Hotel.garantirQuartosPadrao()
    const QUARTOS_PADRAO = [
        { numero: 101, tipo: "Comum", capacidade: 2, valorDiaria: 180, capacidadeJacuzzi: null },
        { numero: 102, tipo: "Comum", capacidade: 3, valorDiaria: 220, capacidadeJacuzzi: null },
        { numero: 103, tipo: "Comum", capacidade: 4, valorDiaria: 260, capacidadeJacuzzi: null },
        { numero: 201, tipo: "Luxo", capacidade: 2, valorDiaria: 420, capacidadeJacuzzi: 2 },
        { numero: 202, tipo: "Luxo", capacidade: 4, valorDiaria: 580, capacidadeJacuzzi: 4 },
        { numero: 203, tipo: "Luxo", capacidade: 6, valorDiaria: 750, capacidadeJacuzzi: 4 },
    ];

    // erro de regra de negócio, com o código HTTP que o servidor Java usaria
    class ErroApi extends Error {
        constructor(status, mensagem) {
            super(mensagem);
            this.status = status;
        }
    }
    const recusar = (mensagem) => { throw new ErroApi(400, mensagem); };

    // ---------------- dados no navegador ----------------

    function novoEstado() {
        return {
            quartos: [],
            reservas: [],
            funcionarios: [{ login: "ADMIN", senha: "123" }],
            sessoes: {},
        };
    }

    function carregar() {
        let estado;
        try {
            estado = JSON.parse(localStorage.getItem(CHAVE)) || novoEstado();
        } catch {
            estado = novoEstado();
        }
        // garante os quartos padrão, como o Arquivo.carregarHotel()
        for (const padrao of QUARTOS_PADRAO) {
            if (!estado.quartos.some((q) => q.numero === padrao.numero)) {
                estado.quartos.push({ ...padrao });
            }
        }
        ordenarQuartos(estado);
        return estado;
    }

    function salvar(estado) {
        localStorage.setItem(CHAVE, JSON.stringify(estado));
    }

    // comuns primeiro, luxo depois, cada grupo por número
    function ordenarQuartos(estado) {
        estado.quartos.sort((a, b) =>
            (a.tipo === "Luxo") - (b.tipo === "Luxo") || a.numero - b.numero);
    }

    // ---------------- validações (iguais à classe Validacao) ----------------

    const Validacao = {
        textoObrigatorio(texto) {
            const t = (texto ?? "").trim();
            if (!t) recusar("Este campo não pode ficar vazio!");
            return t;
        },
        cpf(texto) {
            const cpf = (texto ?? "").replace(/\D/g, "");
            if (!/^\d{11}$/.test(cpf)) recusar("CPF inválido! Digite os 11 números do CPF.");
            return cpf;
        },
        inteiro(texto, minimo) {
            const t = (texto ?? "").trim();
            if (!/^[+-]?\d+$/.test(t) || Math.abs(Number(t)) > 2147483647) {
                recusar("Digite um número inteiro válido!");
            }
            const n = Number(t);
            if (n < minimo) recusar("Número abaixo do mínimo permitido!");
            return n;
        },
        dinheiro(texto, minimo) {
            const t = (texto ?? "").trim();
            if (!/^\d{1,7}([.,]\d{1,2})?$/.test(t)) {
                recusar("Digite um valor válido! (ex: 150 ou 150,50 - até 7 dígitos e 2 casas decimais)");
            }
            const n = Number(t.replace(",", "."));
            if (n < minimo) recusar("Valor abaixo do mínimo permitido!");
            return n;
        },
        // data "aaaa-mm-dd" do <input type="date">, recusando datas inexistentes
        data(texto) {
            const t = (texto ?? "").trim();
            const m = /^(\d{4})-(\d{2})-(\d{2})$/.exec(t);
            const d = m && new Date(Number(m[1]), Number(m[2]) - 1, Number(m[3]));
            if (!m || d.getFullYear() !== Number(m[1]) || d.getMonth() !== Number(m[2]) - 1
                || d.getDate() !== Number(m[3])) {
                recusar("Data inválida! Use o formato dd/MM/aaaa (ex: 25/12/2030).");
            }
            return t;
        },
    };

    // ---------------- regras de reserva (iguais à classe Reserva) ----------------

    function hoje() {
        const d = new Date();
        return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, "0")}-${String(d.getDate()).padStart(2, "0")}`;
    }

    const diarias = (r) =>
        Math.round((new Date(r.saida + "T12:00:00") - new Date(r.entrada + "T12:00:00")) / 86400000);

    function taxaCancelamento(reserva, quarto) {
        const [a, m, d] = reserva.entrada.split("-").map(Number);
        const checkin = new Date(a, m - 1, d, HORA_CHECKIN, 0, 0);
        const horas = Math.trunc((checkin - new Date()) / 3600000);
        return horas < HORAS_MINIMAS_CANCELAMENTO ? quarto.valorDiaria : 0;
    }

    function descreverReserva(estado, r) {
        const quarto = estado.quartos.find((q) => q.numero === r.numero);
        return {
            quarto: { ...quarto },
            entrada: r.entrada,
            saida: r.saida,
            diarias: diarias(r),
            valorTotal: diarias(r) * quarto.valorDiaria,
            horasMinimasCancelamento: HORAS_MINIMAS_CANCELAMENTO,
            horaCheckin: HORA_CHECKIN,
        };
    }

    function listarQuartos(estado, completo) {
        return estado.quartos.map((q) => ({
            ...q,
            reservas: estado.reservas.filter((r) => r.numero === q.numero).map((r) => completo
                ? { entrada: r.entrada, saida: r.saida, codigo: r.codigo, cpf: r.cpf,
                    diarias: diarias(r), valorTotal: diarias(r) * q.valorDiaria }
                : { entrada: r.entrada, saida: r.saida }),
        }));
    }

    function verificarDisponibilidade(estado, numero, entrada, saida) {
        const conflito = estado.reservas.some((r) =>
            r.numero === numero && entrada < r.saida && saida > r.entrada);
        if (conflito) recusar("Quarto já reservado nesse período!");
    }

    function prepararReserva(estado, dados) {
        const cpf = Validacao.cpf(dados.cpf);
        const numero = Validacao.inteiro(dados.quarto, 1);
        const entrada = Validacao.data(dados.entrada);
        const saida = Validacao.data(dados.saida);

        if (!estado.quartos.some((q) => q.numero === numero)) recusar("Quarto não encontrado!");
        if (entrada < hoje()) recusar("Não é possível fazer reservas no passado!");
        if (entrada >= saida) recusar("A data de saída deve ser posterior à entrada!");
        verificarDisponibilidade(estado, numero, entrada, saida);

        let codigo;
        do {
            codigo = String(Math.floor(Math.random() * 1000000)).padStart(6, "0");
        } while (estado.reservas.some((r) => r.codigo === codigo));

        return { numero, entrada, saida, cpf, codigo };
    }

    function buscarReserva(estado, dados) {
        const codigo = Validacao.textoObrigatorio(dados.codigo);
        const cpf = Validacao.cpf(dados.cpf);
        const reserva = estado.reservas.find((r) => r.codigo === codigo && r.cpf === cpf);
        if (!reserva) recusar("Reserva não encontrada ou CPF não confere!");
        return reserva;
    }

    // ---------------- funcionários (iguais às classes Equipe e Funcionario) ----------------

    function exigirLogin(estado, token) {
        const login = estado.sessoes[token];
        const funcionario = login && estado.funcionarios.find((f) => f.login.toUpperCase() === login.toUpperCase());
        if (!funcionario) throw new ErroApi(401, "Sessão expirada. Faça login novamente.");
        return funcionario;
    }

    function gerarToken() {
        const bytes = new Uint8Array(24);
        crypto.getRandomValues(bytes);
        return [...bytes].map((b) => b.toString(16).padStart(2, "0")).join("");
    }

    // ---------------- rotas (iguais ao ServidorWeb.rotearApi) ----------------

    function requisitar(metodo, caminho, dados = {}, token = "") {
        const estado = carregar();
        const rota = metodo + " " + caminho;

        switch (rota) {
            case "GET /api/quartos":
                return listarQuartos(estado, false);

            case "POST /api/reservas/simular":
                return descreverReserva(estado, prepararReserva(estado, dados));

            case "POST /api/reservas": {
                const reserva = prepararReserva(estado, dados);
                estado.reservas.push(reserva);
                salvar(estado);
                return { ...descreverReserva(estado, reserva), codigo: reserva.codigo };
            }

            case "POST /api/cancelamentos/simular": {
                const reserva = buscarReserva(estado, dados);
                const quarto = estado.quartos.find((q) => q.numero === reserva.numero);
                return { ...descreverReserva(estado, reserva), taxa: taxaCancelamento(reserva, quarto) };
            }

            case "POST /api/cancelamentos": {
                const reserva = buscarReserva(estado, dados);
                const quarto = estado.quartos.find((q) => q.numero === reserva.numero);
                const taxa = taxaCancelamento(reserva, quarto);
                estado.reservas = estado.reservas.filter((r) => r !== reserva);
                salvar(estado);
                return { taxa };
            }

            case "POST /api/login": {
                const login = Validacao.textoObrigatorio(dados.login);
                const senha = Validacao.textoObrigatorio(dados.senha);
                const funcionario = estado.funcionarios.find((f) =>
                    f.login.toUpperCase() === login.toUpperCase() && f.senha === senha);
                if (!funcionario) throw new ErroApi(401, "Login ou senha incorretos!");
                const novoToken = gerarToken();
                estado.sessoes[novoToken] = funcionario.login;
                salvar(estado);
                return { token: novoToken, login: funcionario.login };
            }

            case "POST /api/logout":
                delete estado.sessoes[token];
                salvar(estado);
                return { ok: true };

            case "GET /api/admin/quartos":
                exigirLogin(estado, token);
                return listarQuartos(estado, true);

            case "POST /api/admin/quartos": {
                exigirLogin(estado, token);
                const numero = Validacao.inteiro(dados.numero, 1);
                const capacidade = Validacao.inteiro(dados.capacidade, 1);
                const valorDiaria = Validacao.dinheiro(dados.valorDiaria, 0.01);
                const luxo = dados.luxo === "true";
                const capacidadeJacuzzi = luxo ? Validacao.inteiro(dados.capacidadeJacuzzi, 1) : null;

                if (estado.quartos.some((q) => q.numero === numero)) recusar("Quarto já cadastrado!");

                const quarto = { numero, tipo: luxo ? "Luxo" : "Comum", capacidade, valorDiaria, capacidadeJacuzzi };
                estado.quartos.push(quarto);
                ordenarQuartos(estado);
                salvar(estado);
                return { ...quarto };
            }

            case "GET /api/admin/funcionarios": {
                const logado = exigirLogin(estado, token);
                return estado.funcionarios.map((f) => ({
                    login: f.login,
                    podeExcluir: f.login.toUpperCase() !== "ADMIN" && f.login.toUpperCase() !== logado.login.toUpperCase(),
                }));
            }

            case "POST /api/admin/funcionarios": {
                exigirLogin(estado, token);
                const login = Validacao.textoObrigatorio(dados.login);
                const senha = Validacao.textoObrigatorio(dados.senha);
                if (estado.funcionarios.some((f) => f.login.toUpperCase() === login.toUpperCase())) {
                    recusar("Já existe um funcionário com esse login!");
                }
                estado.funcionarios.push({ login, senha });
                salvar(estado);
                return { login };
            }

            case "POST /api/admin/funcionarios/excluir": {
                const logado = exigirLogin(estado, token);
                const login = (dados.login ?? "").trim().toUpperCase();
                const alvo = estado.funcionarios.find((f) => f.login.toUpperCase() === login);
                if (!alvo) recusar("Funcionário não encontrado!");
                if (alvo.login.toUpperCase() === "ADMIN") recusar("O funcionário ADMIN não pode ser excluído!");
                if (alvo.login.toUpperCase() === logado.login.toUpperCase()) recusar("Você não pode excluir o próprio usuário!");

                estado.funcionarios = estado.funcionarios.filter((f) => f !== alvo);
                for (const [t, l] of Object.entries(estado.sessoes)) {
                    if (l.toUpperCase() === alvo.login.toUpperCase()) delete estado.sessoes[t];
                }
                salvar(estado);
                return { ok: true };
            }

            case "POST /api/admin/senha": {
                const logado = exigirLogin(estado, token);
                const atual = Validacao.textoObrigatorio(dados.senhaAtual);
                const nova = Validacao.textoObrigatorio(dados.novaSenha);
                if (logado.senha !== atual) recusar("Senha atual incorreta!");
                if (nova === atual) recusar("A nova senha deve ser diferente da atual!");

                logado.senha = nova;
                for (const [t, l] of Object.entries(estado.sessoes)) {
                    if (t !== token && l.toUpperCase() === logado.login.toUpperCase()) delete estado.sessoes[t];
                }
                salvar(estado);
                return { ok: true };
            }

            default:
                throw new ErroApi(404, "Endereço não encontrado.");
        }
    }

    // apaga os dados da demonstração e volta aos dados iniciais
    function restaurar() {
        localStorage.removeItem(CHAVE);
    }

    return { requisitar, restaurar, ErroApi };
})();
