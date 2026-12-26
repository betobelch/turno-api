package io.github.betobelch.turno.cadastros;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface RegraUnidadeRepository extends JpaRepository<RegraUnidade, RegraUnidade.Chave> {

    @Query("select r from RegraUnidade r where r.chave.unidadeId = :unidadeId")
    List<RegraUnidade> daUnidade(String unidadeId);
}
