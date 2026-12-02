package com.saasluanmori.service;

import com.saasluanmori.config.TenantContext;
import com.saasluanmori.config.UsuarioLogado;
import com.saasluanmori.domain.AcaoAuditoria;
import com.saasluanmori.domain.CadastroProduto;
import com.saasluanmori.domain.ErroCampo;
import com.saasluanmori.domain.Fornecedor;
import com.saasluanmori.domain.MedidasProduto;
import com.saasluanmori.domain.MovimentoEstoque;
import com.saasluanmori.domain.OrdemAlfabetica;
import com.saasluanmori.domain.Papel;
import com.saasluanmori.domain.Permissao;
import com.saasluanmori.domain.Usuario;
import com.saasluanmori.domain.Permissoes;
import com.saasluanmori.domain.Produto;
import com.saasluanmori.domain.RegrasEstoque;
import com.saasluanmori.domain.TextoJs;
import com.saasluanmori.repository.FornecedorRepository;
import com.saasluanmori.repository.MovimentoEstoqueRepository;
import com.saasluanmori.repository.ProdutoRepository;
import com.saasluanmori.repository.RegrasEstoqueRepository;
import com.saasluanmori.repository.TravaDaLoja;
import com.saasluanmori.repository.UsuarioRepository;
import com.saasluanmori.service.HistoricoService.Alvo;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Catálogo e estoque inicial da loja. O histórico e a operação sempre compartilham a transação. */
@Service
@Transactional
public class ProdutoService {
    private final UsuarioRepository usuarios;
    private final ProdutoRepository produtos;
    private final MovimentoEstoqueRepository movimentos;
    private final RegrasEstoqueRepository regras;
    private final FornecedorRepository fornecedores;
    private final TravaDaLoja trava;
    private final HistoricoService historico;

    public ProdutoService(ProdutoRepository produtos, MovimentoEstoqueRepository movimentos, RegrasEstoqueRepository regras,
            FornecedorRepository fornecedores, TravaDaLoja trava, HistoricoService historico, UsuarioRepository usuarios) {
        this.usuarios = usuarios;
        this.produtos = produtos;
        this.movimentos = movimentos;
        this.regras = regras;
        this.fornecedores = fornecedores;
        this.trava = trava;
        this.historico = historico;
    }

    /** Serializa a gravação antes de reler o papel e as permissões atuais de quem fez o pedido. */
    UsuarioLogado iniciarGravacao(UsuarioLogado quem, Permissao permissao) {
        trava.travar("produtos:codigos");
        UsuarioLogado atual = quem;
        if (quem.papel() != Papel.SUPER_ADMIN) {
            Usuario u = usuarios.findByTenantIdAndId(TenantContext.require(), quem.usuarioId())
                    .filter(Usuario::isAtivo).orElseThrow(() -> ErroDeRegra.de(403, UsuarioService.ACESSO_DESATIVADO));
            atual = new UsuarioLogado(quem.lojaId(), quem.lojaNome(), quem.lojaSubdominio(), u.getId(), u.getPapel(),
                    u.getPermissoes(), u.getNome(), u.getUsuario(), quem.sessaoId(), quem.senhaProvisoria());
        }
        if (!atual.pode(permissao)) throw ErroDeRegra.de(403, Permissoes.mensagemSemPermissao(permissao));
        return atual;
    }

    @Transactional(readOnly = true)
    public List<Produto> listar() {
        return produtos.findByTenantIdAndExcluidoFalse(TenantContext.require()).stream()
                .sorted(Comparator.comparing(Produto::getNome, OrdemAlfabetica.PT_BR_COMPARADOR)
                        .thenComparing(Produto::getCriadoEm).thenComparing(Produto::getId)).toList();
    }

    @Transactional(readOnly = true)
    public Produto buscar(UUID id) {
        if (id == null) throw ErroDeRegra.de(404, "Produto não encontrado.");
        return produtos.findByTenantIdAndIdAndExcluidoFalse(TenantContext.require(), id)
                .orElseThrow(() -> ErroDeRegra.de(404, "Produto não encontrado."));
    }

    @Transactional(readOnly = true)
    public boolean temHistorico(UUID id) {
        return movimentos.existsByTenantIdAndProdutoIdAndTipoNot(TenantContext.require(), id, "inicial");
    }

    @Transactional(readOnly = true)
    public RegrasEstoque regras() {
        return regras.findByTenantId(TenantContext.require()).orElseGet(RegrasEstoque::padrao);
    }

    public Produto cadastrar(UsuarioLogado quem, CadastroProduto entrada, int inicial, Integer custo, boolean mesmoAssim) {
        UsuarioLogado atual = iniciarGravacao(quem, Permissao.PRODUTOS_CADASTRAR);
        CadastroProduto dados = conferir(entrada);
        if (inicial < 0 || inicial > 9999999) {
            throw campo("estoqueInicial", dados.unidade().equals("kg") ? "O estoque inicial é um peso de 0 em diante (até 3 casas)."
                    : "O estoque inicial é um número inteiro de unidades, de 0 em diante.");
        }
        if (custo != null && custo < 0) throw campo("custoInicialCentavos", "O custo do estoque inicial não pode ser negativo.");
        if (custo != null && custo == 0) custo = null;
        if (custo != null && inicial == 0) throw campo("custoInicialCentavos", "Informe o custo só quando houver estoque inicial.");
        unidadePermitida(dados.unidade());
        if (custo != null && !atual.pode(Permissao.PRODUTOS_ALTERAR)) throw ErroDeRegra.de(403, "Custo do estoque inicial: só o Dono ou o Administrador.");
        fornecedorAtivo(dados.fornecedorId());
        List<Produto> catalogo = listar();
        conferirBarras(dados.codigoBarras(), null, catalogo);
        if (!mesmoAssim) conferirParecido(dados, null, catalogo);
        Produto p = produtos.save(new Produto(proximoCodigo(catalogo, dados.codigoBarras()), dados));
        if (inicial > 0) movimentos.save(new MovimentoEstoque(p.getId(), "inicial", inicial, "Estoque inicial", null, null, custo));
        Map<String, Object> detalhes = inicial == 0 ? Map.of("codigoInterno", p.getCodigoInterno())
                : Map.of("codigoInterno", p.getCodigoInterno(), "estoqueInicial", inicial, "unidade", dados.unidade());
        historico.registrar(quem.usuarioId(), AcaoAuditoria.PRODUTO_CRIADO, new Alvo("produto", p.getId()), detalhes);
        return p;
    }

    public Produto alterar(UsuarioLogado quem, UUID id, java.util.function.UnaryOperator<CadastroProduto> mudanca, boolean mesmoAssim) {
        iniciarGravacao(quem, Permissao.PRODUTOS_ALTERAR);
        Produto p = buscar(id);
        CadastroProduto antes = p.cadastro();
        CadastroProduto d = conferir(mudanca.apply(antes));
        if (antes.equals(d)) return p;
        List<String> campos = new ArrayList<>();
        if (!Objects.equals(antes.nome(), d.nome())) campos.add("nome");
        if (!Objects.equals(antes.codigoBarras(), d.codigoBarras())) campos.add("codigoBarras");
        if (!Objects.equals(antes.marca(), d.marca())) campos.add("marca");
        if (!Objects.equals(antes.pesoGramas(), d.pesoGramas())) campos.add("pesoGramas");
        if (!Objects.equals(antes.fornecedorId(), d.fornecedorId())) {
            fornecedorAtivo(d.fornecedorId());
            campos.add("fornecedorId");
        }
        if (campos.contains("codigoBarras")) conferirBarras(d.codigoBarras(), id, listar());
        if (!antes.unidade().equals(d.unidade())) {
            unidadePermitida(d.unidade());
            if (temHistorico(id)) throw new ErroDeRegra(409, antes.nome() + " já tem vendas ou movimentos de estoque: a unidade não pode mudar (o saldo e as vendas estão em "
                    + (antes.unidade().equals("kg") ? "kg" : "unidades") + "). Para vender de outro jeito, cadastre um produto novo e inative este.",
                    null, null, List.of(new ErroCampo("unidade", "Não muda com história.")));
            campos.add("unidade");
        }
        if (!mesmoAssim && campos.stream().anyMatch(Set.of("marca","nome","pesoGramas")::contains)) conferirParecido(d, id, listar());
        p.aplicar(d);
        Alvo alvo = new Alvo("produto", id);
        if (d.precoCentavos() != antes.precoCentavos()) historico.registrar(quem.usuarioId(), AcaoAuditoria.PRODUTO_PRECO_ALTERADO, alvo,
                Map.of("de", antes.precoCentavos(), "para", d.precoCentavos()));
        if (!campos.isEmpty()) historico.registrar(quem.usuarioId(), AcaoAuditoria.PRODUTO_ALTERADO, alvo, Map.of("campos", campos));
        return p;
    }

    public Produto ativo(UsuarioLogado quem, UUID id, boolean ativo) {
        iniciarGravacao(quem, Permissao.PRODUTOS_ALTERAR);
        Produto p = buscar(id);
        if (p.isAtivo() != ativo) {
            p.definirAtivo(ativo);
            historico.registrar(quem.usuarioId(), ativo ? AcaoAuditoria.PRODUTO_REATIVADO : AcaoAuditoria.PRODUTO_INATIVADO, new Alvo("produto", id));
        }
        return p;
    }

    public Produto excluir(UsuarioLogado quem, UUID id) {
        iniciarGravacao(quem, Permissao.PRODUTOS_ALTERAR);
        Produto p = buscar(id);
        if (temHistorico(id)) throw ErroDeRegra.de(409, p.getNome() + " tem vendas ou movimentos de estoque e não pode ser excluído. Use “Inativar”.");
        p.excluir();
        historico.registrar(quem.usuarioId(), AcaoAuditoria.PRODUTO_EXCLUIDO, null,
                Map.of("nome", p.getNome(), "codigo", Objects.requireNonNullElse(p.getCodigoBarras(), p.getCodigoInterno())));
        return p;
    }

    private void unidadePermitida(String u) {
        RegrasEstoque r = regras();
        boolean kg = u.equals("kg");
        if (kg ? !r.isPorQuilo() : !r.isPorUnidade()) throw ErroDeRegra.noCampo(kg
                ? "Esta loja não vende por quilo. Ligue o kg em Produtos e estoque → Regras do estoque."
                : "Esta loja não vende por unidade.", "unidade", "Unidade desligada nas regras da loja.");
    }

    private void fornecedorAtivo(UUID id) {
        if (id != null && fornecedores.findByTenantIdAndId(TenantContext.require(), id).filter(Fornecedor::isAtivo).isEmpty())
            throw ErroDeRegra.noCampo("Fornecedor não encontrado ou desativado. Escolha outro na lista.", "fornecedorId", "Fornecedor inválido.");
    }

    private static String proximoCodigo(List<Produto> catalogo, String barras) {
        Set<String> usados = new HashSet<>();
        usados.add(barras);
        long maior = 0;
        for (Produto p : catalogo) {
            maior = Math.max(maior, Long.parseLong(p.getCodigoInterno()));
            usados.add(p.getCodigoInterno());
            usados.add(p.getCodigoBarras());
        }
        String codigo;
        do {
            if (++maior > 9007199254740991L) throw ErroDeRegra.de(409, "O código interno passou do limite de dígitos.");
            codigo = String.format(java.util.Locale.ROOT, "%04d", maior);
        } while (usados.contains(codigo));
        return codigo;
    }

    private static void conferirBarras(String codigo, UUID id, List<Produto> catalogo) {
        if (codigo == null) return;
        for (Produto p : catalogo) {
            if (!p.getId().equals(id) && (codigo.equals(p.getCodigoBarras()) || codigo.equals(p.getCodigoInterno())))
                throw new ErroDeRegra(409, "Código de barras repetido: " + codigo + " já está vinculado ao produto \"" + p.getNome() + "\".",
                        null, null, List.of(new ErroCampo("codigoBarras", "Já usado em \"" + p.getNome() + "\".")));
        }
    }

    private static void conferirParecido(CadastroProduto d, UUID id, List<Produto> catalogo) {
        for (Produto p : catalogo) {
            if (!p.getId().equals(id) && chave(p.getNome()).equals(chave(d.nome())) && chave(p.getMarca()).equals(chave(d.marca()))
                    && Objects.equals(p.getPesoGramas(), d.pesoGramas()))
                throw ErroDeRegra.de(409, "Já existe produto com o mesmo nome, marca e peso: \"" + p.getNome() + "\" (código " + p.getCodigoInterno() + ").", "produto_parecido");
        }
    }

    private static String chave(String s) {
        return s == null ? "" : TextoJs.linha(s).toLowerCase(MedidasProduto.PT_BR);
    }

    static ErroDeRegra campo(String nome, String mensagem) {
        return ErroDeRegra.noCampo(mensagem, nome, mensagem);
    }

    private static CadastroProduto conferir(CadastroProduto d) {
        String nome = d.nome() == null ? "" : TextoJs.trim(java.text.Normalizer.normalize(d.nome(), java.text.Normalizer.Form.NFC));
        if (nome.isEmpty()) throw campo("nome", "Informe o nome do produto.");
        if (nome.length() > 120) throw campo("nome", "O nome pode ter até 120 caracteres.");
        if (TextoJs.temControle(nome)) throw campo("nome", "O nome contém caracteres inválidos.");
        String barras = d.codigoBarras() == null ? "" : TextoJs.trim(d.codigoBarras());
        if (!barras.isEmpty() && !barras.matches("[0-9]+")) throw campo("codigoBarras", "O código de barras deve ter só números.");
        if (barras.length() > 64) throw campo("codigoBarras", "O código de barras pode ter até 64 dígitos.");
        if (d.precoCentavos() <= 0) throw campo("precoCentavos", "O preço de venda deve ser maior que zero. Brinde é lançado na venda (100% de desconto, com autorização do Dono).");
        String marca = d.marca() == null ? "" : TextoJs.linha(d.marca());
        if (marca.length() > 60) throw campo("marca", "A marca pode ter até 60 caracteres.");
        if (TextoJs.temControle(marca)) throw campo("marca", "A marca contém caracteres inválidos.");
        Integer peso = d.pesoGramas();
        if (peso != null && (peso < 0 || peso > 1000000)) throw campo("pesoGramas", "O peso vai de 0 a 1.000 kg, com até 3 casas (gramas).");
        if (!"un".equals(d.unidade()) && !"kg".equals(d.unidade())) throw campo("unidade", "Escolha como o produto é vendido: por unidade (un) ou por quilo (kg).");
        return new CadastroProduto(nome, barras.isEmpty() ? null : barras, d.precoCentavos(), marca.isEmpty() ? null : marca,
                peso != null && peso == 0 ? null : peso, d.unidade(), d.fornecedorId());
    }
}
