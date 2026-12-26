package io.github.betobelch.turno.escala;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface AtribuicaoRepository extends JpaRepository<Atribuicao, String> {

    @Query("""
            select a from Atribuicao a, Escala e
            where e.id = a.escalaId and e.setorId in :setores and e.estado in :estados
              and a.data between :de and :ate
            order by a.data, a.id
            """)
    List<Atribuicao> dosSetores(
            Collection<String> setores, Collection<EstadoEscala> estados, LocalDate de, LocalDate ate);

    List<Atribuicao> findByFuncionarioIdInAndDataBetween(Collection<String> pessoas, LocalDate de, LocalDate ate);

    List<Atribuicao> findByEscalaIdIn(Collection<UUID> escalas);

    @Query("select distinct e.setorId from Atribuicao a, Escala e where e.id = a.escalaId and a.id in :ids")
    Set<String> setoresDe(Collection<String> ids);
}
