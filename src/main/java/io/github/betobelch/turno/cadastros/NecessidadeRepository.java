package io.github.betobelch.turno.cadastros;

import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.Query;

public interface NecessidadeRepository extends CadastroRepository<Necessidade> {

    @Query("select n from Necessidade n, Posto p where p.id = n.postoId and p.setorId in :setores order by n.id")
    List<Necessidade> dosSetores(Collection<String> setores);
}
