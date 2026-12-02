package com.saasluanmori.domain;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.util.Locale;

/** Conversão de valores que a pessoa digita, sem passar por ponto flutuante. */
public final class MedidasProduto {
    public static final Locale PT_BR = Locale.forLanguageTag("pt-BR");

    private MedidasProduto() {
    }

    public static Integer centavos(String valor) {
        String s = TextoJs.trocarEspacos(valor.replaceAll("(?i)R\\$", ""), "");
        if (s.contains(",") || s.matches("[0-9]{1,3}(\\.[0-9]{3})+")) {
            if (!s.matches("(?:[0-9]+|[0-9]{1,3}(?:\\.[0-9]{3})+)(?:,[0-9]{0,2})?")) return null;
            s = s.replace(".", "").replace(',', '.');
        }
        if (!s.matches("[0-9]+(?:\\.[0-9]{0,2})?")) return null;
        return inteiro(s, 2);
    }

    public static Integer quantidade(String valor, String unidade) {
        String s = TextoJs.trim(valor).replaceFirst("(?i)" + TextoJs.ESPACO + "*(?:un|kg)$", "").replace(',', '.');
        boolean kg = "kg".equals(unidade);
        if (!s.matches(kg ? "[0-9]+(?:\\.[0-9]{1,3})?" : "[0-9]+")) return null;
        return inteiro(s, kg ? 3 : 0);
    }

    private static Integer inteiro(String s, int casas) {
        try {
            return new BigDecimal(s).movePointRight(casas).intValueExact();
        } catch (ArithmeticException e) {
            return null;
        }
    }

    public static String numero(long quantidade, String unidade) {
        return "kg".equals(unidade) ? BigDecimal.valueOf(quantidade, 3).stripTrailingZeros().toPlainString().replace('.', ',')
                : Long.toString(quantidade);
    }

    public static String formatar(long quantidade, String unidade) {
        return numero(quantidade, unidade) + " " + unidade;
    }

    public static String dinheiro(long centavos) {
        return NumberFormat.getCurrencyInstance(PT_BR).format(BigDecimal.valueOf(centavos, 2));
    }
}
