# Sistema de Reservas – Pousada do Sol e Mar

Projeto de conclusão da disciplina **Linguagem de Programação II (LPII)**.

🌐 **[Abrir o site (demonstração online)](https://matiasartur.github.io/PousadaSoleMar/)**. Login da equipe: **ADMIN** / **123**.

Aplicação desenvolvida em Java e baseada nos princípios da **Programação Orientada a Objetos (POO)**. O sistema auxilia uma pousada no gerenciamento de quartos, reservas e funcionários, com áreas separadas para **funcionários** (acesso com login e senha) e **clientes**.

O sistema pode ser usado de duas formas, com as mesmas regras e os mesmos dados:

- **Console**: menus no terminal (`principal.Main`).
- **Site**: páginas no navegador servidas por um servidor web em Java (`web.ServidorWeb`). Veja [Versão web](#versão-web).

Os dados são armazenados em arquivo e recuperados automaticamente quando o programa é iniciado novamente.

## Funcionalidades

Ao iniciar, o sistema pergunta se o usuário é funcionário ou cliente:

| Opção | Perfil | Descrição |
|:---:|---|---|
| 1 | **Funcionário** | Pede login e senha. Se estiverem corretos, abre o menu do funcionário. |
| 2 | **Cliente** | Abre o menu do cliente, sem necessidade de login. |
| 0 | **Sair** | Encerra o programa. |

O sistema já vem com o funcionário padrão **ADMIN**, senha **123**.

### Menu do funcionário

| Opção | Funcionalidade | Descrição |
|:---:|---|---|
| 1 | **Cadastrar quarto** | Cadastra quartos comuns ou de luxo, com número, capacidade e valor da diária. Quartos de luxo possuem jacuzzi. |
| 2 | **Listar quartos** | Exibe todos os quartos cadastrados, os períodos reservados e os códigos das reservas. |
| 3 | **Consultar quarto** | Apresenta os dados de um quarto específico e todas as suas reservas, com o valor de cada uma. |
| 4 | **Cadastrar funcionário** | Cadastra um novo funcionário com login e senha, que passam a dar acesso ao menu do funcionário. |
| 5 | **Excluir funcionário** | Remove um funcionário após confirmação. |
| 6 | **Alterar minha senha** | Troca a senha do funcionário logado. Pede a senha atual e a nova duas vezes. |
| 9 | **Voltar** | Retorna à escolha entre funcionário e cliente. |
| 0 | **Sair** | Encerra o programa. |

### Menu do cliente

| Opção | Funcionalidade | Descrição |
|:---:|---|---|
| 1 | **Fazer reserva** | Solicita CPF, número do quarto e datas de entrada e saída. Verifica a disponibilidade, mostra o valor a pagar e, após a confirmação, gera um código de reserva de 6 dígitos. |
| 2 | **Cancelar reserva** | Cancela uma reserva a partir do código e do CPF usado na reserva. Pode haver taxa de cancelamento. |
| 3 | **Ver quartos disponíveis** | Exibe os quartos e os períodos já reservados, sem mostrar os códigos das reservas. |
| 9 | **Voltar** | Retorna à escolha entre funcionário e cliente. |
| 0 | **Sair** | Encerra o programa. |

## Regras de negócio

### Quartos e reservas

- A pousada sempre tem 6 quartos padrão. Eles são criados ao carregar os dados, se ainda não existirem, tanto no console quanto no site. Os quartos que já existirem com esses números não são alterados.

  | Quarto | Tipo | Capacidade | Jacuzzi | Diária |
  |:---:|---|:---:|:---:|---:|
  | 101 | Comum | 2 | – | R$ 180,00 |
  | 102 | Comum | 3 | – | R$ 220,00 |
  | 103 | Comum | 4 | – | R$ 260,00 |
  | 201 | Luxo | 2 | 2 pessoas | R$ 420,00 |
  | 202 | Luxo | 4 | 4 pessoas | R$ 580,00 |
  | 203 | Luxo | 6 | 4 pessoas | R$ 750,00 |

- O número de cada quarto deve ser único, mesmo entre quartos comuns e de luxo.
- A data de entrada não pode ser anterior à data atual.
- A data de saída deve ser posterior à data de entrada.
- Um quarto não pode possuir duas reservas com períodos conflitantes. A saída de um hóspede e a entrada de outro podem ocorrer no mesmo dia.
- As datas informadas devem ser válidas, impedindo entradas como `31/02/2026`.
- O CPF deve ter 11 dígitos e pode ser digitado com ou sem pontos e traço.
- Cada reserva recebe um código de identificação único de 6 dígitos.

### Valores

- **Valor a pagar** = quantidade de diárias × valor da diária do quarto. A quantidade de diárias é o número de noites entre a entrada e a saída.
- O valor é exibido antes da confirmação da reserva.
- **Taxa de cancelamento:** o cancelamento feito com menos de **48 horas** de antecedência do check-in, às **14h do dia da entrada**, tem taxa de **1 diária**. O cliente é avisado da taxa e precisa confirmar o cancelamento.

### Segurança

- O menu do funcionário só é acessado com login e senha válidos. O login não diferencia maiúsculas de minúsculas, mas a senha diferencia.
- Não é possível cadastrar dois funcionários com o mesmo login.
- O funcionário **ADMIN** e o funcionário que está logado não podem ser excluídos, garantindo que sempre exista alguém com acesso ao sistema.
- A reserva só é cancelada se o CPF informado for o mesmo usado na reserva. Em caso de erro, o sistema não informa se foi o código ou o CPF que estava incorreto.
- O cliente não vê os códigos das reservas na lista de quartos.

### Validação de entradas

Todas as entradas são validadas pela classe `Leitura`. Se o usuário digitar um valor inválido, como texto em um campo numérico, uma data inexistente ou um campo vazio, a pergunta é repetida sem interromper o programa.

- **Valores em dinheiro** (diária) aceitam apenas números como `150`, `150,5` ou `150,50`, com até 7 dígitos antes da vírgula e 2 casas decimais. Textos como `Infinity`, `NaN` ou `1e5`, que o Java normalmente aceitaria como números, são recusados.
- **Fim da entrada:** se a entrada do teclado for encerrada (Ctrl+Z no Windows, Ctrl+D no Linux/Mac), o programa exibe uma mensagem e encerra normalmente, sem erro. Os dados já estão salvos, pois o sistema grava após cada alteração.

## Estrutura do projeto

```text
PousadaSoleMar/
│
├── principal/
│   └── Main.java                  # Escolha de perfil e menus de funcionário e cliente
│
├── funcoes/
│   ├── Hotel.java                 # Regras e gerenciamento de quartos e reservas
│   ├── Quarto.java                # Classe de quarto comum
│   ├── QuartoLuxo.java            # Quarto de luxo (herança de Quarto)
│   ├── Reserva.java               # Reserva, valor a pagar e taxa de cancelamento
│   ├── Funcionario.java           # Funcionário (login e senha)
│   ├── Equipe.java                # Lista de funcionários, login, cadastro e exclusão
│   ├── Validacao.java             # Regras de validação (CPF, datas, números, valores)
│   └── Leitura.java               # Leitura do teclado, usando a Validacao
│
├── arquivo/
│   └── Arquivo.java               # Persistência dos dados
│
├── web/
│   ├── ServidorWeb.java           # Servidor HTTP: entrega o site e responde à API em JSON
│   └── Json.java                  # Conversão de mapas e listas para JSON
│
├── frontend/
│   ├── index.html                 # Páginas do site (cliente e funcionário)
│   ├── style.css                  # Visual do site
│   ├── app.js                     # Lógica do site (chama a API do servidor)
│   └── demo.js                    # Modo demonstração: mesma API, com os dados no navegador
│
├── .github/workflows/
│   └── pages.yml                  # Publica a pasta frontend no GitHub Pages
│
├── diagrama_de_classes.png        # Diagrama de classes
└── README.md
```

## Como executar

### Pré-requisitos

- JDK 11 ou superior instalado.
- Terminal ou ambiente de desenvolvimento, como o Visual Studio Code.

### Compilação

Na pasta raiz do projeto, execute o comando:

```bash
javac -encoding UTF-8 -d out funcoes/*.java arquivo/*.java principal/*.java web/*.java
```

### Execução

Após a compilação, execute a versão de console:

```bash
java -cp out principal.Main
```

**Visual Studio Code:** também é possível abrir a pasta do projeto e executar o arquivo `Main.java` utilizando o botão **Run**.

## Versão web

O site oferece as mesmas funções do console, no navegador:

- **Quartos e reservas** (cliente): cartões com os quartos, preço e datas ocupadas; formulário de reserva que mostra o valor antes da confirmação e exibe o código da reserva no final.
- **Cancelar reserva** (cliente): pede o código e o CPF, mostra a taxa de cancelamento (se houver) e pede confirmação.
- **Funcionários** (com login): lista de quartos com todas as reservas (código, CPF, datas e valor) e filtro; cadastro de quartos comuns e de luxo; cadastro e exclusão de funcionários; troca da própria senha, com medidor de força.

### Executando o site

Depois de compilar (comando acima), execute **a partir da pasta do projeto**:

```bash
java -cp out web.ServidorWeb
```

E abra **http://localhost:8080** no navegador. Para usar outra porta: `java -cp out web.ServidorWeb 9000`. Para encerrar, pressione `Ctrl+C` no terminal.

O servidor só aceita conexões do próprio computador (`localhost`). Ele usa apenas o `HttpServer` que já vem no JDK, sem bibliotecas externas.

> Não execute o console e o site ao mesmo tempo: cada um carrega os dados ao iniciar e grava por cima do outro.

### Modo demonstração (GitHub Pages)

O site também está publicado no **[GitHub Pages](https://matiasartur.github.io/PousadaSoleMar/)**. Como o GitHub Pages não executa Java, o site entra automaticamente em **modo demonstração** quando não encontra o servidor (no Pages, no Live Server ou ao abrir o `index.html` direto):

- O arquivo `frontend/demo.js` responde aos mesmos endereços da API e segue as mesmas regras do Java: 6 quartos padrão, datas e conflitos, taxa de cancelamento de 48h, login da equipe, troca de senha etc.
- Os dados ficam no `localStorage` do navegador. Cada visitante tem seus próprios dados, e nada é enviado para servidor nenhum.
- Uma faixa no rodapé avisa que é uma demonstração e tem o botão **Restaurar dados**, que volta ao estado inicial.

A publicação é automática: o workflow `.github/workflows/pages.yml` envia a pasta `frontend` para o Pages a cada push no `main` que altere o site. Com o servidor Java rodando (`http://localhost:8080`), o modo demonstração não é usado.

### Como funciona

As regras de negócio ficam nas classes `Hotel`, `Equipe` e `Validacao`, em métodos que não leem o teclado nem escrevem na tela: recebem os dados e lançam `IllegalArgumentException` quando algo não é permitido. O menu de console e o servidor web chamam esses mesmos métodos, então as duas interfaces seguem exatamente as mesmas regras e gravam nos mesmos arquivos.

O navegador conversa com o servidor por esta API (respostas em JSON; erros vêm como `{"erro": "mensagem"}`):

| Método e endereço | Login | Descrição |
|---|:---:|---|
| `GET /api/quartos` | | Quartos e períodos ocupados, sem códigos nem CPFs. |
| `POST /api/reservas/simular` | | Confere a reserva e devolve o valor, sem gravar. |
| `POST /api/reservas` | | Faz a reserva e devolve o código. |
| `POST /api/cancelamentos/simular` | | Confere código e CPF e devolve a taxa, sem cancelar. |
| `POST /api/cancelamentos` | | Cancela a reserva. |
| `POST /api/login` / `POST /api/logout` | | Entra e sai da área do funcionário. |
| `GET /api/admin/quartos` | ✔ | Quartos com todas as reservas (código, CPF, valor). |
| `POST /api/admin/quartos` | ✔ | Cadastra um quarto comum ou de luxo. |
| `GET /api/admin/funcionarios` | ✔ | Lista os funcionários. |
| `POST /api/admin/funcionarios` | ✔ | Cadastra um funcionário. |
| `POST /api/admin/funcionarios/excluir` | ✔ | Exclui um funcionário (nunca o ADMIN nem o próprio usuário). |
| `POST /api/admin/senha` | ✔ | Troca a senha do funcionário logado (pede a senha atual) e encerra as outras sessões dele. |

## Armazenamento de dados

Os arquivos são criados automaticamente na pasta a partir da qual o programa é executado.

| Arquivo | Conteúdo |
|---|---|
| `hotel.dat` | Quartos e reservas, salvos por serialização. Recuperados ao iniciar o sistema. |
| `funcionarios.dat` | Funcionários cadastrados, salvos por serialização. Recuperados ao iniciar o sistema. |
| `reservas.txt` | Registro de todas as reservas e cancelamentos, com valores e taxas. |
| `quartos.txt` | Lista atualizada dos quartos cadastrados. |
| `funcionarios.txt` | Lista atualizada dos logins e senhas dos funcionários. |

Os arquivos `.dat` permitem continuar o uso mesmo após o encerramento do programa. Os arquivos `.txt` servem para consulta e podem ser abertos em qualquer editor de texto.

Para iniciar o sistema sem os dados anteriores, basta excluir os arquivos `.dat`. Sem o `funcionarios.dat`, o sistema volta a ter apenas o funcionário **ADMIN**.

As classes salvas em arquivo possuem um `serialVersionUID` fixo. Assim, alterações no código não impedem a leitura dos dados já salvos.

## Diagrama de classes

O diagrama de classes apresenta a estrutura do projeto, suas classes, atributos, métodos e relacionamentos, incluindo a herança entre `Quarto` e `QuartoLuxo`, a classe `Validacao` (usada pelo console e pelo site) e as classes do pacote `web` (`ServidorWeb`, suas classes internas e `Json`).

📐 **[Abrir o diagrama de classes em tamanho real](diagrama_de_classes.png)**

[![Diagrama de Classes](diagrama_de_classes.png)](diagrama_de_classes.png)

## Gerenciamento do projeto

O desenvolvimento foi organizado utilizando a metodologia **Kanban**, com o auxílio do Trello para distribuição de tarefas, acompanhamento das atividades e organização das etapas do projeto.

## Equipe

Projeto desenvolvido por:

- Artur Matias Salles
- Maria Eduarda Mucelini
- Mariana Santos Silva
- Augusto Maximo
- Arthur Tozzato
- Pedro Henrique Carvalho

---

*Projeto acadêmico desenvolvido como trabalho de conclusão da disciplina Linguagem de Programação II (LPII) - FAESA.*
