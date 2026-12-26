package io.github.betobelch.turno.cadastros;

import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.Query;

public interface SetorRepository extends CadastroRepository<Setor> {

    /**
     * Trava os setores até o fim da transação. Escala e trocas passam por aqui antes de conferir as regras: sem isso,
     * duas gravações em semanas vizinhas poderiam ser válidas sozinhas e inválidas juntas. A ordem evita impasse.
     */
    @Query(value = "select id from setor where id in (:ids) order by id for update", nativeQuery = true)
    List<String> travar(Collection<String> ids);
}
