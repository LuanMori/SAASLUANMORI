package com.saasluanmori.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.saasluanmori.domain.RegrasDoUsuario.Alteracao;
import com.saasluanmori.domain.RegrasDoUsuario.Alterar;
import com.saasluanmori.domain.RegrasDoUsuario.Criar;
import com.saasluanmori.domain.RegrasDoUsuario.ExcluirDados;
import com.saasluanmori.domain.RegrasDoUsuario.NovoUsuario;
import com.saasluanmori.domain.RegrasDoUsuario.ParaRegra;
import com.saasluanmori.domain.RegrasDoUsuario.PedidoDeAlteracao;
import com.saasluanmori.domain.RegrasDoUsuario.RedefinirSenha;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * As regras dos usuários da loja, uma a uma, com as mesmas entradas e saídas dos testes do sistema antigo
 * ({@code legacy/core/test/usuario.test.ts:87-307}) e de {@code docs/migracao/03-REGRAS-DE-NEGOCIO.md} §3, mais o que
 * muda num formulário (decisão T25).
 */
class RegrasDoUsuarioTest {

    private static final UUID DONO = UUID.randomUUID();
    private static final UUID DONO2 = UUID.randomUUID();
    private static final UUID ADM = UUID.randomUUID();
    private static final UUID VEND = UUID.randomUUID();
    private static final UUID SUP = UUID.randomUUID();

    private static final ParaRegra dono = new ParaRegra(DONO, Papel.DONO, true, List.of());
    private static final ParaRegra dono2 = new ParaRegra(DONO2, Papel.DONO, true, List.of());
    private static final ParaRegra adm = new ParaRegra(ADM, Papel.ADMINISTRADOR, true, List.of());
    private static final ParaRegra vend = new ParaRegra(VEND, Papel.VENDEDOR, true, List.of());
    private static final ParaRegra sup = new ParaRegra(SUP, Papel.SUPER_ADMIN, true, List.of());
    private static final List<ParaRegra> loja = List.of(dono, adm, vend);

    /** Os campos como um formulário manda: cada nome com um valor (ou mais, separados por "|"). */
    private static Map<String, List<String>> campos(String... pares) {
        Map<String, List<String>> m = new LinkedHashMap<>();
        for (int i = 0; i < pares.length; i += 2) {
            m.put(pares[i], List.of(pares[i + 1].split("\\|", -1)));
        }
        return m;
    }

    private static List<String> camposComErro(Resultado<?> r) {
        return r.erros().stream().map(ErroCampo::campo).toList();
    }

    private static String mensagem(Resultado<?> r) {
        return r.ok() ? "" : r.erros().get(0).mensagem();
    }

    private static String mensagem(Optional<ErroCampo> r) {
        return r.map(ErroCampo::mensagem).orElse("");
    }

    private static Alterar alterar(String nome, Papel papel, Boolean ativo, List<Permissao> permissoes) {
        return new Alterar(new Alteracao(nome, papel, ativo, permissoes));
    }

    // ---------------------------------------------------------------- dados

    @Test
    void nomeLoginMinusculoSemEspacoPapelESenhaProvisoria() {
        Resultado<NovoUsuario> r = RegrasDoUsuario.validarNovo(campos("nome", "  Maria   Souza ", "usuario", " Maria.Souza ", "papel", "vendedor", "senha", "caixa-da-loja-1"));
        assertThat(r.ok()).isTrue();
        assertThat(r.valor()).isEqualTo(new NovoUsuario("Maria Souza", "maria.souza", Papel.VENDEDOR, "caixa-da-loja-1", null));

        assertThat(camposComErro(RegrasDoUsuario.validarNovo(campos("nome", "M", "usuario", "maria souza", "papel", "super_admin", "senha", "123"))))
                .containsExactly("nome", "usuario", "papel", "senha");
        assertThat(camposComErro(RegrasDoUsuario.validarNovo(campos("nome", "Maria", "usuario", "maria", "papel", "dono", "senha", "caixa-da-loja-1", "lojaId", "x"))))
                .containsExactly("lojaId");
        assertThat(camposComErro(RegrasDoUsuario.validarNovo(campos("nome", "Ma\u0000ria", "usuario", "maria", "papel", "dono", "senha", "caixa-da-loja-1"))))
                .containsExactly("nome");
        assertThat(camposComErro(RegrasDoUsuario.validarNovo(campos("nome", "x".repeat(121), "usuario", "maria", "papel", "dono", "senha", "caixa-da-loja-1"))))
                .containsExactly("nome");
    }

    @Test
    void asMensagensDeCadaCampo() {
        Resultado<NovoUsuario> r = RegrasDoUsuario.validarNovo(campos("nome", "M", "usuario", "_ana", "papel", "chefe", "senha", "1234567"));
        assertThat(r.erros()).containsExactly(
                new ErroCampo("nome", "Informe o nome da pessoa."),
                new ErroCampo("usuario", "O usuário (login) tem de 2 a 40 letras minúsculas ou números, sem espaço (pode ter ponto, hífen e _)."),
                new ErroCampo("papel", "Escolha o papel: Dono, Administrador, Vendedor, Personalizado."),
                new ErroCampo("senha", "A senha precisa ter pelo menos 8 caracteres."));
        assertThat(mensagem(RegrasDoUsuario.validarNovo(campos("nome", "x".repeat(121), "usuario", "maria", "papel", "vendedor", "senha", "caixa-da-loja-1"))))
                .isEqualTo("O nome pode ter até 120 caracteres.");
        assertThat(mensagem(RegrasDoUsuario.validarNovo(campos("nome", "Ma\u0007ria", "usuario", "maria", "papel", "vendedor", "senha", "caixa-da-loja-1"))))
                .isEqualTo("O nome contém caracteres inválidos.");
        // a senha confere o login e o nome da pessoa
        assertThat(mensagem(RegrasDoUsuario.validarNovo(campos("nome", "Maria Souza", "usuario", "mariasouza", "papel", "vendedor", "senha", "MariaSouza99"))))
                .isEqualTo("A senha não pode ter o seu usuário ou o seu nome.");
        assertThat(mensagem(RegrasDoUsuario.validarNovo(campos("nome", "Maria Souza", "usuario", "maria", "papel", "vendedor", "senha", "senha123"))))
                .isEqualTo("Esta senha é fácil de adivinhar. Escolha outra.");
        assertThat(mensagem(RegrasDoUsuario.validarNovo(campos("nome", "Maria Souza", "usuario", "maria", "papel", "vendedor", "senha", "x".repeat(129)))))
                .isEqualTo("A senha pode ter até 128 caracteres.");
    }

    @Test
    void numFormularioUmCampoDeTextoMandadoDuasVezesNaoETexto() {
        Resultado<NovoUsuario> r = RegrasDoUsuario.validarNovo(campos("nome", "Maria|Maria", "usuario", "maria|maria", "papel", "vendedor|vendedor", "senha", "caixa-da-loja-1|x"));
        assertThat(r.erros()).extracting(ErroCampo::campo).containsExactly("nome", "usuario", "papel", "senha");
        assertThat(r.erros().get(0).mensagem()).isEqualTo("Informe o nome da pessoa.");
        assertThat(r.erros().get(3).mensagem()).isEqualTo("A senha precisa ter pelo menos 8 caracteres.");
        // sem nenhum campo, cada um dá o seu aviso
        assertThat(camposComErro(RegrasDoUsuario.validarNovo(Map.of()))).containsExactly("nome", "usuario", "papel", "senha");
    }

    @Test
    void personalizadoPrecisaDeFuncoesSoDasQueSePodemDarComOAcessoATelaDoExtra() {
        String[] base = {"nome", "Gil Souza", "usuario", "gil", "senha", "senha-forte-123"};
        Resultado<NovoUsuario> v = RegrasDoUsuario.validarNovo(mais(base, "papel", "personalizado", "permissoes", "relatorios|vender|vender"));
        assertThat(v.valor().permissoes()).containsExactly(Permissao.VENDER, Permissao.RELATORIOS); // sem repetir, na ordem da lista
        assertThat(camposComErro(RegrasDoUsuario.validarNovo(mais(base, "papel", "personalizado")))).containsExactly("permissoes");
        assertThat(mensagem(RegrasDoUsuario.validarNovo(mais(base, "papel", "personalizado")))).isEqualTo("Marque pelo menos uma função para o Personalizado.");
        assertThat(mensagem(RegrasDoUsuario.validarNovo(mais(base, "papel", "personalizado", "permissoes", "brinde"))))
                .isEqualTo("Esta função não pode ser dada a um Personalizado: brinde.");
        assertThat(mensagem(RegrasDoUsuario.validarNovo(mais(base, "papel", "personalizado", "permissoes", "usuarios")))).contains("não pode ser dada");
        assertThat(mensagem(RegrasDoUsuario.validarNovo(mais(base, "papel", "personalizado", "permissoes", "dados.restaurar")))).contains("não pode ser dada");
        assertThat(mensagem(RegrasDoUsuario.validarNovo(mais(base, "papel", "vendedor", "permissoes", "vender"))))
                .isEqualTo("Funções escolhidas só no papel Personalizado.");
        // o extra de uma tela pede o acesso a ela
        assertThat(mensagem(RegrasDoUsuario.validarNovo(mais(base, "papel", "personalizado", "permissoes", "clientes.cpf"))))
                .isEqualTo("Para “Ver o CPF completo do cliente”, marque também a tela “Clientes”.");
        assertThat(mensagem(RegrasDoUsuario.validarAlteracao(new PedidoDeAlteracao(null, null, null, List.of("relatorios", "estorno")))))
                .isEqualTo("Para “Cancelar venda e devolver itens sem pedir senha”, marque também a tela “Frente de caixa”.");
        Resultado<NovoUsuario> coerente = RegrasDoUsuario.validarNovo(mais(base, "papel", "personalizado", "permissoes", "clientes.cpf|clientes|produtos.cadastrar|loja.configurar"));
        assertThat(coerente.valor().permissoes()).containsExactly(Permissao.CLIENTES, Permissao.CLIENTES_CPF, Permissao.PRODUTOS_CADASTRAR, Permissao.LOJA_CONFIGURAR);
    }

    private static Map<String, List<String>> mais(String[] base, String... pares) {
        String[] todos = new String[base.length + pares.length];
        System.arraycopy(base, 0, todos, 0, base.length);
        System.arraycopy(pares, 0, todos, base.length, pares.length);
        return campos(todos);
    }

    @Test
    void alteracaoPeloMenosUmCampo() {
        Resultado<Alteracao> r = RegrasDoUsuario.validarAlteracao(new PedidoDeAlteracao(null, "administrador", false, null));
        assertThat(r.valor()).isEqualTo(new Alteracao(null, Papel.ADMINISTRADOR, false, null));
        assertThat(RegrasDoUsuario.validarAlteracao(new PedidoDeAlteracao(null, null, null, null)).erros())
                .containsExactly(new ErroCampo("_", "Nada para alterar."));
        assertThat(camposComErro(RegrasDoUsuario.validarAlteracao(new PedidoDeAlteracao("M", "chefe", null, List.of())))).containsExactly("nome", "papel", "permissoes");
        assertThat(RegrasDoUsuario.validarAlteracao(new PedidoDeAlteracao("  Ana   Maria ", null, null, null)).valor().nome()).isEqualTo("Ana Maria");
        assertThat(RegrasDoUsuario.validarAlteracao(PedidoDeAlteracao.doAtivo(true)).valor()).isEqualTo(new Alteracao(null, null, true, null));
    }

    // ---------------------------------------------------------------- quem gerencia quem

    @Test
    void vendedorNaoGerenciaUsuarios() {
        assertThat(mensagem(RegrasDoUsuario.conferirGestao(vend, null, new Criar(Papel.VENDEDOR, null), loja)))
                .isEqualTo("Cadastrar, alterar e desativar usuários: só o Dono ou o Administrador.");
    }

    @Test
    void administradorGerenciaVendedorEAdministradorMasNaoMexeEmDonoNemPromoveADono() {
        assertThat(RegrasDoUsuario.conferirGestao(adm, null, new Criar(Papel.VENDEDOR, null), loja)).isEmpty();
        assertThat(RegrasDoUsuario.conferirGestao(adm, null, new Criar(Papel.DONO, null), loja))
                .contains(new ErroCampo("papel", "O Dono e o Administrador só são cadastrados pelo suporte (Adm. Sup), na implantação do sistema."));
        assertThat(mensagem(RegrasDoUsuario.conferirGestao(adm, vend, alterar(null, Papel.DONO, null, null), loja))).startsWith("Só um Dono");
        ParaRegra adm2 = new ParaRegra(UUID.randomUUID(), Papel.ADMINISTRADOR, true, List.of());
        assertThat(RegrasDoUsuario.conferirGestao(adm, adm2, alterar("Caio Lima", null, null, null), loja)).isEmpty();
        assertThat(mensagem(RegrasDoUsuario.conferirGestao(adm, dono, new RedefinirSenha(), loja)))
                .isEqualTo("Só um Dono altera, desativa ou redefine a senha de outro Dono, ou dá o papel de Dono.");
        assertThat(mensagem(RegrasDoUsuario.conferirGestao(adm, dono, alterar(null, null, false, null), loja))).startsWith("Só um Dono");
        assertThat(RegrasDoUsuario.conferirGestao(adm, vend, new RedefinirSenha(), loja)).isEmpty();
    }

    @Test
    void ninguemSeDesativaNemMudaOProprioPapelAPropriaSenhaEEmTrocarMinhaSenha() {
        assertThat(RegrasDoUsuario.conferirGestao(adm, adm, alterar(null, null, false, null), loja))
                .contains(new ErroCampo("ativo", "Você não pode desativar o seu próprio usuário."));
        assertThat(RegrasDoUsuario.conferirGestao(dono, dono, alterar(null, Papel.VENDEDOR, null, null), List.of(dono, dono2)))
                .contains(new ErroCampo("papel", "Você não pode mudar o seu próprio papel nem as suas funções. Peça a outro Dono."));
        assertThat(RegrasDoUsuario.conferirGestao(dono, dono, alterar("Ana Maria", Papel.DONO, null, null), loja)).isEmpty();
        assertThat(mensagem(RegrasDoUsuario.conferirGestao(adm, adm, new RedefinirSenha(), loja))).isEqualTo("Para a sua própria senha, use “Trocar minha senha”.");
        // as próprias funções também não
        ParaRegra gil = new ParaRegra(UUID.randomUUID(), Papel.PERSONALIZADO, true, List.of("vender"));
        assertThat(mensagem(RegrasDoUsuario.conferirGestao(gil, gil, alterar(null, null, null, List.of(Permissao.CAIXA)), List.of(gil))))
                .isEqualTo("Cadastrar, alterar e desativar usuários: só o Dono ou o Administrador.");
    }

    @Test
    void aLojaNuncaFicaSemUmDonoAtivo() {
        ParaRegra outroDono = new ParaRegra(UUID.randomUUID(), Papel.DONO, true, List.of());
        // com dois Donos, um pode tirar o outro
        assertThat(RegrasDoUsuario.conferirGestao(dono, outroDono, alterar(null, null, false, null), List.of(dono, outroDono))).isEmpty();
        // o Dono desativado não conta
        ParaRegra donoDesativado = new ParaRegra(DONO, Papel.DONO, false, List.of());
        assertThat(mensagem(RegrasDoUsuario.conferirGestao(dono, outroDono, alterar(null, Papel.VENDEDOR, null, null), List.of(outroDono, donoDesativado))))
                .isEqualTo("Mantenha pelo menos um Dono ativo na loja.");
        // nem o Adm. Sup deixa a loja sem Dono
        assertThat(mensagem(RegrasDoUsuario.conferirGestao(sup, outroDono, alterar(null, null, false, null), List.of(outroDono))))
                .isEqualTo("Mantenha pelo menos um Dono ativo na loja.");
        // tirar um Dono que já estava desativado não conta
        ParaRegra donoFora = new ParaRegra(UUID.randomUUID(), Papel.DONO, false, List.of());
        assertThat(RegrasDoUsuario.conferirGestao(sup, donoFora, alterar(null, Papel.VENDEDOR, null, null), List.of(donoFora))).isEmpty();
    }

    @Test
    void donoEAdministradorCadastramSoVendedorEPersonalizadoDonoEAdministradorSoOAdmSup() {
        assertThat(RegrasDoUsuario.papeisQuePodeCriar(Papel.DONO, List.of())).containsExactly(Papel.VENDEDOR, Papel.PERSONALIZADO);
        assertThat(RegrasDoUsuario.papeisQuePodeCriar(Papel.ADMINISTRADOR, List.of())).containsExactly(Papel.VENDEDOR, Papel.PERSONALIZADO);
        assertThat(RegrasDoUsuario.papeisQuePodeCriar(Papel.VENDEDOR, List.of())).isEmpty();
        assertThat(RegrasDoUsuario.papeisQuePodeCriar(Papel.PERSONALIZADO, List.of("vender", "usuarios"))).isEmpty();
        assertThat(RegrasDoUsuario.papeisQuePodeCriar(Papel.SUPER_ADMIN, List.of()))
                .containsExactly(Papel.DONO, Papel.ADMINISTRADOR, Papel.VENDEDOR, Papel.PERSONALIZADO);
        assertThat(mensagem(RegrasDoUsuario.conferirGestao(dono, null, new Criar(Papel.ADMINISTRADOR, null), loja))).contains("só são cadastrados pelo suporte");
        assertThat(RegrasDoUsuario.conferirGestao(dono, vend, alterar(null, Papel.ADMINISTRADOR, null, null), loja))
                .contains(new ErroCampo("papel", "Só o suporte (Adm. Sup) dá o papel de Dono ou de Administrador."));
        assertThat(RegrasDoUsuario.conferirGestao(dono, adm, alterar(null, Papel.VENDEDOR, null, null), loja)).isEmpty(); // tirar o papel pode
        // o Adm. Sup cadastra o Dono (implantação) e o Administrador, e dá esses papéis
        assertThat(RegrasDoUsuario.conferirGestao(sup, null, new Criar(Papel.DONO, null), List.of())).isEmpty();
        assertThat(RegrasDoUsuario.conferirGestao(sup, vend, alterar(null, Papel.ADMINISTRADOR, null, null), loja)).isEmpty();
        assertThat(RegrasDoUsuario.conferirGestao(sup, dono, new RedefinirSenha(), loja)).isEmpty();
        // ninguém da loja mexe no Adm. Sup (ele não é da loja)
        assertThat(RegrasDoUsuario.conferirGestao(dono, sup, alterar(null, null, false, null), loja)).contains(new ErroCampo("_", "Usuário não encontrado."));
    }

    @Test
    void personalizadoPrecisaDeFuncoesQueQuemCadastraTambemTem() {
        assertThat(RegrasDoUsuario.conferirGestao(dono, null, new Criar(Papel.PERSONALIZADO, List.of(Permissao.VENDER, Permissao.FINANCEIRO)), loja)).isEmpty();
        assertThat(RegrasDoUsuario.conferirGestao(dono, null, new Criar(Papel.PERSONALIZADO, List.of()), loja))
                .contains(new ErroCampo("permissoes", "Marque pelo menos uma função para o Personalizado."));
        // um Personalizado que gerencia usuários não existe (a gestão de usuários não se dá)
        ParaRegra gil = new ParaRegra(UUID.randomUUID(), Papel.PERSONALIZADO, true, List.of("vender"));
        assertThat(RegrasDoUsuario.conferirGestao(gil, null, new Criar(Papel.VENDEDOR, null), loja)).isPresent();
        // virar Personalizado pede as funções; funções só no Personalizado
        assertThat(mensagem(RegrasDoUsuario.conferirGestao(dono, vend, alterar(null, Papel.PERSONALIZADO, null, null), loja)))
                .isEqualTo("Marque pelo menos uma função para o Personalizado.");
        assertThat(RegrasDoUsuario.conferirGestao(dono, vend, alterar(null, Papel.PERSONALIZADO, null, List.of(Permissao.CAIXA)), loja)).isEmpty();
        assertThat(RegrasDoUsuario.conferirGestao(adm, gil, alterar(null, null, null, List.of(Permissao.CAIXA, Permissao.COMPRAS)), List.of(dono, adm, vend, gil))).isEmpty();
        assertThat(RegrasDoUsuario.conferirGestao(dono, vend, alterar(null, null, null, List.of(Permissao.CAIXA)), loja))
                .contains(new ErroCampo("permissoes", "Funções escolhidas só no papel Personalizado."));
    }

    @Test
    void excluirDadosSoODonoSoDeUsuarioDesativadoNuncaDeSiMesmo() {
        ParaRegra fora = new ParaRegra(UUID.randomUUID(), Papel.VENDEDOR, false, List.of());
        assertThat(RegrasDoUsuario.conferirGestao(dono, fora, new ExcluirDados(), loja)).isEmpty();
        assertThat(RegrasDoUsuario.conferirGestao(sup, fora, new ExcluirDados(), loja)).isEmpty();
        assertThat(mensagem(RegrasDoUsuario.conferirGestao(adm, fora, new ExcluirDados(), loja))).isEqualTo("Excluir os dados de um usuário desativado (LGPD): só o Dono.");
        assertThat(mensagem(RegrasDoUsuario.conferirGestao(dono, vend, new ExcluirDados(), loja))).isEqualTo("Desative o usuário antes de excluir os dados dele.");
        assertThat(mensagem(RegrasDoUsuario.conferirGestao(dono, new ParaRegra(DONO, Papel.DONO, false, List.of()), new ExcluirDados(), loja)))
                .isEqualTo("Você não pode excluir os seus próprios dados por aqui.");
        assertThat(mensagem(RegrasDoUsuario.conferirGestao(dono, null, new ExcluirDados(), loja))).isEqualTo("Usuário não encontrado.");
    }

    @Test
    void quemFoiDesativadoNaoGerenciaNada() {
        ParaRegra fora = new ParaRegra(DONO, Papel.DONO, false, List.of());
        assertThat(mensagem(RegrasDoUsuario.conferirGestao(fora, null, new Criar(Papel.VENDEDOR, null), loja)))
                .isEqualTo("Cadastrar, alterar e desativar usuários: só o Dono ou o Administrador.");
    }

    @Test
    void situacaoNaListaDeUsuarios() {
        Instant agora = Instant.parse("2026-11-18T12:00:00Z");
        assertThat(RegrasDoUsuario.situacao(false, false, null, agora)).isEqualTo("Desativado");
        assertThat(RegrasDoUsuario.situacao(true, true, Instant.parse("2026-11-18T12:01:00Z"), agora)).isEqualTo("Bloqueado (senhas erradas)");
        assertThat(RegrasDoUsuario.situacao(true, true, Instant.parse("2026-11-18T11:00:00Z"), agora)).isEqualTo("Senha provisória");
        assertThat(RegrasDoUsuario.situacao(true, false, null, agora)).isEqualTo("Ativo");
        // o bloqueio que termina agora já não vale
        assertThat(RegrasDoUsuario.situacao(true, false, agora, agora)).isEqualTo("Ativo");
    }
}
