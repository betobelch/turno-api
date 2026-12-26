package io.github.betobelch.turno.auditoria;

import java.time.LocalDate;

/**
 * O que aconteceu, para o histórico.
 *
 * @param assunto nomes no momento da ação, para o registro sobreviver a exclusões
 * @param antes valores antigos, gravados em JSON; nulo em criações
 * @param depois valores novos, gravados em JSON; nulo em exclusões
 */
public record Evento(
        AcaoAuditada acao,
        String setorId,
        String assunto,
        String detalhe,
        LocalDate data,
        Object antes,
        Object depois) {}
