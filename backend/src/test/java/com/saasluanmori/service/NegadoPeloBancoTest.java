package com.saasluanmori.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.SQLException;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.InvalidDataAccessResourceUsageException;

/**
 * Quando o banco nega uma gravação (a trava de usuários, o RLS ou um GRANT), a pessoa recebe a mensagem do servidor
 * antigo ({@code legacy/api/src/http/filtro-erros.ts:47-51}); os outros erros continuam sendo erros.
 */
class NegadoPeloBancoTest {

    @Test
    void reconheceANegacaoPeloCodigoOuPelaMensagem() {
        assertThat(NegadoPeloBanco.negou(new InvalidDataAccessResourceUsageException("x", new SQLException("ERROR: algo", "42501")))).isTrue();
        assertThat(NegadoPeloBanco.negou(new RuntimeException("permission denied for table usuarios"))).isTrue();
        assertThat(NegadoPeloBanco.negou(new RuntimeException("falhou", new SQLException("ERROR: usuarios: só um Dono mexe em outro Dono")))).isTrue();
        assertThat(NegadoPeloBanco.negou(new RuntimeException("new row violates row-level security policy", new SQLException("x", "42501")))).isTrue();
        assertThat(NegadoPeloBanco.MENSAGEM).isEqualTo("Você não tem permissão para fazer isso.");
    }

    @Test
    void osOutrosErrosNaoSaoNegacao() {
        assertThat(NegadoPeloBanco.negou(new DataIntegrityViolationException("duplicate key", new SQLException("duplicate key value", "23505")))).isFalse();
        assertThat(NegadoPeloBanco.negou(new IllegalStateException("outra coisa"))).isFalse();
        assertThat(NegadoPeloBanco.negou(null)).isFalse();
    }
}
