package com.saasluanmori.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.saasluanmori.config.TenantContext;
import com.saasluanmori.config.UsuarioLogado;
import com.saasluanmori.domain.ErroCampo;
import com.saasluanmori.domain.Papel;
import com.saasluanmori.domain.RegrasDoUsuario.PedidoDeAlteracao;
import com.saasluanmori.domain.Usuario;
import com.saasluanmori.domain.UuidV7;
import com.saasluanmori.service.UsuarioService.ItemDoHistorico;
import com.saasluanmori.teste.BancoDeTeste;
import com.saasluanmori.teste.DadosDeTeste;
import com.saasluanmori.teste.DadosDeTeste.LojaDeTeste;
import com.saasluanmori.teste.TesteComBanco;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * A equipe da loja pela aplicação, regra por regra ({@code docs/migracao/03-REGRAS-DE-NEGOCIO.md} §3 e §17;
 * {@code legacy/api/src/usuarios/usuarios.service.ts}): cadastrar, alterar, desativar e reativar, a senha provisória
 * nova e a exclusão dos dados (LGPD), com a permissão, os erros 400, 403, 404 e 409 na ordem do antigo, as sessões que
 * terminam, o histórico na mesma transação, a lista e o Histórico com os nomes de hoje, e a trava da loja.
 */
class UsuarioServiceTest extends TesteComBanco {

    private static final String SENHA = "caixa-da-loja-1";

    @Autowired
    private UsuarioService servico;

    @Autowired
    private FornecedorService fornecedores;

    @Autowired
    private PasswordEncoder senhas;

    private LojaDeTeste loja;
    private LojaDeTeste outra;
    private UsuarioLogado dono;
    private UsuarioLogado adm;
    private UsuarioLogado vendedor;
    private UsuarioLogado suporte;

    @BeforeEach
    void cadastrar() {
        loja = DadosDeTeste.novaLoja("Pet Shop da Ana");
        outra = DadosDeTeste.novaLoja("Outra loja");
        dono = logado(loja, "ana", "Ana Paula", Papel.DONO);
        adm = logado(loja, "caio", "Caio Lima", Papel.ADMINISTRADOR);
        vendedor = logado(loja, "bruno", "Bruno", Papel.VENDEDOR);
        String login = "sup" + UUID.randomUUID().toString().substring(0, 8);
        UUID sup = DadosDeTeste.novoSuporte(login, null);
        suporte = new UsuarioLogado(loja.id(), loja.nome(), loja.subdominio(), sup, Papel.SUPER_ADMIN, List.of(), Papel.NOME_SUPORTE, login, UuidV7.gerar(), false);
    }

    private static UsuarioLogado logado(LojaDeTeste l, String login, String nome, Papel papel) {
        UUID id = DadosDeTeste.novoUsuario(l.id(), login, nome, papel, null, false);
        return new UsuarioLogado(l.id(), l.nome(), l.subdominio(), id, papel, List.of(), nome, login, UuidV7.gerar(), false);
    }

    /** Como na requisição: a loja e a pessoa no contexto. */
    private static <T> T como(UsuarioLogado quem, Supplier<T> acao) {
        return TenantContext.comLoja(quem.lojaId(), quem.usuarioId(), acao);
    }

    private static Map<String, List<String>> dados(String... pares) {
        Map<String, List<String>> m = new LinkedHashMap<>();
        for (int i = 0; i < pares.length; i += 2) {
            m.computeIfAbsent(pares[i], k -> new ArrayList<>()).add(pares[i + 1]);
        }
        return m;
    }

    private Usuario criar(UsuarioLogado quem, String... pares) {
        return como(quem, () -> servico.criar(quem, dados(pares)));
    }

    private Usuario alterar(UsuarioLogado quem, UUID id, PedidoDeAlteracao pedido) {
        return como(quem, () -> servico.alterar(quem, id, pedido));
    }

    private static void recusa(ThrowingCallable acao, int status, String mensagem) {
        assertThatThrownBy(acao).isInstanceOfSatisfying(ErroDeRegra.class, e -> {
            assertThat(e.status()).isEqualTo(status);
            assertThat(e.getMessage()).isEqualTo(mensagem);
        });
    }

    /** Uma consulta como a role dona, na loja dada: cada linha com as colunas separadas por "|". */
    private static List<String> consultar(UUID lojaId, String sql, Object... parametros) throws SQLException {
        List<String> r = new ArrayList<>();
        try (Connection c = BancoDeTeste.conectar(BancoDeTeste.DONO, BancoDeTeste.DONO_SENHA)) {
            c.setAutoCommit(false);
            try (PreparedStatement ps = c.prepareStatement("SELECT set_config('app.tenant_id', ?, true)")) {
                ps.setString(1, lojaId.toString());
                ps.execute();
            }
            try (PreparedStatement ps = c.prepareStatement(sql)) {
                for (int i = 0; i < parametros.length; i++) {
                    ps.setObject(i + 1, parametros[i]);
                }
                try (ResultSet rs = ps.executeQuery()) {
                    int n = rs.getMetaData().getColumnCount();
                    while (rs.next()) {
                        StringBuilder linha = new StringBuilder();
                        for (int i = 1; i <= n; i++) {
                            linha.append(i > 1 ? "|" : "").append(rs.getString(i));
                        }
                        r.add(linha.toString());
                    }
                }
            }
            c.rollback();
        }
        return r;
    }

    /** O histórico de usuários da loja, na ordem: "acao|alvo_id|detalhes|criado_por". */
    private List<String> historicoDeUsuarios() throws SQLException {
        return consultar(loja.id(), "SELECT acao, alvo_id, detalhes::text, criado_por FROM auditoria WHERE acao LIKE 'usuario.%' ORDER BY criado_em, id");
    }

    /** Uma sessão aberta para a pessoa (como se ela tivesse entrado). */
    private static UUID sessaoAberta(UUID lojaId, UUID usuario) {
        UUID id = UuidV7.gerar();
        String token = (UUID.randomUUID().toString() + UUID.randomUUID()).replace("-", "").substring(0, 64);
        DadosDeTeste.executar(lojaId.toString(), "INSERT INTO sessoes (id, tenant_id, usuario_id, token_hash, expira_em) VALUES (?, ?, ?, ?, now() + interval '1 day')",
                id, lojaId, usuario, token);
        return id;
    }

    private List<String> sessoesAbertas(UUID usuario) throws SQLException {
        return consultar(loja.id(), "SELECT id FROM sessoes WHERE usuario_id = ? AND encerrada_em IS NULL", usuario);
    }

    // ---------------------------------------------------------------- cadastrar

    @Test
    void cadastraComASenhaProvisoriaENoHistoricoFicaOPapel() throws SQLException {
        Usuario u = criar(dono, "nome", "  Joana   Souza ", "usuario", " Joana.Souza ", "papel", "vendedor", "senha", SENHA);
        assertThat(u.getNome()).isEqualTo("Joana Souza");
        assertThat(u.getUsuario()).isEqualTo("joana.souza");
        assertThat(u.getTenantId()).isEqualTo(loja.id());
        String hash = consultar(loja.id(), "SELECT senha_hash FROM usuarios WHERE id = ?", u.getId()).get(0);
        assertThat(senhas.matches(SENHA, hash)).isTrue();
        assertThat(consultar(loja.id(), "SELECT papel, permissoes::text, ativo, senha_provisoria, criado_por FROM usuarios WHERE id = ?", u.getId()))
                .containsExactly("vendedor|{}|t|t|" + dono.usuarioId());
        assertThat(historicoDeUsuarios()).containsExactly("usuario.criado|" + u.getId() + "|{\"papel\": \"vendedor\"}|" + dono.usuarioId());
    }

    @Test
    void oPersonalizadoGuardaAsFuncoesNaOrdemDaLista() throws SQLException {
        Usuario u = criar(adm, "nome", "Gil Souza", "usuario", "gil", "papel", "personalizado", "senha", SENHA,
                "permissoes", "clientes.cpf", "permissoes", "clientes", "permissoes", "vender", "permissoes", "vender");
        assertThat(u.getPermissoes()).containsExactly("vender", "clientes", "clientes.cpf");
        assertThat(historicoDeUsuarios()).containsExactly(
                "usuario.criado|" + u.getId() + "|{\"papel\": \"personalizado\", \"permissoes\": [\"vender\", \"clientes\", \"clientes.cpf\"]}|" + adm.usuarioId());
    }

    @Test
    void cadastrarExigeAPermissaoEDepoisOsDados() {
        recusa(() -> criar(vendedor, "nome", "Joana", "usuario", "joana", "papel", "vendedor", "senha", SENHA), 403,
                "Cadastrar, alterar e desativar usuários: só o Dono ou o Administrador.");
        // sem a permissão, nem os dados são conferidos
        recusa(() -> criar(vendedor, "nome", "J"), 403, "Cadastrar, alterar e desativar usuários: só o Dono ou o Administrador.");
        assertThatThrownBy(() -> criar(dono, "nome", "J", "usuario", "joana", "papel", "vendedor", "senha", SENHA))
                .isInstanceOfSatisfying(ErroDeRegra.class, e -> {
                    assertThat(e.status()).isEqualTo(400);
                    assertThat(e.getMessage()).isEqualTo("Dados do usuário inválidos.");
                    assertThat(e.erros()).containsExactly(new ErroCampo("nome", "Informe o nome da pessoa."));
                });
    }

    @Test
    void donoEAdministradorSoPeloSuporte() throws SQLException {
        assertThatThrownBy(() -> criar(dono, "nome", "Outro Dono", "usuario", "outro", "papel", "administrador", "senha", SENHA))
                .isInstanceOfSatisfying(ErroDeRegra.class, e -> {
                    assertThat(e.status()).isEqualTo(403);
                    assertThat(e.codigo()).isEqualTo("regra_usuarios");
                    assertThat(e.erros()).containsExactly(new ErroCampo("papel",
                            "O Dono e o Administrador só são cadastrados pelo suporte (Adm. Sup), na implantação do sistema."));
                });
        // o Adm. Sup cadastra o Dono e o Administrador; no histórico, ele é quem fez
        Usuario d = criar(suporte, "nome", "Dona Nova", "usuario", "dona", "papel", "dono", "senha", SENHA);
        assertThat(d.getPapel()).isEqualTo(Papel.DONO);
        assertThat(consultar(loja.id(), "SELECT criado_por FROM usuarios WHERE id = ?", d.getId())).containsExactly(suporte.usuarioId().toString());
        assertThat(historicoDeUsuarios()).containsExactly("usuario.criado|" + d.getId() + "|{\"papel\": \"dono\"}|" + suporte.usuarioId());
    }

    @Test
    void oLoginNaoSeRepeteNaLojaNemEOLoginDoSuporte() {
        assertThatThrownBy(() -> criar(dono, "nome", "Outra Ana", "usuario", "ANA", "papel", "vendedor", "senha", SENHA))
                .isInstanceOfSatisfying(ErroDeRegra.class, e -> {
                    assertThat(e.status()).isEqualTo(409);
                    assertThat(e.getMessage()).isEqualTo("Já existe o usuário \"ana\" nesta loja. Escolha outro login.");
                    assertThat(e.erros()).containsExactly(new ErroCampo("usuario", "Já usado nesta loja."));
                });
        recusa(() -> criar(dono, "nome", "Falso Suporte", "usuario", suporte.usuario(), "papel", "vendedor", "senha", SENHA), 409,
                "Já existe o usuário \"" + suporte.usuario() + "\" nesta loja. Escolha outro login.");
        // o mesmo login na outra loja pode
        UsuarioLogado donoDaOutra = logado(outra, "beto", "Beto", Papel.DONO);
        assertThat(criar(donoDaOutra, "nome", "Ana da Outra", "usuario", "ana", "papel", "vendedor", "senha", SENHA).getTenantId()).isEqualTo(outra.id());
    }

    @Test
    void quemFazERelidoDoBanco() {
        // desativado depois de entrar: não gerencia mais nada
        DadosDeTeste.desativarUsuario(loja.id(), adm.usuarioId());
        recusa(() -> criar(adm, "nome", "Joana", "usuario", "joana", "papel", "vendedor", "senha", SENHA), 403,
                "Cadastrar, alterar e desativar usuários: só o Dono ou o Administrador.");
        // quem não é desta loja
        UsuarioLogado estranho = new UsuarioLogado(loja.id(), loja.nome(), loja.subdominio(), UuidV7.gerar(), Papel.DONO, List.of(), "Estranho", "estranho",
                UuidV7.gerar(), false);
        recusa(() -> criar(estranho, "nome", "Joana", "usuario", "joana", "papel", "vendedor", "senha", SENHA), 403, "Seu acesso a esta loja está desativado.");
    }

    // ---------------------------------------------------------------- listar e histórico

    @Test
    void aListaTemOsAtivosPrimeiroPorNomeESemOSuporte() {
        criar(dono, "nome", "Élida", "usuario", "elida", "papel", "vendedor", "senha", SENHA);
        Usuario zeca = criar(dono, "nome", "Zeca", "usuario", "zeca", "papel", "vendedor", "senha", SENHA);
        criar(dono, "nome", "abel", "usuario", "abel", "papel", "vendedor", "senha", SENHA);
        alterar(dono, zeca.getId(), PedidoDeAlteracao.doAtivo(false));
        List<String> nomes = como(dono, () -> servico.listar(dono)).stream().map(Usuario::getNome).toList();
        assertThat(nomes).containsExactly("abel", "Ana Paula", "Bruno", "Caio Lima", "Élida", "Zeca");
        recusa(() -> como(vendedor, () -> servico.listar(vendedor)), 403, "Cadastrar, alterar e desativar usuários: só o Dono ou o Administrador.");
    }

    @Test
    void oHistoricoTemOsNomesDeHojeOSuporteEOResumo() {
        Usuario joana = criar(suporte, "nome", "Joana", "usuario", "joana", "papel", "personalizado", "senha", SENHA, "permissoes", "vender");
        alterar(dono, joana.getId(), new PedidoDeAlteracao("Joana Souza", "vendedor", null, null));
        como(dono, () -> fornecedores.cadastrar(dono, Map.of("nome", List.of("Distribuidora Sul"))));
        List<ItemDoHistorico> h = como(dono, () -> servico.historico(dono));
        assertThat(h).extracting(ItemDoHistorico::quem, ItemDoHistorico::oQue).containsExactly(
                org.assertj.core.groups.Tuple.tuple("Ana Paula", "Fornecedor cadastrado: Distribuidora Sul"),
                org.assertj.core.groups.Tuple.tuple("Ana Paula", "Usuário alterado: Joana Souza (papel: Personalizado → Vendedor • funções do Personalizado: 0)"),
                org.assertj.core.groups.Tuple.tuple("Suporte", "Usuário criado: Joana Souza (Personalizado • 1 função)"));
        recusa(() -> como(vendedor, () -> servico.historico(vendedor)), 403, "Cadastrar, alterar e desativar usuários: só o Dono ou o Administrador.");
    }

    @Test
    void oHistoricoMostraOsUltimos40() {
        Usuario joana = criar(dono, "nome", "Joana", "usuario", "joana", "papel", "vendedor", "senha", SENHA);
        for (int i = 0; i < 45; i++) {
            alterar(dono, joana.getId(), PedidoDeAlteracao.doAtivo(i % 2 != 0));
        }
        List<ItemDoHistorico> h = como(dono, () -> servico.historico(dono));
        assertThat(h).hasSize(UsuarioService.HISTORICO);
        assertThat(h.get(0).oQue()).isEqualTo("Usuário desativado: Joana");
        assertThat(h).isSortedAccordingTo((a, b) -> b.criadoEm().compareTo(a.criadoEm()));
    }

    // ---------------------------------------------------------------- alterar

    @Test
    void alteraSoOQueMudouEOHistoricoDizQuaisCampos() throws SQLException {
        Usuario joana = criar(dono, "nome", "Joana", "usuario", "joana", "papel", "vendedor", "senha", SENHA);
        // vendedor vira Personalizado (com as funções)
        alterar(dono, joana.getId(), new PedidoDeAlteracao("Joana Souza", "personalizado", null, List.of("relatorios", "vender")));
        assertThat(consultar(loja.id(), "SELECT nome, papel, permissoes::text FROM usuarios WHERE id = ?", joana.getId()))
                .containsExactly("Joana Souza|personalizado|{vender,relatorios}");
        // nada mudou: nada é gravado
        alterar(dono, joana.getId(), new PedidoDeAlteracao("Joana Souza", "personalizado", null, List.of("vender", "relatorios")));
        // Personalizado vira Vendedor: perde as funções
        alterar(dono, joana.getId(), new PedidoDeAlteracao(null, "vendedor", null, null));
        assertThat(consultar(loja.id(), "SELECT papel, permissoes::text FROM usuarios WHERE id = ?", joana.getId())).containsExactly("vendedor|{}");
        List<String> h = historicoDeUsuarios();
        assertThat(h).hasSize(3);
        assertThat(h.get(1)).isEqualTo("usuario.alterado|" + joana.getId()
                + "|{\"campos\": [\"nome\", \"papel\", \"permissoes\"], \"papelAntes\": \"vendedor\", \"permissoes\": [\"vender\", \"relatorios\"], \"papelDepois\": \"personalizado\"}|"
                + dono.usuarioId());
        assertThat(h.get(2)).isEqualTo("usuario.alterado|" + joana.getId()
                + "|{\"campos\": [\"papel\", \"permissoes\"], \"papelAntes\": \"personalizado\", \"permissoes\": [], \"papelDepois\": \"vendedor\"}|" + dono.usuarioId());
    }

    @Test
    void desativarEncerraAsSessoesEReativarVolta() throws SQLException {
        sessaoAberta(loja.id(), vendedor.usuarioId());
        UUID outraPessoa = sessaoAberta(loja.id(), adm.usuarioId());
        Usuario b = alterar(dono, vendedor.usuarioId(), PedidoDeAlteracao.doAtivo(false));
        assertThat(b.isAtivo()).isFalse();
        assertThat(sessoesAbertas(vendedor.usuarioId())).isEmpty();
        assertThat(sessoesAbertas(adm.usuarioId())).containsExactly(outraPessoa.toString());
        assertThat(consultar(loja.id(), "SELECT atualizado_por FROM sessoes WHERE usuario_id = ?", vendedor.usuarioId())).containsExactly(dono.usuarioId().toString());
        alterar(dono, vendedor.usuarioId(), PedidoDeAlteracao.doAtivo(true));
        assertThat(historicoDeUsuarios()).containsExactly(
                "usuario.desativado|" + vendedor.usuarioId() + "|{}|" + dono.usuarioId(),
                "usuario.reativado|" + vendedor.usuarioId() + "|{}|" + dono.usuarioId());
    }

    @Test
    void asRegrasDeQuemMexeEmQuem() {
        recusa(() -> alterar(adm, adm.usuarioId(), PedidoDeAlteracao.doAtivo(false)), 403, "Você não pode desativar o seu próprio usuário.");
        recusa(() -> alterar(adm, dono.usuarioId(), new PedidoDeAlteracao("Ana", null, null, null)), 403,
                "Só um Dono altera, desativa ou redefine a senha de outro Dono, ou dá o papel de Dono.");
        recusa(() -> alterar(dono, vendedor.usuarioId(), new PedidoDeAlteracao(null, "administrador", null, null)), 403,
                "Só o suporte (Adm. Sup) dá o papel de Dono ou de Administrador.");
        // nem o Adm. Sup deixa a loja sem um Dono ativo
        recusa(() -> alterar(suporte, dono.usuarioId(), PedidoDeAlteracao.doAtivo(false)), 403, "Mantenha pelo menos um Dono ativo na loja.");
        // o alvo precisa ser desta loja
        UsuarioLogado donoDaOutra = logado(outra, "beto", "Beto", Papel.DONO);
        recusa(() -> alterar(dono, donoDaOutra.usuarioId(), new PedidoDeAlteracao("Beto", null, null, null)), 404, "Usuário não encontrado.");
        recusa(() -> alterar(dono, null, new PedidoDeAlteracao("Beto", null, null, null)), 404, "Usuário não encontrado.");
        recusa(() -> alterar(dono, suporte.usuarioId(), PedidoDeAlteracao.doAtivo(false)), 404, "Usuário não encontrado.");
        // os dados vêm antes de tudo
        recusa(() -> alterar(dono, null, new PedidoDeAlteracao("J", null, null, null)), 400, "Dados do usuário inválidos.");
    }

    @Test
    void doisDonosTiradosAoMesmoTempoNaoDeixamALojaSemDono() throws Exception {
        UsuarioLogado bia = logado(loja, "bia", "Bia", Papel.DONO);
        UsuarioLogado outraSessao = new UsuarioLogado(loja.id(), loja.nome(), loja.subdominio(), suporte.usuarioId(), Papel.SUPER_ADMIN, List.of(),
                Papel.NOME_SUPORTE, suporte.usuario(), UuidV7.gerar(), false);
        CountDownLatch largada = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            Future<Object> um = pool.submit(() -> desativarDepois(largada, suporte, dono.usuarioId()));
            Future<Object> dois = pool.submit(() -> desativarDepois(largada, outraSessao, bia.usuarioId()));
            largada.countDown();
            List<Object> r = List.of(um.get(30, TimeUnit.SECONDS), dois.get(30, TimeUnit.SECONDS));
            assertThat(r).filteredOn(ErroDeRegra.class::isInstance).hasSize(1)
                    .allSatisfy(e -> assertThat(((ErroDeRegra) e).getMessage()).isEqualTo("Mantenha pelo menos um Dono ativo na loja."));
        } finally {
            pool.shutdownNow();
        }
        assertThat(consultar(loja.id(), "SELECT count(*) FROM usuarios WHERE papel = 'dono' AND ativo")).containsExactly("1");
    }

    private Object desativarDepois(CountDownLatch largada, UsuarioLogado quem, UUID alvo) throws InterruptedException {
        largada.await();
        try {
            return alterar(quem, alvo, PedidoDeAlteracao.doAtivo(false));
        } catch (ErroDeRegra e) {
            return e;
        }
    }

    // ---------------------------------------------------------------- senha provisória nova

    @Test
    void novaSenhaProvisoriaTiraOBloqueioEEncerraAsSessoes() throws SQLException {
        DadosDeTeste.executar(loja.id().toString(), "UPDATE usuarios SET tentativas_erradas = 3, bloqueado_ate = now() + interval '5 minutes', senha_provisoria = false WHERE id = ?",
                vendedor.usuarioId());
        sessaoAberta(loja.id(), vendedor.usuarioId());
        como(adm, () -> servico.redefinirSenha(adm, vendedor.usuarioId(), "nova-senha-da-loja"));
        String[] linha = consultar(loja.id(), "SELECT senha_hash, senha_provisoria, tentativas_erradas, bloqueado_ate FROM usuarios WHERE id = ?", vendedor.usuarioId())
                .get(0).split("\\|");
        assertThat(senhas.matches("nova-senha-da-loja", linha[0])).isTrue();
        assertThat(linha).containsSubsequence("t", "0", "null");
        assertThat(sessoesAbertas(vendedor.usuarioId())).isEmpty();
        assertThat(historicoDeUsuarios()).containsExactly("usuario.senha_redefinida|" + vendedor.usuarioId() + "|{}|" + adm.usuarioId());
    }

    @Test
    void novaSenhaComAsRegrasDaSenhaDaPessoaENuncaParaSiMesmo() {
        assertThatThrownBy(() -> como(adm, () -> servico.redefinirSenha(adm, vendedor.usuarioId(), "bruno-123")))
                .isInstanceOfSatisfying(ErroDeRegra.class, e -> {
                    assertThat(e.status()).isEqualTo(400);
                    assertThat(e.getMessage()).isEqualTo("A senha não pode ter o seu usuário ou o seu nome.");
                    assertThat(e.erros()).containsExactly(new ErroCampo("senha", "A senha não pode ter o seu usuário ou o seu nome."));
                });
        recusa(() -> como(adm, () -> servico.redefinirSenha(adm, adm.usuarioId(), "nova-senha-da-loja")), 403,
                "Para a sua própria senha, use “Trocar minha senha”.");
        recusa(() -> como(adm, () -> servico.redefinirSenha(adm, dono.usuarioId(), "nova-senha-da-loja")), 403,
                "Só um Dono altera, desativa ou redefine a senha de outro Dono, ou dá o papel de Dono.");
        // a regra de quem mexe em quem vem antes da senha
        recusa(() -> como(adm, () -> servico.redefinirSenha(adm, adm.usuarioId(), "1")), 403, "Para a sua própria senha, use “Trocar minha senha”.");
    }

    // ---------------------------------------------------------------- excluir os dados (LGPD)

    @Test
    void excluirOsDadosApagaNomeLoginSenhaUltimoAcessoEFoto() throws SQLException {
        DadosDeTeste.executar(loja.id().toString(), "UPDATE usuarios SET ultimo_acesso_em = now(), foto = ?, ativo = false WHERE id = ?",
                "data:image/png;base64,iVBORw0KGgo=", vendedor.usuarioId());
        sessaoAberta(loja.id(), vendedor.usuarioId());
        Usuario u = como(dono, () -> servico.excluirDados(dono, vendedor.usuarioId()));
        String semHifens = vendedor.usuarioId().toString().replace("-", "");
        assertThat(u.getNome()).isEqualTo("Usuário removido");
        assertThat(consultar(loja.id(), "SELECT nome, usuario, senha_hash, senha_provisoria, ultimo_acesso_em, foto FROM usuarios WHERE id = ?", vendedor.usuarioId()))
                .containsExactly("Usuário removido|removido-" + semHifens.substring(8) + "|null|t|null|null");
        assertThat(sessoesAbertas(vendedor.usuarioId())).isEmpty();
        assertThat(historicoDeUsuarios()).containsExactly(
                "usuario.dados_excluidos|" + vendedor.usuarioId() + "|{}|" + dono.usuarioId());
        // no histórico, o que a pessoa fez continua, como "Usuário removido"
        assertThat(como(dono, () -> servico.historico(dono))).extracting(ItemDoHistorico::oQue).contains("Dados do usuário excluídos (LGPD): Usuário removido");
    }

    @Test
    void excluirOsDadosSoODonoSoDeQuemEstaDesativado() {
        recusa(() -> como(dono, () -> servico.excluirDados(dono, vendedor.usuarioId())), 403, "Desative o usuário antes de excluir os dados dele.");
        DadosDeTeste.desativarUsuario(loja.id(), vendedor.usuarioId());
        recusa(() -> como(adm, () -> servico.excluirDados(adm, vendedor.usuarioId())), 403, "Excluir os dados de um usuário desativado (LGPD): só o Dono.");
        // o Adm. Sup também pode
        assertThat(como(suporte, () -> servico.excluirDados(suporte, vendedor.usuarioId())).getNome()).isEqualTo("Usuário removido");
    }
}
