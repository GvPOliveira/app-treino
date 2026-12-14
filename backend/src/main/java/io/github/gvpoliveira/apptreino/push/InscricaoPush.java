package io.github.gvpoliveira.apptreino.push;

import io.github.gvpoliveira.apptreino.model.Usuario;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;

import java.time.Instant;

/**
 * Um navegador (ou celular) que aceitou receber notificações. O endpoint é o endereço
 * do serviço da Apple ou do Google pra aquele aparelho; p256dh e auth são as chaves pra
 * criptografar a mensagem só pra ele.
 */
@Entity
public class InscricaoPush {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Usuario usuario;

    private String endpoint;
    private String p256dh;
    private String auth;
    private Instant criadaEm;

    protected InscricaoPush() {
    }

    public InscricaoPush(Usuario usuario, String endpoint, String p256dh, String auth, Instant criadaEm) {
        this.usuario = usuario;
        this.endpoint = endpoint;
        this.p256dh = p256dh;
        this.auth = auth;
        this.criadaEm = criadaEm;
    }

    /** O mesmo aparelho se inscreveu de novo (ou trocou de conta): atualiza as chaves e o dono. */
    public void renovar(Usuario usuario, String p256dh, String auth, Instant criadaEm) {
        this.usuario = usuario;
        this.p256dh = p256dh;
        this.auth = auth;
        this.criadaEm = criadaEm;
    }

    public Long getId() {
        return id;
    }

    public String getEndpoint() {
        return endpoint;
    }

    public String getP256dh() {
        return p256dh;
    }

    public String getAuth() {
        return auth;
    }
}
