package com.saasluanmori.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.saasluanmori.domain.Papel;
import com.saasluanmori.teste.DadosDeTeste;
import com.saasluanmori.teste.DadosDeTeste.LojaDeTeste;
import com.saasluanmori.teste.TesteComBanco;
import jakarta.servlet.http.Cookie;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.sql.SQLException;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.InvalidDataAccessResourceUsageException;
import org.springframework.mock.web.MockCookie;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * A rede de segurança de toda tela ({@link NegacaoDoBanco}): a negação do banco (a trava de usuários, o RLS ou um
 * GRANT) chega como 403 "Você não tem permissão para fazer isso.", como no servidor antigo; os outros erros continuam
 * sendo erros (500). As rotas deste teste só jogam o erro, como se a gravação tivesse sido negada.
 */
@AutoConfigureMockMvc
@Import(NegacaoDoBancoTest.Rotas.class)
class NegacaoDoBancoTest extends TesteComBanco {

    @RestController
    static class Rotas {

        @PostMapping("/teste-negacao/rls")
        void rls() {
            throw new InvalidDataAccessResourceUsageException("gravação negada", new SQLException("ERROR: new row violates row-level security policy", "42501"));
        }

        @PostMapping("/teste-negacao/trava")
        void trava() {
            throw new DataIntegrityViolationException("gravação negada", new SQLException("ERROR: usuarios: só um Dono mexe em outro Dono", "P0001"));
        }

        @PostMapping("/teste-negacao/outro")
        void outro() {
            throw new DataIntegrityViolationException("chave repetida", new SQLException("duplicate key value violates unique constraint", "23505"));
        }
    }

    @Autowired
    private MockMvc mvc;

    @Autowired
    private PasswordEncoder senhas;

    private LojaDeTeste loja;
    private Cookie ana;
    private String token;

    @BeforeEach
    void entrar() throws Exception {
        loja = DadosDeTeste.novaLoja("Pet Shop da Ana");
        DadosDeTeste.novoUsuario(loja.id(), "ana", "Ana Paula", Papel.DONO, senhas.encode("senha-da-ana-1"), false);
        MvcResult r = mvc.perform(doMesmoSite(post("/entrar")).param("loja", loja.subdominio()).param("usuario", "ana").param("senha", "senha-da-ana-1")).andReturn();
        ana = new Cookie("sessao", ((MockCookie) r.getResponse().getCookie("sessao")).getValue());
        String html = mvc.perform(get("/usuarios").cookie(ana)).andReturn().getResponse().getContentAsString();
        Matcher m = Pattern.compile("X-CSRF-TOKEN&quot;:&quot;([^&]+)&quot;").matcher(html);
        assertThat(m.find()).isTrue();
        token = m.group(1);
    }

    private static MockHttpServletRequestBuilder doMesmoSite(MockHttpServletRequestBuilder r) {
        return r.header("Host", "localhost").header("Origin", "http://localhost").with(req -> {
            req.setRemoteAddr("10.80.0.1");
            return req;
        });
    }

    private MvcResult pedir(String rota, boolean htmx) throws Exception {
        MockHttpServletRequestBuilder r = doMesmoSite(post(rota)).cookie(ana).header("X-CSRF-TOKEN", token);
        if (htmx) {
            r.header("HX-Request", "true");
        }
        return mvc.perform(r).andReturn();
    }

    @Test
    void numPedidoDoHtmxNadaETrocadoEAMensagemVemNoCabecalho() throws Exception {
        for (String rota : new String[] {"/teste-negacao/rls", "/teste-negacao/trava"}) {
            MvcResult r = pedir(rota, true);
            assertThat(r.getResponse().getStatus()).isEqualTo(403);
            assertThat(r.getResponse().getHeader("HX-Reswap")).isEqualTo("none");
            assertThat(URLDecoder.decode(r.getResponse().getHeader("X-Recusa"), StandardCharsets.UTF_8)).isEqualTo("Você não tem permissão para fazer isso.");
            assertThat(r.getResponse().getHeader("X-Recusa")).doesNotContain("+", " ");
        }
    }

    @Test
    void numaPaginaInteiraEO403() throws Exception {
        assertThat(pedir("/teste-negacao/rls", false).getResponse().getStatus()).isEqualTo(403);
    }

    @Test
    void osOutrosErrosContinuamSendoErros() {
        // sem tratamento, o erro sobe (no servidor de verdade, a página de erro do 500)
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> pedir("/teste-negacao/outro", true)).hasRootCauseInstanceOf(SQLException.class);
    }
}
