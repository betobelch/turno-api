package io.github.betobelch.turno.auth;

import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

interface TokenRenovacaoRepository extends JpaRepository<TokenRenovacao, UUID> {

    /** Com trava: dois pedidos com o mesmo token não podem renovar os dois. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<TokenRenovacao> findByResumo(String resumo);

    @Modifying
    @Query("delete from TokenRenovacao t where t.familia = :familia")
    void apagarFamilia(UUID familia);

    @Modifying
    @Query("delete from TokenRenovacao t where t.usuarioId = :usuarioId and t.expiraEm < :agora")
    void apagarVencidos(String usuarioId, Instant agora);
}
