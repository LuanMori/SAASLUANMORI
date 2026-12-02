package com.saasluanmori.domain;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * O que a coluna "O quê" do Histórico mostra ({@code descreverAuditoria}, {@code legacy/web/src/painel/TelaUsuarios.tsx:285-293},
 * e {@code resumirAuditoria}, {@code legacy/core/src/auditoria.ts:184-471}; {@code docs/migracao/03-REGRAS-DE-NEGOCIO.md}
 * §17): o texto da ação, o nome de hoje do alvo e o resumo dos detalhes, com as partes separadas por " • " e, no fim,
 * quem autorizou. Os detalhes não têm dado pessoal: os nomes são buscados na hora de mostrar. Cada módulo acrescenta o
 * resumo das ações dele quando é reconstruído; ação sem texto conhecido aparece com a própria chave, como no antigo.
 */
public final class DescricaoDoHistorico {

    /** {@code NOME_CAMPO_FORNECEDOR} ({@code auditoria.ts:161}). */
    private static final Map<String, String> NOME_CAMPO_FORNECEDOR = Map.of(
            "nome", "nome", "documento", "documento", "telefone", "telefone", "contato", "contato", "observacao", "observação");

    private DescricaoDoHistorico() {
    }

    /** {@code ACOES_AUDITORIA[acao] ?? acao}. */
    public static String texto(String acao) {
        return AcaoAuditoria.daChave(acao).map(AcaoAuditoria::texto).orElse(acao);
    }

    /**
     * "Usuário criado: Joana (Vendedor)": o texto, o nome do alvo (se houver) e o resumo (se houver)
     * ({@code descreverAuditoria}).
     */
    public static String descrever(String texto, String nomeDoAlvo, String resumo) {
        String alvo = nomeDoAlvo != null && !nomeDoAlvo.isEmpty() ? ": " + nomeDoAlvo : "";
        return texto + alvo + (resumo.isEmpty() ? "" : " (" + resumo + ")");
    }

    /**
     * {@code resumirAuditoria}: o resumo dos detalhes ("papel: Vendedor → Personalizado • funções do Personalizado: 3").
     * {@code nomeDoUsuario} acha o nome de quem autorizou pelo id ({@code null} = não achou: não aparece). Vazio = sem
     * resumo.
     */
    public static String resumo(String acao, Map<String, Object> detalhes, Function<String, String> nomeDoUsuario) {
        Map<String, Object> d = detalhes == null ? Map.of() : detalhes;
        String autorizou = d.get("autorizadoPor") instanceof String id ? nomeDoUsuario.apply(id) : null;
        List<String> partes = new ArrayList<>();
        switch (acao) {
            case "usuario.criado" -> {
                int n = d.get("permissoes") instanceof List<?> l ? l.size() : 0;
                partes.add(papel(d.get("papel")));
                partes.add("personalizado".equals(d.get("papel")) && n > 0 ? n + " " + (n == 1 ? "função" : "funções") : null);
            }
            case "usuario.alterado" -> {
                String antes = papel(d.get("papelAntes"));
                String depois = papel(d.get("papelDepois"));
                if (antes != null && depois != null) {
                    partes.add("papel: " + antes + " → " + depois);
                }
                if (d.get("campos") instanceof List<?> campos && campos.contains("permissoes")) {
                    partes.add(d.get("permissoes") instanceof List<?> l ? "funções do Personalizado: " + l.size() : "funções do Personalizado");
                }
            }
            case "produto.criado" -> {
                if (d.get("codigoInterno") instanceof String codigo) partes.add("código " + codigo);
            }
            case "produto.excluido" -> {
                if (d.get("nome") instanceof String nome) partes.add(nome);
                if (d.get("codigo") instanceof String codigo) partes.add("código " + codigo);
            }
            case "produto.alterado" -> partes.add(lista(d.get("campos"),
                    Map.of("codigoBarras", "código de barras", "precoCentavos", "preço", "pesoGramas", "peso", "fornecedorId", "fornecedor")));
            case "produto.preco_alterado" -> {
                if (d.get("de") instanceof Number de && d.get("para") instanceof Number para)
                    partes.add(MedidasProduto.dinheiro(de.longValue()) + " → " + MedidasProduto.dinheiro(para.longValue()));
            }
            case "loja.regras_alteradas" -> partes.add(lista(d.get("secoes"), Map.of("produtos", "unidades de venda", "estoque", "motivos de ajuste")));
            case "estoque.entrada", "estoque.ajuste" -> {
                if (d.get("quantidade") instanceof Number q) partes.add((q.longValue() > 0 ? "+" : "") + medida(q, d));
                if (d.get("motivo") instanceof String motivo) partes.add(motivo);
                if (d.get("observacao") instanceof String observacao) partes.add(observacao);
            }
            case "estoque.minimo" -> partes.add(d.get("minimo") instanceof Number q ? "mínimo " + medida(q, d) : "sem aviso de estoque baixo");
            case "sessao.saiu" -> partes.add("inatividade".equals(d.get("motivo")) ? "por falta de uso" : null);
            case "usuario.foto_alterada" -> partes.add(Boolean.TRUE.equals(d.get("tirou")) ? "tirou a foto" : null);
            case "fornecedor.alterado" -> partes.add(lista(d.get("campos"), NOME_CAMPO_FORNECEDOR));
            default -> {
                // as outras ações não têm resumo (ou ainda não foram reconstruídas)
            }
        }
        if (autorizou != null && !autorizou.isEmpty()) {
            partes.add("autorizado por " + autorizou);
        }
        return String.join(" • ", partes.stream().filter(p -> p != null && !p.isEmpty()).toList());
    }

    private static String medida(Number q, Map<String, Object> d) {
        return MedidasProduto.formatar(q.longValue(), "kg".equals(d.get("unidade")) ? "kg" : "un");
    }

    /** {@code papel(p)}: o nome do papel de loja, ou {@code null}. */
    private static String papel(Object valor) {
        return valor instanceof String s ? Papel.deValor(s).filter(Papel::ehDeLoja).map(Papel::rotulo).orElse(null) : null;
    }

    /** {@code lista(v, nomes)}: os textos da lista com o nome de cada um, separados por vírgula; vazia = {@code null}. */
    private static String lista(Object valor, Map<String, String> nomes) {
        if (!(valor instanceof List<?> l)) {
            return null;
        }
        String texto = String.join(", ", l.stream().filter(String.class::isInstance).map(x -> nomes.getOrDefault((String) x, (String) x)).toList());
        return texto.isEmpty() ? null : texto;
    }
}
