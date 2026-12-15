package io.github.gvpoliveira.apptreino.model;

import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;

import java.time.LocalDate;

/** O peso e as medidas de um aluno num dia. Cada aluno tem no máximo uma por dia (o banco garante). */
@Entity
public class MedidaCorporal {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Usuario aluno;

    private LocalDate data;

    @Embedded
    private Medidas medidas;

    protected MedidaCorporal() {
    }

    public MedidaCorporal(Usuario aluno, LocalDate data, Medidas medidas) {
        this.aluno = aluno;
        this.data = data;
        this.medidas = medidas;
    }

    /** Mediu de novo no mesmo dia (ou corrigiu): vale o que veio agora, inteiro. */
    public void registrar(Medidas medidas) {
        this.medidas = medidas;
    }

    public Long getId() {
        return id;
    }

    public LocalDate getData() {
        return data;
    }

    public Medidas getMedidas() {
        return medidas;
    }
}
