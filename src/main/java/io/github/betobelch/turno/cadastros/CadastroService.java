package io.github.betobelch.turno.cadastros;

import io.github.betobelch.turno.auditoria.AcaoAuditada;
import io.github.betobelch.turno.auditoria.AuditoriaService;
import io.github.betobelch.turno.auditoria.Evento;
import io.github.betobelch.turno.auth.Sessao;
import io.github.betobelch.turno.cadastros.CadastroDtos.Filtro;
import io.github.betobelch.turno.comum.CodigoErro;
import io.github.betobelch.turno.comum.Entidade;
import io.github.betobelch.turno.comum.ErroApi;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Expression;
import java.text.Normalizer;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.transaction.annotation.Transactional;

/**
 * Listar, criar, alterar e excluir, iguais em todos os cadastros. Cada um diz só o que tem de próprio.
 *
 * <p>As chaves estrangeiras do banco são a última palavra: referência que não existe vira 422, e excluir algo em uso
 * vira 409.
 */
public abstract class CadastroService<E extends Entidade, D> {

    private static final String COM_ACENTO = "áàâãäéèêëíìîïóòôõöúùûüçñ";
    private static final String SEM_ACENTO = "aaaaaeeeeiiiiooooouuuucn";

    private final CadastroRepository<E> repositorio;
    private final AuditoriaService auditoria;
    /** Nome do campo no contrato para o atributo da entidade. */
    private final Map<String, String> ordenaveis;

    protected CadastroService(
            CadastroRepository<E> repositorio, AuditoriaService auditoria, Map<String, String> ordenaveis) {
        this.repositorio = repositorio;
        this.auditoria = auditoria;
        this.ordenaveis = ordenaveis;
    }

    protected abstract E nova(String id);

    protected abstract D paraDto(E entidade);

    protected abstract void copiar(D dto, E entidade);

    /** Como o cadastro aparece no histórico. */
    protected abstract String rotulo(D dto);

    protected abstract Specification<E> filtrar(Filtro filtro, Sessao sessao);

    /** Setor a que o cadastro pertence, para o histórico do gestor. */
    protected String setorDe(D dto) {
        return null;
    }

    /** Conferências que o banco não faz. */
    protected void validar(D novo, E atual) {}

    protected void depoisDeCriar(E entidade) {}

    @Transactional(readOnly = true)
    public Page<D> listar(Filtro filtro, Pageable pagina) {
        List<Sort.Order> ordens = pagina.getSort().stream().map(this::traduzir).toList();
        // O id no fim torna a ordem estável entre páginas.
        Sort ordem = Sort.by(ordens).and(Sort.by("id"));
        Pageable traduzida = PageRequest.of(pagina.getPageNumber(), pagina.getPageSize(), ordem);
        return repositorio.findAll(filtrar(filtro, Sessao.atual()), traduzida).map(this::paraDto);
    }

    @Transactional(readOnly = true)
    public D obter(String id) {
        Specification<E> esta = (r, q, cb) -> cb.equal(r.get("id"), id);
        Filtro semFiltro = new Filtro(null, null, null, null, null);
        return repositorio
                .findOne(esta.and(filtrar(semFiltro, Sessao.atual())))
                .map(this::paraDto)
                .orElseThrow(() -> new ErroApi(CodigoErro.NAO_ENCONTRADO));
    }

    @Transactional
    public D criar(D dto) {
        validar(dto, null);
        E entidade = nova(UUID.randomUUID().toString());
        D gravado = gravar(dto, entidade);
        depoisDeCriar(entidade);
        registrar(AcaoAuditada.CADASTRO_CRIADO, gravado, null, gravado);
        return gravado;
    }

    @Transactional
    public D alterar(String id, D dto) {
        E entidade = buscar(id);
        D antes = paraDto(entidade);
        validar(dto, entidade);
        D gravado = gravar(dto, entidade);
        registrar(AcaoAuditada.CADASTRO_ALTERADO, gravado, antes, gravado);
        return gravado;
    }

    @Transactional
    public void excluir(String id) {
        E entidade = buscar(id);
        D antes = paraDto(entidade);
        String rotulo = rotulo(antes);
        try {
            repositorio.delete(entidade);
            repositorio.flush();
        } catch (DataIntegrityViolationException erro) {
            throw new ErroApi(CodigoErro.EM_USO, "\"%s\" está em uso e não pode ser excluído.".formatted(rotulo));
        }
        auditoria.registrar(new Evento(AcaoAuditada.CADASTRO_EXCLUIDO, setorDe(antes), rotulo, "", null, antes, null));
    }

    private E buscar(String id) {
        return repositorio.findById(id).orElseThrow(() -> new ErroApi(CodigoErro.NAO_ENCONTRADO));
    }

    private D gravar(D dto, E entidade) {
        copiar(dto, entidade);
        try {
            return paraDto(repositorio.saveAndFlush(entidade));
        } catch (DataIntegrityViolationException erro) {
            throw new ErroApi(CodigoErro.INVALIDO, "O cadastro aponta para um registro que não existe.");
        }
    }

    private void registrar(AcaoAuditada acao, D dto, D antes, D depois) {
        auditoria.registrar(new Evento(acao, setorDe(dto), rotulo(dto), "", null, antes, depois));
    }

    private Sort.Order traduzir(Sort.Order ordem) {
        String atributo = ordenaveis.get(ordem.getProperty());
        if (atributo == null) {
            throw ErroApi.campo(
                    "sort",
                    "não é possível ordenar por \"%s\"; use: %s"
                            .formatted(
                                    ordem.getProperty(),
                                    String.join(
                                            ", ",
                                            ordenaveis.keySet().stream()
                                                    .sorted()
                                                    .toList())));
        }
        return ordem.withProperty(atributo);
    }

    /** Busca por texto sem diferenciar maiúsculas nem acentos. */
    protected static <T> Specification<T> contem(String termo, String... atributos) {
        if (termo == null || termo.isBlank()) {
            return Specification.unrestricted();
        }
        String normal = Normalizer.normalize(termo.strip(), Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT)
                .replaceAll("([%_!])", "!$1");
        return (r, q, cb) -> {
            Expression<String> texto = cb.literal("");
            for (String atributo : atributos) {
                texto = cb.concat(cb.concat(texto, r.get(atributo)), " ");
            }
            return cb.like(semAcento(cb, texto), "%" + normal + "%", '!');
        };
    }

    private static Expression<String> semAcento(CriteriaBuilder cb, Expression<String> texto) {
        return cb.function("translate", String.class, cb.lower(texto), cb.literal(COM_ACENTO), cb.literal(SEM_ACENTO));
    }

    protected static <T> Specification<T> igual(String atributo, String valor) {
        return valor == null || valor.isBlank()
                ? Specification.unrestricted()
                : (r, q, cb) -> cb.equal(r.get(atributo), valor);
    }
}
