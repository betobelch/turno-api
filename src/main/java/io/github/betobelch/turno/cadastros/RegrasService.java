package io.github.betobelch.turno.cadastros;

import io.github.betobelch.turno.auditoria.AcaoAuditada;
import io.github.betobelch.turno.auditoria.AuditoriaService;
import io.github.betobelch.turno.auditoria.Evento;
import io.github.betobelch.turno.cadastros.CadastroDtos.RegraDto;
import io.github.betobelch.turno.comum.CodigoErro;
import io.github.betobelch.turno.comum.ErroApi;
import io.github.betobelch.turno.regras.dominio.ConfiguracaoRegra;
import io.github.betobelch.turno.regras.dominio.Gravidade;
import io.github.betobelch.turno.regras.dominio.RegraId;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** As regras de cada unidade. O cálculo fica no motor. */
@Service
public class RegrasService {

    /** Valores de exemplo. Cada empresa precisa validar os seus com o RH ou o jurídico. */
    private static final List<ConfiguracaoRegra> PADRAO = List.of(
            new ConfiguracaoRegra(RegraId.DESCANSO_MINIMO, true, Gravidade.BLOQUEIA, 11.0),
            new ConfiguracaoRegra(RegraId.FOLGA_SEMANAL, true, Gravidade.BLOQUEIA, 24.0),
            new ConfiguracaoRegra(RegraId.HORAS_POR_SEMANA, true, Gravidade.ALERTA, 44.0),
            new ConfiguracaoRegra(RegraId.DIAS_SEGUIDOS, true, Gravidade.BLOQUEIA, 6.0),
            new ConfiguracaoRegra(RegraId.HABILIDADE_OBRIGATORIA, true, Gravidade.BLOQUEIA, null),
            new ConfiguracaoRegra(RegraId.INDISPONIBILIDADE, true, Gravidade.BLOQUEIA, null));

    /** A escala é lida com 35 dias de margem, então uma sequência maior que isto não seria vista inteira. */
    private static final int MAX_DIAS = 30;

    private static final int HORAS_NA_SEMANA = 168;

    private final RegraUnidadeRepository regras;
    private final UnidadeRepository unidades;
    private final AuditoriaService auditoria;

    RegrasService(RegraUnidadeRepository regras, UnidadeRepository unidades, AuditoriaService auditoria) {
        this.regras = regras;
        this.unidades = unidades;
        this.auditoria = auditoria;
    }

    @Transactional
    public void criarPadrao(String unidadeId) {
        regras.saveAll(PADRAO.stream().map(c -> new RegraUnidade(unidadeId, c)).toList());
    }

    @Transactional
    public List<RegraDto> substituir(String unidadeId, List<RegraDto> novas) {
        Unidade unidade = unidades.findById(unidadeId).orElseThrow(() -> new ErroApi(CodigoErro.NAO_ENCONTRADO));
        validar(novas);
        List<RegraUnidade> atuais = regras.daUnidade(unidadeId);
        List<RegraDto> antes = atuais.stream().map(Mapeador::dto).toList();
        regras.deleteAll(atuais);
        regras.flush();
        List<RegraUnidade> gravadas = regras.saveAllAndFlush(novas.stream()
                .map(d -> new RegraUnidade(
                        unidadeId, new ConfiguracaoRegra(d.rule(), d.enabled(), d.severity(), d.value())))
                .toList());
        List<RegraDto> depois = gravadas.stream().map(Mapeador::dto).toList();
        auditoria.registrar(
                new Evento(AcaoAuditada.REGRAS_ALTERADAS, null, unidade.getNome(), "", null, antes, depois));
        return depois;
    }

    private static void validar(List<RegraDto> novas) {
        Set<RegraId> vistas = new HashSet<>();
        for (int i = 0; i < novas.size(); i++) {
            RegraDto regra = novas.get(i);
            if (!regra.rule().configuravel() || !vistas.add(regra.rule())) {
                throw ErroApi.campo("[" + i + "].rule", "regra repetida ou que não pode ser configurada");
            }
            if (!valorCabe(regra)) {
                throw ErroApi.campo("[" + i + "].value", "valor fora do que a regra aceita");
            }
        }
    }

    private static boolean valorCabe(RegraDto regra) {
        Double valor = regra.value();
        return switch (regra.rule().unidade()) {
            case HORAS -> valor != null && valor > 0 && valor <= HORAS_NA_SEMANA;
            case DIAS -> valor != null && valor >= 1 && valor <= MAX_DIAS && valor == Math.rint(valor);
            case NENHUMA -> valor == null;
        };
    }
}
