package com.saasluanmori.domain;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Os usuários da loja: os dados de um usuário novo e de uma alteração, quem mexe em quem e a situação de cada um, com as
 * mensagens do sistema antigo ({@code legacy/core/src/usuario.ts:1-287}; {@code docs/migracao/03-REGRAS-DE-NEGOCIO.md}
 * §3). O formulário manda campos de texto, não um objeto JSON (decisão T25): um campo de texto mandado mais de uma vez
 * não é um texto, e as funções do Personalizado são os valores do campo {@code permissoes}.
 */
public final class RegrasDoUsuario {

    /** {@code LIMITES_USUARIO.nomeMin} e {@code nomeMax}. */
    public static final int NOME_MIN = 2;
    public static final int NOME_MAX = 120;

    /** O nome que fica no lugar do de quem pediu a exclusão dos dados ({@code NOME_USUARIO_REMOVIDO}). */
    public static final String NOME_USUARIO_REMOVIDO = "Usuário removido";

    /** Os campos de um usuário novo ({@code usuario.ts:155}). */
    public static final List<String> CAMPOS_DO_NOVO = List.of("nome", "usuario", "papel", "senha", "permissoes");

    static final String SO_PELO_SUPORTE = "O Dono e o Administrador só são cadastrados pelo suporte (Adm. Sup), na implantação do sistema.";

    static final String MARQUE_UMA_FUNCAO = "Marque pelo menos uma função para o Personalizado.";

    static final String SO_NO_PERSONALIZADO = "Funções escolhidas só no papel Personalizado.";

    /** Um usuário novo, conferido. As funções só existem no Personalizado ({@code null} nos outros papéis). */
    public record NovoUsuario(String nome, String usuario, Papel papel, String senha, List<Permissao> permissoes) {
    }

    /**
     * Uma alteração como chega da tela ({@code AlteracaoUsuario} antes da conferência): cada campo {@code null} não muda.
     * As funções são as chaves, na ordem em que vieram.
     */
    public record PedidoDeAlteracao(String nome, String papel, Boolean ativo, List<String> permissoes) {

        public static PedidoDeAlteracao doAtivo(boolean ativo) {
            return new PedidoDeAlteracao(null, null, ativo, null);
        }
    }

    /** Uma alteração conferida: cada campo {@code null} não muda; as funções vêm na ordem da lista de permissões. */
    public record Alteracao(String nome, Papel papel, Boolean ativo, List<Permissao> permissoes) {
    }

    /** O que a regra precisa saber de cada usuário ({@code UsuarioParaRegra}); quem faz pode ser o Adm. Sup. */
    public record ParaRegra(UUID id, Papel papel, boolean ativo, List<String> permissoes) {

        public ParaRegra {
            permissoes = List.copyOf(permissoes);
        }
    }

    /** O que se quer fazer com um usuário ({@code AcaoSobreUsuario}). */
    public sealed interface Acao permits Criar, Alterar, RedefinirSenha, ExcluirDados {
    }

    public record Criar(Papel papel, List<Permissao> permissoes) implements Acao {
    }

    public record Alterar(Alteracao mudanca) implements Acao {
    }

    public record RedefinirSenha() implements Acao {
    }

    public record ExcluirDados() implements Acao {
    }

    private RegrasDoUsuario() {
    }

    /** {@code validarNovoUsuario} ({@code usuario.ts:152-169}). */
    public static Resultado<NovoUsuario> validarNovo(Map<String, List<String>> entrada) {
        List<ErroCampo> erros = new ArrayList<>();
        for (String k : entrada.keySet()) {
            if (!CAMPOS_DO_NOVO.contains(k)) {
                erros.add(new ErroCampo(k, "Campo não permitido."));
            }
        }
        String nome = lerNome(texto(entrada.get("nome")), erros);
        Optional<String> login = Login.validar(texto(entrada.get("usuario")));
        if (login.isEmpty()) {
            erros.add(new ErroCampo("usuario", Login.MENSAGEM_FORMATO));
        }
        Papel papel = lerPapel(texto(entrada.get("papel")), erros);
        List<Permissao> permissoes = null;
        List<String> funcoes = entrada.get("permissoes");
        if (papel == Papel.PERSONALIZADO) {
            permissoes = lerPermissoes(funcoes, erros);
        } else if (funcoes != null && !funcoes.isEmpty()) {
            erros.add(new ErroCampo("permissoes", SO_NO_PERSONALIZADO));
        }
        String senha = texto(entrada.get("senha"));
        RegrasDeSenha.validar(senha, login.orElse(null), nome).ifPresent(m -> erros.add(new ErroCampo("senha", m)));
        if (!erros.isEmpty()) {
            return Resultado.falhou(erros);
        }
        return Resultado.ok(new NovoUsuario(nome, login.get(), papel, senha, permissoes));
    }

    /** {@code validarAlteracaoUsuario} ({@code usuario.ts:171-185}). */
    public static Resultado<Alteracao> validarAlteracao(PedidoDeAlteracao pedido) {
        List<ErroCampo> erros = new ArrayList<>();
        String nome = pedido.nome() == null ? null : lerNome(pedido.nome(), erros);
        Papel papel = pedido.papel() == null ? null : lerPapel(pedido.papel(), erros);
        List<Permissao> permissoes = pedido.permissoes() == null ? null : lerPermissoes(pedido.permissoes(), erros);
        boolean vazia = pedido.nome() == null && pedido.papel() == null && pedido.permissoes() == null && pedido.ativo() == null;
        if (erros.isEmpty() && vazia) {
            erros.add(new ErroCampo("_", "Nada para alterar."));
        }
        return erros.isEmpty() ? Resultado.ok(new Alteracao(nome, papel, pedido.ativo(), permissoes)) : Resultado.falhou(erros);
    }

    /** {@code lerNome} ({@code usuario.ts:102-108}): o que não é texto vira vazio. */
    static String lerNome(String valor, List<ErroCampo> erros) {
        String nome = valor == null ? "" : TextoJs.linha(valor);
        if (nome.length() < NOME_MIN) {
            erros.add(new ErroCampo("nome", "Informe o nome da pessoa."));
        } else if (nome.length() > NOME_MAX) {
            erros.add(new ErroCampo("nome", "O nome pode ter até " + NOME_MAX + " caracteres."));
        } else if (TextoJs.temControle(nome)) {
            erros.add(new ErroCampo("nome", "O nome contém caracteres inválidos."));
        }
        return nome;
    }

    /** {@code lerPapel} ({@code usuario.ts:110-113}): só os papéis de loja; {@code null} se não for um deles. */
    static Papel lerPapel(String valor, List<ErroCampo> erros) {
        Optional<Papel> papel = Papel.deValor(valor == null ? "" : valor).filter(Papel::ehDeLoja);
        if (papel.isEmpty()) {
            String lista = Papel.DE_LOJA.stream().map(Papel::rotulo).collect(Collectors.joining(", "));
            erros.add(new ErroCampo("papel", "Escolha o papel: " + lista + "."));
        }
        return papel.orElse(null);
    }

    /**
     * {@code lerPermissoes} ({@code usuario.ts:115-135}): pelo menos uma, só das que se podem dar, o extra de uma tela
     * com o acesso a ela; na ordem da lista de permissões, sem repetir.
     */
    static List<Permissao> lerPermissoes(List<String> valores, List<ErroCampo> erros) {
        if (valores == null || valores.isEmpty()) {
            erros.add(new ErroCampo("permissoes", MARQUE_UMA_FUNCAO));
            return List.of();
        }
        Optional<String> estranha = valores.stream().filter(p -> Permissoes.concedivel(p).isEmpty()).findFirst();
        if (estranha.isPresent()) {
            erros.add(new ErroCampo("permissoes", "Esta função não pode ser dada a um Personalizado: " + estranha.get() + "."));
            return List.of();
        }
        Set<Permissao> marcadas = valores.stream().map(p -> Permissoes.concedivel(p).orElseThrow()).collect(Collectors.toSet());
        Optional<Permissao> solta = Permissoes.CONCEDIVEIS.stream()
                .filter(marcadas::contains)
                .filter(p -> TelasDoPersonalizado.telaQueAFuncaoPede(p).map(t -> !marcadas.contains(t.acesso())).orElse(false))
                .findFirst();
        if (solta.isPresent()) {
            String tela = TelasDoPersonalizado.telaQueAFuncaoPede(solta.get()).orElseThrow().tela();
            erros.add(new ErroCampo("permissoes", "Para “" + solta.get().texto() + "”, marque também a tela “" + tela + "”."));
            return List.of();
        }
        return Permissoes.CONCEDIVEIS.stream().filter(marcadas::contains).toList();
    }

    /**
     * {@code papeisQuePodeCriar} ({@code usuario.ts:196-204}): o Dono e o Administrador cadastram Vendedor e
     * Personalizado; o Dono (na implantação) e o Administrador, só o Adm. Sup.
     */
    public static List<Papel> papeisQuePodeCriar(Papel papel, List<String> permissoes) {
        if (papel == Papel.SUPER_ADMIN) {
            return Papel.DE_LOJA;
        }
        return Permissoes.pode(papel, permissoes, Permissao.USUARIOS) ? List.of(Papel.VENDEDOR, Papel.PERSONALIZADO) : List.of();
    }

    /**
     * {@code conferirGestaoDeUsuario} ({@code usuario.ts:216-279}): pode {@code ator} fazer {@code acao} com {@code alvo}
     * ({@code null} ao criar)? {@code daLoja} são todos os usuários da loja, para a regra "nunca sem um Dono ativo".
     * Devolve a recusa, com o campo dela ({@code _} quando não é de um campo).
     */
    public static Optional<ErroCampo> conferirGestao(ParaRegra ator, ParaRegra alvo, Acao acao, List<ParaRegra> daLoja) {
        if (!ator.ativo() || !pode(ator, Permissao.USUARIOS)) {
            return recusa(Permissoes.mensagemSemPermissao(Permissao.USUARIOS));
        }
        if (acao instanceof Criar c) {
            if (!papeisQuePodeCriar(ator.papel(), ator.permissoes()).contains(c.papel())) {
                boolean soPeloSuporte = c.papel() == Papel.DONO || c.papel() == Papel.ADMINISTRADOR;
                return recusa(soPeloSuporte ? SO_PELO_SUPORTE : Permissoes.mensagemSemPermissao(Permissao.USUARIOS), "papel");
            }
            if (c.papel() == Papel.PERSONALIZADO && (c.permissoes() == null || c.permissoes().isEmpty())) {
                return recusa(MARQUE_UMA_FUNCAO, "permissoes");
            }
            return daFuncoes(ator, c.permissoes());
        }
        // o Adm. Sup não é da loja
        if (alvo == null || alvo.papel() == Papel.SUPER_ADMIN) {
            return recusa("Usuário não encontrado.");
        }
        boolean ehEle = alvo.id().equals(ator.id());
        boolean mexeEmDono = alvo.papel() == Papel.DONO || acao instanceof Alterar a && a.mudanca().papel() == Papel.DONO;
        if (mexeEmDono && !pode(ator, Permissao.USUARIOS_DONOS)) {
            return recusa("Só um Dono altera, desativa ou redefine a senha de outro Dono, ou dá o papel de Dono.");
        }
        if (acao instanceof RedefinirSenha) {
            return ehEle ? recusa("Para a sua própria senha, use “Trocar minha senha”.") : Optional.empty();
        }
        if (acao instanceof ExcluirDados) {
            if (!pode(ator, Permissao.USUARIOS_EXCLUIR_DADOS)) {
                return recusa(Permissoes.mensagemSemPermissao(Permissao.USUARIOS_EXCLUIR_DADOS));
            }
            if (ehEle) {
                return recusa("Você não pode excluir os seus próprios dados por aqui.");
            }
            return alvo.ativo() ? recusa("Desative o usuário antes de excluir os dados dele.") : Optional.empty();
        }
        Alteracao m = ((Alterar) acao).mudanca();
        if (ehEle && Boolean.FALSE.equals(m.ativo())) {
            return recusa("Você não pode desativar o seu próprio usuário.", "ativo");
        }
        if (ehEle && (m.papel() != null && m.papel() != alvo.papel() || m.permissoes() != null)) {
            return recusa("Você não pode mudar o seu próprio papel nem as suas funções. Peça a outro Dono.", "papel");
        }
        // dar o papel de Dono ou de Administrador: só o Adm. Sup
        if (m.papel() != null && m.papel() != alvo.papel() && (m.papel() == Papel.DONO || m.papel() == Papel.ADMINISTRADOR)
                && ator.papel() != Papel.SUPER_ADMIN) {
            return recusa("Só o suporte (Adm. Sup) dá o papel de Dono ou de Administrador.", "papel");
        }
        // funções: só no Personalizado (o papel novo, ou o atual se o papel não muda)
        Papel papelDepois = m.papel() != null ? m.papel() : alvo.papel();
        if (m.permissoes() != null && papelDepois != Papel.PERSONALIZADO) {
            return recusa(SO_NO_PERSONALIZADO, "permissoes");
        }
        if (papelDepois == Papel.PERSONALIZADO && alvo.papel() != Papel.PERSONALIZADO && (m.permissoes() == null || m.permissoes().isEmpty())) {
            return recusa(MARQUE_UMA_FUNCAO, "permissoes");
        }
        Optional<ErroCampo> funcoes = daFuncoes(ator, m.permissoes());
        if (funcoes.isPresent()) {
            return funcoes;
        }
        // a loja nunca fica sem um Dono ativo
        boolean deixaDeSerDonoAtivo = alvo.papel() == Papel.DONO && alvo.ativo()
                && (m.papel() != null && m.papel() != Papel.DONO || Boolean.FALSE.equals(m.ativo()));
        if (deixaDeSerDonoAtivo && daLoja.stream().noneMatch(u -> !u.id().equals(alvo.id()) && u.papel() == Papel.DONO && u.ativo())) {
            return recusa("Mantenha pelo menos um Dono ativo na loja.");
        }
        return Optional.empty();
    }

    /** {@code situacaoDoUsuario} ({@code usuario.ts:281-287}): a situação que a lista mostra. */
    public static String situacao(boolean ativo, boolean senhaProvisoria, Instant bloqueadoAte, Instant agora) {
        if (!ativo) {
            return "Desativado";
        }
        if (bloqueadoAte != null && bloqueadoAte.isAfter(agora)) {
            return "Bloqueado (senhas erradas)";
        }
        return senhaProvisoria ? "Senha provisória" : "Ativo";
    }

    /** Ninguém dá ao Personalizado uma função que não tem (o Administrador não dá o que é só do Dono). */
    private static Optional<ErroCampo> daFuncoes(ParaRegra ator, List<Permissao> lista) {
        if (lista == null || lista.stream().allMatch(p -> Permissoes.CONCEDIVEIS.contains(p) && pode(ator, p))) {
            return Optional.empty();
        }
        return recusa("Você só pode dar ao Personalizado as funções que você mesmo tem.", "permissoes");
    }

    private static boolean pode(ParaRegra quem, Permissao p) {
        return Permissoes.pode(quem.papel(), quem.permissoes(), p);
    }

    private static Optional<ErroCampo> recusa(String mensagem) {
        return recusa(mensagem, "_");
    }

    private static Optional<ErroCampo> recusa(String mensagem, String campo) {
        return Optional.of(new ErroCampo(campo, mensagem));
    }

    /** Um campo de texto do formulário: mandado uma vez só, é o texto; mais de uma vez não é texto ({@code null}). */
    private static String texto(List<String> valores) {
        return valores == null || valores.size() != 1 ? null : valores.get(0);
    }
}
