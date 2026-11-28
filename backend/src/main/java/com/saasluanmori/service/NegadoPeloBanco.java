package com.saasluanmori.service;

import java.sql.SQLException;
import java.util.regex.Pattern;

/**
 * A segunda barreira, no próprio banco, negou a gravação: a trava de usuários ({@code usuarios_trava_api}), o RLS ou
 * um GRANT. A aplicação deixou passar algo que não devia; a pessoa recebe a mensagem do servidor antigo
 * ({@code legacy/api/src/http/filtro-erros.ts:47-51,83-86}; {@code docs/migracao/03-REGRAS-DE-NEGOCIO.md} §3.4).
 */
public final class NegadoPeloBanco {

    /** 403 "Você não tem permissão para fazer isso.". */
    public static final String MENSAGEM = "Você não tem permissão para fazer isso.";

    /** {@code /42501|permission denied|usuarios: /} do antigo. */
    private static final Pattern NEGOU = Pattern.compile("42501|permission denied|usuarios: ");

    /** Até onde seguir as causas (uma corrente de causas não tem por que ser maior). */
    private static final int PROFUNDIDADE = 20;

    private NegadoPeloBanco() {
    }

    /** O erro (ou uma das causas dele) é a negação do banco? */
    public static boolean negou(Throwable erro) {
        Throwable t = erro;
        for (int i = 0; t != null && i < PROFUNDIDADE; i++, t = t.getCause()) {
            if (t instanceof SQLException s && "42501".equals(s.getSQLState())) {
                return true;
            }
            if (t.getMessage() != null && NEGOU.matcher(t.getMessage()).find()) {
                return true;
            }
        }
        return false;
    }
}
