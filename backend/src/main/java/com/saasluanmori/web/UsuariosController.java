package com.saasluanmori.web;

import com.saasluanmori.config.UsuarioLogado;
import com.saasluanmori.domain.Papel;
import com.saasluanmori.domain.Permissao;
import com.saasluanmori.domain.RegrasDoUsuario;
import com.saasluanmori.domain.RegrasDoUsuario.PedidoDeAlteracao;
import com.saasluanmori.domain.SenhaProvisoria;
import com.saasluanmori.domain.Usuario;
import com.saasluanmori.service.ErroDeRegra;
import com.saasluanmori.service.UsuarioService;
import jakarta.servlet.http.HttpServletResponse;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * A aba Usuários ({@code legacy/web/src/painel/TelaUsuarios.tsx}; {@code docs/migracao/01-MAPA-DE-TELAS.md} §13): a
 * equipe da loja, o que cada papel pode fazer, o histórico e as janelas de cadastrar, editar, criar a senha provisória
 * e excluir os dados. As ações vão pelo HTMX, como o React fazia (decisão T22):
 * <ul>
 *   <li>cadastrar e criar a senha provisória deram certo: a janela vira "Usuário criado" ou "Senha provisória criada",
 *       com a senha; a lista só recarrega quando ela fecha ({@code fechar()});</li>
 *   <li>editar e excluir os dados deram certo: a janela fecha, o aviso aparece e a equipe e o histórico recarregam; o
 *       erro que estava no alto continua ({@code fechar(mensagem)});</li>
 *   <li>desativar e reativar: o aviso, ou o erro no alto ({@code alternarAtivo});</li>
 *   <li>uma recusa na janela: os avisos voltam nos marcadores dela, e o que foi digitado fica nos campos.</li>
 * </ul>
 * As regras e a ordem das conferências ficam no {@link UsuarioService}; aqui ficam as conferências que a tela fazia antes
 * de mandar ({@link FormularioDeUsuario}) e a montagem da tela.
 */
@Controller
@RequestMapping("/usuarios")
public class UsuariosController {

    /** O campo escondido do token de CSRF não é um dado do usuário. */
    private static final String CAMPO_CSRF = "_csrf";

    /** Os scripts da aba: a janela por cima da tela, os formulários e os cartões e funções do usuário. */
    private static final List<String> SCRIPTS = List.of("/js/janela.js", "/js/formulario.js", "/js/usuarios.js");

    /** A janela inteira: onde a resposta entra quando ela vira outra ou fecha. */
    private static final String A_JANELA = "closest .modal-fundo";

    /** Os campos da senha provisória (na janela de cadastrar e na de criar a senha nova). */
    private static final List<String> CAMPOS_DA_SENHA = List.of("us-senha", "us-nova-senha");

    /** Os marcadores de aviso de cada campo da janela "Novo usuário". */
    private static final List<String> CAMPOS_DO_NOVO = List.of("nome", "usuario", "papel", "permissoes", "senha");

    private final Moldura moldura;
    private final UsuarioService usuarios;

    public UsuariosController(Moldura moldura, UsuarioService usuarios) {
        this.moldura = moldura;
        this.usuarios = usuarios;
    }

    @GetMapping
    public String tela(@AuthenticationPrincipal UsuarioLogado logado, Model modelo) {
        moldura.preencher(modelo, logado, Menu.Secao.USUARIOS);
        modelo.addAttribute("scripts", SCRIPTS);
        if (logado.pode(Permissao.USUARIOS)) {
            aba(modelo, logado, null, null);
            modelo.addAttribute("conteudo", "usuarios/usuarios");
        }
        return "painel";
    }

    // ---------------------------------------------------------------- cadastrar

    /** A janela "Novo usuário", com o Vendedor marcado e a senha provisória já sorteada. */
    @GetMapping("/novo")
    public String novo(@AuthenticationPrincipal UsuarioLogado logado, Model modelo, HttpServletResponse res) {
        if (!logado.pode(Permissao.USUARIOS)) {
            return recusaFora(res, modelo, usuarios.semPermissao());
        }
        List<Papel> opcoes = RegrasDoUsuario.papeisQuePodeCriar(logado.papel(), logado.permissoes());
        Papel papel = opcoes.contains(Papel.VENDEDOR) ? Papel.VENDEDOR : opcoes.isEmpty() ? Papel.VENDEDOR : opcoes.get(0);
        modelo.addAttribute("cartoes", TelaDeUsuarios.cartoesDaEquipe(opcoes, papel, false));
        modelo.addAttribute("outros", TelaDeUsuarios.outrosCartoes(opcoes, papel, false));
        modelo.addAttribute("rotuloDosOutros", opcoes.contains(Papel.DONO) ? "Só o suporte, na implantação" : "Papel atual");
        modelo.addAttribute("soPeloSuporte", opcoes.contains(Papel.DONO) ? null : TelaDeUsuarios.SO_PELO_SUPORTE);
        modelo.addAttribute("personalizado", papel == Papel.PERSONALIZADO);
        modelo.addAttribute("telas", TelaDeUsuarios.telasDoAcesso(logado, List.of()));
        modelo.addAttribute("senha", SenhaProvisoria.sortear());
        return "usuarios/janelas :: novo";
    }

    /** "Gerar": outra senha provisória sorteada no servidor (decisão T15), no lugar do campo. */
    @GetMapping("/senha-provisoria")
    public String senhaProvisoria(@RequestParam(defaultValue = "us-senha") String campo, Model modelo) {
        modelo.addAttribute("id", CAMPOS_DA_SENHA.contains(campo) ? campo : CAMPOS_DA_SENHA.get(0));
        modelo.addAttribute("valor", SenhaProvisoria.sortear());
        return "usuarios/janelas :: campoDaSenha";
    }

    @PostMapping
    public String criar(@AuthenticationPrincipal UsuarioLogado logado, @RequestParam MultiValueMap<String, String> corpo, Model modelo,
            HttpServletResponse res) {
        Map<String, List<String>> dados = dadosDe(corpo);
        Map<String, String> daTela = FormularioDeUsuario.conferirNovo(dados);
        if (!daTela.isEmpty()) {
            // como na tela antiga: os avisos de cada campo, e o aviso geral fica como estava
            return avisosDoNovo(res, modelo, 422, daTela, dados, false, null);
        }
        try {
            Usuario u = usuarios.criar(logado, dados);
            return criado(res, modelo, "Usuário criado", u, dados.get("senha").get(0));
        } catch (ErroDeRegra e) {
            return avisosDoNovo(res, modelo, e.status(), FormularioDeUsuario.porCampo(e.erros()), dados, true, e.getMessage());
        }
    }

    // ---------------------------------------------------------------- editar

    /** A janela "Editar <nome>", com o que a pessoa tem hoje. */
    @GetMapping("/{id}/editar")
    public String editar(@AuthenticationPrincipal UsuarioLogado logado, @PathVariable String id, Model modelo, HttpServletResponse res) {
        try {
            Usuario u = usuarios.buscar(logado, idDe(id));
            boolean ehEu = u.getId().equals(logado.usuarioId());
            List<Papel> podeCriar = RegrasDoUsuario.papeisQuePodeCriar(logado.papel(), logado.permissoes());
            // o papel atual sempre aparece; dar Dono ou Administrador, só o Adm. Sup
            List<Papel> opcoes = Papel.DE_LOJA.stream().filter(p -> p == u.getPapel() || podeCriar.contains(p)).toList();
            List<String> antes = TelaDeUsuarios.funcoesDaJanela(u.getPermissoes());
            modelo.addAttribute("u", u);
            modelo.addAttribute("ehEu", ehEu);
            modelo.addAttribute("cartoes", TelaDeUsuarios.cartoesDaEquipe(opcoes, u.getPapel(), ehEu));
            modelo.addAttribute("outros", TelaDeUsuarios.outrosCartoes(opcoes, u.getPapel(), ehEu));
            modelo.addAttribute("rotuloDosOutros", podeCriar.contains(Papel.DONO) ? "Só o suporte, na implantação" : "Papel atual");
            modelo.addAttribute("soPeloSuporte", !ehEu && !podeCriar.contains(Papel.DONO) ? TelaDeUsuarios.SO_PELO_SUPORTE : null);
            modelo.addAttribute("personalizado", u.getPapel() == Papel.PERSONALIZADO);
            modelo.addAttribute("telas", TelaDeUsuarios.telasDoAcesso(logado, antes));
            modelo.addAttribute("antes", antes);
            return "usuarios/janelas :: editar";
        } catch (ErroDeRegra e) {
            return recusaFora(res, modelo, e);
        }
    }

    @PostMapping("/{id}")
    public String alterar(@AuthenticationPrincipal UsuarioLogado logado, @PathVariable String id, @RequestParam MultiValueMap<String, String> corpo,
            Model modelo, HttpServletResponse res) {
        UUID alvo = idDe(id);
        Optional<PedidoDeAlteracao> pedido = FormularioDeUsuario.alteracao(dadosDe(corpo), logado.usuarioId().equals(alvo));
        if (pedido.isEmpty()) {
            // nada mudou: a janela só fecha ({return aoFechar()})
            res.setHeader("HX-Retarget", A_JANELA);
            res.setHeader("HX-Reswap", "outerHTML");
            return "usuarios/janelas :: nada";
        }
        try {
            Usuario u = usuarios.alterar(logado, alvo, pedido.get());
            return fechado(res, modelo, logado, u.getNome() + ": alterações salvas.");
        } catch (ErroDeRegra e) {
            return alertaDaJanela(res, modelo, e.status(), e.getMessage());
        }
    }

    // ---------------------------------------------------------------- desativar e reativar

    @PostMapping("/{id}/desativar")
    public String desativar(@AuthenticationPrincipal UsuarioLogado logado, @PathVariable String id, Model modelo, HttpServletResponse res) {
        return definirAtivo(logado, id, false, modelo, res);
    }

    @PostMapping("/{id}/reativar")
    public String reativar(@AuthenticationPrincipal UsuarioLogado logado, @PathVariable String id, Model modelo, HttpServletResponse res) {
        return definirAtivo(logado, id, true, modelo, res);
    }

    /** {@code alternarAtivo} ({@code TelaUsuarios.tsx:85-95}). */
    private String definirAtivo(UsuarioLogado logado, String id, boolean ativo, Model modelo, HttpServletResponse res) {
        try {
            Usuario u = usuarios.alterar(logado, idDe(id), PedidoDeAlteracao.doAtivo(ativo));
            listasDaAba(modelo, logado);
            modelo.addAttribute("aviso", ativo ? u.getNome() + " foi reativado." : u.getNome() + " foi desativado. As sessões abertas dele terminaram.");
            modelo.addAttribute("erro", null);
            return "usuarios/usuarios :: alternado";
        } catch (ErroDeRegra e) {
            return recusaFora(res, modelo, e);
        }
    }

    // ---------------------------------------------------------------- senha provisória nova

    /** A janela "Nova senha para <nome>", com a senha provisória já sorteada. */
    @GetMapping("/{id}/senha")
    public String senha(@AuthenticationPrincipal UsuarioLogado logado, @PathVariable String id, Model modelo, HttpServletResponse res) {
        try {
            modelo.addAttribute("u", usuarios.buscar(logado, idDe(id)));
            modelo.addAttribute("senha", SenhaProvisoria.sortear());
            return "usuarios/janelas :: senha";
        } catch (ErroDeRegra e) {
            return recusaFora(res, modelo, e);
        }
    }

    @PostMapping("/{id}/senha")
    public String redefinirSenha(@AuthenticationPrincipal UsuarioLogado logado, @PathVariable String id, @RequestParam(required = false) String senha,
            Model modelo, HttpServletResponse res) {
        try {
            Usuario alvo = usuarios.buscar(logado, idDe(id));
            Optional<String> daTela = FormularioDeUsuario.conferirNovaSenha(senha, alvo.getUsuario(), alvo.getNome());
            if (daTela.isPresent()) {
                return alertaDaJanela(res, modelo, 422, daTela.get());
            }
            Usuario u = usuarios.redefinirSenha(logado, alvo.getId(), senha);
            return criado(res, modelo, "Senha provisória criada", u, senha);
        } catch (ErroDeRegra e) {
            return alertaDaJanela(res, modelo, e.status(), e.getMessage());
        }
    }

    // ---------------------------------------------------------------- excluir os dados (LGPD)

    @GetMapping("/{id}/excluir-dados")
    public String excluir(@AuthenticationPrincipal UsuarioLogado logado, @PathVariable String id, Model modelo, HttpServletResponse res) {
        try {
            modelo.addAttribute("u", usuarios.buscar(logado, idDe(id)));
            return "usuarios/janelas :: excluir";
        } catch (ErroDeRegra e) {
            return recusaFora(res, modelo, e);
        }
    }

    @PostMapping("/{id}/excluir-dados")
    public String excluirDados(@AuthenticationPrincipal UsuarioLogado logado, @PathVariable String id, Model modelo, HttpServletResponse res) {
        try {
            usuarios.excluirDados(logado, idDe(id));
            return fechado(res, modelo, logado, "Dados pessoais excluídos. O histórico continua, como “Usuário removido”.");
        } catch (ErroDeRegra e) {
            return alertaDaJanela(res, modelo, e.status(), e.getMessage());
        }
    }

    // ---------------------------------------------------------------- recarregar

    /**
     * A equipe e o histórico de novo, sem mexer nos avisos: fechar "Usuário criado" ou "Senha provisória criada"
     * ({@code fechar()}). Sem a permissão, a aba fica só com o erro, como o React quando a lista era recusada.
     */
    @GetMapping("/listas")
    public String listas(@AuthenticationPrincipal UsuarioLogado logado, Model modelo, HttpServletResponse res) {
        try {
            listasDaAba(modelo, logado);
            return "usuarios/usuarios :: listas";
        } catch (ErroDeRegra e) {
            res.setStatus(e.status());
            modelo.addAttribute("erro", e.getMessage());
            return "usuarios/usuarios :: bloqueado";
        }
    }

    // ---------------------------------------------------------------- respostas

    /** A janela vira "Usuário criado" ou "Senha provisória criada", com o login e a senha para entregar à pessoa. */
    private static String criado(HttpServletResponse res, Model modelo, String titulo, Usuario u, String senha) {
        res.setHeader("HX-Retarget", A_JANELA);
        res.setHeader("HX-Reswap", "outerHTML");
        modelo.addAttribute("titulo", titulo);
        modelo.addAttribute("u", u);
        modelo.addAttribute("senha", senha);
        return "usuarios/janelas :: criado";
    }

    /** Deu certo numa janela: ela fecha, o aviso aparece e a equipe e o histórico recarregam; o erro do alto fica. */
    private String fechado(HttpServletResponse res, Model modelo, UsuarioLogado logado, String aviso) {
        res.setHeader("HX-Retarget", A_JANELA);
        res.setHeader("HX-Reswap", "outerHTML");
        listasDaAba(modelo, logado);
        modelo.addAttribute("aviso", aviso);
        return "usuarios/usuarios :: recarregar";
    }

    /** Uma recusa fora das janelas: o aviso some e o erro aparece no alto; nada mais muda. */
    private static String recusaFora(HttpServletResponse res, Model modelo, ErroDeRegra e) {
        res.setStatus(e.status());
        res.setHeader("HX-Reswap", "none");
        modelo.addAttribute("aviso", null);
        modelo.addAttribute("erro", e.getMessage());
        return "usuarios/usuarios :: recusa";
    }

    /** Uma recusa na janela de editar, de criar a senha nova ou de excluir os dados: o aviso geral dela. */
    private static String alertaDaJanela(HttpServletResponse res, Model modelo, int status, String mensagem) {
        res.setStatus(status);
        modelo.addAttribute("erroGeral", mensagem);
        return "usuarios/janelas :: alerta";
    }

    /**
     * Uma recusa na janela "Novo usuário": o aviso de cada campo (os outros somem, como o {@code setErros} da tela) e, se
     * veio do servidor, o aviso geral. O marcador das funções só existe com o Personalizado marcado.
     */
    private static String avisosDoNovo(HttpServletResponse res, Model modelo, int status, Map<String, String> erros, Map<String, List<String>> dados,
            boolean geral, String mensagem) {
        res.setStatus(status);
        boolean personalizado = List.of(Papel.PERSONALIZADO.valor()).equals(dados.get("papel"));
        modelo.addAttribute("campos", CAMPOS_DO_NOVO.stream().filter(c -> personalizado || !c.equals("permissoes")).toList());
        modelo.addAttribute("erros", erros);
        modelo.addAttribute("comAlerta", geral);
        modelo.addAttribute("erroGeral", mensagem);
        return "usuarios/janelas :: avisosDoNovo";
    }

    /** O conteúdo da aba: a equipe, a matriz de permissões, o histórico e os avisos. */
    private void aba(Model modelo, UsuarioLogado logado, String aviso, String erro) {
        listasDaAba(modelo, logado);
        modelo.addAttribute("papeisDeLoja", TelaDeUsuarios.papeisDeLoja());
        modelo.addAttribute("permissoes", TelaDeUsuarios.permissoes());
        modelo.addAttribute("aviso", aviso);
        modelo.addAttribute("erro", erro);
    }

    private void listasDaAba(Model modelo, UsuarioLogado logado) {
        List<Usuario> lista = usuarios.listar(logado);
        modelo.addAttribute("equipe", TelaDeUsuarios.equipe(lista, logado));
        modelo.addAttribute("ativos", TelaDeUsuarios.ativos(lista));
        modelo.addAttribute("historico", TelaDeUsuarios.historico(usuarios.historico(logado)));
    }

    /** Os campos enviados, na ordem, sem o token de CSRF. */
    private static Map<String, List<String>> dadosDe(MultiValueMap<String, String> corpo) {
        Map<String, List<String>> dados = new LinkedHashMap<>(corpo);
        dados.remove(CAMPO_CSRF);
        return dados;
    }

    /** O id do endereço; um texto que não é id fica nulo e não é de ninguém (404, como no antigo). */
    private static UUID idDe(String id) {
        try {
            return UUID.fromString(id);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
