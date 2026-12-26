package io.github.betobelch.turno.escala;

import io.github.betobelch.turno.auth.Sessao;
import io.github.betobelch.turno.cadastros.SetorRepository;
import io.github.betobelch.turno.comum.Calendario;
import io.github.betobelch.turno.comum.CodigoErro;
import io.github.betobelch.turno.comum.ErroApi;
import io.github.betobelch.turno.escala.EscalaDtos.SemanaDto;
import io.github.betobelch.turno.escala.EscalaDtos.SemanaRef;
import io.github.betobelch.turno.escala.EscalaDtos.SemanasDto;
import io.github.betobelch.turno.regras.ViolacaoDto;
import io.github.betobelch.turno.regras.dominio.Violacao;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Estado e versão das semanas. */
@Service
public class SemanasService {

    private static final DateTimeFormatter DIA = DateTimeFormatter.ofPattern("dd/MM");
    private static final DateTimeFormatter DIA_E_HORA = DateTimeFormatter.ofPattern("dd/MM 'às' HH:mm");

    /** Um setor em uma semana. */
    public record Chave(String setorId, LocalDate semana) implements Comparable<Chave> {

        @Override
        public int compareTo(Chave outra) {
            int porSetor = setorId.compareTo(outra.setorId);
            return porSetor != 0 ? porSetor : semana.compareTo(outra.semana);
        }

        static Chave de(Escala escala) {
            return new Chave(escala.getSetorId(), escala.getSemana());
        }
    }

    private final EscalaRepository escalas;
    private final SetorRepository setores;
    private final LeituraEscalaService leitura;
    private final HistoricoDaEscala historico;
    private final Calendario calendario;
    private final EntityManager banco;

    SemanasService(
            EscalaRepository escalas,
            SetorRepository setores,
            LeituraEscalaService leitura,
            HistoricoDaEscala historico,
            Calendario calendario,
            EntityManager banco) {
        this.escalas = escalas;
        this.setores = setores;
        this.leitura = leitura;
        this.historico = historico;
        this.calendario = calendario;
        this.banco = banco;
    }

    /** Publica rascunhos sem bloqueios. Ou todas as semanas pedidas mudam, ou nenhuma. */
    @Transactional
    public SemanasDto publicar(List<SemanaRef> pedidas) {
        return mudar(pedidas, EstadoEscala.RASCUNHO, EstadoEscala.PUBLICADA);
    }

    /** Fecha semanas publicadas, sem volta. */
    @Transactional
    public SemanasDto fechar(List<SemanaRef> pedidas) {
        return mudar(pedidas, EstadoEscala.PUBLICADA, EstadoEscala.FECHADA);
    }

    private SemanasDto mudar(List<SemanaRef> pedidas, EstadoEscala de, EstadoEscala para) {
        Sessao sessao = Sessao.atual();
        Set<Chave> chaves = new TreeSet<>();
        pedidas.forEach(p -> {
            sessao.exigirSetor(p.sectorId());
            LeituraEscalaService.conferirSegunda(p.weekStart());
            chaves.add(new Chave(p.sectorId(), p.weekStart()));
        });
        Set<String> envolvidos = chaves.stream().map(Chave::setorId).collect(Collectors.toSet());
        if (setores.travar(envolvidos).size() != envolvidos.size()) {
            throw ErroApi.campo("weeks", "setor não encontrado");
        }
        Map<Chave, Escala> existentes = carregar(chaves);
        for (Chave chave : chaves) {
            Escala escala = existentes.get(chave);
            EstadoEscala estado = escala == null ? EstadoEscala.RASCUNHO : escala.getEstado();
            if (estado != de) {
                throw new ErroApi(
                        de == EstadoEscala.RASCUNHO
                                ? CodigoErro.SEMANA_NAO_E_RASCUNHO
                                : CodigoErro.SEMANA_NAO_PUBLICADA);
            }
            conferirVersao(chave, escala, pedidas);
            if (para == EstadoEscala.PUBLICADA) {
                recusarSeHouverBloqueio(chave);
            }
        }
        Map<Chave, Escala> alteradas = registrarAlteracao(chaves, existentes);
        alteradas.values().forEach(e -> {
            e.mudarPara(para);
            historico.semanaMudou(e, de);
        });
        escalas.flush();
        return new SemanasDto(alteradas.values().stream().map(SemanaDto::de).toList());
    }

    private void recusarSeHouverBloqueio(Chave chave) {
        List<Violacao> bloqueios = leitura.violacoesDaSemana(chave.setorId(), chave.semana()).stream()
                .filter(Violacao::bloqueia)
                .toList();
        if (!bloqueios.isEmpty()) {
            throw new ErroApi(CodigoErro.TEM_BLOQUEIOS, "Corrija os bloqueios da semana antes de publicar.")
                    .com("violations", ViolacaoDto.de(bloqueios));
        }
    }

    Set<Chave> chavesDe(Collection<Atribuicao> atribuicoes) {
        Set<UUID> ids = atribuicoes.stream().map(Atribuicao::getEscalaId).collect(Collectors.toSet());
        return escalas.findAllById(ids).stream().map(Chave::de).collect(Collectors.toSet());
    }

    Map<Chave, Escala> carregar(Set<Chave> chaves) {
        Map<Chave, Escala> achadas = new TreeMap<>();
        chaves.forEach(
                c -> escalas.findBySetorIdAndSemana(c.setorId(), c.semana()).ifPresent(e -> achadas.put(c, e)));
        return achadas;
    }

    /**
     * Compara a versão que a pessoa estava vendo com a do banco. Quem grava precisa dizer o que viu: sem isso, não dá
     * para saber se está passando por cima do trabalho de outra pessoa.
     */
    void conferirVersao(Chave chave, Escala escala, List<SemanaRef> vistas) {
        SemanaRef vista = vistas.stream()
                .filter(v ->
                        v.sectorId().equals(chave.setorId()) && v.weekStart().equals(chave.semana()))
                .findFirst()
                .orElseThrow(() -> ErroApi.campo(
                        "weeks",
                        "falta a versão do setor %s na semana de %s"
                                .formatted(chave.setorId(), DIA.format(chave.semana()))));
        Long atual = escala == null ? null : escala.getVersao();
        if (Objects.equals(vista.version(), atual)) {
            return;
        }
        String detalhe = escala == null
                ? "A semana de %s mudou desde que você a abriu.".formatted(DIA.format(chave.semana()))
                : "%s alterou a semana de %s em %s, depois que você a abriu. Nada foi gravado: recarregue e refaça."
                        .formatted(
                                escala.getAlteradaPor(),
                                DIA.format(chave.semana()),
                                DIA_E_HORA.format(escala.getAlteradaEm().atZone(calendario.fuso())));
        throw new ErroApi(CodigoErro.CONFLITO_DE_VERSAO, detalhe)
                .com("weeks", escala == null ? List.of() : List.of(SemanaDto.de(escala)));
    }

    /**
     * Sobe a versão de cada semana, criando as que ainda não existem. O incremento é forçado porque mexer em um turno
     * não muda nenhuma coluna da escala.
     */
    public Map<Chave, Escala> registrarAlteracao(Set<Chave> chaves, Map<Chave, Escala> existentes) {
        String autor = Sessao.atual().nome();
        Map<Chave, Escala> alteradas = new TreeMap<>();
        for (Chave chave : chaves) {
            Escala escala = existentes.get(chave);
            if (escala == null) {
                escala = escalas.saveAndFlush(
                        new Escala(chave.setorId(), chave.semana(), EstadoEscala.RASCUNHO, autor, calendario.agora()));
            } else {
                escala.registrarAlteracao(autor, calendario.agora());
                escalas.flush();
                banco.lock(escala, LockModeType.PESSIMISTIC_FORCE_INCREMENT);
            }
            alteradas.put(chave, escala);
        }
        return alteradas;
    }

    String setorDaEscala(UUID escalaId, Map<Chave, Escala> escalasTocadas) {
        return escalasTocadas.values().stream()
                .filter(e -> e.getId().equals(escalaId))
                .map(Escala::getSetorId)
                .findFirst()
                .orElseThrow();
    }
}
