package funcoes;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Guarda a lista de funcionários do hotel. Faz o login na área de
 * funcionários e o cadastro e a exclusão de funcionários.
 * Sempre começa com o funcionário padrão ADMIN (senha 123).
 *
 * Assim como no Hotel, as regras ficam em métodos sem teclado e sem tela
 * (usados pelo console e pelo site), e os métodos de console só leem os
 * dados, chamam as regras e mostram o resultado.
 */

public class Equipe implements Serializable {

    // versão fixa: permite mudar a classe sem perder o funcionarios.dat já salvo
    private static final long serialVersionUID = 6825544468080125290L;

    private List<Funcionario> funcionarios;

    public Equipe() {
        this.funcionarios = new ArrayList<>();
        this.funcionarios.add(new Funcionario("ADMIN", "123"));
    }

    // ===================================================================
    // REGRAS (sem teclado e sem tela)
    // ===================================================================

    // lista dos funcionários, somente leitura
    public List<Funcionario> getFuncionarios() {
        return Collections.unmodifiableList(funcionarios);
    }

    // devolve o funcionário se o login e a senha estiverem certos, ou null
    public Funcionario autenticar(String login, String senha) {
        for (Funcionario funcionario : funcionarios) {
            if (funcionario.autenticar(login, senha)) {
                return funcionario;
            }
        }
        return null;
    }

    // cadastra um funcionário, recusando logins vazios ou repetidos
    public Funcionario adicionarFuncionario(String login, String senha) {

        Funcionario novoFuncionario = new Funcionario(
                Validacao.textoObrigatorio(login), Validacao.textoObrigatorio(senha));

        if (funcionarios.contains(novoFuncionario)) {
            throw new IllegalArgumentException("Já existe um funcionário com esse login!");
        }

        funcionarios.add(novoFuncionario);
        return novoFuncionario;
    }

    /**
     * encontra o funcionário que pode ser excluído. O ADMIN e o próprio
     * funcionário que está logado não podem ser excluídos, para que sempre
     * exista alguém capaz de entrar no sistema.
     */
    public Funcionario buscarParaExcluir(String login, Funcionario logado) {

        Funcionario encontrado = null;

        for (Funcionario funcionario : funcionarios) {
            if (funcionario.getLogin().equalsIgnoreCase(login == null ? "" : login.trim())) {
                encontrado = funcionario;
                break;
            }
        }

        if (encontrado == null) {
            throw new IllegalArgumentException("Funcionário não encontrado!");
        }
        if (encontrado.getLogin().equalsIgnoreCase("ADMIN")) {
            throw new IllegalArgumentException("O funcionário ADMIN não pode ser excluído!");
        }
        if (encontrado.equals(logado)) {
            throw new IllegalArgumentException("Você não pode excluir o próprio usuário!");
        }

        return encontrado;
    }

    public void removerFuncionario(Funcionario funcionario) {
        funcionarios.remove(funcionario);
    }

    /**
     * troca a senha do funcionário logado. Pede a senha atual para que
     * ninguém troque a senha de outra pessoa usando um computador já logado.
     */
    public void alterarSenha(Funcionario logado, String senhaAtual, String novaSenha) {

        String atual = Validacao.textoObrigatorio(senhaAtual);
        String nova = Validacao.textoObrigatorio(novaSenha);

        if (!logado.autenticar(logado.getLogin(), atual)) {
            throw new IllegalArgumentException("Senha atual incorreta!");
        }
        if (nova.equals(atual)) {
            throw new IllegalArgumentException("A nova senha deve ser diferente da atual!");
        }

        logado.setSenha(nova);
    }

    // ===================================================================
    // MENU DE CONSOLE
    // ===================================================================

    /**
     * pede login e senha e retorna o funcionário que entrou,
     * ou null se o login ou a senha estiverem errados
     */
    public Funcionario fazerLogin() {

        System.out.println("\n--- Login do Funcionário ---");

        String login = Leitura.lerTextoObrigatorio("Login: ");
        String senha = Leitura.lerTextoObrigatorio("Senha: ");

        Funcionario funcionario = autenticar(login, senha);

        if (funcionario == null) {
            System.out.println("\nLogin ou senha incorretos!");
        } else {
            System.out.println("\nBem-vindo(a), " + funcionario.getLogin() + "!");
        }
        return funcionario;
    }

    // mostra os funcionários e exclui o escolhido pelo login, após confirmação
    public void excluirFuncionario(Funcionario logado) {

        System.out.println("\n--- Excluir Funcionário ---");

        for (Funcionario funcionario : funcionarios) {
            System.out.println("  " + funcionario);
        }

        String login = Leitura.lerTextoObrigatorio("\nLogin do funcionário a excluir: ");

        Funcionario encontrado;
        try {
            encontrado = buscarParaExcluir(login, logado);
        } catch (IllegalArgumentException e) {
            System.out.println("\n" + e.getMessage());
            return;
        }

        boolean confirmar = Leitura.lerBoolean(
                "Confirma a exclusão de " + encontrado.getLogin() + "? (S/N): ");

        if (!confirmar) {
            System.out.println("\nExclusão cancelada.");
            return;
        }

        removerFuncionario(encontrado);
        System.out.println("\nFuncionário excluído com sucesso!");
    }

    // pede a senha atual e a nova (duas vezes) e troca a senha do logado
    public void alterarMinhaSenha(Funcionario logado) {

        System.out.println("\n--- Alterar Minha Senha ---");

        String atual = Leitura.lerTextoObrigatorio("Senha atual: ");
        String nova = Leitura.lerTextoObrigatorio("Nova senha: ");
        String confirmacao = Leitura.lerTextoObrigatorio("Repita a nova senha: ");

        if (!nova.equals(confirmacao)) {
            System.out.println("\nAs senhas não conferem!");
            return;
        }

        try {
            alterarSenha(logado, atual, nova);
            System.out.println("\nSenha alterada com sucesso!");
        } catch (IllegalArgumentException e) {
            System.out.println("\n" + e.getMessage());
        }
    }

    // cadastra um novo funcionário, recusando logins que já existem
    public void cadastrarFuncionario() {

        System.out.println("\n--- Cadastrar Funcionário ---");

        String login = Leitura.lerTextoObrigatorio("Login do novo funcionário: ");
        String senha = Leitura.lerTextoObrigatorio("Senha do novo funcionário: ");

        try {
            Funcionario novoFuncionario = adicionarFuncionario(login, senha);
            System.out.println("\nFuncionário cadastrado com sucesso!");
            System.out.println(novoFuncionario);
        } catch (IllegalArgumentException e) {
            System.out.println("\n" + e.getMessage());
        }
    }

    // monta o texto do arquivo funcionarios.txt com o login e a senha de cada um
    public String gerarRelatorioFuncionarios() {

        StringBuilder texto = new StringBuilder();

        texto.append("========================================\n")
                .append("       POUSADA DO SOL E MAR\n")
                .append("            FUNCIONÁRIOS\n")
                .append("========================================\n")
                .append("Total de funcionários: ").append(funcionarios.size()).append("\n\n");

        for (Funcionario funcionario : funcionarios) {
            texto.append("Login: ").append(funcionario.getLogin()).append("\n")
                    .append("Senha: ").append(funcionario.getSenha()).append("\n")
                    .append("----------------------------------------\n");
        }

        return texto.toString();
    }

    // duas equipes são iguais se tiverem os mesmos funcionários
    @Override
    public boolean equals(Object obj) {

        if (this == obj) {
            return true;
        }

        if (obj == null || getClass() != obj.getClass()) {
            return false;
        }

        Equipe outra = (Equipe) obj;

        return funcionarios.equals(outra.funcionarios);
    }

    @Override
    public int hashCode() {
        return funcionarios.hashCode();
    }

    @Override
    public String toString() {
        return "Equipe com " + funcionarios.size() + " funcionário(s)";
    }
}
