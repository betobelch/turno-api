package io.github.betobelch.turno.demo;

import io.github.betobelch.turno.auditoria.AcaoAuditada;
import io.github.betobelch.turno.auditoria.AuditoriaService;
import io.github.betobelch.turno.auditoria.Evento;
import io.github.betobelch.turno.auth.Usuario;
import io.github.betobelch.turno.cadastros.CadastroDtos.FuncionarioDto;
import io.github.betobelch.turno.cadastros.CadastroDtos.HabilidadeDto;
import io.github.betobelch.turno.cadastros.CadastroDtos.IndisponibilidadeDto;
import io.github.betobelch.turno.cadastros.CadastroDtos.ModeloTurnoDto;
import io.github.betobelch.turno.cadastros.CadastroDtos.NecessidadeDto;
import io.github.betobelch.turno.cadastros.CadastroDtos.PostoDto;
import io.github.betobelch.turno.cadastros.CadastroDtos.SetorDto;
import io.github.betobelch.turno.cadastros.CadastroDtos.UnidadeDto;
import io.github.betobelch.turno.cadastros.CorTurno;
import io.github.betobelch.turno.cadastros.Funcionario;
import io.github.betobelch.turno.cadastros.Habilidade;
import io.github.betobelch.turno.cadastros.Mapeador;
import io.github.betobelch.turno.cadastros.ModeloTurno;
import io.github.betobelch.turno.cadastros.Necessidade;
import io.github.betobelch.turno.cadastros.Posto;
import io.github.betobelch.turno.cadastros.RegrasService;
import io.github.betobelch.turno.cadastros.Setor;
import io.github.betobelch.turno.cadastros.TipoUnidade;
import io.github.betobelch.turno.cadastros.Unidade;
import io.github.betobelch.turno.cadastros.UnidadeRepository;
import io.github.betobelch.turno.comum.Calendario;
import io.github.betobelch.turno.comum.Entidade;
import io.github.betobelch.turno.comum.Propriedades;
import io.github.betobelch.turno.demo.EquipeDemo.Vaga;
import io.github.betobelch.turno.escala.Escala;
import io.github.betobelch.turno.escala.EstadoEscala;
import jakarta.persistence.EntityManager;
import java.math.BigDecimal;
import java.text.Normalizer;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Carrega a empresa fictícia de transporte quando o banco está vazio. São os mesmos dados da API simulada do
 * front-end, para as duas mostrarem as mesmas telas.
 */
@Component
@Profile("demo")
public class CargaDemo implements ApplicationRunner {

    static final String GESTORA = "Marina Teixeira";

    private static final Logger LOG = LoggerFactory.getLogger(CargaDemo.class);
    private static final String DOMINIO = "@turno.example";
    private static final Map<String, String> UNIDADES =
            new TreeMap<>(Map.of("norte", "Garagem Norte", "sul", "Garagem Sul"));

    private final UnidadeRepository unidades;
    private final RegrasService regras;
    private final AuditoriaService auditoria;
    private final Calendario calendario;
    private final Propriedades propriedades;
    private final PasswordEncoder senhas;
    private final EntityManager banco;

    CargaDemo(
            UnidadeRepository unidades,
            RegrasService regras,
            AuditoriaService auditoria,
            Calendario calendario,
            Propriedades propriedades,
            PasswordEncoder senhas,
            EntityManager banco) {
        this.unidades = unidades;
        this.regras = regras;
        this.auditoria = auditoria;
        this.calendario = calendario;
        this.propriedades = propriedades;
        this.senhas = senhas;
        this.banco = banco;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments argumentos) {
        if (unidades.count() > 0) {
            LOG.info("O banco já tem dados: a carga de demonstração não foi feita.");
            return;
        }
        LocalDate hoje = calendario.hoje();
        LocalDate semana = Calendario.segundaDaSemana(hoje);
        criarHabilidadesETurnos();
        UNIDADES.forEach(this::criarUnidade);
        EscalaDemo escala = new EscalaDemo(hoje, semana);
        List<String> nomes = new ArrayList<>(EquipeDemo.NOMES);
        for (String unidade : UNIDADES.keySet()) {
            contratar(unidade, "operacao", EquipeDemo.OPERACAO, nomes, escala);
            contratar(unidade, "manutencao", EquipeDemo.MANUTENCAO, nomes, escala);
        }
        escala.criarConflitos();
        banco.flush();
        criarEscalas(semana, escala);
        criarUsuarios();
        LOG.info("Dados de demonstração carregados: {} turnos.", escala.turnos().size());
    }

    private void criarHabilidadesETurnos() {
        Map.of(
                        "cnh-d", "Habilitação D",
                        "socorros", "Primeiros socorros",
                        "diesel", "Mecânica diesel",
                        "eletrica", "Elétrica veicular")
                .forEach((id, nome) -> {
                    Habilidade habilidade = new Habilidade(id);
                    Mapeador.copiar(new HabilidadeDto(id, nome), habilidade);
                    banco.persist(habilidade);
                });
        criarTurno("manha", "Manhã", "M", 6, 14, CorTurno.MOSTARDA);
        criarTurno("tarde", "Tarde", "T", 14, 22, CorTurno.TERRACOTA);
        criarTurno("noite", "Noite", "N", 22, 6, CorTurno.ARDOSIA);
        criarTurno("plantao", "Plantão 12h", "P", 7, 19, CorTurno.MUSGO);
    }

    private void criarTurno(String id, String nome, String codigo, int inicio, int fim, CorTurno cor) {
        ModeloTurno turno = new ModeloTurno(id);
        Mapeador.copiar(
                new ModeloTurnoDto(id, nome, codigo, LocalTime.of(inicio, 0), LocalTime.of(fim, 0), 60, cor), turno);
        banco.persist(turno);
    }

    private void criarUnidade(String id, String nome) {
        Unidade unidade = new Unidade(id);
        Mapeador.copiar(
                new UnidadeDto(id, nome, TipoUnidade.GARAGEM, "Ipê-Mirim", LocalTime.of(22, 0), LocalTime.of(5, 0)),
                unidade);
        banco.persist(unidade);
        banco.flush();
        regras.criarPadrao(id);
        criarSetor(id, "operacao", "Operação");
        criarSetor(id, "manutencao", "Manutenção");
        criarPosto(id, "operacao", "patio", "Pátio", List.of("cnh-d"));
        criarPosto(id, "operacao", "portaria", "Portaria", List.of());
        criarPosto(id, "manutencao", "oficina", "Oficina", List.of("diesel"));
        criarPosto(id, "manutencao", "lavagem", "Lavagem", List.of());
        criarNecessidades(id, EquipeDemo.OPERACAO);
        criarNecessidades(id, EquipeDemo.MANUTENCAO);
    }

    private void criarSetor(String unidadeId, String sufixo, String nome) {
        Setor setor = new Setor(unidadeId + "-" + sufixo);
        Mapeador.copiar(new SetorDto(setor.getId(), nome, unidadeId), setor);
        banco.persist(setor);
    }

    private void criarPosto(String unidadeId, String setor, String sufixo, String nome, List<String> exigidas) {
        Posto posto = new Posto(unidadeId + "-" + sufixo);
        Mapeador.copiar(new PostoDto(posto.getId(), nome, unidadeId + "-" + setor, exigidas), posto);
        banco.persist(posto);
    }

    /** Necessidades que batem com a equipe, agrupando os dias com a mesma quantidade. */
    private void criarNecessidades(String unidadeId, List<Vaga> vagas) {
        Map<String, Map<Integer, List<Integer>>> diasPorQuantidade = new TreeMap<>();
        for (int dia = 0; dia <= 6; dia++) {
            Map<String, Double> pessoas = new TreeMap<>();
            for (Vaga vaga : vagas) {
                double presenca = vaga.revezamento() ? 0.5 : vaga.folgas().contains(dia) ? 0 : 1;
                pessoas.merge(vaga.posto() + "|" + vaga.turno(), presenca, Double::sum);
            }
            for (Map.Entry<String, Double> entrada : pessoas.entrySet()) {
                diasPorQuantidade
                        .computeIfAbsent(entrada.getKey(), c -> new TreeMap<>())
                        .computeIfAbsent(entrada.getValue().intValue(), q -> new ArrayList<>())
                        .add(dia);
            }
        }
        diasPorQuantidade.forEach((chave, porQuantidade) -> porQuantidade.forEach((quantidade, dias) -> {
            if (quantidade > 0) {
                criarNecessidade(unidadeId, chave.split("\\|"), quantidade, dias);
            }
        }));
    }

    private void criarNecessidade(String unidadeId, String[] postoETurno, int quantidade, List<Integer> dias) {
        String posto = postoETurno[0];
        String turno = postoETurno[1];
        List<String> habilidades = switch (posto) {
            case "patio" -> List.of("cnh-d");
            case "oficina" -> List.of("diesel");
            default -> List.of();
        };
        String id = "n-%s-%s-%s-%d".formatted(unidadeId, posto, turno, quantidade);
        Necessidade necessidade = new Necessidade(id);
        Mapeador.copiar(
                new NecessidadeDto(id, unidadeId + "-" + posto, turno, dias, quantidade, habilidades), necessidade);
        banco.persist(necessidade);
    }

    private void contratar(String unidadeId, String setor, List<Vaga> vagas, List<String> nomes, EscalaDemo escala) {
        for (int i = 0; i < vagas.size(); i++) {
            Vaga vaga = vagas.get(i);
            String setorId = unidadeId + "-" + setor;
            String id = "%s-%02d".formatted(setorId, i + 1);
            String postoId = unidadeId + "-" + vaga.posto();
            boolean folgaNoDomingo = vaga.cargo().equals("Porteiro") && !vaga.revezamento();
            // Quem tem turnos marcados dentro de um período bloqueado: um dos conflitos de propósito.
            List<IndisponibilidadeDto> bloqueios = id.equals(EscalaDemo.INDISPONIVEL)
                    ? List.of(new IndisponibilidadeDto(
                            "i-1",
                            escala.rascunho().plusDays(5),
                            escala.rascunho().plusDays(18)))
                    : List.of();
            Funcionario pessoa = new Funcionario(id);
            Mapeador.copiar(
                    new FuncionarioDto(
                            id,
                            nomes.removeFirst(),
                            vaga.cargo(),
                            setorId,
                            postoId,
                            BigDecimal.valueOf(vaga.revezamento() ? 44 : 36),
                            vaga.habilidades(),
                            folgaNoDomingo ? List.of(0) : List.of(),
                            bloqueios),
                    pessoa);
            banco.persist(pessoa);
            escala.preencher(id, postoId, vaga);
        }
    }

    /** A semana passada fechada, a atual e a próxima publicadas, e a seguinte em rascunho. */
    private void criarEscalas(LocalDate semana, EscalaDemo escala) {
        Map<LocalDate, EstadoEscala> estados = new TreeMap<>(Map.of(
                semana.minusWeeks(1),
                EstadoEscala.FECHADA,
                semana,
                EstadoEscala.PUBLICADA,
                semana.plusWeeks(1),
                EstadoEscala.PUBLICADA,
                escala.rascunho(),
                EstadoEscala.RASCUNHO));
        for (String unidade : UNIDADES.keySet()) {
            for (String sufixo : List.of("-operacao", "-manutencao")) {
                String setorId = unidade + sufixo;
                estados.forEach((segunda, estado) -> {
                    Escala nova = new Escala(setorId, segunda, estado, GESTORA, calendario.agora());
                    banco.persist(nova);
                    banco.flush();
                    escala.turnosDe(nova).forEach(banco::persist);
                    if (estado != EstadoEscala.RASCUNHO && setorId.equals("norte-operacao")) {
                        registrar(nova);
                    }
                });
            }
        }
        banco.flush();
        escala.trocas(calendario.agora()).forEach(banco::persist);
    }

    private void registrar(Escala escala) {
        AcaoAuditada acao = escala.getEstado() == EstadoEscala.FECHADA
                ? AcaoAuditada.SEMANA_FECHADA
                : AcaoAuditada.SEMANA_PUBLICADA;
        auditoria.registrarComo(
                "marina",
                GESTORA,
                new Evento(acao, escala.getSetorId(), "Operação", "", escala.getSemana(), null, null));
    }

    private void criarUsuarios() {
        // O mesmo resumo para todos: são contas públicas, e 43 resumos BCrypt atrasariam a partida.
        String hash = senhas.encode(propriedades.demo().senha());
        List<Entidade> contas = new ArrayList<>(List.of(
                Usuario.admin("admin", "Otávio Lemos", "admin" + DOMINIO, hash),
                Usuario.gestor("marina", GESTORA, "gestora.norte" + DOMINIO, hash, Set.of("norte-operacao")),
                Usuario.gestor(
                        "helena",
                        "Helena Prates",
                        "gestora.sul" + DOMINIO,
                        hash,
                        Set.of("sul-operacao", "sul-manutencao"))));
        banco.createQuery("select f from Funcionario f", Funcionario.class)
                .getResultList()
                .forEach(f -> contas.add(Usuario.funcionario(f.getId(), f.getNome(), emailDe(f.getNome()), hash)));
        contas.forEach(banco::persist);
    }

    private static String emailDe(String nome) {
        String semAcento = Normalizer.normalize(nome, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        return semAcento.toLowerCase(Locale.ROOT).replace(' ', '.') + DOMINIO;
    }
}
