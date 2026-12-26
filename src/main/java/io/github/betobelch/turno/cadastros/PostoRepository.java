package io.github.betobelch.turno.cadastros;

import org.springframework.data.jpa.repository.Query;

public interface PostoRepository extends CadastroRepository<Posto> {

    @Query("""
            select exists (select 1 from Funcionario f where f.postoPadraoId = :postoId)
                or exists (select 1 from Atribuicao a where a.postoId = :postoId)
            """)
    boolean emUso(String postoId);
}
