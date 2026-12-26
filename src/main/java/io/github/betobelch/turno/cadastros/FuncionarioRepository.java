package io.github.betobelch.turno.cadastros;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.Query;

public interface FuncionarioRepository extends CadastroRepository<Funcionario> {

    List<Funcionario> findBySetorIdInOrderById(Collection<String> setores);

    @Query("select exists (select 1 from Atribuicao a where a.funcionarioId = :id and a.data >= :data)")
    boolean temTurnoDesde(String id, LocalDate data);
}
