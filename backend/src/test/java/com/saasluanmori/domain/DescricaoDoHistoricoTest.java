package com.saasluanmori.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import org.junit.jupiter.api.Test;

/**
 * A coluna "O quê" do Histórico: o texto da ação, o nome do alvo e o resumo, como {@code descreverAuditoria} e
 * {@code resumirAuditoria} ({@code legacy/web/src/painel/TelaUsuarios.tsx:285-293}; {@code legacy/core/src/auditoria.ts:184-471};
 * {@code legacy/core/test/auditoria.test.ts}).
 */
class DescricaoDoHistoricoTest {

    private static final Function<String, String> NINGUEM = id -> null;

    @Test
    void oTextoDeCadaAcaoEAChaveQuandoNaoHaTexto() {
        assertThat(DescricaoDoHistorico.texto("usuario.criado")).isEqualTo("Usuário criado");
        assertThat(DescricaoDoHistorico.texto("usuario.senha_redefinida")).isEqualTo("Senha redefinida pelo Dono ou Administrador");
        assertThat(DescricaoDoHistorico.texto("usuario.dados_excluidos")).isEqualTo("Dados do usuário excluídos (LGPD)");
        assertThat(DescricaoDoHistorico.texto("sessao.bloqueado")).isEqualTo("Bloqueado por senhas erradas");
        assertThat(DescricaoDoHistorico.texto("fornecedor.reativado")).isEqualTo("Fornecedor reativado");
        assertThat(DescricaoDoHistorico.texto("acao.que.nao.existe")).isEqualTo("acao.que.nao.existe");
    }

    @Test
    void textoNomeDoAlvoEResumo() {
        assertThat(DescricaoDoHistorico.descrever("Usuário criado", "Joana", "Vendedor")).isEqualTo("Usuário criado: Joana (Vendedor)");
        assertThat(DescricaoDoHistorico.descrever("Entrou no sistema", null, "")).isEqualTo("Entrou no sistema");
        assertThat(DescricaoDoHistorico.descrever("Usuário desativado", "", "")).isEqualTo("Usuário desativado");
        assertThat(DescricaoDoHistorico.descrever("Saiu do sistema", null, "por falta de uso")).isEqualTo("Saiu do sistema (por falta de uso)");
    }

    @Test
    void usuarioCriadoComOPapelEAsFuncoesDoPersonalizado() {
        assertThat(DescricaoDoHistorico.resumo("usuario.criado", Map.of("papel", "vendedor"), NINGUEM)).isEqualTo("Vendedor");
        assertThat(DescricaoDoHistorico.resumo("usuario.criado", Map.of("papel", "personalizado", "permissoes", List.of("vender")), NINGUEM))
                .isEqualTo("Personalizado • 1 função");
        assertThat(DescricaoDoHistorico.resumo("usuario.criado", Map.of("papel", "personalizado", "permissoes", List.of("vender", "caixa")), NINGUEM))
                .isEqualTo("Personalizado • 2 funções");
        assertThat(DescricaoDoHistorico.resumo("usuario.criado", Map.of("papel", "super_admin"), NINGUEM)).isEmpty();
    }

    @Test
    void usuarioAlteradoComOPapelDeAntesEDeDepoisEAsFuncoes() {
        assertThat(DescricaoDoHistorico.resumo("usuario.alterado",
                Map.of("campos", List.of("papel", "permissoes"), "papelAntes", "personalizado", "papelDepois", "vendedor", "permissoes", List.of()), NINGUEM))
                .isEqualTo("papel: Personalizado → Vendedor • funções do Personalizado: 0");
        assertThat(DescricaoDoHistorico.resumo("usuario.alterado", Map.of("campos", List.of("permissoes")), NINGUEM)).isEqualTo("funções do Personalizado");
        assertThat(DescricaoDoHistorico.resumo("usuario.alterado", Map.of("campos", List.of("nome")), NINGUEM)).isEmpty();
    }

    @Test
    void saidaPorFaltaDeUsoFotoTiradaECamposDoFornecedor() {
        assertThat(DescricaoDoHistorico.resumo("sessao.saiu", Map.of("motivo", "inatividade"), NINGUEM)).isEqualTo("por falta de uso");
        assertThat(DescricaoDoHistorico.resumo("sessao.saiu", Map.of(), NINGUEM)).isEmpty();
        assertThat(DescricaoDoHistorico.resumo("usuario.foto_alterada", Map.of("tirou", true), NINGUEM)).isEqualTo("tirou a foto");
        assertThat(DescricaoDoHistorico.resumo("usuario.foto_alterada", Map.of(), NINGUEM)).isEmpty();
        assertThat(DescricaoDoHistorico.resumo("fornecedor.alterado", Map.of("campos", List.of("nome", "observacao", "outro")), NINGUEM))
                .isEqualTo("nome, observação, outro");
        assertThat(DescricaoDoHistorico.resumo("fornecedor.alterado", Map.of("campos", List.of()), NINGUEM)).isEmpty();
    }

    @Test
    void quemAutorizouNoFimSoQuandoONomeEAchado() {
        assertThat(DescricaoDoHistorico.resumo("sessao.saiu", Map.of("motivo", "inatividade", "autorizadoPor", "u1"), id -> "u1".equals(id) ? "Ana" : null))
                .isEqualTo("por falta de uso • autorizado por Ana");
        assertThat(DescricaoDoHistorico.resumo("usuario.desativado", Map.of("autorizadoPor", "u2"), id -> null)).isEmpty();
        // detalhes com um valor nulo (o JSON aceita) não quebram o resumo
        Map<String, Object> comNulo = new HashMap<>();
        comNulo.put("motivo", null);
        assertThat(DescricaoDoHistorico.resumo("sessao.saiu", comNulo, NINGUEM)).isEmpty();
    }
}
