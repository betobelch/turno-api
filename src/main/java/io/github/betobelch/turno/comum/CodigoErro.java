package io.github.betobelch.turno.comum;

import com.fasterxml.jackson.annotation.JsonValue;
import org.springframework.http.HttpStatus;

/** Motivos de recusa do contrato. O código é estável; a mensagem pode mudar. */
public enum CodigoErro {
    NAO_AUTENTICADO("unauthorized", HttpStatus.UNAUTHORIZED, "Entre de novo para continuar."),
    CREDENCIAIS_INVALIDAS("bad_credentials", HttpStatus.UNAUTHORIZED, "E-mail ou senha incorretos."),
    PROIBIDO("forbidden", HttpStatus.FORBIDDEN, "Seu perfil não permite esta ação."),
    NAO_ENCONTRADO("not_found", HttpStatus.NOT_FOUND, "Registro não encontrado."),
    INVALIDO("invalid", HttpStatus.UNPROCESSABLE_CONTENT, "Há dados inválidos."),
    EM_USO("in_use", HttpStatus.CONFLICT, "O cadastro está em uso."),
    SEMANA_FECHADA("week_closed", HttpStatus.CONFLICT, "A semana está fechada e não pode ser alterada."),
    SEMANA_NAO_E_RASCUNHO("week_not_draft", HttpStatus.CONFLICT, "A semana já foi publicada."),
    SEMANA_NAO_PUBLICADA("week_not_published", HttpStatus.CONFLICT, "A semana não está publicada."),
    CONFLITO_DE_VERSAO("version_conflict", HttpStatus.CONFLICT, "Outra pessoa alterou esta escala."),
    TEM_BLOQUEIOS("has_blocks", HttpStatus.UNPROCESSABLE_CONTENT, "Há regras que bloqueiam esta operação."),
    TROCA_JA_ABERTA("swap_open", HttpStatus.CONFLICT, "Já existe um pedido aberto para este turno."),
    TROCA_NO_PASSADO("swap_past", HttpStatus.UNPROCESSABLE_CONTENT, "Só dá para trocar turnos a partir de amanhã."),
    TROCA_DESATUALIZADA("swap_stale", HttpStatus.CONFLICT, "A escala mudou depois do pedido."),
    TROCA_EM_OUTRO_ESTADO("swap_transition", HttpStatus.CONFLICT, "O pedido já não aceita esta ação.");

    private final String codigo;
    private final HttpStatus status;
    private final String mensagem;

    CodigoErro(String codigo, HttpStatus status, String mensagem) {
        this.codigo = codigo;
        this.status = status;
        this.mensagem = mensagem;
    }

    @JsonValue
    public String codigo() {
        return codigo;
    }

    public HttpStatus status() {
        return status;
    }

    public String mensagem() {
        return mensagem;
    }
}
