package io.github.betobelch.turno.trocas;

import io.github.betobelch.turno.trocas.dominio.EstadoTroca;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface PedidoTrocaRepository extends JpaRepository<PedidoTroca, String> {

    @Query("""
            select t from PedidoTroca t, Funcionario f
            where f.id = t.solicitanteId and f.setorId in :setores
            order by t.criadaEm, t.id
            """)
    List<PedidoTroca> dosSetores(Collection<String> setores);

    @Query("""
            select exists (
                select 1 from PedidoTroca t
                where t.estado in :abertos and (t.turno.id = :turnoId or t.turnoDoColega.id = :turnoId))
            """)
    boolean existeComTurno(String turnoId, Collection<EstadoTroca> abertos);
}
