package io.github.betobelch.turno.cadastros;

import io.github.betobelch.turno.comum.Entidade;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.repository.NoRepositoryBean;

@NoRepositoryBean
public interface CadastroRepository<E extends Entidade> extends JpaRepository<E, String>, JpaSpecificationExecutor<E> {}
