package com.saasluanmori.domain;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * O Personalizado tela por tela ({@code TELAS_DO_PERSONALIZADO}, {@code legacy/core/src/permissoes.ts:85-123};
 * {@code docs/migracao/05-MATRIZ-PERMISSOES.md} §4): {@code acesso} abre a tela (é o que o menu pede) e os {@code extras}
 * são o que se faz dentro dela, que só valem com o acesso. Sem {@code acesso}, a tela é de todos (a consulta de Produtos
 * e estoque) ou a função vale em várias telas (as regras da loja). Cada função que se pode dar ao Personalizado está aqui
 * uma vez só.
 */
public final class TelasDoPersonalizado {

    /** Uma tela, com o acesso a ela ({@code null} = de todos) e os extras, na ordem da tela. */
    public record Tela(String tela, Permissao acesso, List<Permissao> extras) {

        public Tela {
            extras = List.copyOf(extras);
        }
    }

    public static final List<Tela> TELAS = List.of(
            new Tela("Frente de caixa", Permissao.VENDER, List.of(Permissao.DESCONTO_ACIMA_DO_LIMITE, Permissao.ESTORNO)),
            new Tela("Caixa do dia", Permissao.CAIXA, List.of(Permissao.CAIXA_RETIRADA, Permissao.CAIXA_DIFERENCA, Permissao.CAIXA_DESFAZER)),
            new Tela("Produtos e estoque", null, List.of(Permissao.PRODUTOS_CADASTRAR, Permissao.PRODUTOS_ALTERAR, Permissao.ESTOQUE_LANCAR)),
            new Tela("Compras", Permissao.COMPRAS, List.of()),
            new Tela("Clientes", Permissao.CLIENTES,
                    List.of(Permissao.CLIENTES_DESATIVAR, Permissao.CLIENTES_LIMITE, Permissao.CLIENTES_CPF, Permissao.CLIENTES_FIADO)),
            new Tela("Financeiro", Permissao.FINANCEIRO, List.of()),
            new Tela("Relatórios", Permissao.RELATORIOS, List.of()),
            new Tela("Dados e backup", Permissao.DADOS, List.of()),
            new Tela("Regras da loja", null, List.of(Permissao.LOJA_CONFIGURAR)));

    private TelasDoPersonalizado() {
    }

    /** {@code telaQueAFuncaoPede}: a tela cujo acesso o extra pede, ou vazio se a função não depende de tela nenhuma. */
    public static Optional<Tela> telaQueAFuncaoPede(Permissao p) {
        return TELAS.stream().filter(t -> t.acesso() != null && t.extras().contains(p)).findFirst();
    }

    /**
     * {@code funcoesCoerentes}: tira os extras que ficaram sem o acesso à tela deles (não valeriam), na ordem da lista
     * de permissões; o que não se pode dar a um Personalizado também fica de fora.
     */
    public static List<Permissao> funcoesCoerentes(List<Permissao> lista) {
        Set<Permissao> marcadas = new HashSet<>(lista);
        return Permissoes.CONCEDIVEIS.stream()
                .filter(marcadas::contains)
                .filter(p -> telaQueAFuncaoPede(p).map(t -> marcadas.contains(t.acesso())).orElse(true))
                .toList();
    }
}
