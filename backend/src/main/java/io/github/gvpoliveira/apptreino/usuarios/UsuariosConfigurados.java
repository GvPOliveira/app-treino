package io.github.gvpoliveira.apptreino.usuarios;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * As contas do app, lidas da configuração (propriedades "app.usuarios.*"): a professora,
 * o aluno e, se preenchido, um segundo aluno (aluno2). Os dois alunos ficam vinculados
 * à professora.
 * <p>
 * Os valores vêm do arquivo segredos.properties (fora do Git) ou de variáveis de
 * ambiente, como APP_USUARIOS_ALUNO_SENHA. Assim nenhuma senha fica no repositório,
 * que é público. Não existe tela de cadastro: só entra quem estiver configurado aqui.
 */
@ConfigurationProperties("app.usuarios")
public record UsuariosConfigurados(Conta professora, Conta aluno, Conta aluno2) {

    /** Login vazio quer dizer que a conta não foi configurada. */
    public record Conta(String nome, String login, String senha) {

        public boolean configurada() {
            return login != null && !login.isBlank();
        }

        // Sem isso, um log ou uma mensagem de erro com a conta mostraria a senha
        @Override
        public String toString() {
            return "Conta[login=" + login + "]";
        }
    }
}
