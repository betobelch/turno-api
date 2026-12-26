package io.github.betobelch.turno.painel.dominio;

import java.util.List;
import java.util.stream.Collectors;

/**
 * CSV com ponto e vírgula e marca de UTF-8, que o Excel em português abre direto. Textos que começam com = + - @
 * ganham um apóstrofo para não virarem fórmula.
 */
public final class Csv {

    private static final String MARCA_UTF8 = "\uFEFF";

    private Csv() {}

    public static String gerar(List<List<Object>> linhas) {
        return linhas.stream()
                .map(linha -> linha.stream().map(Csv::celula).collect(Collectors.joining(";")))
                .collect(Collectors.joining("\r\n", MARCA_UTF8, "\r\n"));
    }

    private static String celula(Object valor) {
        if (valor instanceof Number numero) {
            return numero.toString().replace('.', ',');
        }
        String texto = String.valueOf(valor);
        String seguro = !texto.isEmpty() && "=+-@\t\r".indexOf(texto.charAt(0)) >= 0 ? "'" + texto : texto;
        boolean precisaAspas = seguro.chars().anyMatch(c -> ";\"\n\r".indexOf(c) >= 0);
        return precisaAspas ? '"' + seguro.replace("\"", "\"\"") + '"' : seguro;
    }
}
