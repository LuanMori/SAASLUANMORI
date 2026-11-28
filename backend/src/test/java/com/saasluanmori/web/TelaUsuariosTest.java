package com.saasluanmori.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.saasluanmori.domain.Papel;
import com.saasluanmori.teste.BancoDeTeste;
import com.saasluanmori.teste.DadosDeTeste;
import com.saasluanmori.teste.DadosDeTeste.LojaDeTeste;
import com.saasluanmori.teste.TesteComBanco;
import jakarta.servlet.http.Cookie;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.mock.web.MockCookie;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * A aba Usuários de ponta a ponta no servidor ({@code legacy/web/src/painel/TelaUsuarios.tsx};
 * {@code docs/migracao/01-MAPA-DE-TELAS.md} §13): a equipe com as ações de cada linha, o que cada papel pode fazer, o
 * histórico, as janelas de cadastrar, editar, criar a senha provisória e excluir os dados, os avisos de cada campo, as
 * respostas que fecham ou trocam a janela, quem pode, o texto escapado e o CSRF.
 */
@AutoConfigureMockMvc
class TelaUsuariosTest extends TesteComBanco {

    private static final AtomicInteger IPS = new AtomicInteger(10);
    private static final String ORIGEM = "http://localhost";

    @Autowired
    private MockMvc mvc;

    @Autowired
    private PasswordEncoder senhas;

    private LojaDeTeste loja;
    private UUID bruno;
    private UUID carla;
    private UUID anaId;
    private Cookie ana;
    private String tokenDaAna;

    @BeforeEach
    void cadastrar() throws Exception {
        loja = DadosDeTeste.novaLoja("Pet Shop da Ana");
        anaId = DadosDeTeste.novoUsuario(loja.id(), "ana", "Ana Paula", Papel.DONO, senhas.encode("senha-da-ana-1"), false);
        DadosDeTeste.novoUsuario(loja.id(), "caio", "Caio", Papel.ADMINISTRADOR, senhas.encode("senha-do-caio-1"), false);
        bruno = DadosDeTeste.novoUsuario(loja.id(), "bruno", "Bruno", Papel.VENDEDOR, senhas.encode("senha-do-bruno-1"), false);
        carla = DadosDeTeste.novoUsuario(loja.id(), "carla", "Carla", Papel.VENDEDOR, senhas.encode("senha-da-carla-1"), false);
        DadosDeTeste.desativarUsuario(loja.id(), carla);
        ana = entrar("ana", "senha-da-ana-1");
        tokenDaAna = token(pagina("/usuarios", ana));
    }

    private MockHttpServletRequestBuilder doMesmoSite(MockHttpServletRequestBuilder r) {
        return r.header("Host", "localhost").header("Origin", ORIGEM).with(req -> {
            req.setRemoteAddr("10.70.0." + IPS.incrementAndGet());
            return req;
        });
    }

    /** Um pedido do HTMX: com o cabeçalho dele e o token de CSRF do {@code hx-headers}. */
    private MockHttpServletRequestBuilder htmx(MockHttpServletRequestBuilder r, Cookie sessao, String token) {
        return doMesmoSite(r).cookie(sessao).header("HX-Request", "true").header("X-CSRF-TOKEN", token);
    }

    private Cookie entrar(String usuario, String senha) throws Exception {
        MvcResult r = mvc.perform(doMesmoSite(post("/entrar")).param("loja", loja.subdominio()).param("usuario", usuario).param("senha", senha))
                .andExpect(status().isFound())
                .andReturn();
        MockCookie c = (MockCookie) r.getResponse().getCookie("sessao");
        assertThat(c).isNotNull();
        return new Cookie("sessao", c.getValue());
    }

    private String pagina(String endereco, Cookie sessao) throws Exception {
        return mvc.perform(get(endereco).cookie(sessao)).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
    }

    private static String token(String html) {
        Matcher m = Pattern.compile("X-CSRF-TOKEN&quot;:&quot;([^&]+)&quot;").matcher(html);
        assertThat(m.find()).as("token de CSRF na página").isTrue();
        return m.group(1);
    }

    /** O HTML sem as quebras de linha e a indentação do modelo (o navegador também não as mostra). */
    private static String junto(String html) {
        return html.replaceAll(">\\s+<", "><").replaceAll("\\s+", " ");
    }

    private static String corpo(MvcResult r) throws Exception {
        return junto(r.getResponse().getContentAsString()).trim();
    }

    private MvcResult enviar(MockHttpServletRequestBuilder r, String... pares) throws Exception {
        MockHttpServletRequestBuilder p = htmx(r, ana, tokenDaAna);
        for (int i = 0; i < pares.length; i += 2) {
            p.param(pares[i], pares[i + 1]);
        }
        return mvc.perform(p).andReturn();
    }

    private String coluna(String sql, Object id) throws Exception {
        try (Connection c = BancoDeTeste.conectar(BancoDeTeste.DONO, BancoDeTeste.DONO_SENHA)) {
            c.setAutoCommit(false);
            try (PreparedStatement ps = c.prepareStatement("SELECT set_config('app.tenant_id', ?, true)")) {
                ps.setString(1, loja.id().toString());
                ps.execute();
            }
            try (PreparedStatement ps = c.prepareStatement(sql)) {
                ps.setObject(1, id);
                try (ResultSet rs = ps.executeQuery()) {
                    assertThat(rs.next()).isTrue();
                    String v = rs.getString(1);
                    c.rollback();
                    return v;
                }
            }
        }
    }

    // ---------------------------------------------------------------- a aba

    @Test
    void aAbaComAEquipeAMatrizEOHistorico() throws Exception {
        String html = junto(pagina("/usuarios", ana));
        assertThat(html).contains(
                "<main class=\"painel-conteudo\" aria-label=\"Usuários\"><div class=\"rel us\">",
                "<header class=\"vg-topo\"><div><h1>Usuários</h1><p class=\"suave\">Quem pode entrar nesta loja e o que cada um pode fazer. Cada pessoa tem o próprio usuário e senha.</p></div>"
                        + "<button type=\"button\" class=\"botao botao-primario\" hx-target=\"closest .us\" hx-swap=\"beforeend\" data-abre-janela data-foco=\"novo-usuario\" hx-get=\"/usuarios/novo\">+ Novo usuário</button></header>",
                "<p id=\"us-aviso\" data-aviso-da-parte hidden></p><p id=\"us-erro\" data-erro-da-parte hidden></p>",
                "<section class=\"card card-plano\" aria-labelledby=\"us-lista-titulo\"><div class=\"card-cabeca\"><h2 id=\"us-lista-titulo\">Equipe da loja</h2><span class=\"suave\">3 ativos</span></div>",
                "<thead><tr><th>Nome</th><th>Usuário</th><th>Papel</th><th>Situação</th><th>Último acesso</th><th><span class=\"sr-only\">Ações</span></th></tr></thead>",
                "<td data-rotulo=\"Nome\">Ana Paula<small class=\"suave\"> (você)</small></td><td data-rotulo=\"Usuário\" class=\"mono\">ana</td><td data-rotulo=\"Papel\">Dono</td>"
                        + "<td data-rotulo=\"Situação\"><span class=\"us-situacao us-ativo\">Ativo</span></td>",
                "<p class=\"card-rodape\">Desativar tira o acesso na hora (as sessões abertas terminam) e mantém o histórico. Para trocar a sua própria senha, use a aba Meu usuário (ou clique no seu nome, no canto de baixo da barra lateral).</p>",
                "<section class=\"card card-plano\" aria-labelledby=\"us-perm-titulo\"><div class=\"card-cabeca\"><h2 id=\"us-perm-titulo\">O que cada papel pode fazer</h2>"
                        + "<button type=\"button\" class=\"link\" aria-expanded=\"false\" data-ver-permissoes>Ver</button></div><template data-permissoes>",
                "<thead><tr><th>Permissão</th><th class=\"numero\">Dono</th><th class=\"numero\">Administrador</th><th class=\"numero\">Vendedor</th><th class=\"numero\">Personalizado</th></tr></thead>",
                "<tr><td data-rotulo=\"Permissão\">Vender na Frente de caixa</td><td class=\"numero\" data-rotulo=\"Dono\"><span aria-label=\"pode\">✓</span></td>"
                        + "<td class=\"numero\" data-rotulo=\"Administrador\"><span aria-label=\"pode\">✓</span></td><td class=\"numero\" data-rotulo=\"Vendedor\"><span aria-label=\"pode\">✓</span></td>"
                        + "<td class=\"numero\" data-rotulo=\"Personalizado\"><span class=\"suave\" aria-label=\"se marcada\">se marcada</span></td></tr>",
                "<tr><td data-rotulo=\"Permissão\">Ferramentas do Adm. Sup (atualizações, ajustes, visões e manutenção)</td><td class=\"numero\" data-rotulo=\"Dono\"><span class=\"suave\" aria-label=\"não pode\">—</span></td>",
                "<div class=\"card-cabeca\"><h2 id=\"us-hist-titulo\">Histórico</h2><span class=\"suave\">Quem fez o quê (últimos 40 registros)</span></div>",
                "<thead><tr><th>Quando</th><th>Quem</th><th>O quê</th></tr></thead>",
                "<td data-rotulo=\"Quem\">Ana Paula</td><td data-rotulo=\"O quê\">Entrou no sistema</td>",
                "<script src=\"/js/janela.js\"></script><script src=\"/js/formulario.js\"></script><script src=\"/js/usuarios.js\"></script>");
        // ativos primeiro e por nome; a Carla (desativada) no fim, com "Excluir dados"
        assertThat(html.indexOf(">Ana Paula<")).isLessThan(html.indexOf(">Bruno<"));
        assertThat(html.indexOf(">Bruno<")).isLessThan(html.indexOf(">Caio<"));
        assertThat(html.indexOf(">Caio<")).isLessThan(html.indexOf(">Carla<"));
        assertThat(html).contains("<tr class=\"us-inativo\"><td data-rotulo=\"Nome\">Carla</td>", "<span class=\"us-situacao us-desativado\">Desativado</span>",
                ">Reativar</button><button type=\"button\" class=\"link us-perigo\" hx-target=\"closest .us\" hx-swap=\"beforeend\" data-abre-janela aria-label=\"Excluir os dados de Carla\"");
        // as 31 permissões, e o item Usuários da barra marcado
        assertThat(html.split("<td data-rotulo=\"Permissão\">", -1)).hasSize(32);
        assertThat(html).containsPattern("class=\"nav active\" aria-current=\"page\" data-ir=\"/usuarios\"");
    }

    @Test
    void asAcoesDeCadaLinhaComoNaTelaAntiga() throws Exception {
        String html = junto(pagina("/usuarios", ana));
        // a própria linha: só Editar
        assertThat(html).containsPattern("<td data-rotulo=\"Ações\" class=\"us-acoes\"><button type=\"button\" class=\"link\"[^>]* aria-label=\"Editar Ana Paula\"[^>]*>Editar</button></td>");
        // o Bruno: Editar, Desativar e Nova senha, sem espaço entre eles
        assertThat(html).containsPattern("aria-label=\"Editar Bruno\"[^>]*>Editar</button><button type=\"button\" class=\"link\" hx-target=\"closest section\" hx-swap=\"outerHTML\" data-limpa-avisos aria-label=\"Desativar Bruno\" hx-post=\"/usuarios/"
                + bruno + "/desativar\" data-foco=\"ativo-" + bruno + "\">Desativar</button><button type=\"button\" class=\"link\"[^>]* aria-label=\"Nova senha para Bruno\"");
        // o Administrador não mexe no Dono nem exclui dados
        Cookie caio = entrar("caio", "senha-do-caio-1");
        String doCaio = junto(pagina("/usuarios", caio));
        assertThat(doCaio).containsPattern("<td data-rotulo=\"Ações\" class=\"us-acoes\"></td>");
        assertThat(doCaio).doesNotContain("Editar Ana Paula", "Excluir os dados de Carla");
        assertThat(doCaio).contains("aria-label=\"Reativar Carla\"");
    }

    @Test
    void quemNaoTemAPermissaoNaoVeAAbaNemAsJanelas() throws Exception {
        Cookie b = entrar("bruno", "senha-do-bruno-1");
        String html = junto(pagina("/usuarios", b));
        assertThat(html).contains("<main class=\"painel-conteudo\" aria-label=\"Usuários\"></main>");
        String tokenDoBruno = token(html);
        MvcResult r = mvc.perform(htmx(get("/usuarios/novo"), b, tokenDoBruno)).andReturn();
        assertThat(r.getResponse().getStatus()).isEqualTo(403);
        assertThat(r.getResponse().getHeader("HX-Reswap")).isEqualTo("none");
        assertThat(corpo(r)).contains("<p id=\"us-aviso\" data-aviso-da-parte hidden hx-swap-oob=\"true\"></p>",
                "<p id=\"us-erro\" data-erro-da-parte class=\"alerta alerta-erro\" role=\"alert\" hx-swap-oob=\"true\">Cadastrar, alterar e desativar usuários: só o Dono ou o Administrador.</p>");
        // o recarregar da lista: a aba fica só com o erro (o "bloqueado" do React)
        MvcResult listas = mvc.perform(htmx(get("/usuarios/listas"), b, tokenDoBruno)).andReturn();
        assertThat(listas.getResponse().getStatus()).isEqualTo(403);
        assertThat(corpo(listas)).contains("<div class=\"rel us\" hx-swap-oob=\"outerHTML:.us\"><header class=\"vg-topo\"><div><h1>Usuários</h1>",
                "</div></header><p class=\"alerta alerta-erro\" role=\"alert\">Cadastrar, alterar e desativar usuários: só o Dono ou o Administrador.</p></div>");
    }

    @Test
    void oTextoDaPessoaVemEscapado() throws Exception {
        DadosDeTeste.novoUsuario(loja.id(), "ze", "<b>Zé</b> & cia", Papel.VENDEDOR, null, false);
        String html = pagina("/usuarios", ana);
        assertThat(html).contains("&lt;b&gt;Zé&lt;/b&gt; &amp; cia").doesNotContain("<b>Zé</b>");
    }

    // ---------------------------------------------------------------- cadastrar

    @Test
    void aJanelaNovoUsuarioComOVendedorMarcadoEASenhaSorteada() throws Exception {
        String html = corpo(enviar(get("/usuarios/novo")));
        assertThat(html).startsWith("<div class=\"modal-fundo\"><div class=\"modal-caixa\" role=\"dialog\" aria-modal=\"true\" aria-labelledby=\"us-janela-titulo\">"
                + "<h2 id=\"us-janela-titulo\" class=\"modal-titulo\">Novo usuário</h2>");
        assertThat(html).contains(
                "<p class=\"modal-sub\">A pessoa entra com o usuário e a senha provisória; no primeiro acesso ela cria a própria senha.</p>",
                "<div class=\"campo\"><label for=\"us-nome\">Nome</label><input id=\"us-nome\" name=\"nome\" maxlength=\"120\" autocomplete=\"off\"><span id=\"us-erro-nome\" hidden></span></div>",
                "<input id=\"us-login\" name=\"usuario\" maxlength=\"40\" autocapitalize=\"none\" spellcheck=\"false\" placeholder=\"ex.: maria.silva\" autocomplete=\"off\" data-minusculas>",
                "<fieldset class=\"us-papel\"><legend>Papel</legend><div class=\"us-papel-opcoes\"><label class=\"us-papel-cartao us-papel-on\"><input type=\"radio\" name=\"papel\" value=\"vendedor\" checked=\"checked\">"
                        + "<span class=\"us-papel-texto\"><b>Vendedor</b><small>Vender na Frente de caixa, abrir e fechar o caixa, cadastrar e consultar clientes e cadastrar produto novo.</small></span></label>"
                        + "<label class=\"us-papel-cartao\"><input type=\"radio\" name=\"papel\" value=\"personalizado\"><span class=\"us-papel-texto\"><b>Personalizado</b><small>Você escolhe o que a pessoa acessa, tela por tela.</small></span></label></div>"
                        + "<span id=\"us-erro-papel\" hidden></span></fieldset>",
                "<p class=\"modal-dica\">O Dono e o Administrador são cadastrados pelo suporte (Adm. Sup), na implantação do sistema.</p><template data-acesso><fieldset class=\"us-acesso\">",
                "<div class=\"us-acesso-tela\" role=\"group\" aria-label=\"Frente de caixa\"><label class=\"us-acesso-nome\"><input type=\"checkbox\" name=\"permissoes\" value=\"vender\" data-acesso-da-tela aria-describedby=\"us-acesso-0\">Frente de caixa</label>"
                        + "<small id=\"us-acesso-0\" class=\"us-acesso-desc\">Vender na Frente de caixa</small><div class=\"us-acesso-extras\"><label class=\"us-acesso-off\"><input type=\"checkbox\" name=\"permissoes\" value=\"desconto.acima_do_limite\" disabled=\"disabled\">Dar desconto acima do limite da loja sem pedir senha</label>",
                "<div class=\"us-acesso-tela\" role=\"group\" aria-label=\"Produtos e estoque\"><span class=\"us-acesso-nome us-acesso-de-todos\">Produtos e estoque</span><small id=\"us-acesso-2\" class=\"us-acesso-desc\">Todos consultam os produtos e o estoque.</small>"
                        + "<div class=\"us-acesso-extras\"><label><input type=\"checkbox\" name=\"permissoes\" value=\"produtos.cadastrar\">Cadastrar produto novo</label>",
                "<div class=\"us-acesso-tela\" role=\"group\" aria-label=\"Compras\"><label class=\"us-acesso-nome\"><input type=\"checkbox\" name=\"permissoes\" value=\"compras\" data-acesso-da-tela>Compras</label></div>",
                "<span id=\"us-erro-permissoes\" hidden></span></fieldset></template>",
                "<button type=\"button\" class=\"botao\" hx-target=\"#us-senha\" hx-swap=\"outerHTML\" hx-get=\"/usuarios/senha-provisoria?campo=us-senha\">Gerar</button></div>"
                        + "<span class=\"modal-dica\">Pelo menos 8 caracteres. A pessoa troca no primeiro acesso.</span><span id=\"us-erro-senha\" hidden></span></div>",
                "<p id=\"us-alerta\" data-alerta hidden></p><div class=\"modal-acoes\"><button type=\"submit\" class=\"botao botao-primario\">Cadastrar</button><button type=\"button\" class=\"botao\" data-fechar>Cancelar</button></div>");
        assertThat(html).containsPattern("<input id=\"us-senha\" name=\"senha\" value=\"[a-hjkmnp-z2-9]{10}\" autocomplete=\"new-password\" spellcheck=\"false\" maxlength=\"128\" class=\"mono\">");
        assertThat(html).doesNotContain("us-papel-grupo", "modal-larga");
    }

    @Test
    void oAdmSupCadastraTambemODonoEOAdministrador() throws Exception {
        String login = "sup" + UUID.randomUUID().toString().substring(0, 8);
        DadosDeTeste.novoSuporte(login, senhas.encode("senha-do-suporte-1"));
        Cookie sup = entrar(login, "senha-do-suporte-1");
        String html = corpo(mvc.perform(htmx(get("/usuarios/novo"), sup, token(pagina("/usuarios", sup)))).andReturn());
        assertThat(html).contains("<p class=\"us-papel-grupo\">Só o suporte, na implantação</p><div class=\"us-papel-opcoes\"><label class=\"us-papel-cartao\"><input type=\"radio\" name=\"papel\" value=\"dono\">"
                + "<span class=\"us-papel-texto\"><b>Dono</b><small>Tudo na loja.</small></span></label><label class=\"us-papel-cartao\"><input type=\"radio\" name=\"papel\" value=\"administrador\">"
                + "<span class=\"us-papel-texto\"><b>Administrador</b><small>Tudo, menos o que é só do Dono.</small></span></label></div>");
        assertThat(html).doesNotContain("O Dono e o Administrador são cadastrados pelo suporte");
    }

    @Test
    void cadastrarComOsAvisosDaTelaSemMexerNoAvisoGeral() throws Exception {
        MvcResult r = enviar(post("/usuarios"), "nome", "M", "usuario", "Maria Souza", "papel", "vendedor", "senha", "123");
        assertThat(r.getResponse().getStatus()).isEqualTo(422);
        assertThat(corpo(r)).contains(
                "<span id=\"us-erro-nome\" hx-swap-oob=\"true\" class=\"campo-erro\">Informe o nome da pessoa.</span>",
                "<span id=\"us-erro-usuario\" hx-swap-oob=\"true\" class=\"campo-erro\">O usuário (login) tem de 2 a 40 letras minúsculas ou números, sem espaço (pode ter ponto, hífen e _).</span>",
                "<span id=\"us-erro-papel\" hx-swap-oob=\"true\" hidden=\"hidden\"></span>",
                "<span id=\"us-erro-senha\" hx-swap-oob=\"true\" class=\"campo-erro\">A senha precisa ter pelo menos 8 caracteres.</span>");
        // o aviso geral fica como estava, e o marcador das funções só existe com o Personalizado
        assertThat(corpo(r)).doesNotContain("us-alerta", "us-erro-permissoes");
        MvcResult p = enviar(post("/usuarios"), "nome", "Gil Souza", "usuario", "gil", "papel", "personalizado", "senha", "senha-forte-123");
        assertThat(p.getResponse().getStatus()).isEqualTo(422);
        assertThat(corpo(p)).contains("<span id=\"us-erro-permissoes\" hx-swap-oob=\"true\" class=\"campo-erro\">Marque pelo menos uma função para o Personalizado.</span>");
    }

    @Test
    void cadastrouAJanelaViraUsuarioCriadoComALoginEASenha() throws Exception {
        MvcResult r = enviar(post("/usuarios"), "nome", "  Joana   Souza ", "usuario", "Joana.Souza", "papel", "personalizado", "senha", "senha-forte-123",
                "permissoes", "clientes.cpf", "permissoes", "clientes");
        assertThat(r.getResponse().getStatus()).isEqualTo(200);
        assertThat(r.getResponse().getHeader("HX-Retarget")).isEqualTo("closest .modal-fundo");
        assertThat(r.getResponse().getHeader("HX-Reswap")).isEqualTo("outerHTML");
        assertThat(corpo(r)).isEqualTo("<div class=\"modal-fundo\" data-ao-fechar=\"/usuarios/listas\"><div class=\"modal-caixa\" role=\"dialog\" aria-modal=\"true\" aria-labelledby=\"us-janela-titulo\">"
                + "<h2 id=\"us-janela-titulo\" class=\"modal-titulo\">Usuário criado</h2><div class=\"modal-form\"><p class=\"modal-sub\">Entregue para <strong>Joana Souza</strong> o usuário "
                + "<strong class=\"mono\">joana.souza</strong> e a senha provisória abaixo. No primeiro acesso, a pessoa cria a própria senha (esta deixa de valer).</p>"
                + "<p class=\"us-senha-mostrada mono\" aria-label=\"Senha provisória\">senha-forte-123</p><div class=\"modal-acoes\"><button type=\"button\" class=\"botao botao-primario\" data-fechar>Pronto</button></div></div></div></div>");
        // a lista recarrega quando a janela fecha
        String listas = corpo(enviar(get("/usuarios/listas")));
        assertThat(listas).contains("<section class=\"card card-plano\" aria-labelledby=\"us-lista-titulo\" hx-swap-oob=\"outerHTML:section[aria-labelledby=us-lista-titulo]\">",
                "<td data-rotulo=\"Papel\">Personalizado<small class=\"suave\"> · 2 funções</small></td>", "<span class=\"us-situacao us-senha\">Senha provisória</span>",
                "<section class=\"card card-plano\" aria-labelledby=\"us-hist-titulo\" hx-swap-oob=\"outerHTML:section[aria-labelledby=us-hist-titulo]\">",
                "Usuário criado: Joana Souza (Personalizado • 2 funções)");
        assertThat(listas).doesNotContain("us-aviso", "us-erro");
    }

    @Test
    void cadastrarRecusadoPeloServidorMarcaOCampoEOAvisoGeral() throws Exception {
        MvcResult r = enviar(post("/usuarios"), "nome", "Outro Bruno", "usuario", "BRUNO", "papel", "vendedor", "senha", "senha-forte-123");
        assertThat(r.getResponse().getStatus()).isEqualTo(409);
        assertThat(corpo(r)).contains("<span id=\"us-erro-usuario\" hx-swap-oob=\"true\" class=\"campo-erro\">Já usado nesta loja.</span>",
                "<span id=\"us-erro-nome\" hx-swap-oob=\"true\" hidden=\"hidden\"></span>",
                "<p id=\"us-alerta\" hx-swap-oob=\"true\" data-alerta class=\"alerta alerta-erro\" role=\"alert\">Já existe o usuário &quot;bruno&quot; nesta loja. Escolha outro login.</p>");
        // um Administrador mandado à mão: só pelo suporte
        MvcResult adm = enviar(post("/usuarios"), "nome", "Novo Adm", "usuario", "novoadm", "papel", "administrador", "senha", "senha-forte-123");
        assertThat(adm.getResponse().getStatus()).isEqualTo(403);
        assertThat(corpo(adm)).contains("<span id=\"us-erro-papel\" hx-swap-oob=\"true\" class=\"campo-erro\">O Dono e o Administrador só são cadastrados pelo suporte (Adm. Sup), na implantação do sistema.</span>",
                "role=\"alert\">O Dono e o Administrador só são cadastrados pelo suporte (Adm. Sup), na implantação do sistema.</p>");
    }

    @Test
    void gerarTrocaOCampoPorOutraSenha() throws Exception {
        String html = corpo(enviar(get("/usuarios/senha-provisoria").param("campo", "us-nova-senha")));
        assertThat(html).matches("<input id=\"us-nova-senha\" name=\"senha\" value=\"[a-hjkmnp-z2-9]{10}\" autocomplete=\"new-password\" spellcheck=\"false\" maxlength=\"128\" class=\"mono\">");
        assertThat(corpo(enviar(get("/usuarios/senha-provisoria").param("campo", "outro")))).startsWith("<input id=\"us-senha\" ");
    }

    // ---------------------------------------------------------------- editar

    @Test
    void aJanelaDeEditarGuardaOQueMostrouEMandaSoOQueMudou() throws Exception {
        String janela = corpo(enviar(get("/usuarios/" + bruno + "/editar")));
        assertThat(janela).contains("<h2 id=\"us-janela-titulo\" class=\"modal-titulo\">Editar Bruno</h2>",
                "<input type=\"hidden\" name=\"nome-antes\" value=\"Bruno\"><input type=\"hidden\" name=\"papel-antes\" value=\"vendedor\">",
                "<div class=\"campo\"><label for=\"us-ed-nome\">Nome</label><input id=\"us-ed-nome\" name=\"nome\" value=\"Bruno\" maxlength=\"120\" autocomplete=\"off\"></div>",
                "<p class=\"modal-dica\">O usuário (login) <span class=\"mono\">bruno</span> não muda.</p>",
                "<button type=\"submit\" class=\"botao botao-primario\">Salvar</button>");
        assertThat(janela).doesNotContain("us-erro-papel", "us-erro-permissoes");
        // nada mudou: a resposta vazia fecha a janela, sem aviso
        MvcResult nada = enviar(post("/usuarios/" + bruno), "nome-antes", "Bruno", "papel-antes", "vendedor", "nome", " Bruno ", "papel", "vendedor");
        assertThat(nada.getResponse().getStatus()).isEqualTo(200);
        assertThat(nada.getResponse().getHeader("HX-Retarget")).isEqualTo("closest .modal-fundo");
        assertThat(corpo(nada).trim()).isEmpty();
        // outro nome: o aviso, a equipe e o histórico de novo; o erro do alto fica como estava
        MvcResult r = enviar(post("/usuarios/" + bruno), "nome-antes", "Bruno", "papel-antes", "vendedor", "nome", "Bruno Lima", "papel", "vendedor");
        assertThat(r.getResponse().getStatus()).isEqualTo(200);
        assertThat(corpo(r)).contains("<p id=\"us-aviso\" data-aviso-da-parte class=\"alerta\" role=\"status\" hx-swap-oob=\"true\">Bruno Lima: alterações salvas.</p>",
                "hx-swap-oob=\"outerHTML:section[aria-labelledby=us-lista-titulo]\"", "Usuário alterado: Bruno Lima");
        assertThat(corpo(r)).doesNotContain("us-erro");
        assertThat(coluna("SELECT nome FROM usuarios WHERE id = ?", bruno)).isEqualTo("Bruno Lima");
    }

    @Test
    void editarUmPersonalizadoMostraOAcessoEARecusaVaiNoAvisoGeral() throws Exception {
        DadosDeTeste.executar(loja.id().toString(), "UPDATE usuarios SET papel = 'personalizado', permissoes = ? WHERE id = ?", new String[] {"compras", "clientes.cpf"}, bruno);
        String janela = corpo(enviar(get("/usuarios/" + bruno + "/editar")));
        // o CPF sem a tela Clientes não vale e não aparece marcado
        assertThat(janela).contains("<div class=\"modal-caixa modal-larga\"", "<input type=\"hidden\" name=\"permissoes-antes\" value=\"compras\">",
                "<div class=\"us-acesso-tela us-acesso-on\" role=\"group\" aria-label=\"Compras\"><label class=\"us-acesso-nome\"><input type=\"checkbox\" name=\"permissoes\" value=\"compras\" data-acesso-da-tela checked=\"checked\">Compras</label></div>",
                "<label class=\"us-acesso-off\"><input type=\"checkbox\" name=\"permissoes\" value=\"clientes.cpf\" disabled=\"disabled\">Ver o CPF completo do cliente</label>");
        assertThat(janela).doesNotContain("permissoes-antes\" value=\"clientes.cpf\"", "<template data-acesso><fieldset");
        // sem nenhuma função: a recusa do servidor no aviso geral da janela
        MvcResult r = enviar(post("/usuarios/" + bruno), "nome-antes", "Bruno", "papel-antes", "personalizado", "permissoes-antes", "compras", "nome", "Bruno",
                "papel", "personalizado");
        assertThat(r.getResponse().getStatus()).isEqualTo(400);
        assertThat(corpo(r)).isEqualTo("<p id=\"us-alerta\" hx-swap-oob=\"true\" data-alerta class=\"alerta alerta-erro\" role=\"alert\">Dados do usuário inválidos.</p>");
    }

    @Test
    void quemEditaASiMesmoNaoTemOsCartoesNemAsFuncoes() throws Exception {
        String janela = corpo(enviar(get("/usuarios/" + anaId + "/editar")));
        assertThat(janela).contains("<label class=\"us-papel-cartao us-papel-off\"><input type=\"radio\" name=\"papel\" value=\"vendedor\" disabled=\"disabled\">",
                "<p class=\"modal-dica\">Ninguém muda o próprio papel nem as próprias funções. Peça a outro Dono.</p><p class=\"modal-dica\">O usuário (login)");
        // o papel atual marcado e desligado (o Thymeleaf não fixa a ordem desses dois atributos, que não muda nada na tela)
        assertThat(janela).containsPattern("<p class=\"us-papel-grupo\">Papel atual</p><div class=\"us-papel-opcoes\"><label class=\"us-papel-cartao us-papel-on us-papel-off\">"
                + "<input type=\"radio\" name=\"papel\" value=\"dono\" (checked=\"checked\" disabled=\"disabled\"|disabled=\"disabled\" checked=\"checked\")>");
        assertThat(janela).doesNotContain("data-acesso", "são cadastrados pelo suporte");
    }

    // ---------------------------------------------------------------- desativar e reativar

    @Test
    void desativarEReativarComOAvisoNoAlto() throws Exception {
        MvcResult r = enviar(post("/usuarios/" + bruno + "/desativar"));
        assertThat(r.getResponse().getStatus()).isEqualTo(200);
        String html = corpo(r).trim();
        assertThat(html).startsWith("<section class=\"card card-plano\" aria-labelledby=\"us-lista-titulo\"><div class=\"card-cabeca\">");
        assertThat(html).contains("<p id=\"us-aviso\" data-aviso-da-parte class=\"alerta\" role=\"status\" hx-swap-oob=\"true\">Bruno foi desativado. As sessões abertas dele terminaram.</p>",
                "<p id=\"us-erro\" data-erro-da-parte hidden hx-swap-oob=\"true\"></p>", "Usuário desativado: Bruno", "aria-label=\"Reativar Bruno\"");
        assertThat(corpo(enviar(post("/usuarios/" + bruno + "/reativar")))).contains(">Bruno foi reativado.</p>");
        // recusa: o aviso some e o erro aparece no alto; nada mais muda
        MvcResult eu = enviar(post("/usuarios/" + anaId + "/desativar"));
        assertThat(eu.getResponse().getStatus()).isEqualTo(403);
        assertThat(eu.getResponse().getHeader("HX-Reswap")).isEqualTo("none");
        assertThat(corpo(eu)).isEqualTo("<p id=\"us-aviso\" data-aviso-da-parte hidden hx-swap-oob=\"true\"></p>"
                + "<p id=\"us-erro\" data-erro-da-parte class=\"alerta alerta-erro\" role=\"alert\" hx-swap-oob=\"true\">Você não pode desativar o seu próprio usuário.</p>");
        // um endereço que não é de ninguém
        MvcResult ninguem = enviar(post("/usuarios/nao-e-um-id/desativar"));
        assertThat(ninguem.getResponse().getStatus()).isEqualTo(404);
        assertThat(corpo(ninguem)).contains(">Usuário não encontrado.</p>");
    }

    // ---------------------------------------------------------------- senha provisória nova

    @Test
    void novaSenhaComAsRegrasDaTelaEDepoisASenhaParaEntregar() throws Exception {
        String janela = corpo(enviar(get("/usuarios/" + bruno + "/senha")));
        assertThat(janela).contains("<h2 id=\"us-janela-titulo\" class=\"modal-titulo\">Nova senha para Bruno</h2>",
                "<p class=\"modal-sub\">A senha atual deixa de valer, o bloqueio por senhas erradas some e as sessões abertas dele terminam.</p>",
                "<label for=\"us-nova-senha\">Senha provisória</label>", "<button type=\"submit\" class=\"botao botao-primario\">Criar senha provisória</button>");
        MvcResult recusa = enviar(post("/usuarios/" + bruno + "/senha"), "senha", "bruno-123-x");
        assertThat(recusa.getResponse().getStatus()).isEqualTo(422);
        assertThat(corpo(recusa)).isEqualTo("<p id=\"us-alerta\" hx-swap-oob=\"true\" data-alerta class=\"alerta alerta-erro\" role=\"alert\">A senha não pode ter o seu usuário ou o seu nome.</p>");
        MvcResult r = enviar(post("/usuarios/" + bruno + "/senha"), "senha", "nova-senha-da-loja");
        assertThat(r.getResponse().getStatus()).isEqualTo(200);
        assertThat(corpo(r)).contains("<h2 id=\"us-janela-titulo\" class=\"modal-titulo\">Senha provisória criada</h2>", "Entregue para <strong>Bruno</strong> o usuário <strong class=\"mono\">bruno</strong>",
                "aria-label=\"Senha provisória\">nova-senha-da-loja</p>");
        assertThat(senhas.matches("nova-senha-da-loja", coluna("SELECT senha_hash FROM usuarios WHERE id = ?", bruno))).isTrue();
        // a própria senha não é por aqui
        MvcResult minha = enviar(post("/usuarios/" + anaId + "/senha"), "senha", "nova-senha-da-loja");
        assertThat(minha.getResponse().getStatus()).isEqualTo(403);
        assertThat(corpo(minha)).contains("role=\"alert\">Para a sua própria senha, use “Trocar minha senha”.</p>");
    }

    // ---------------------------------------------------------------- excluir os dados

    @Test
    void excluirOsDadosDeQuemEstaDesativado() throws Exception {
        String janela = corpo(enviar(get("/usuarios/" + carla + "/excluir-dados")));
        assertThat(janela).contains("<h2 id=\"us-janela-titulo\" class=\"modal-titulo\">Excluir os dados de Carla</h2><div class=\"modal-form\">",
                "Para atender um pedido da pessoa (LGPD): o nome, o login e a senha são apagados e não dá para desfazer. O que ela fez continua no histórico, como “Usuário removido”.",
                "<button type=\"button\" class=\"botao botao-perigo\" hx-swap=\"none\" data-salvando=\"Excluindo…\" hx-post=\"/usuarios/" + carla + "/excluir-dados\">Excluir os dados</button>");
        MvcResult r = enviar(post("/usuarios/" + carla + "/excluir-dados"));
        assertThat(r.getResponse().getStatus()).isEqualTo(200);
        assertThat(corpo(r)).contains(">Dados pessoais excluídos. O histórico continua, como “Usuário removido”.</p>", "Dados do usuário excluídos (LGPD): Usuário removido");
        assertThat(coluna("SELECT nome FROM usuarios WHERE id = ?", carla)).isEqualTo("Usuário removido");
        // de quem está ativo, não
        MvcResult ativo = enviar(post("/usuarios/" + bruno + "/excluir-dados"));
        assertThat(ativo.getResponse().getStatus()).isEqualTo(403);
        assertThat(corpo(ativo)).contains("role=\"alert\">Desative o usuário antes de excluir os dados dele.</p>");
    }

    // ---------------------------------------------------------------- CSRF

    @Test
    void semOTokenDeCsrfNadaMuda() throws Exception {
        MvcResult r = mvc.perform(doMesmoSite(post("/usuarios/" + bruno + "/desativar")).cookie(ana).header("HX-Request", "true")).andReturn();
        assertThat(r.getResponse().getStatus()).isEqualTo(403);
        assertThat(r.getResponse().getHeader("HX-Refresh")).isEqualTo("true");
        assertThat(coluna("SELECT ativo::text FROM usuarios WHERE id = ?", bruno)).isEqualTo("true");
    }
}
