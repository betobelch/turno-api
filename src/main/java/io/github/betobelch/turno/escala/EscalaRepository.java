package io.github.betobelch.turno.escala;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EscalaRepository extends JpaRepository<Escala, UUID> {

    Optional<Escala> findBySetorIdAndSemana(String setorId, LocalDate semana);

    List<Escala> findBySetorIdInAndSemanaBetweenOrderBySemanaAscSetorIdAsc(
            Collection<String> setores, LocalDate de, LocalDate ate);
}
