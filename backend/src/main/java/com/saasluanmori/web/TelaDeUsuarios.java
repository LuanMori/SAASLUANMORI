package com.saasluanmori.web;

import com.saasluanmori.config.UsuarioLogado;
import com.saasluanmori.domain.BaseTenantEntity;
import com.saasluanmori.domain.Fuso;
import com.saasluanmori.domain.Papel;
import com.saasluanmori.domain.Permissao;
import com.saasluanmori.domain.Permissoes;
import com.saasluanmori.domain.RegrasDoUsuario;
import com.saasluanmori.domain.TelasDoPersonalizado;
import com.saasluanmori.domain.Usuario;
import com.saasluanmori.service.UsuarioService.ItemDoHistorico;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * O que a aba Usuários mostra, montado como a tela antiga montava ({@code legacy/web/src/painel/TelaUsuarios.tsx}): as
 * linhas da equipe com as ações de cada uma, a matriz "O que cada papel pode fazer", o histórico e, nas janelas, os
 * cartões do papel e o acesso do Personalizado tela por tela.
 */
final class TelaDeUsuarios {

    /** O fuso das datas e horas ({@code FUSO_PADRAO}). */
    static final ZoneId FUSO = Fuso.PADRAO;

    /** {@code SO_PELO_SUPORTE} da tela ({@code TelaUsuarios.tsx:495}). */
    static final String SO_PELO_SUPORTE = "O Dono e o Administrador são cadastrados pelo suporte (Adm. Sup), na implantação do sistema.";

    /** {@code NOTA_DA_TELA}: a explicação das telas sem um "acesso" para marcar ({@code TelaUsuarios.tsx:425-429}). */
    private static final Map<String, String> NOTA_DA_TELA = Map.of(
            "Produtos e estoque", "Todos consultam os produtos e o estoque.",
            "Regras da loja", "Nas telas que têm regras: Caixa do dia, Clientes, Produtos e estoque, Financeiro e Dados e backup.");

    /** Uma linha da equipe ({@code TelaUsuarios.tsx:157-207}). */
    record LinhaDaEquipe(String id, String nome, boolean ehEu, String login, String papel, String funcoes, String situacao, String classeDaSituacao,
            String ultimoAcesso, boolean ativo, boolean podeEditar, boolean podeAlternar, boolean podeExcluir) {
    }

    /** Uma linha do histórico: "28/11/2026 14:05", quem ({@code null} = "—") e o quê. */
    record LinhaDoHistorico(String quando, String quem, String oQue) {
    }

    /** Uma célula da matriz de permissões: o texto, o rótulo para quem não vê ("pode", "não pode", "se marcada") e se é suave. */
    record Celula(String papel, String texto, String rotulo, boolean suave) {
    }

    record LinhaDaPermissao(String texto, List<Celula> celulas) {
    }

    /** Um cartão do papel ({@code EscolhaDoPapel}, {@code TelaUsuarios.tsx:383-423}). */
    record Cartao(String valor, String nome, String descricao, boolean marcado, boolean desligado) {
    }

    /** Um extra de uma tela do Personalizado: marcado e liberado (com o acesso à tela marcado, ou numa tela de todos). */
    record Extra(String chave, String texto, boolean marcado, boolean liberado) {
    }

    /** Uma tela do Personalizado ({@code AcessoDoPersonalizado}, {@code TelaUsuarios.tsx:436-493}). */
    record TelaDoAcesso(String tela, String acesso, String descricao, String idDaDescricao, boolean marcada, List<Extra> extras) {
    }

    private TelaDeUsuarios() {
    }

    // ---------------------------------------------------------------- a aba

    /** As linhas da equipe, com as ações que quem está vendo pode fazer em cada uma. */
    static List<LinhaDaEquipe> equipe(List<Usuario> usuarios, UsuarioLogado eu) {
        boolean souDono = eu.pode(Permissao.USUARIOS_DONOS);
        boolean excluiDados = eu.pode(Permissao.USUARIOS_EXCLUIR_DADOS);
        Instant agora = BaseTenantEntity.agora();
        return usuarios.stream().map(u -> {
            boolean ehEu = u.getId().equals(eu.usuarioId());
            boolean mexeEmDono = u.getPapel() == Papel.DONO && !souDono;
            String situacao = RegrasDoUsuario.situacao(u.isAtivo(), u.isSenhaProvisoria(), u.getTentativas().bloqueadoAte(), agora);
            String funcoes = u.getPapel() == Papel.PERSONALIZADO ? Formato.plural(u.getPermissoes().size(), "função", "funções") : null;
            String ultimo = u.getUltimoAcessoEm() == null ? "—" : Fuso.data(u.getUltimoAcessoEm(), FUSO) + " " + Fuso.hora(u.getUltimoAcessoEm(), FUSO);
            boolean podeExcluir = !mexeEmDono && !u.isAtivo() && !ehEu && excluiDados && !u.getNome().equals(RegrasDoUsuario.NOME_USUARIO_REMOVIDO);
            return new LinhaDaEquipe(u.getId().toString(), u.getNome(), ehEu, u.getUsuario(), u.getPapel().rotulo(), funcoes, situacao,
                    "us-" + situacao.split(" ")[0].toLowerCase(Locale.ROOT), ultimo, u.isAtivo(), !mexeEmDono, !mexeEmDono && !ehEu, podeExcluir);
        }).toList();
    }

    static long ativos(List<Usuario> usuarios) {
        return usuarios.stream().filter(Usuario::isAtivo).count();
    }

    static List<LinhaDoHistorico> historico(List<ItemDoHistorico> itens) {
        return itens.stream()
                .map(h -> new LinhaDoHistorico(Fuso.data(h.criadoEm(), FUSO) + " " + Fuso.hora(h.criadoEm(), FUSO), h.quem(), h.oQue()))
                .toList();
    }

    /** Os nomes das colunas da matriz: os papéis de loja, na ordem. */
    static List<String> papeisDeLoja() {
        return Papel.DE_LOJA.stream().map(Papel::rotulo).toList();
    }

    /** {@code TabelaPermissoes} ({@code TelaUsuarios.tsx:295-350}): a mesma matriz que o servidor usa. */
    static List<LinhaDaPermissao> permissoes() {
        return Arrays.stream(Permissao.values()).map(perm -> {
            List<Papel> quem = Permissoes.quemPode(perm);
            List<Celula> celulas = new ArrayList<>();
            for (Papel p : Papel.DE_LOJA) {
                if (p == Papel.PERSONALIZADO) {
                    celulas.add(Permissoes.CONCEDIVEIS.contains(perm) ? new Celula(p.rotulo(), "se marcada", "se marcada", true)
                            : new Celula(p.rotulo(), "—", "não pode", true));
                } else {
                    celulas.add(quem.contains(p) ? new Celula(p.rotulo(), "✓", "pode", false) : new Celula(p.rotulo(), "—", "não pode", true));
                }
            }
            return new LinhaDaPermissao(perm.texto(), celulas);
        }).toList();
    }

    // ---------------------------------------------------------------- as janelas

    /** {@code DESCRICAO_DO_PAPEL}: o do Vendedor sai da matriz de permissões (muda junto com ela). */
    static String descricao(Papel p) {
        return switch (p) {
            case VENDEDOR -> frase(Arrays.stream(Permissao.values()).filter(x -> Permissoes.pode(Papel.VENDEDOR, List.of(), x)).map(Permissao::texto).toList());
            case PERSONALIZADO -> "Você escolhe o que a pessoa acessa, tela por tela.";
            case DONO -> "Tudo na loja.";
            case ADMINISTRADOR -> "Tudo, menos o que é só do Dono.";
            case SUPER_ADMIN -> throw new IllegalArgumentException(p.valor());
        };
    }

    /** {@code frase}: "Vender na Frente de caixa, abrir e fechar o caixa, … e cadastrar produto novo." */
    static String frase(List<String> itens) {
        List<String> partes = new ArrayList<>();
        for (int i = 0; i < itens.size(); i++) {
            String t = itens.get(i);
            partes.add(i == 0 || t.isEmpty() ? t : t.substring(0, 1).toLowerCase(Locale.ROOT) + t.substring(1));
        }
        String texto = partes.size() > 1 ? String.join(", ", partes.subList(0, partes.size() - 1)) + " e " + partes.get(partes.size() - 1)
                : partes.isEmpty() ? "" : partes.get(0);
        return texto + ".";
    }

    /** Os cartões da equipe (Vendedor e Personalizado) entre as opções, na ordem. */
    static List<Cartao> cartoesDaEquipe(List<Papel> opcoes, Papel valor, boolean desligada) {
        return opcoes.stream().filter(p -> p == Papel.VENDEDOR || p == Papel.PERSONALIZADO).map(p -> cartao(p, valor, desligada)).toList();
    }

    /** Os outros cartões (Dono e Administrador): só o suporte dá, ou é o papel atual de quem está sendo editado. */
    static List<Cartao> outrosCartoes(List<Papel> opcoes, Papel valor, boolean desligada) {
        return opcoes.stream().filter(p -> p == Papel.DONO || p == Papel.ADMINISTRADOR).map(p -> cartao(p, valor, desligada)).toList();
    }

    private static Cartao cartao(Papel p, Papel valor, boolean desligada) {
        return new Cartao(p.valor(), p.rotulo(), descricao(p), p == valor, desligada);
    }

    /**
     * As telas que quem cadastra também tem, com o que está marcado: marcar a tela dá o acesso a ela; os extras de cada tela
     * só ficam liberados com ela marcada.
     */
    static List<TelaDoAcesso> telasDoAcesso(UsuarioLogado eu, List<String> marcadas) {
        Set<String> tem = Set.copyOf(marcadas);
        List<TelaDoAcesso> telas = new ArrayList<>();
        int i = 0;
        for (TelasDoPersonalizado.Tela t : TelasDoPersonalizado.TELAS) {
            if (t.acesso() != null && !eu.pode(t.acesso())) {
                continue;
            }
            List<Permissao> extras = t.extras().stream().filter(eu::pode).toList();
            if (t.acesso() == null && extras.isEmpty()) {
                continue;
            }
            boolean marcada = t.acesso() != null && tem.contains(t.acesso().chave());
            boolean liberada = t.acesso() == null || marcada;
            String desc = t.acesso() != null ? (!t.acesso().texto().equals(t.tela()) ? t.acesso().texto() : null) : NOTA_DA_TELA.get(t.tela());
            List<Extra> ex = extras.stream().map(p -> new Extra(p.chave(), p.texto(), liberada && tem.contains(p.chave()), liberada)).toList();
            telas.add(new TelaDoAcesso(t.tela(), t.acesso() == null ? null : t.acesso().chave(), desc, "us-acesso-" + i, marcada, ex));
            i++;
        }
        return telas;
    }

    /** As funções como a janela de editar mostra: só as que se podem dar e sem os extras que ficaram sem a tela deles. */
    static List<String> funcoesDaJanela(List<String> gravadas) {
        Set<String> tem = Set.copyOf(gravadas);
        return Permissoes.chaves(TelasDoPersonalizado.funcoesCoerentes(Permissoes.CONCEDIVEIS.stream().filter(p -> tem.contains(p.chave())).toList()));
    }
}
