package com.saasluanmori.domain;

import java.util.List;

/**
 * O resultado de uma conferência ({@code Resultado<T>}, {@code legacy/core/src/resultado.ts}): o valor conferido ou os
 * erros de cada campo, na ordem em que as regras os encontraram.
 */
public record Resultado<T>(T valor, List<ErroCampo> erros) {

    public Resultado {
        erros = List.copyOf(erros);
    }

    public static <T> Resultado<T> ok(T valor) {
        return new Resultado<>(valor, List.of());
    }

    public static <T> Resultado<T> falhou(List<ErroCampo> erros) {
        return new Resultado<>(null, erros);
    }

    public boolean ok() {
        return erros.isEmpty();
    }
}
