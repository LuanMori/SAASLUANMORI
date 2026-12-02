package com.saasluanmori.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.saasluanmori.config.TenantContext;
import com.saasluanmori.config.UsuarioLogado;
import com.saasluanmori.domain.CadastroProduto;
import com.saasluanmori.domain.Papel;
import com.saasluanmori.domain.Produto;
import com.saasluanmori.domain.UuidV7;
import com.saasluanmori.teste.BancoDeTeste;
import com.saasluanmori.teste.DadosDeTeste;
import com.saasluanmori.teste.TesteComBanco;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class ProdutoEstoqueTest extends TesteComBanco {
    @Autowired private ProdutoService produtos;
    @Autowired private EstoqueService estoque;

    private UsuarioLogado dono;
    private UsuarioLogado vendedor;

    @BeforeEach
    void preparar() {
        var loja = DadosDeTeste.novaLoja("Pet Shop");
        dono = pessoa(loja, Papel.DONO);
        vendedor = pessoa(loja, Papel.VENDEDOR);
    }

    private static UsuarioLogado pessoa(DadosDeTeste.LojaDeTeste loja, Papel papel) {
        var id = DadosDeTeste.novoUsuario(loja.id(), papel.valor(), papel.rotulo(), papel, null, false);
        return new UsuarioLogado(loja.id(), loja.nome(), loja.subdominio(), id, papel, List.of(), papel.rotulo(), papel.valor(), UuidV7.gerar(), false);
    }

    private static <T> T como(UsuarioLogado quem, Supplier<T> acao) {
        return TenantContext.comLoja(quem.lojaId(), quem.usuarioId(), acao);
    }

    private CadastroProduto dados(String barras) {
        return new CadastroProduto("Ração", barras, 1250, "Pet", null, "un", null);
    }

    private Produto novo() {
        return como(dono, () -> produtos.cadastrar(dono, dados("0001"), 8, 540, false));
    }

    @Test
    void excluirComInicialPreservaLancamentoELiberaOsDoisCodigos() throws Exception {
        Produto antigo = novo();
        como(dono, () -> estoque.minimo(dono, antigo.getId(), 3));
        como(dono, () -> produtos.excluir(dono, antigo.getId()));
        assertThat(como(dono, produtos::listar)).isEmpty();
        assertThat(como(dono, () -> estoque.listar(null, null, null))).isEmpty();
        assertThatThrownBy(() -> como(dono, () -> estoque.saldo(antigo.getId()))).hasMessage("Produto não encontrado.");
        Produto novo = novo();
        assertThat(novo.getId()).isNotEqualTo(antigo.getId());
        assertThat(novo.getCodigoInterno()).isEqualTo("0002").isEqualTo(antigo.getCodigoInterno());
        assertThat(como(dono, () -> estoque.saldo(novo.getId()))).isEqualTo(8);
        try (Connection c = conexao(dono.lojaId())) {
            assertThat(contar(c, "select count(*) from movimentos_estoque where produto_id=? and quantidade=8 and custo_unitario_centavos=540", antigo.getId())).isOne();
            assertThat(contar(c, "select count(*) from produtos where excluido and not ativo and minimo is null and id=?", antigo.getId())).isOne();
            assertThat(contar(c, "select count(*) from auditoria where alvo_id is null and acao='produto.excluido' and detalhes->>'codigo'='0001' and criado_por=?", dono.usuarioId())).isOne();
        }
    }

    @Test
    void movimentoBloqueiaExclusaoEMudancaDeUnidade() {
        Produto p = novo();
        assertThat(como(dono, () -> estoque.lancar(dono, p.getId(), "ajuste", -3, "Outro", "Tampa rachada", null))).isEqualTo(5);
        assertThatThrownBy(() -> como(dono, () -> produtos.excluir(dono, p.getId()))).hasMessageContaining("Use “Inativar”");
        assertThatThrownBy(() -> como(dono, () -> produtos.alterar(dono, p.getId(), d ->
                new CadastroProduto(d.nome(), d.codigoBarras(), d.precoCentavos(), d.marca(), d.pesoGramas(), "kg", null), false))).hasMessageContaining("a unidade não pode mudar");
        assertThatThrownBy(() -> como(dono, () -> estoque.lancar(dono, p.getId(), "ajuste", -6, "Outro", null, null))).hasMessageContaining("saldo atual 5 un");
        assertThat(como(dono, () -> produtos.ativo(dono, p.getId(), false)).isAtivo()).isFalse();
    }

    @Test
    void permissaoECodigosSaoConferidosAntesDeGravar() {
        assertThatThrownBy(() -> como(vendedor, () -> produtos.cadastrar(vendedor, dados("123"), 1, 100, false))).hasMessageContaining("Custo do estoque inicial");
        Produto p = como(vendedor, () -> produtos.cadastrar(vendedor, dados("123"), 1, null, false));
        assertThatThrownBy(() -> como(vendedor, () -> produtos.excluir(vendedor, p.getId()))).isInstanceOfSatisfying(ErroDeRegra.class, e -> assertThat(e.status()).isEqualTo(403));
        assertThatThrownBy(() -> como(dono, () -> produtos.cadastrar(dono, dados(p.getCodigoInterno()), 0, null, true))).hasMessageContaining("Código de barras repetido");
        assertThatThrownBy(() -> como(dono, () -> produtos.cadastrar(dono, dados(null), 0, null, false))).isInstanceOfSatisfying(ErroDeRegra.class,
                e -> assertThat(e.codigo()).isEqualTo("produto_parecido"));
        assertThat(como(dono, () -> produtos.cadastrar(dono, dados(null), 0, null, true)).getCodigoInterno()).isEqualTo("0002");
    }

    @Test
    void revogarPapelImpedeGravacaoMesmoComOPedidoAntigo() {
        Produto p = novo();
        DadosDeTeste.executar(dono.lojaId().toString(), "update usuarios set papel='vendedor' where id=?", dono.usuarioId());
        assertThatThrownBy(() -> como(dono, () -> produtos.excluir(dono, p.getId())))
                .isInstanceOfSatisfying(ErroDeRegra.class, e -> assertThat(e.status()).isEqualTo(403));
        assertThat(como(dono, produtos::listar)).hasSize(1);
    }

    @Test
    void regrasPorLojaEDataEfetivaDoMovimento() {
        Produto p = novo();
        como(dono, () -> { estoque.definirRegras(dono, List.of("kg"), List.of("Contagem")); return null; });
        assertThatThrownBy(this::novo).hasMessage("Esta loja não vende por unidade.");
        assertThatThrownBy(() -> como(dono, () -> estoque.lancar(dono, p.getId(), "ajuste", 1, "Outro", null, null))).hasMessage("Escolha o motivo do ajuste: Contagem.");
        LocalDate dia = LocalDate.of(2025, 1, 2);
        como(dono, () -> estoque.lancar(dono, p.getId(), "ajuste", 1, "Contagem", "  Duas   caixas ", dia));
        assertThat(como(dono, () -> estoque.listar(p.getId(), dia, dia))).singleElement().satisfies(m -> assertThat(m.getObservacao()).isEqualTo("Duas caixas"));
        assertThatThrownBy(() -> como(dono, () -> estoque.lancar(dono, p.getId(), "entrada", 1, "", null, LocalDate.now().plusDays(2)))).hasMessage("Data no futuro não é permitida.");
    }

    @Test
    void sqlDaOutraLojaNaoVeProdutosMovimentosOuRegras() throws Exception {
        Produto p = novo();
        como(dono, () -> { estoque.definirRegras(dono, List.of("un"), List.of("Outro")); return null; });
        var outra = DadosDeTeste.novaLoja("Outra loja");
        try (Connection c = conexao(outra.id())) {
            for (String tabela : List.of("produtos", "movimentos_estoque", "regras_estoque"))
                assertThat(contar(c, "select count(*) from " + tabela + " where tenant_id=?", dono.lojaId())).isZero();
        }
        try (Connection c = conexao(dono.lojaId()); var ps = c.prepareStatement("update movimentos_estoque set quantidade=99 where produto_id=?")) {
            ps.setObject(1, p.getId());
            assertThatThrownBy(ps::executeUpdate).isInstanceOf(SQLException.class).hasMessageContaining("permission denied");
        }
    }

    @Test
    void exclusaoEEntradaConcorrentesPreservamOResultadoDaPrimeiraOperacao() throws Exception {
        var p = novo();
        var iniciar = new CountDownLatch(1);
        try (var pool = Executors.newFixedThreadPool(2)) {
            var a = pool.submit(disputar(iniciar, () -> produtos.excluir(dono, p.getId())));
            var b = pool.submit(disputar(iniciar, () -> estoque.lancar(dono, p.getId(), "entrada", 1, "", null, null)));
            iniciar.countDown();
            int excluiu = a.get(10, TimeUnit.SECONDS);
            int lancou = b.get(10, TimeUnit.SECONDS);
            if (excluiu == 200) {
                assertThat(lancou).isEqualTo(404);
                assertThat(como(dono, produtos::listar)).isEmpty();
            } else {
                assertThat(excluiu).isEqualTo(409);
                assertThat(lancou).isEqualTo(200);
                assertThat(como(dono, () -> estoque.saldo(p.getId()))).isEqualTo(9);
            }
        }
    }

    private Callable<Integer> disputar(CountDownLatch inicio, Supplier<?> acao) {
        return () -> {
            inicio.await();
            try {
                como(dono, acao);
                return 200;
            } catch (ErroDeRegra e) {
                return e.status();
            }
        };
    }

    private static Connection conexao(UUID loja) throws SQLException {
        Connection c = BancoDeTeste.conectar(BancoDeTeste.APP, BancoDeTeste.APP_SENHA);
        c.setAutoCommit(false);
        try (var ps = c.prepareStatement("select set_config('app.tenant_id', ?, true)")) {
            ps.setString(1, loja.toString());
            ps.execute();
        }
        return c;
    }

    private static int contar(Connection c, String sql, UUID id) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setObject(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getInt(1);
            }
        }
    }
}
