package io.github.betobelch.turno.comum;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Recusa prevista no contrato. Vira um ProblemDetail em {@link TratadorDeErros}. */
public class ErroApi extends RuntimeException {

    /** Um campo recusado, com o nome que ele tem no JSON. */
    public record Campo(String field, String message) {}

    private final CodigoErro codigo;
    private final transient Map<String, Object> extras = new LinkedHashMap<>();

    public ErroApi(CodigoErro codigo) {
        this(codigo, codigo.mensagem());
    }

    public ErroApi(CodigoErro codigo, String detalhe) {
        super(detalhe);
        this.codigo = codigo;
    }

    public static ErroApi campo(String campo, String mensagem) {
        return new ErroApi(CodigoErro.INVALIDO).com("errors", List.of(new Campo(campo, mensagem)));
    }

    public ErroApi com(String nome, Object valor) {
        extras.put(nome, valor);
        return this;
    }

    public CodigoErro codigo() {
        return codigo;
    }

    public Map<String, Object> extras() {
        return extras;
    }
}
