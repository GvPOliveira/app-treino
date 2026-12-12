package io.github.gvpoliveira.apptreino.model;

import io.github.gvpoliveira.apptreino.model.enums.Perfil;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;

import java.util.Collections;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

/**
 * Quem usa o app: a professora ou um aluno.
 * As tabelas são criadas pelo Flyway (db/migration), não pelo Hibernate.
 */
@Entity
public class Usuario {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String nome;

    private String login;

    /** Hash da senha. A senha em texto puro nunca é guardada. */
    private String senha;

    // EAGER porque os perfis são sempre usados junto com o usuário (no login)
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "usuario_perfil", joinColumns = @JoinColumn(name = "usuario_id"))
    @Column(name = "perfil")
    @Enumerated(EnumType.STRING)
    private Set<Perfil> perfis = new HashSet<>();

    /** Anotações da professora sobre este aluno. Só ela vê. */
    private String anotacoes;

    /** Professora responsável pelo aluno. Nulo para a própria professora. */
    @ManyToOne(fetch = FetchType.LAZY)
    private Usuario professor;

    /** Exigido pelo JPA; o código do app usa o outro construtor. */
    protected Usuario() {
    }

    public Usuario(String nome, String login, String senhaCriptografada, Set<Perfil> perfis) {
        this.nome = nome;
        this.login = normalizarLogin(login);
        this.senha = senhaCriptografada;
        this.perfis.addAll(perfis);
    }

    /**
     * Login sem espaços nas pontas e sem maiúsculas: "Beto " e "beto" são o mesmo usuário.
     * O teclado do celular costuma pôr a primeira letra maiúscula sozinho.
     */
    public static String normalizarLogin(String login) {
        return login == null ? "" : login.strip().toLowerCase(Locale.ROOT);
    }

    public void vincularProfessor(Usuario professor) {
        this.professor = professor;
    }

    public void anotar(String anotacoes) {
        this.anotacoes = anotacoes;
    }

    public void alterarNome(String nome) {
        this.nome = nome;
    }

    public void alterarSenha(String senhaCriptografada) {
        this.senha = senhaCriptografada;
    }

    public Long getId() {
        return id;
    }

    public String getNome() {
        return nome;
    }

    public String getLogin() {
        return login;
    }

    public String getSenha() {
        return senha;
    }

    public Set<Perfil> getPerfis() {
        return Collections.unmodifiableSet(perfis);
    }

    public String getAnotacoes() {
        return anotacoes;
    }

    public Usuario getProfessor() {
        return professor;
    }
}
