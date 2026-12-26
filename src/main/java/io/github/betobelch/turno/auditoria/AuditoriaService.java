package io.github.betobelch.turno.auditoria;

import io.github.betobelch.turno.auth.Sessao;
import io.github.betobelch.turno.comum.Calendario;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.persistence.EntityManager;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@Service
public class AuditoriaService {

    @Schema(name = "AuditEntry")
    public record RegistroDto(
            UUID id,
            Instant at,
            String actorName,
            AcaoAuditada action,
            String sectorId,
            String subject,
            String detail,
            LocalDate date,
            @Schema(type = "object") JsonNode before,
            @Schema(type = "object") JsonNode after) {}

    @Schema(name = "AuditPage")
    public record PaginaDto(List<RegistroDto> items, long total) {}

    private final RegistroAuditoriaRepository registros;
    private final EntityManager banco;
    private final Calendario calendario;
    private final JsonMapper json;

    AuditoriaService(
            RegistroAuditoriaRepository registros, EntityManager banco, Calendario calendario, JsonMapper json) {
        this.registros = registros;
        this.banco = banco;
        this.calendario = calendario;
        this.json = json;
    }

    /** Na mesma transação da mudança: ou as duas ficam gravadas, ou nenhuma. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void registrar(Evento evento) {
        Sessao sessao = Sessao.atual();
        registrarComo(sessao.usuarioId(), sessao.nome(), evento);
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void registrarComo(String atorId, String atorNome, Evento evento) {
        banco.persist(new RegistroAuditoria(
                calendario.agora(), atorId, atorNome, evento, emJson(evento.antes()), emJson(evento.depois())));
    }

    @Transactional(readOnly = true)
    public PaginaDto listar(String grupo, int inicio, int quantidade) {
        Sessao sessao = Sessao.atual();
        List<AcaoAuditada> acoes = Arrays.stream(AcaoAuditada.values())
                .filter(a -> grupo.isEmpty() || a.grupo().equals(grupo))
                .toList();
        Specification<RegistroAuditoria> filtro = (r, q, cb) -> r.get("acao").in(acoes);
        if (!sessao.ehAdmin()) {
            filtro = filtro.and((r, q, cb) -> r.get("setorId").in(sessao.setores()));
        }
        List<RegistroDto> itens = registros
                .findBy(
                        filtro,
                        busca -> busca.sortBy(Sort.by("ordem").descending())
                                .limit(inicio + quantidade)
                                .all())
                .stream()
                .skip(inicio)
                .map(this::paraDto)
                .toList();
        return new PaginaDto(itens, registros.count(filtro));
    }

    private String emJson(Object valor) {
        return valor == null ? null : json.writeValueAsString(valor);
    }

    private RegistroDto paraDto(RegistroAuditoria r) {
        return new RegistroDto(
                r.getId(),
                r.getInstante(),
                r.getAtorNome(),
                r.getAcao(),
                r.getSetorId(),
                r.getAssunto(),
                r.getDetalhe(),
                r.getData(),
                r.getAntes() == null ? null : json.readTree(r.getAntes()),
                r.getDepois() == null ? null : json.readTree(r.getDepois()));
    }
}
