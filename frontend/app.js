// =====================================================================
// Pousada do Sol e Mar: lógica do site
// Conversa com o servidor Java (web/ServidorWeb.java) pelos endereços /api/...
// =====================================================================

"use strict";

// ---------------------------------------------------------------------
// ferramentas
// ---------------------------------------------------------------------

const $ = (seletor, raiz = document) => raiz.querySelector(seletor);
const $$ = (seletor, raiz = document) => [...raiz.querySelectorAll(seletor)];

const moeda = new Intl.NumberFormat("pt-BR", { style: "currency", currency: "BRL" });
const poucoMovimento = matchMedia("(prefers-reduced-motion: reduce)").matches;

// "2026-12-25" -> "25/12/2026"
const dataBR = (iso) => iso.split("-").reverse().join("/");

// "2026-12-25" -> "25 dez"
const dataCurta = (iso) =>
    new Date(iso + "T12:00:00").toLocaleDateString("pt-BR", { day: "2-digit", month: "short" }).replace(".", "");

// data de hoje no formato do <input type="date">
function hojeISO() {
    const d = new Date();
    d.setMinutes(d.getMinutes() - d.getTimezoneOffset());
    return d.toISOString().slice(0, 10);
}

// noites entre duas datas ISO
const noites = (entrada, saida) =>
    Math.round((new Date(saida + "T12:00:00") - new Date(entrada + "T12:00:00")) / 86400000);

// "12345678901" -> "123.456.789-01"
function formatarCPF(texto) {
    const n = texto.replace(/\D/g, "").slice(0, 11);
    return n
        .replace(/(\d{3})(\d)/, "$1.$2")
        .replace(/(\d{3})(\d)/, "$1.$2")
        .replace(/(\d{3})(\d{1,2})$/, "$1-$2");
}

/**
 * cria um elemento HTML. O texto é sempre colocado com textContent,
 * nunca como HTML, para que dados digitados não virem código na página.
 */
function el(tag, atributos = {}, ...filhos) {
    const elemento = document.createElement(tag);
    for (const [nome, valor] of Object.entries(atributos)) {
        if (valor === false || valor === null || valor === undefined) continue;
        if (nome === "class") elemento.className = valor;
        else if (nome === "style") elemento.style.cssText = valor;
        else if (nome.startsWith("on")) elemento.addEventListener(nome.slice(2), valor);
        else elemento.setAttribute(nome, valor);
    }
    for (const filho of filhos.flat()) {
        if (filho === null || filho === undefined || filho === false) continue;
        elemento.append(filho instanceof Node ? filho : document.createTextNode(String(filho)));
    }
    return elemento;
}

// reinicia a animação de entrada de um elemento
function animar(elemento, classe = "passo") {
    elemento.classList.remove(classe);
    void elemento.offsetWidth;
    elemento.classList.add(classe);
}

// mostra um passo e esconde os outros do mesmo grupo, com animação
function mostrarPasso(passos, qual) {
    for (const [nome, elemento] of Object.entries(passos)) {
        elemento.hidden = nome !== qual;
        if (nome === qual) animar(elemento);
    }
}

// preenche uma <dl> de resumo com pares [rótulo, valor, destacar?]
function preencherResumo(dl, linhas) {
    dl.replaceChildren(...linhas.flatMap(([rotulo, valor, destaque], i) => [
        el("dt", { class: destaque ? "total-rotulo" : null, style: `animation-delay:${i * 50}ms` }, rotulo),
        el("dd", { class: destaque ? "total" : null, style: `animation-delay:${i * 50}ms` }, valor),
    ]));
}

function mostrarMensagem(container, texto, ok = false) {
    const caixa = $(".mensagem", container);
    caixa.textContent = texto || "";
    caixa.classList.toggle("ok", ok);
    if (texto && !ok) animar(caixa, "tremer");
}

// aviso flutuante no canto da tela
function avisar(texto, erro = false) {
    const toast = el("div", { class: "toast" + (erro ? " erro" : ""), role: "status" }, texto);
    $("#avisos").append(toast);
    setTimeout(() => {
        toast.classList.add("sumindo");
        setTimeout(() => toast.remove(), 300);
    }, 3200);
}

// anima um número de 0 (ou do valor atual) até o valor final
function contar(elemento, final, formatar = (n) => Math.round(n).toLocaleString("pt-BR")) {
    const inicio = Number(elemento.dataset.valor || 0);
    elemento.dataset.valor = final;

    if (poucoMovimento) {
        elemento.textContent = formatar(final);
        return;
    }

    const duracao = 900;
    const t0 = performance.now();
    function quadro(agora) {
        const p = Math.min((agora - t0) / duracao, 1);
        const suave = 1 - Math.pow(1 - p, 3);
        elemento.textContent = formatar(inicio + (final - inicio) * suave);
        if (p < 1) requestAnimationFrame(quadro);
    }
    requestAnimationFrame(quadro);
}

// move a "pílula" de fundo até o botão ativo
function moverIndicador(indicador, botao) {
    if (!botao || !botao.offsetWidth) return;
    indicador.style.width = botao.offsetWidth + "px";
    indicador.style.transform = `translateX(${botao.offsetLeft}px)`;
}

// ---------------------------------------------------------------------
// comunicação com o servidor
// ---------------------------------------------------------------------

let sessao = JSON.parse(sessionStorage.getItem("sessao") || "null");

/**
 * modo demonstração: null = ainda não sabemos, true = sem servidor Java
 * (os dados ficam no navegador, pelo demo.js), false = servidor Java encontrado.
 * No GitHub Pages nem tentamos o servidor.
 */
let modoDemo = location.hostname.endsWith("github.io") || location.protocol === "file:" ? true : null;

async function api(metodo, caminho, dados) {
    if (modoDemo) return apiDemo(metodo, caminho, dados);

    const opcoes = { method: metodo, headers: {} };

    if (dados) opcoes.body = new URLSearchParams(dados);
    if (sessao) opcoes.headers.Authorization = "Bearer " + sessao.token;

    let resposta;
    try {
        resposta = await fetch(caminho, opcoes);
    } catch {
        // na primeira tentativa, sem servidor = modo demonstração
        if (modoDemo === null) return ativarDemo(metodo, caminho, dados);
        throw new Error("O servidor não respondeu. Ele ainda está rodando?");
    }

    // o servidor Java sempre responde JSON; outra coisa quer dizer que a página
    // foi aberta por outro servidor (ex.: Live Server, GitHub Pages)
    const tipo = resposta.headers.get("Content-Type") || "";
    if (!tipo.includes("application/json")) {
        resposta.body?.cancel().catch(() => {});
        if (modoDemo === null) return ativarDemo(metodo, caminho, dados);
        throw new Error("Resposta inesperada do servidor.");
    }
    modoDemo = false;

    const corpo = await resposta.json().catch(() => ({}));

    if (resposta.status === 401 && sessao && caminho.startsWith("/api/admin")) {
        encerrarSessao();
    }
    if (!resposta.ok) throw new Error(corpo.erro || "Erro inesperado.");
    return corpo;
}

function ativarDemo(metodo, caminho, dados) {
    modoDemo = true;
    // uma sessão do servidor Java não vale no modo demonstração
    if (sessao) encerrarSessao();
    mostrarFaixaDemo();
    return apiDemo(metodo, caminho, dados);
}

// mesmas respostas do servidor Java, calculadas no navegador (demo.js)
async function apiDemo(metodo, caminho, dados) {
    try {
        return structuredClone(DemoApi.requisitar(metodo, caminho, dados || {}, sessao ? sessao.token : ""));
    } catch (erro) {
        if (erro.status === 401 && sessao && caminho.startsWith("/api/admin")) encerrarSessao();
        throw new Error(erro.message || "Erro inesperado.");
    }
}

function mostrarFaixaDemo() {
    const faixa = $("#faixa-demo");
    if (!faixa.hidden) return;
    faixa.hidden = false;
    animar(faixa, "entrar");
}

$("#restaurar-demo").addEventListener("click", () => {
    if (!confirm("Apagar as reservas, quartos e funcionários criados nesta demonstração?")) return;
    DemoApi.restaurar();
    if (sessao) encerrarSessao();
    quartosCliente = [];
    quartosAdm = [];
    avisar("Dados da demonstração restaurados.");
    irPara("quartos");
});

if (modoDemo) mostrarFaixaDemo();

// mostra o carregando no botão enquanto espera, e o erro se houver
async function enviando(botao, container, acao) {
    botao.setAttribute("aria-busy", "true");
    mostrarMensagem(container, "");
    try {
        await acao();
    } catch (erro) {
        mostrarMensagem(container, erro.message);
    } finally {
        botao.removeAttribute("aria-busy");
    }
}

// ---------------------------------------------------------------------
// navegação entre telas
// ---------------------------------------------------------------------

const indicadorMenu = $(".menu-indicador");

function irPara(tela) {
    $$(".tela").forEach((t) => {
        const mostrar = t.id === "tela-" + tela;
        if (mostrar && t.hidden) animar(t, "entrar");
        t.hidden = !mostrar;
    });
    $$(".aba").forEach((a) => a.classList.toggle("ativa", a.dataset.ir === tela));
    moverIndicador(indicadorMenu, $(".aba.ativa"));
    window.scrollTo({ top: 0, behavior: poucoMovimento ? "auto" : "smooth" });
    atualizarTopo();

    if (tela === "quartos") carregarQuartos();
    if (tela === "funcionario" && sessao) carregarAreaFuncionario();
}

$$("[data-ir]").forEach((botao) =>
    botao.addEventListener("click", (evento) => {
        evento.preventDefault();
        irPara(botao.dataset.ir);
    })
);

$("#ver-quartos").addEventListener("click", (evento) => {
    evento.preventDefault();
    $("#quartos").scrollIntoView({ behavior: poucoMovimento ? "auto" : "smooth" });
});

// cabeçalho transparente sobre a abertura; sólido e com sombra ao rolar
function atualizarTopo() {
    const naAbertura = !$("#tela-quartos").hidden && scrollY < 40;
    $("#topo").classList.toggle("sobre-hero", naAbertura);
    $("#topo").classList.toggle("rolou", scrollY > 10);
}
addEventListener("scroll", atualizarTopo, { passive: true });

// reposiciona as pílulas quando a janela muda de tamanho
addEventListener("resize", () => {
    moverIndicador(indicadorMenu, $(".aba.ativa"));
    moverIndicador($(".sub-indicador"), $(".sub-aba.ativa"));
});

// máscara de CPF, só números no código e data mínima = hoje
$$("[data-cpf]").forEach((campo) =>
    campo.addEventListener("input", () => (campo.value = formatarCPF(campo.value)))
);
$$(".entrada-codigo").forEach((campo) =>
    campo.addEventListener("input", () => (campo.value = campo.value.replace(/\D/g, "")))
);
$$("[data-hoje]").forEach((campo) => (campo.min = hojeISO()));

// =====================================================================
// CLIENTE: QUARTOS E RESERVA
// =====================================================================

const formReserva = $("#form-reserva");
const selectQuarto = $("#select-quarto");
const passosReserva = {
    form: formReserva,
    confirmar: $("#confirmar-reserva"),
    feito: $("#reserva-feita"),
};

let quartosCliente = [];
let filtroTipo = "";

function passoReserva(qual) {
    mostrarPasso(passosReserva, qual);
    const indice = Object.keys(passosReserva).indexOf(qual);
    $$(".etapas li").forEach((li, i) => li.classList.toggle("ativa", i <= indice));
    $("#progresso-reserva").style.width = ((indice + 1) / 3) * 100 + "%";
}

function mostrarEsqueleto() {
    $("#lista-quartos").replaceChildren(...[0, 1, 2].map(() => el("div", { class: "esqueleto" })));
}

async function carregarQuartos() {
    if (!quartosCliente.length) mostrarEsqueleto();

    try {
        quartosCliente = await api("GET", "/api/quartos");
    } catch (erro) {
        $("#lista-quartos").replaceChildren(el("p", { class: "vazio" }, erro.message));
        return;
    }

    contar($("#total-quartos"), quartosCliente.length);

    // atualiza a caixa de seleção do formulário, mantendo a escolha atual
    const escolhido = selectQuarto.value;
    selectQuarto.replaceChildren(
        el("option", { value: "" }, quartosCliente.length ? "Selecione um quarto" : "Nenhum quarto disponível"),
        ...quartosCliente.map((q) =>
            el("option", { value: q.numero }, `Quarto ${q.numero} · ${q.tipo} · ${moeda.format(q.valorDiaria)}`)
        )
    );
    selectQuarto.value = escolhido;

    desenharQuartos();
    atualizarEstimativa();
}

function desenharQuartos() {
    const lista = $("#lista-quartos");
    const hoje = hojeISO();
    const visiveis = quartosCliente.filter((q) => !filtroTipo || q.tipo === filtroTipo);

    if (!visiveis.length) {
        lista.replaceChildren(el("p", { class: "vazio" },
            quartosCliente.length ? "Nenhum quarto desse tipo." : "Nenhum quarto cadastrado ainda."));
        return;
    }

    lista.replaceChildren(
        ...visiveis.map((quarto, i) => {
            const luxo = quarto.tipo === "Luxo";

            // para o cliente, só interessam os períodos que ainda não passaram
            const ocupados = quarto.reservas
                .filter((r) => r.saida > hoje)
                .sort((a, b) => a.entrada.localeCompare(b.entrada));
            const ocupadoHoje = ocupados.some((r) => r.entrada <= hoje && hoje < r.saida);

            return el("article", {
                class: "quarto aparecer" + (luxo ? " luxo" : "") +
                    (String(quarto.numero) === selectQuarto.value ? " selecionado" : ""),
                style: `--i:${i}`,
                "data-numero": quarto.numero,
            },
                el("div", { class: "quarto-capa" },
                    luxo && el("div", { class: "bolhas", "aria-hidden": "true" },
                        el("span"), el("span"), el("span"), el("span")),
                    el("span", { class: "selo" + (luxo ? " luxo" : "") }, quarto.tipo),
                    el("div", { class: "quarto-numero" }, el("small", {}, "Quarto"), quarto.numero)
                ),
                el("div", { class: "quarto-corpo" },
                    el("span", { class: "status" + (ocupadoHoje ? " ocupado-hoje" : "") },
                        ocupadoHoje ? "Ocupado hoje" : "Livre hoje"),
                    el("ul", { class: "caracteristicas" },
                        el("li", {}, `👥 até ${quarto.capacidade}`),
                        luxo && el("li", {}, `🛁 jacuzzi p/ ${quarto.capacidadeJacuzzi}`)
                    ),
                    ocupados.length
                        ? el("details", { class: "datas-ocupadas" },
                            el("summary", {}, `${ocupados.length} período(s) ocupado(s)`),
                            el("ul", {}, ocupados.map((r, j) =>
                                el("li", { style: `animation-delay:${j * 40}ms` },
                                    `${dataCurta(r.entrada)} → ${dataCurta(r.saida)}`))))
                        : el("span", { class: "datas-ocupadas" }, "Nenhuma data ocupada"),
                    el("div", { class: "quarto-preco" }, moeda.format(quarto.valorDiaria), " ", el("small", {}, "/ noite")),
                    el("button", {
                        type: "button",
                        class: "botao secundario",
                        onclick: () => escolherQuarto(quarto.numero),
                    }, "Reservar")
                )
            );
        })
    );
}

$$(".chip").forEach((chip) =>
    chip.addEventListener("click", () => {
        filtroTipo = chip.dataset.tipo;
        $$(".chip").forEach((c) => c.classList.toggle("ativo", c === chip));
        desenharQuartos();
    })
);

function escolherQuarto(numero) {
    passoReserva("form");
    selectQuarto.value = String(numero);
    marcarQuartoEscolhido();
    atualizarEstimativa();
    $("#painel-reserva").scrollIntoView({ behavior: poucoMovimento ? "auto" : "smooth", block: "center" });
    setTimeout(() => $("[name=cpf]", formReserva).focus({ preventScroll: true }), 350);
}

function marcarQuartoEscolhido() {
    $$(".quarto").forEach((card) =>
        card.classList.toggle("selecionado", card.dataset.numero === selectQuarto.value)
    );
}

// mostra o valor estimado assim que quarto e datas estiverem preenchidos
function atualizarEstimativa() {
    const caixa = $("#estimativa");
    const quarto = quartosCliente.find((q) => String(q.numero) === selectQuarto.value);
    const entrada = $("[name=entrada]", formReserva).value;
    const saida = $("[name=saida]", formReserva).value;
    const n = entrada && saida ? noites(entrada, saida) : 0;

    if (!quarto || n <= 0) {
        caixa.hidden = true;
        return;
    }

    const estavaEscondida = caixa.hidden;
    caixa.hidden = false;
    caixa.replaceChildren(
        el("span", {}, `${n} noite(s) × ${moeda.format(quarto.valorDiaria)}`),
        el("strong", {}, moeda.format(n * quarto.valorDiaria))
    );
    if (estavaEscondida) animar(caixa, "estimativa");
}

selectQuarto.addEventListener("change", () => {
    marcarQuartoEscolhido();
    atualizarEstimativa();
});

// a saída não pode ser antes do dia seguinte à entrada
$("[name=entrada]", formReserva).addEventListener("change", (evento) => {
    const saida = $("[name=saida]", formReserva);
    if (evento.target.value) {
        const dia = new Date(evento.target.value + "T12:00:00");
        dia.setDate(dia.getDate() + 1);
        saida.min = dia.toISOString().slice(0, 10);
        if (saida.value && saida.value < saida.min) saida.value = "";
    }
    atualizarEstimativa();
});
$("[name=saida]", formReserva).addEventListener("change", atualizarEstimativa);

let dadosReserva = null;

formReserva.addEventListener("submit", (evento) => {
    evento.preventDefault();
    const dados = Object.fromEntries(new FormData(formReserva));

    if (!dados.quarto) return mostrarMensagem(formReserva, "Selecione um quarto.");
    if (!dados.entrada || !dados.saida) return mostrarMensagem(formReserva, "Informe as datas de entrada e saída.");

    enviando($("button[type=submit]", formReserva), formReserva, async () => {
        const simulacao = await api("POST", "/api/reservas/simular", dados);
        dadosReserva = dados;

        preencherResumo($("#resumo-reserva"), [
            ["Quarto", `${simulacao.quarto.numero} · ${simulacao.quarto.tipo}`],
            ["CPF", formatarCPF(dados.cpf)],
            ["Entrada", `${dataBR(simulacao.entrada)}, ${simulacao.horaCheckin}h`],
            ["Saída", dataBR(simulacao.saida)],
            ["Diárias", `${simulacao.diarias} × ${moeda.format(simulacao.quarto.valorDiaria)}`],
            ["Total", moeda.format(simulacao.valorTotal), true],
        ]);
        $("#aviso-reserva").textContent =
            `Cancelamentos com menos de ${simulacao.horasMinimasCancelamento}h de antecedência do check-in ` +
            `(${simulacao.horaCheckin}h do dia da entrada) pagam taxa de 1 diária.`;

        mostrarMensagem(passosReserva.confirmar, "");
        passoReserva("confirmar");
    });
});

$("#voltar-reserva").addEventListener("click", () => passoReserva("form"));

$("#botao-confirmar-reserva").addEventListener("click", (evento) => {
    enviando(evento.currentTarget, passosReserva.confirmar, async () => {
        const reserva = await api("POST", "/api/reservas", dadosReserva);

        $("#codigo-reserva").textContent = reserva.codigo;
        preencherResumo($("#resumo-reserva-feita"), [
            ["Quarto", `${reserva.quarto.numero} · ${reserva.quarto.tipo}`],
            ["Período", `${dataBR(reserva.entrada)} a ${dataBR(reserva.saida)}`],
            ["Valor a pagar", moeda.format(reserva.valorTotal), true],
        ]);

        formReserva.reset();
        $("#estimativa").hidden = true;
        dadosReserva = null;
        passoReserva("feito");
        carregarQuartos();
    });
});

$("#codigo-reserva").addEventListener("click", async (evento) => {
    try {
        await navigator.clipboard.writeText(evento.currentTarget.textContent);
        avisar("Código copiado!");
    } catch {
        avisar("Não foi possível copiar. Anote o código.", true);
    }
});

$("#nova-reserva").addEventListener("click", () => {
    passoReserva("form");
    marcarQuartoEscolhido();
});

// =====================================================================
// CLIENTE: CANCELAR
// =====================================================================

const formCancelar = $("#form-cancelar");
const passosCancelamento = {
    form: formCancelar,
    confirmar: $("#confirmar-cancelamento"),
    feito: $("#cancelamento-feito"),
};
let dadosCancelamento = null;

formCancelar.addEventListener("submit", (evento) => {
    evento.preventDefault();
    const dados = Object.fromEntries(new FormData(formCancelar));

    enviando($("button[type=submit]", formCancelar), formCancelar, async () => {
        const reserva = await api("POST", "/api/cancelamentos/simular", dados);
        dadosCancelamento = dados;

        preencherResumo($("#resumo-cancelamento"), [
            ["Código", dados.codigo.trim()],
            ["Quarto", `${reserva.quarto.numero} · ${reserva.quarto.tipo}`],
            ["Período", `${dataBR(reserva.entrada)} a ${dataBR(reserva.saida)}`],
            ["Valor da reserva", moeda.format(reserva.valorTotal)],
            ["Taxa de cancelamento", moeda.format(reserva.taxa), true],
        ]);

        $("#aviso-cancelamento").textContent = reserva.taxa > 0
            ? `Faltam menos de ${reserva.horasMinimasCancelamento}h para o check-in ` +
              `(${reserva.horaCheckin}h do dia da entrada). Será cobrada a taxa de 1 diária.`
            : "";

        mostrarMensagem(passosCancelamento.confirmar, "");
        mostrarPasso(passosCancelamento, "confirmar");
    });
});

$("#manter-reserva").addEventListener("click", () => {
    formCancelar.reset();
    mostrarPasso(passosCancelamento, "form");
});

$("#botao-confirmar-cancelamento").addEventListener("click", (evento) => {
    enviando(evento.currentTarget, passosCancelamento.confirmar, async () => {
        const resultado = await api("POST", "/api/cancelamentos", dadosCancelamento);

        $("#texto-cancelamento-feito").textContent = resultado.taxa > 0
            ? `Taxa de cancelamento a pagar: ${moeda.format(resultado.taxa)}.`
            : "Cancelamento feito sem taxa.";

        formCancelar.reset();
        dadosCancelamento = null;
        mostrarPasso(passosCancelamento, "feito");
    });
});

$("#novo-cancelamento").addEventListener("click", () => mostrarPasso(passosCancelamento, "form"));

// =====================================================================
// EQUIPE (FUNCIONÁRIOS)
// =====================================================================

const formLogin = $("#form-login");
const inicial = (login) => login.charAt(0).toUpperCase();

function encerrarSessao() {
    sessao = null;
    sessionStorage.removeItem("sessao");
    $("#area-login").hidden = false;
    $("#area-funcionario").hidden = true;
    animar($("#area-login"), "entrar");
}

formLogin.addEventListener("submit", (evento) => {
    evento.preventDefault();
    const dados = Object.fromEntries(new FormData(formLogin));

    enviando($("button[type=submit]", formLogin), formLogin, async () => {
        sessao = await api("POST", "/api/login", dados);
        sessionStorage.setItem("sessao", JSON.stringify(sessao));
        formLogin.reset();
        carregarAreaFuncionario();
    });
});

$("#sair").addEventListener("click", async () => {
    await api("POST", "/api/logout").catch(() => {});
    encerrarSessao();
    avisar("Você saiu da área da equipe.");
});

function carregarAreaFuncionario() {
    const entrando = $("#area-funcionario").hidden;
    $("#area-login").hidden = true;
    $("#area-funcionario").hidden = false;
    if (entrando) animar($("#area-funcionario"), "entrar");

    $("#nome-funcionario").textContent = sessao.login;
    $("#avatar-funcionario").textContent = inicial(sessao.login);
    requestAnimationFrame(() => moverIndicador($(".sub-indicador"), $(".sub-aba.ativa")));

    carregarQuartosAdm();
    carregarFuncionarios();
}

$$(".sub-aba").forEach((aba) =>
    aba.addEventListener("click", () => {
        $$(".sub-aba").forEach((a) => a.classList.toggle("ativa", a === aba));
        moverIndicador($(".sub-indicador"), aba);
        $$(".sub-tela").forEach((t) => {
            const mostrar = t.id === aba.dataset.sub;
            if (mostrar && t.hidden) animar(t, "entrar");
            t.hidden = !mostrar;
        });
    })
);

// ---------- quartos ----------

let quartosAdm = [];

async function carregarQuartosAdm() {
    if (!quartosAdm.length) {
        $("#adm-lista-quartos").replaceChildren(...[0, 1].map(() => el("div", { class: "esqueleto linha" })));
    }
    try {
        quartosAdm = await api("GET", "/api/admin/quartos");
        atualizarIndicadores();
        desenharQuartosAdm();
    } catch (erro) {
        $("#adm-lista-quartos").replaceChildren(el("p", { class: "vazio" }, erro.message));
    }
}

function atualizarIndicadores() {
    const hoje = hojeISO();
    const reservas = quartosAdm.flatMap((q) => q.reservas);

    contar($("[data-contar=quartos]"), quartosAdm.length);
    contar($("[data-contar=hoje]"), reservas.filter((r) => r.entrada <= hoje && hoje < r.saida).length);
    contar($("[data-contar=futuras]"), reservas.filter((r) => r.entrada > hoje).length);
    contar($("[data-contar=receita]"),
        reservas.filter((r) => r.saida > hoje).reduce((soma, r) => soma + r.valorTotal, 0),
        (n) => moeda.format(n));
}

function desenharQuartosAdm() {
    const filtro = $("#filtro-quartos").value.replace(/[.\-\s]/g, "").toLowerCase();
    const hoje = hojeISO();

    const visiveis = quartosAdm.filter((q) =>
        !filtro ||
        String(q.numero).includes(filtro) ||
        q.reservas.some((r) => r.codigo.includes(filtro) || r.cpf.includes(filtro))
    );

    if (!visiveis.length) {
        $("#adm-lista-quartos").replaceChildren(
            el("p", { class: "vazio" }, quartosAdm.length ? "Nenhum quarto encontrado." : "Nenhum quarto cadastrado.")
        );
        return;
    }

    $("#adm-lista-quartos").replaceChildren(
        ...visiveis.map((quarto, i) => {
            const luxo = quarto.tipo === "Luxo";
            const reservas = [...quarto.reservas].sort((a, b) => a.entrada.localeCompare(b.entrada));

            return el("div", { class: "quarto-adm aparecer", style: `--i:${i}` },
                el("div", { class: "quarto-adm-topo" },
                    el("span", { class: "marcador" + (luxo ? " luxo" : "") }),
                    el("strong", {}, `Quarto ${quarto.numero}`),
                    el("span", { class: "selo" + (luxo ? " luxo" : "") }, quarto.tipo),
                    el("span", { class: "info" },
                        `${quarto.capacidade} pessoa(s)` +
                        (luxo ? ` · jacuzzi p/ ${quarto.capacidadeJacuzzi}` : "") +
                        ` · ${moeda.format(quarto.valorDiaria)}/diária`)
                ),
                reservas.length
                    ? el("div", { class: "tabela-rolagem" }, el("table", {},
                        el("thead", {}, el("tr", {},
                            el("th", {}, "Código"), el("th", {}, "CPF"), el("th", {}, "Entrada"),
                            el("th", {}, "Saída"), el("th", {}, "Diárias"), el("th", {}, "Valor")
                        )),
                        el("tbody", {}, reservas.map((r) => {
                            const hospedado = r.entrada <= hoje && hoje < r.saida;
                            return el("tr", { class: r.saida <= hoje ? "passada" : null },
                                el("td", { class: "mono" }, r.codigo,
                                    hospedado && el("span", { class: "etiqueta" }, "hospedado")),
                                el("td", { class: "mono" }, formatarCPF(r.cpf)),
                                el("td", {}, dataBR(r.entrada)),
                                el("td", {}, dataBR(r.saida)),
                                el("td", { class: "num" }, r.diarias),
                                el("td", { class: "num" }, moeda.format(r.valorTotal))
                            );
                        }))
                    ))
                    : el("p", { class: "sem-reservas" }, "Sem reservas cadastradas.")
            );
        })
    );
}

$("#filtro-quartos").addEventListener("input", desenharQuartosAdm);

const formQuarto = $("#form-quarto");

function atualizarCampoJacuzzi() {
    const luxo = $("[name=luxo]:checked", formQuarto).value === "true";
    $("#campo-jacuzzi").classList.toggle("aberto", luxo);
}
$$("[name=luxo]", formQuarto).forEach((r) => r.addEventListener("change", atualizarCampoJacuzzi));

formQuarto.addEventListener("submit", (evento) => {
    evento.preventDefault();
    const dados = Object.fromEntries(new FormData(formQuarto));

    enviando($("button[type=submit]", formQuarto), formQuarto, async () => {
        const quarto = await api("POST", "/api/admin/quartos", dados);
        formQuarto.reset();
        atualizarCampoJacuzzi();
        avisar(`Quarto ${quarto.numero} cadastrado!`);
        carregarQuartosAdm();
    });
});

// ---------- funcionários ----------

async function carregarFuncionarios() {
    const lista = $("#lista-funcionarios");
    let funcionarios;

    try {
        funcionarios = await api("GET", "/api/admin/funcionarios");
    } catch (erro) {
        lista.replaceChildren(el("li", {}, erro.message));
        return;
    }

    lista.replaceChildren(
        ...funcionarios.map((f, i) =>
            el("li", { class: "aparecer", style: `--i:${i}` },
                el("span", { class: "avatar" }, inicial(f.login)),
                el("span", { class: "nome" }, f.login),
                f.podeExcluir
                    ? el("button", {
                        type: "button",
                        class: "botao-texto",
                        onclick: (e) => excluirFuncionario(f.login, e.currentTarget.closest("li")),
                    }, "Excluir")
                    : el("span", { class: "nota" },
                        f.login.toUpperCase() === "ADMIN" ? "padrão do sistema" : "você")
            )
        )
    );
}

async function excluirFuncionario(login, item) {
    if (!confirm(`Confirma a exclusão de ${login}?`)) return;

    try {
        await api("POST", "/api/admin/funcionarios/excluir", { login });
        item.classList.add("saindo");
        avisar(`${login} foi excluído.`);
        setTimeout(() => { if (sessao) carregarFuncionarios(); }, 300);
    } catch (erro) {
        avisar(erro.message, true);
        if (sessao) carregarFuncionarios();
    }
}

const formFuncionario = $("#form-funcionario");

formFuncionario.addEventListener("submit", (evento) => {
    evento.preventDefault();
    const dados = Object.fromEntries(new FormData(formFuncionario));

    enviando($("button[type=submit]", formFuncionario), formFuncionario, async () => {
        const novo = await api("POST", "/api/admin/funcionarios", dados);
        formFuncionario.reset();
        avisar(`${novo.login} agora faz parte da equipe!`);
        carregarFuncionarios();
    });
});

// ---------- minha senha ----------

const formSenha = $("#form-senha");

// nota de 0 a 4 para a nova senha: tamanho e variedade de caracteres
function forcaDaSenha(senha) {
    if (!senha) return 0;
    let pontos = 0;
    if (senha.length >= 8) pontos++;
    if (senha.length >= 12) pontos++;
    if (/[a-z]/.test(senha) && /[A-Z]/.test(senha)) pontos++;
    if (/\d/.test(senha)) pontos++;
    if (/[^A-Za-z0-9]/.test(senha)) pontos++;
    return Math.max(1, Math.min(4, pontos));
}

$("#nova-senha").addEventListener("input", (evento) => {
    const nivel = forcaDaSenha(evento.target.value);
    const forca = $("#forca-senha");
    forca.dataset.nivel = nivel;
    $("small", forca).textContent = ["", "Fraca", "Razoável", "Boa", "Forte"][nivel];
});

formSenha.addEventListener("submit", (evento) => {
    evento.preventDefault();
    const dados = Object.fromEntries(new FormData(formSenha));

    if (!dados.senhaAtual || !dados.novaSenha) {
        return mostrarMensagem(formSenha, "Preencha a senha atual e a nova senha.");
    }
    if (dados.novaSenha !== dados.confirmacao) {
        return mostrarMensagem(formSenha, "As senhas não conferem!");
    }

    enviando($("button[type=submit]", formSenha), formSenha, async () => {
        await api("POST", "/api/admin/senha", { senhaAtual: dados.senhaAtual, novaSenha: dados.novaSenha });
        formSenha.reset();
        delete $("#forca-senha").dataset.nivel;
        $("#forca-senha small").textContent = "";
        avisar("Senha alterada com sucesso!");
    });
});

// ---------------------------------------------------------------------
// início
// ---------------------------------------------------------------------

irPara("quartos");
document.fonts?.ready.then(() => moverIndicador(indicadorMenu, $(".aba.ativa")));
