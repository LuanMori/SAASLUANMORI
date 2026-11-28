package com.saasluanmori.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.saasluanmori.domain.Papel;
import com.saasluanmori.domain.UuidV7;
import com.saasluanmori.teste.BancoDeTeste;
import com.saasluanmori.teste.DadosDeTeste;
import com.saasluanmori.teste.DadosDeTeste.LojaDeTeste;
import com.saasluanmori.teste.TesteComBanco;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Os usuários direto no banco, por SQL, sem passar pela aplicação: o RLS só deixa a {@code saas_app} ver e gravar a
 * loja da transação, e a trava do banco ({@code usuarios_trava_api}, {@code docs/migracao/03-REGRAS-DE-NEGOCIO.md} §3.4)
 * barra sozinha o que é mais grave, mesmo que a aplicação deixasse passar: quem não é Dono, Administrador nem o suporte
 * não cadastra nem altera; Dono e Administrador só pelo suporte; só um Dono mexe em outro Dono; ninguém se desativa nem
 * muda o próprio papel; o Personalizado tem pelo menos uma função; a loja nunca fica sem um Dono ativo.
 */
class IsolamentoUsuariosTest extends TesteComBanco {

    private LojaDeTeste lojaA;
    private LojaDeTeste lojaB;
    private UUID ana;
    private UUID caio;
    private UUID bruno;
    private UUID bia;
    private UUID suporte;

    @BeforeEach
    void cadastrar() {
        lojaA = DadosDeTeste.novaLoja("Loja A");
        lojaB = DadosDeTeste.novaLoja("Loja B");
        ana = DadosDeTeste.novoUsuario(lojaA.id(), "ana", "Ana", Papel.DONO, null, false);
        caio = DadosDeTeste.novoUsuario(lojaA.id(), "caio", "Caio", Papel.ADMINISTRADOR, null, false);
        bruno = DadosDeTeste.novoUsuario(lojaA.id(), "bruno", "Bruno", Papel.VENDEDOR, null, false);
        bia = DadosDeTeste.novoUsuario(lojaB.id(), "bia", "Bia", Papel.DONO, null, false);
        suporte = DadosDeTeste.novoSuporte("sup" + UUID.randomUUID().toString().substring(0, 8), null);
    }

    /** A conexão da aplicação, numa transação com a loja e quem faz ({@code null} = ninguém logado). */
    private static Connection comoApp(UUID loja, UUID pessoa) throws SQLException {
        Connection c = BancoDeTeste.conectar(BancoDeTeste.APP, BancoDeTeste.APP_SENHA);
        c.setAutoCommit(false);
        try (PreparedStatement ps = c.prepareStatement("SELECT set_config('app.tenant_id', ?, true), set_config('app.usuario_id', ?, true)")) {
            ps.setString(1, loja.toString());
            ps.setString(2, pessoa == null ? "" : pessoa.toString());
            ps.execute();
        }
        return c;
    }

    private static int executar(Connection c, String sql, Object... parametros) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            for (int i = 0; i < parametros.length; i++) {
                ps.setObject(i + 1, parametros[i]);
            }
            return ps.executeUpdate();
        }
    }

    private static int inserir(Connection c, UUID loja, String login, String papel, String[] permissoes) throws SQLException {
        return executar(c, "INSERT INTO usuarios (id, tenant_id, usuario, nome, papel, permissoes, senha_hash) VALUES (?, ?, ?, ?, ?::papel, ?, 'x')",
                UuidV7.gerar(), loja, login, "Nova Pessoa", papel, permissoes);
    }

    /** O comando é negado pelo banco com o código e a mensagem dados. */
    private static void negado(UUID loja, UUID pessoa, String estado, String trecho, String sql, Object... parametros) throws SQLException {
        try (Connection c = comoApp(loja, pessoa)) {
            assertThatThrownBy(() -> executar(c, sql, parametros)).isInstanceOfSatisfying(SQLException.class, e -> {
                assertThat(e.getSQLState()).isEqualTo(estado);
                assertThat(e.getMessage()).contains(trecho);
            });
            c.rollback();
        }
    }

    // ---------------------------------------------------------------- isolamento (RLS)

    @Test
    void soEnxergaEGravaOsUsuariosDaLojaDaTransacao() throws SQLException {
        try (Connection c = comoApp(lojaA.id(), ana)) {
            try (PreparedStatement ps = c.prepareStatement("SELECT count(*) FROM usuarios WHERE id = ? OR id = ?")) {
                ps.setObject(1, bia);
                ps.setObject(2, suporte);
                try (ResultSet rs = ps.executeQuery()) {
                    assertThat(rs.next()).isTrue();
                    assertThat(rs.getInt(1)).as("nem a Bia (outra loja) nem o Adm. Sup aparecem").isZero();
                }
            }
            assertThat(executar(c, "UPDATE usuarios SET nome = 'Invadida' WHERE id = ?", bia)).isZero();
            c.rollback();
        }
        negado(lojaA.id(), ana, "42501", "row-level security", "INSERT INTO usuarios (id, tenant_id, usuario, nome, papel, senha_hash) VALUES (?, ?, 'intrusa', 'Intrusa', 'vendedor', 'x')",
                UuidV7.gerar(), lojaB.id());
    }

    @Test
    void aAplicacaoNaoApagaUsuarioNemTrocaALojaDeNinguem() throws SQLException {
        negado(lojaA.id(), ana, "42501", "permission denied", "DELETE FROM usuarios WHERE id = ?", bruno);
        negado(lojaA.id(), ana, "42501", "permission denied", "UPDATE usuarios SET tenant_id = ? WHERE id = ?", lojaB.id(), bruno);
    }

    // ---------------------------------------------------------------- a trava do banco

    @Test
    void semNinguemLogadoNaoCadastraNemAlteraMasOLoginPassa() throws SQLException {
        negado(lojaA.id(), null, "42501", "usuarios: cadastro sem ninguém logado",
                "INSERT INTO usuarios (id, tenant_id, usuario, nome, papel, senha_hash) VALUES (?, ?, 'nova', 'Nova', 'vendedor', 'x')", UuidV7.gerar(), lojaA.id());
        negado(lojaA.id(), null, "42501", "usuarios: alteração sem ninguém logado", "UPDATE usuarios SET nome = 'Outro' WHERE id = ?", bruno);
        // o login (tentativas, bloqueio e último acesso) acontece antes de alguém estar logado
        try (Connection c = comoApp(lojaA.id(), null)) {
            assertThat(executar(c, "UPDATE usuarios SET tentativas_erradas = 1, ultimo_acesso_em = now() WHERE id = ?", bruno)).isEqualTo(1);
            c.rollback();
        }
    }

    @Test
    void soODonoOAdministradorEOSuporteCadastramEAlteram() throws SQLException {
        negado(lojaA.id(), bruno, "42501", "usuarios: só o Dono, o Administrador ou o suporte cadastra e altera usuários",
                "INSERT INTO usuarios (id, tenant_id, usuario, nome, papel, senha_hash) VALUES (?, ?, 'nova', 'Nova', 'vendedor', 'x')", UuidV7.gerar(), lojaA.id());
        negado(lojaA.id(), bruno, "42501", "usuarios: só o Dono, o Administrador ou o suporte", "UPDATE usuarios SET nome = 'Outro' WHERE id = ?", caio);
        // quem foi desativado também não
        DadosDeTeste.desativarUsuario(lojaA.id(), caio);
        negado(lojaA.id(), caio, "42501", "usuarios: só o Dono, o Administrador ou o suporte", "UPDATE usuarios SET nome = 'Outro' WHERE id = ?", bruno);
        try (Connection c = comoApp(lojaA.id(), ana)) {
            assertThat(inserir(c, lojaA.id(), "nova", "vendedor", new String[0])).isEqualTo(1);
            c.rollback();
        }
    }

    @Test
    void donoEAdministradorSoPeloSuporte() throws SQLException {
        negado(lojaA.id(), ana, "42501", "usuarios: só o suporte (Adm. Sup) cadastra ou dá o papel de Dono ou de Administrador",
                "INSERT INTO usuarios (id, tenant_id, usuario, nome, papel, senha_hash) VALUES (?, ?, 'outro', 'Outro', 'dono', 'x')", UuidV7.gerar(), lojaA.id());
        negado(lojaA.id(), ana, "42501", "usuarios: só o suporte (Adm. Sup)", "UPDATE usuarios SET papel = 'administrador' WHERE id = ?", bruno);
        try (Connection c = comoApp(lojaA.id(), suporte)) {
            assertThat(inserir(c, lojaA.id(), "outro", "dono", new String[0])).isEqualTo(1);
            assertThat(executar(c, "UPDATE usuarios SET papel = 'administrador' WHERE id = ?", bruno)).isEqualTo(1);
            c.rollback();
        }
    }

    @Test
    void soUmDonoMexeEmOutroDono() throws SQLException {
        negado(lojaA.id(), caio, "42501", "usuarios: só um Dono mexe em outro Dono", "UPDATE usuarios SET nome = 'Ana Maria' WHERE id = ?", ana);
        UUID outroDono = DadosDeTeste.novoUsuario(lojaA.id(), "dora", "Dora", Papel.DONO, null, false);
        try (Connection c = comoApp(lojaA.id(), ana)) {
            assertThat(executar(c, "UPDATE usuarios SET nome = 'Dora Lima' WHERE id = ?", outroDono)).isEqualTo(1);
            c.rollback();
        }
    }

    @Test
    void ninguemSeDesativaNemMudaOProprioPapelOuAsProprias() throws SQLException {
        negado(lojaA.id(), caio, "42501", "usuarios: ninguém desativa nem muda o próprio papel ou as próprias funções",
                "UPDATE usuarios SET ativo = false WHERE id = ?", caio);
        negado(lojaA.id(), caio, "42501", "usuarios: ninguém desativa", "UPDATE usuarios SET papel = 'vendedor' WHERE id = ?", caio);
        // trocar a própria senha passa
        try (Connection c = comoApp(lojaA.id(), caio)) {
            assertThat(executar(c, "UPDATE usuarios SET senha_hash = 'y', senha_provisoria = false WHERE id = ?", caio)).isEqualTo(1);
            c.rollback();
        }
    }

    @Test
    void oPersonalizadoPrecisaDePeloMenosUmaFuncao() throws SQLException {
        negado(lojaA.id(), ana, "23514", "usuarios: o Personalizado precisa de pelo menos uma função",
                "INSERT INTO usuarios (id, tenant_id, usuario, nome, papel, senha_hash) VALUES (?, ?, 'gil', 'Gil', 'personalizado', 'x')", UuidV7.gerar(), lojaA.id());
        negado(lojaA.id(), ana, "23514", "usuarios: o Personalizado precisa", "UPDATE usuarios SET papel = 'personalizado' WHERE id = ?", bruno);
        try (Connection c = comoApp(lojaA.id(), ana)) {
            assertThat(inserir(c, lojaA.id(), "gil", "personalizado", new String[] {"vender"})).isEqualTo(1);
            c.rollback();
        }
    }

    @Test
    void aLojaNuncaFicaSemUmDonoAtivo() throws SQLException {
        negado(lojaA.id(), suporte, "42501", "usuarios: a loja precisa de pelo menos um Dono ativo", "UPDATE usuarios SET ativo = false WHERE id = ?", ana);
        negado(lojaA.id(), suporte, "42501", "usuarios: a loja precisa de pelo menos um Dono ativo", "UPDATE usuarios SET papel = 'vendedor' WHERE id = ?", ana);
        // com outro Dono ativo, pode
        DadosDeTeste.novoUsuario(lojaA.id(), "dora", "Dora", Papel.DONO, null, false);
        try (Connection c = comoApp(lojaA.id(), suporte)) {
            assertThat(executar(c, "UPDATE usuarios SET ativo = false WHERE id = ?", ana)).isEqualTo(1);
            c.rollback();
        }
    }
}
