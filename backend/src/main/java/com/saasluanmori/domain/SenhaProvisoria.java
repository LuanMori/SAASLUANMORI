package com.saasluanmori.domain;

import java.security.SecureRandom;

/**
 * A senha provisória sorteada ({@code sortearSenhaProvisoria}, {@code legacy/web/src/painel/TelaUsuarios.tsx:59-66}):
 * 10 letras e números de {@code abcdefghjkmnpqrstuvwxyz23456789} (sem 0/o e 1/l/i: fácil de ditar), cada um escolhido
 * pelo resto da divisão de um número de 32 bits sorteado por 31, como o {@code crypto.getRandomValues} da tela antiga.
 * Sorteada no servidor (decisão T15 de {@code docs/migracao/06-RISCOS-E-DECISOES.md}).
 */
public final class SenhaProvisoria {

    public static final String LETRAS = "abcdefghjkmnpqrstuvwxyz23456789";

    public static final int TAMANHO = 10;

    private static final SecureRandom SORTEIO = new SecureRandom();

    private SenhaProvisoria() {
    }

    public static String sortear() {
        StringBuilder senha = new StringBuilder(TAMANHO);
        for (int i = 0; i < TAMANHO; i++) {
            senha.append(LETRAS.charAt((int) (Integer.toUnsignedLong(SORTEIO.nextInt()) % LETRAS.length())));
        }
        return senha.toString();
    }
}
