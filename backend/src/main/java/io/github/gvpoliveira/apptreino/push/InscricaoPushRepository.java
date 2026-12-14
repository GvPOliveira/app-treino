package io.github.gvpoliveira.apptreino.push;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface InscricaoPushRepository extends JpaRepository<InscricaoPush, Long> {

    Optional<InscricaoPush> findByEndpoint(String endpoint);

    List<InscricaoPush> findByUsuarioId(Long usuarioId);

    void deleteByEndpointAndUsuarioId(String endpoint, Long usuarioId);
}
