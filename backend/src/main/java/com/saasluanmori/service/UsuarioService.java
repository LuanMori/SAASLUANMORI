package com.saasluanmori.service;

import com.saasluanmori.config.TenantContext;
import com.saasluanmori.config.UsuarioLogado;
import com.saasluanmori.domain.AcaoAuditoria;
import com.saasluanmori.domain.BaseTenantEntity;
import com.saasluanmori.domain.DescricaoDoHistorico;
import com.saasluanmori.domain.ErroCampo;
import com.saasluanmori.domain.Fornecedor;
import com.saasluanmori.domain.OrdemAlfabetica;
import com.saasluanmori.domain.Papel;
import com.saasluanmori.domain.Permissao;
import com.saasluanmori.domain.Permissoes;
import com.saasluanmori.domain.RegistroAuditoria;
import com.saasluanmori.domain.RegrasDeSenha;
import com.saasluanmori.domain.RegrasDoUsuario;
import com.saasluanmori.domain.RegrasDoUsuario.Acao;
import com.saasluanmori.domain.RegrasDoUsuario.Alteracao;
import com.saasluanmori.domain.RegrasDoUsuario.Alterar;
import com.saasluanmori.domain.RegrasDoUsuario.Criar;
import com.saasluanmori.domain.RegrasDoUsuario.ExcluirDados;
import com.saasluanmori.domain.RegrasDoUsuario.NovoUsuario;
import com.saasluanmori.domain.RegrasDoUsuario.ParaRegra;
import com.saasluanmori.domain.RegrasDoUsuario.PedidoDeAlteracao;
import com.saasluanmori.domain.RegrasDoUsuario.RedefinirSenha;
import com.saasluanmori.domain.Resultado;
import com.saasluanmori.domain.Usuario;
import com.saasluanmori.repository.AuditoriaRepository;
import com.saasluanmori.repository.FornecedorRepository;
import com.saasluanmori.repository.ProdutoRepository;
import com.saasluanmori.repository.SessaoRepository;
import com.saasluanmori.repository.SuporteRepository;
import com.saasluanmori.repository.TravaDaLoja;
import com.saasluanmori.repository.UsuarioRepository;
import com.saasluanmori.service.HistoricoService.Alvo;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * A equipe da loja (aba Usuários), com as regras e as mensagens do sistema antigo
 * ({@code legacy/api/src/usuarios/usuarios.service.ts:1-206}; {@code legacy/web/src/demo/usuariosDemo.ts:425-555};
 * {@code docs/migracao/03-REGRAS-DE-NEGOCIO.md} §3 e §17). Quem cuida: a permissão {@code usuarios} (Dono, Administrador e
 * Adm. Sup). As conferências seguem a ordem do antigo: a permissão (403), os dados (400), a trava da loja, quem faz relido
 * do banco (o papel pode ter mudado depois do login), o alvo (404), as regras de quem mexe em quem (403,
 * {@code regra_usuarios}) e, ao cadastrar, o login repetido (409). Toda gravação passa pela trava
 * {@code usuarios:<loja>}, a mesma da trava do banco, e o histórico entra na mesma transação. Se a trava do banco negar
 * mesmo assim, a pessoa recebe 403 "Você não tem permissão para fazer isso.", como no antigo.
 */
@Service
public class UsuarioService {

    private static final Logger LOG = LoggerFactory.getLogger(UsuarioService.class);

    /** {@code naoEncontrado} ({@code usuarios.service.ts:46}). */
    public static final String NAO_ENCONTRADO = "Usuário não encontrado.";

    /** Quem faz não é (mais) da loja ({@code usuarios.service.ts:76}). */
    static final String ACESSO_DESATIVADO = "Seu acesso a esta loja está desativado.";

    static final String DADOS_INVALIDOS = "Dados do usuário inválidos.";

    /** O código das recusas de regra ({@code usuarios.service.ts:48-50}). */
    static final String REGRA = "regra_usuarios";

    /** Quantos registros o Histórico mostra ({@code TelaUsuarios.tsx:73}). */
    public static final int HISTORICO = 40;

    /** O índice que não deixa o login se repetir na loja. */
    private static final String LOGIN_UNICO = "usuarios_tenant_id_usuario_key";

    /** Ativos primeiro, depois por nome em pt-BR ({@code usuariosDemo.ts:425-428}); empate: a ordem do cadastro. */
    private static final Comparator<Usuario> ORDEM = Comparator.comparing((Usuario u) -> !u.isAtivo())
            .thenComparing(Usuario::getNome, OrdemAlfabetica.PT_BR_COMPARADOR);

    /** Uma linha do Histórico: quando, quem fez ({@code null} = o sistema ou uma tentativa sem login) e o quê. */
    public record ItemDoHistorico(UUID id, Instant criadoEm, String quem, String oQue) {
    }

    /** Quem faz (relido do banco), os usuários da loja para as regras e as linhas inteiras. */
    private record Contexto(ParaRegra ator, List<ParaRegra> daLoja, List<Usuario> todos) {
    }

    private final UsuarioRepository usuarios;
    private final SessaoRepository sessoes;
    private final SuporteRepository suporte;
    private final AuditoriaRepository auditoria;
    private final FornecedorRepository fornecedores;
    private final ProdutoRepository produtos;
    private final TravaDaLoja trava;
    private final HistoricoService historico;
    private final ComLoja comLoja;
    private final PasswordEncoder senhas;

    public UsuarioService(UsuarioRepository usuarios, SessaoRepository sessoes, SuporteRepository suporte, AuditoriaRepository auditoria,
            FornecedorRepository fornecedores, ProdutoRepository produtos, TravaDaLoja trava, HistoricoService historico, ComLoja comLoja, PasswordEncoder senhas) {
        this.usuarios = usuarios;
        this.sessoes = sessoes;
        this.suporte = suporte;
        this.auditoria = auditoria;
        this.fornecedores = fornecedores;
        this.produtos = produtos;
        this.trava = trava;
        this.historico = historico;
        this.comLoja = comLoja;
        this.senhas = senhas;
    }

    /** A equipe da loja: ativos primeiro e por nome; o Adm. Sup não aparece (não é da loja). */
    @Transactional(readOnly = true)
    public List<Usuario> listar(UsuarioLogado quem) {
        exigir(quem);
        List<Usuario> lista = new ArrayList<>(usuarios.findByTenantIdOrderByCriadoEmAscIdAsc(TenantContext.require()).stream()
                .filter(u -> u.getPapel().ehDeLoja())
                .toList());
        lista.sort(ORDEM);
        return lista;
    }

    /**
     * Os últimos registros do histórico da loja, do mais novo para o mais antigo, com os nomes de hoje: quem fez (o Adm.
     * Sup aparece como "Suporte"), o alvo e quem autorizou ({@code legacy/api/src/auditoria/auditoria.controller.ts:28-66};
     * {@code usuariosDemo.ts:534-555}).
     */
    @Transactional(readOnly = true)
    public List<ItemDoHistorico> historico(UsuarioLogado quem) {
        exigir(quem);
        UUID loja = TenantContext.require();
        List<RegistroAuditoria> linhas = auditoria.findByTenantIdOrderByCriadoEmDescIdDesc(loja, PageRequest.of(0, HISTORICO));
        Set<UUID> dosProdutos = new LinkedHashSet<>();
        Set<UUID> pessoas = new LinkedHashSet<>();
        Set<UUID> doFornecedor = new LinkedHashSet<>();
        for (RegistroAuditoria r : linhas) {
            if (r.getCriadoPor() != null) {
                pessoas.add(r.getCriadoPor());
            }
            if (r.getAlvoId() != null && "usuario".equals(r.getAlvoTipo())) {
                pessoas.add(r.getAlvoId());
            }
            if (r.getAlvoId() != null && "produto".equals(r.getAlvoTipo())) dosProdutos.add(r.getAlvoId());
            if (r.getAlvoId() != null && "fornecedor".equals(r.getAlvoTipo())) {
                doFornecedor.add(r.getAlvoId());
            }
            if (r.getDetalhes().get("autorizadoPor") instanceof String id) {
                uuid(id).ifPresent(pessoas::add);
            }
        }
        Map<UUID, String> nomes = new HashMap<>();
        if (!pessoas.isEmpty()) {
            usuarios.findByTenantIdAndIdIn(loja, pessoas).forEach(u -> nomes.put(u.getId(), u.getNome()));
        }
        // quem não é da loja pode ser o Adm. Sup: aparece como "Suporte" (a linha dele não aparece para a aplicação)
        for (UUID id : pessoas) {
            if (!nomes.containsKey(id) && suporte.porId(id).isPresent()) {
                nomes.put(id, Papel.NOME_SUPORTE);
            }
        }
        Map<UUID, String> nomesDosFornecedores = new HashMap<>();
        if (!doFornecedor.isEmpty()) {
            fornecedores.findByTenantIdAndIdIn(loja, doFornecedor).forEach(f -> nomesDosFornecedores.put(f.getId(), nomeDe(f)));
        }
        Map<UUID, String> nomesDosProdutos = new HashMap<>();
        if (!dosProdutos.isEmpty()) {
            produtos.findByTenantIdAndIdInAndExcluidoFalse(loja, dosProdutos).forEach(p -> nomesDosProdutos.put(p.getId(), p.getNome()));
        }
        return linhas.stream().map(r -> {
            String quemFez = r.getCriadoPor() == null ? null : nomes.get(r.getCriadoPor());
            String alvo = null;
            if (r.getAlvoId() != null && "usuario".equals(r.getAlvoTipo())) {
                alvo = nomes.get(r.getAlvoId());
            } else if (r.getAlvoId() != null && "fornecedor".equals(r.getAlvoTipo())) {
                alvo = nomesDosFornecedores.get(r.getAlvoId());
            } else if ("produto".equals(r.getAlvoTipo())) {
                alvo = nomesDosProdutos.get(r.getAlvoId());
            }
            String resumo = DescricaoDoHistorico.resumo(r.getAcao(), r.getDetalhes(), id -> uuid(id).map(nomes::get).orElse(null));
            return new ItemDoHistorico(r.getId(), r.getCriadoEm(), quemFez, DescricaoDoHistorico.descrever(DescricaoDoHistorico.texto(r.getAcao()), alvo, resumo));
        }).toList();
    }

    /** Um usuário da loja, para as janelas ({@code id} nulo = o endereço nem trazia um id: 404). */
    @Transactional(readOnly = true)
    public Usuario buscar(UsuarioLogado quem, UUID id) {
        exigir(quem);
        if (id == null) {
            throw ErroDeRegra.de(404, NAO_ENCONTRADO);
        }
        return usuarios.findByTenantIdAndId(TenantContext.require(), id)
                .filter(u -> u.getPapel().ehDeLoja())
                .orElseThrow(() -> ErroDeRegra.de(404, NAO_ENCONTRADO));
    }

    /**
     * {@code criar} ({@code usuarios.service.ts:95-118}): grava com a senha provisória (no primeiro acesso, a pessoa
     * cria a dela). O login não pode ser de ninguém da loja nem o do Adm. Sup (senão a pessoa da loja tomaria o lugar
     * dele no login).
     */
    public Usuario criar(UsuarioLogado quem, Map<String, List<String>> entrada) {
        exigir(quem);
        Resultado<NovoUsuario> v = RegrasDoUsuario.validarNovo(entrada);
        if (!v.ok()) {
            throw new ErroDeRegra(400, DADOS_INVALIDOS, null, null, v.erros());
        }
        NovoUsuario novo = v.valor();
        String hash = senhas.encode(novo.senha());
        try {
            return gravar(quem, () -> {
                Contexto c = travarELer(quem);
                conferir(c.ator(), null, new Criar(novo.papel(), novo.permissoes()), c.daLoja());
                boolean jaExiste = c.todos().stream().anyMatch(u -> u.getUsuario().equals(novo.usuario()));
                if (jaExiste || suporte.paraLogin(novo.usuario()).isPresent()) {
                    throw loginRepetido(novo.usuario());
                }
                List<String> funcoes = novo.permissoes() == null ? List.of() : Permissoes.chaves(novo.permissoes());
                Usuario criado = usuarios.saveAndFlush(new Usuario(novo.usuario(), novo.nome(), novo.papel(), funcoes, hash));
                Map<String, Object> detalhes = new LinkedHashMap<>();
                detalhes.put("papel", novo.papel().valor());
                if (novo.permissoes() != null) {
                    detalhes.put("permissoes", funcoes);
                }
                historico.registrar(quem.usuarioId(), AcaoAuditoria.USUARIO_CRIADO, Alvo.usuario(criado.getId()), detalhes);
                return criado;
            });
        } catch (DataIntegrityViolationException e) {
            if (String.valueOf(e.getMessage()).contains(LOGIN_UNICO)) {
                throw loginRepetido(novo.usuario());
            }
            throw e;
        }
    }

    /**
     * {@code alterar} ({@code usuarios.service.ts:120-153}): grava só o que mudou; quem deixa de ser Personalizado perde
     * as funções; desativar encerra as sessões da pessoa. No histórico, o nome novo e o antigo não aparecem (dado
     * pessoal): só quais campos mudaram, o papel de antes e o de depois, e as funções.
     */
    public Usuario alterar(UsuarioLogado quem, UUID id, PedidoDeAlteracao pedido) {
        exigir(quem);
        Resultado<Alteracao> v = RegrasDoUsuario.validarAlteracao(pedido);
        if (!v.ok()) {
            throw new ErroDeRegra(400, DADOS_INVALIDOS, null, null, v.erros());
        }
        Alteracao m = v.valor();
        return gravar(quem, () -> {
            Contexto c = travarELer(quem);
            Usuario alvo = alvo(c, id);
            conferir(c.ator(), paraRegra(alvo), new Alterar(m), c.daLoja());

            List<String> novasFuncoes = m.permissoes() == null ? null : Permissoes.chaves(m.permissoes());
            List<String> campos = new ArrayList<>();
            if (m.nome() != null && !m.nome().equals(alvo.getNome())) {
                campos.add("nome");
            }
            if (m.papel() != null && m.papel() != alvo.getPapel()) {
                campos.add("papel");
            }
            if (novasFuncoes != null && !novasFuncoes.equals(alvo.getPermissoes())) {
                campos.add("permissoes");
            }
            if (m.ativo() != null && m.ativo() != alvo.isAtivo()) {
                campos.add("ativo");
            }
            // quem deixa de ser Personalizado perde as funções
            if (m.papel() != null && m.papel() != Papel.PERSONALIZADO && !alvo.getPermissoes().isEmpty() && !campos.contains("permissoes")) {
                campos.add("permissoes");
            }
            if (campos.isEmpty()) {
                return alvo;
            }
            Papel papelAntes = alvo.getPapel();
            if (campos.contains("nome")) {
                alvo.renomear(m.nome());
            }
            Papel papelDepois = m.papel() != null ? m.papel() : papelAntes;
            if (campos.contains("papel") || campos.contains("permissoes")) {
                List<String> funcoes = papelDepois != Papel.PERSONALIZADO ? List.of() : novasFuncoes != null ? novasFuncoes : alvo.getPermissoes();
                alvo.definirPapel(papelDepois, funcoes);
            }
            if (campos.contains("ativo")) {
                alvo.definirAtivo(m.ativo());
            }
            usuarios.saveAndFlush(alvo);

            Alvo alvoDoHistorico = Alvo.usuario(alvo.getId());
            if (campos.contains("ativo")) {
                if (!alvo.isAtivo()) {
                    sessoes.encerrarTodas(TenantContext.require(), alvo.getId(), BaseTenantEntity.agora(), quem.usuarioId());
                }
                historico.registrar(quem.usuarioId(), alvo.isAtivo() ? AcaoAuditoria.USUARIO_REATIVADO : AcaoAuditoria.USUARIO_DESATIVADO, alvoDoHistorico);
            }
            List<String> outros = campos.stream().filter(k -> !k.equals("ativo")).toList();
            if (!outros.isEmpty()) {
                Map<String, Object> detalhes = new LinkedHashMap<>();
                detalhes.put("campos", outros);
                if (outros.contains("papel")) {
                    detalhes.put("papelAntes", papelAntes.valor());
                    detalhes.put("papelDepois", alvo.getPapel().valor());
                }
                if (outros.contains("permissoes")) {
                    detalhes.put("permissoes", alvo.getPermissoes());
                }
                historico.registrar(quem.usuarioId(), AcaoAuditoria.USUARIO_ALTERADO, alvoDoHistorico, detalhes);
            }
            return alvo;
        });
    }

    /**
     * {@code redefinirSenha} ({@code usuarios.service.ts:155-171}): uma senha PROVISÓRIA nova (a pessoa cria a dela no
     * próximo acesso); a anterior deixa de valer, o bloqueio por senhas erradas some e as sessões da pessoa terminam.
     */
    public Usuario redefinirSenha(UsuarioLogado quem, UUID id, String senha) {
        exigir(quem);
        return gravar(quem, () -> {
            Contexto c = travarELer(quem);
            Usuario alvo = alvo(c, id);
            conferir(c.ator(), paraRegra(alvo), new RedefinirSenha(), c.daLoja());
            Optional<String> problema = RegrasDeSenha.validar(senha, alvo.getUsuario(), alvo.getNome());
            if (problema.isPresent()) {
                throw new ErroDeRegra(400, problema.get(), null, null, List.of(new ErroCampo("senha", problema.get())));
            }
            alvo.redefinirSenha(senhas.encode(senha));
            usuarios.saveAndFlush(alvo);
            sessoes.encerrarTodas(TenantContext.require(), alvo.getId(), BaseTenantEntity.agora(), quem.usuarioId());
            historico.registrar(quem.usuarioId(), AcaoAuditoria.USUARIO_SENHA_REDEFINIDA, Alvo.usuario(alvo.getId()));
            return alvo;
        });
    }

    /**
     * LGPD ({@code usuarios.service.ts:173-198}): apaga os dados pessoais de um usuário DESATIVADO (nome, login, senha,
     * último acesso e a foto, como a demonstração, {@code usuariosDemo.ts:510-530}). A linha fica, como "Usuário
     * removido", para o histórico continuar dizendo que alguém fez aquilo. Só o Dono (e o Adm. Sup).
     */
    public Usuario excluirDados(UsuarioLogado quem, UUID id) {
        exigir(quem);
        return gravar(quem, () -> {
            Contexto c = travarELer(quem);
            Usuario alvo = alvo(c, id);
            conferir(c.ator(), paraRegra(alvo), new ExcluirDados(), c.daLoja());
            String semHifens = alvo.getId().toString().replace("-", "");
            alvo.excluirDados("removido-" + semHifens.substring(semHifens.length() - 24));
            usuarios.saveAndFlush(alvo);
            usuarios.apagarFoto(TenantContext.require(), alvo.getId());
            sessoes.encerrarTodas(TenantContext.require(), alvo.getId(), BaseTenantEntity.agora(), quem.usuarioId());
            historico.registrar(quem.usuarioId(), AcaoAuditoria.USUARIO_DADOS_EXCLUIDOS, Alvo.usuario(alvo.getId()));
            return alvo;
        });
    }

    /** A recusa de quem não tem a permissão {@code usuarios} ({@code @Exige('usuarios')} do antigo). */
    public ErroDeRegra semPermissao() {
        return ErroDeRegra.de(403, Permissoes.mensagemSemPermissao(Permissao.USUARIOS));
    }

    private void exigir(UsuarioLogado quem) {
        if (!quem.pode(Permissao.USUARIOS)) {
            throw semPermissao();
        }
    }

    /**
     * A transação da loja, com quem faz. A negação da trava do banco (ou do RLS) vira 403 com a mensagem do antigo e fica
     * no log como aviso ({@code banco_negou}).
     */
    private <T> T gravar(UsuarioLogado quem, Supplier<T> tarefa) {
        try {
            return comLoja.executar(quem.lojaId(), quem.usuarioId(), tarefa);
        } catch (ErroDeRegra e) {
            throw e;
        } catch (RuntimeException e) {
            if (NegadoPeloBanco.negou(e)) {
                LOG.warn("banco_negou loja={} usuario={} erro={}", quem.lojaId(), quem.usuarioId(), e.getClass().getSimpleName());
                throw ErroDeRegra.de(403, NegadoPeloBanco.MENSAGEM);
            }
            throw e;
        }
    }

    /**
     * {@code comTrava} ({@code usuarios.service.ts:67-81}): a trava da loja e quem faz relido do banco. O Adm. Sup não é
     * da loja (a sessão já conferiu que ele está ativo); quem não é mais da loja recebe 403.
     */
    private Contexto travarELer(UsuarioLogado quem) {
        trava.travar("usuarios");
        List<Usuario> todos = usuarios.findByTenantIdOrderByCriadoEmAscIdAsc(TenantContext.require());
        List<ParaRegra> daLoja = todos.stream().filter(u -> u.getPapel().ehDeLoja()).map(UsuarioService::paraRegra).toList();
        ParaRegra ator = quem.papel() == Papel.SUPER_ADMIN
                ? new ParaRegra(quem.usuarioId(), Papel.SUPER_ADMIN, true, List.of())
                : daLoja.stream().filter(u -> u.id().equals(quem.usuarioId())).findFirst().orElseThrow(() -> ErroDeRegra.de(403, ACESSO_DESATIVADO));
        return new Contexto(ator, daLoja, todos);
    }

    /** {@code lerAlvo} ({@code usuarios.service.ts:83-88}): um usuário da loja, ou 404. */
    private static Usuario alvo(Contexto c, UUID id) {
        return c.todos().stream()
                .filter(u -> u.getId().equals(id) && u.getPapel().ehDeLoja())
                .findFirst()
                .orElseThrow(() -> ErroDeRegra.de(404, NAO_ENCONTRADO));
    }

    private static void conferir(ParaRegra ator, ParaRegra alvo, Acao acao, List<ParaRegra> daLoja) {
        Optional<ErroCampo> recusa = RegrasDoUsuario.conferirGestao(ator, alvo, acao, daLoja);
        if (recusa.isPresent()) {
            throw new ErroDeRegra(403, recusa.get().mensagem(), REGRA, null, List.of(recusa.get()));
        }
    }

    private static ParaRegra paraRegra(Usuario u) {
        return new ParaRegra(u.getId(), u.getPapel(), u.isAtivo(), u.getPermissoes());
    }

    /** {@code loginRepetido} ({@code usuarios.service.ts:201-206}). */
    private static ErroDeRegra loginRepetido(String login) {
        return new ErroDeRegra(409, "Já existe o usuário \"" + login + "\" nesta loja. Escolha outro login.", null, null,
                List.of(new ErroCampo("usuario", "Já usado nesta loja.")));
    }

    private static String nomeDe(Fornecedor f) {
        return f.getNome();
    }

    private static Optional<UUID> uuid(String texto) {
        try {
            return Optional.of(UUID.fromString(texto));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }
}
