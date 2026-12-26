package io.github.betobelch.turno.auth;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface UsuarioRepository extends JpaRepository<Usuario, String> {

    Optional<Usuario> findByEmail(String email);

    @Query("select f.setorId from Funcionario f where f.id = :funcionarioId")
    Optional<String> setorDoFuncionario(String funcionarioId);
}
