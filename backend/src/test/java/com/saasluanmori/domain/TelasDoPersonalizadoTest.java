package com.saasluanmori.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import org.junit.jupiter.api.Test;

/** O Personalizado tela por tela, como no teste antigo ({@code legacy/core/test/usuario.test.ts:87-110}). */
class TelasDoPersonalizadoTest {

    @Test
    void cadaFuncaoQueSePodeDarApareceUmaVezEOExtraPedeOAcessoATelaDele() {
        List<Permissao> todas = new ArrayList<>();
        for (TelasDoPersonalizado.Tela t : TelasDoPersonalizado.TELAS) {
            if (t.acesso() != null) {
                todas.add(t.acesso());
            }
            todas.addAll(t.extras());
        }
        assertThat(todas).containsExactlyInAnyOrderElementsOf(Permissoes.CONCEDIVEIS);
        assertThat(new HashSet<>(todas)).hasSize(todas.size());
        assertThat(TelasDoPersonalizado.TELAS).extracting(TelasDoPersonalizado.Tela::tela).containsExactly("Frente de caixa", "Caixa do dia",
                "Produtos e estoque", "Compras", "Clientes", "Financeiro", "Relatórios", "Dados e backup", "Regras da loja");
        assertThat(TelasDoPersonalizado.telaQueAFuncaoPede(Permissao.CLIENTES_CPF)).map(TelasDoPersonalizado.Tela::tela).contains("Clientes");
        assertThat(TelasDoPersonalizado.telaQueAFuncaoPede(Permissao.ESTORNO)).map(TelasDoPersonalizado.Tela::acesso).contains(Permissao.VENDER);
        assertThat(TelasDoPersonalizado.telaQueAFuncaoPede(Permissao.PRODUTOS_CADASTRAR)).isEmpty(); // Produtos e estoque: todos consultam
        assertThat(TelasDoPersonalizado.telaQueAFuncaoPede(Permissao.LOJA_CONFIGURAR)).isEmpty(); // regras: em várias telas
        assertThat(TelasDoPersonalizado.telaQueAFuncaoPede(Permissao.CLIENTES)).isEmpty(); // o acesso em si
    }

    @Test
    void semOAcessoOExtraSaiEAOrdemEADaLista() {
        assertThat(TelasDoPersonalizado.funcoesCoerentes(List.of(Permissao.CLIENTES_CPF, Permissao.RELATORIOS, Permissao.CAIXA_DESFAZER, Permissao.PRODUTOS_CADASTRAR)))
                .containsExactly(Permissao.PRODUTOS_CADASTRAR, Permissao.RELATORIOS);
        assertThat(TelasDoPersonalizado.funcoesCoerentes(List.of(Permissao.CLIENTES_CPF, Permissao.CLIENTES, Permissao.VENDER, Permissao.ESTORNO)))
                .containsExactly(Permissao.VENDER, Permissao.CLIENTES, Permissao.CLIENTES_CPF, Permissao.ESTORNO);
        // o que não se pode dar fica de fora
        assertThat(TelasDoPersonalizado.funcoesCoerentes(List.of(Permissao.BRINDE, Permissao.USUARIOS, Permissao.CAIXA))).containsExactly(Permissao.CAIXA);
    }
}
