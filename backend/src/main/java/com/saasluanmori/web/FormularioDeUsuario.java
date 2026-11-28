package com.saasluanmori.web;

import com.saasluanmori.domain.ErroCampo;
import com.saasluanmori.domain.Papel;
import com.saasluanmori.domain.Permissao;
import com.saasluanmori.domain.Permissoes;
import com.saasluanmori.domain.RegrasDeSenha;
import com.saasluanmori.domain.RegrasDoUsuario;
import com.saasluanmori.domain.RegrasDoUsuario.PedidoDeAlteracao;
import com.saasluanmori.domain.TelasDoPersonalizado;
import com.saasluanmori.domain.TextoJs;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * O que as janelas da aba Usuários conferiam e montavam na própria tela antes de mandar ao servidor
 * ({@code legacy/web/src/painel/TelaUsuarios.tsx:497-697}): o usuário novo com as mesmas regras do servidor (os avisos
 * aparecem embaixo de cada campo e o aviso geral fica como estava), a alteração com só o que mudou em relação ao que a
 * janela mostrou (nada mudou: a janela fecha) e a senha provisória nova com as regras da senha da pessoa.
 */
final class FormularioDeUsuario {

    /** Os campos escondidos da janela de editar com o que ela mostrou (o {@code u} da tela antiga). */
    static final String NOME_ANTES = "nome-antes";
    static final String PAPEL_ANTES = "papel-antes";
    static final String PERMISSOES_ANTES = "permissoes-antes";

    private FormularioDeUsuario() {
    }

    /**
     * {@code validarNovoUsuario} na tela ({@code TelaUsuarios.tsx:518-525}): campo → aviso; vazio = pode mandar. Como o
     * {@code Object.fromEntries} da tela, o último aviso de cada campo vale.
     */
    static Map<String, String> conferirNovo(Map<String, List<String>> dados) {
        return porCampo(RegrasDoUsuario.validarNovo(dados).erros());
    }

    /** Os avisos de cada campo de uma recusa (o último de cada campo vale). */
    static Map<String, String> porCampo(List<ErroCampo> erros) {
        Map<String, String> r = new LinkedHashMap<>();
        for (ErroCampo e : erros) {
            r.put(e.campo(), e.mensagem());
        }
        return r;
    }

    /**
     * {@code ModalEditarUsuario.enviar} ({@code TelaUsuarios.tsx:603-611}): só o que mudou em relação ao que a janela
     * mostrou. O nome muda se, sem os espaços das pontas, ficou diferente; o papel, se outro cartão foi marcado; as funções,
     * no Personalizado, se o papel mudou ou se a lista (sem os extras que ficaram sem a tela) ficou diferente. Quem edita a
     * si mesmo não tem os cartões nem as funções na janela. Vazio = nada mudou.
     */
    static Optional<PedidoDeAlteracao> alteracao(Map<String, List<String>> dados, boolean ehEu) {
        String nomeAntes = um(dados, NOME_ANTES);
        String papelAntes = um(dados, PAPEL_ANTES);
        List<String> antes = dados.getOrDefault(PERMISSOES_ANTES, List.of());
        String nome = um(dados, "nome");
        String nomeDaTela = nome == null ? "" : nome;
        String papelDaTela = ehEu || um(dados, "papel") == null ? papelAntes : um(dados, "papel");
        List<String> funcoesDaTela = ehEu ? antes : coerentes(dados.getOrDefault("permissoes", List.of()));

        String novoNome = !TextoJs.trim(nomeDaTela).equals(nomeAntes) ? nomeDaTela : null;
        String novoPapel = papelDaTela != null && !papelDaTela.equals(papelAntes) ? papelDaTela : null;
        List<String> novasFuncoes = null;
        if (Papel.PERSONALIZADO.valor().equals(papelDaTela) && (novoPapel != null || !funcoesDaTela.equals(antes))) {
            novasFuncoes = funcoesDaTela;
        }
        if (novoNome == null && novoPapel == null && novasFuncoes == null) {
            return Optional.empty();
        }
        return Optional.of(new PedidoDeAlteracao(novoNome, novoPapel, null, novasFuncoes));
    }

    /** {@code validarSenhaNova} na tela ({@code TelaUsuarios.tsx:660-663}), com o login e o nome da pessoa. */
    static Optional<String> conferirNovaSenha(String senha, String login, String nome) {
        return RegrasDeSenha.validar(senha, login, nome);
    }

    /** {@code funcoesCoerentes} das funções marcadas (só as que se podem dar, sem os extras sem a tela). */
    private static List<String> coerentes(List<String> chaves) {
        List<Permissao> marcadas = chaves.stream().map(Permissoes::concedivel).flatMap(Optional::stream).toList();
        return Permissoes.chaves(TelasDoPersonalizado.funcoesCoerentes(marcadas));
    }

    /** Um campo mandado uma vez só ({@code null} se não veio, ou veio mais de uma vez). */
    private static String um(Map<String, List<String>> dados, String campo) {
        List<String> v = dados.get(campo);
        return v == null || v.size() != 1 ? null : v.get(0);
    }
}
