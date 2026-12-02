package com.saasluanmori.service;

import com.saasluanmori.config.TenantContext;
import com.saasluanmori.config.UsuarioLogado;
import com.saasluanmori.domain.AcaoAuditoria;
import com.saasluanmori.domain.Fuso;
import com.saasluanmori.domain.MedidasProduto;
import com.saasluanmori.domain.MovimentoEstoque;
import com.saasluanmori.domain.Permissao;
import com.saasluanmori.domain.Produto;
import com.saasluanmori.domain.RegrasEstoque;
import com.saasluanmori.domain.TextoJs;
import com.saasluanmori.repository.MovimentoEstoqueRepository;
import com.saasluanmori.repository.RegrasEstoqueRepository;
import com.saasluanmori.service.HistoricoService.Alvo;
import java.text.Normalizer;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class EstoqueService {
    private final ProdutoService produtos;
    private final MovimentoEstoqueRepository movimentos;
    private final RegrasEstoqueRepository regras;
    private final HistoricoService historico;

    public EstoqueService(ProdutoService produtos, MovimentoEstoqueRepository movimentos, RegrasEstoqueRepository regras, HistoricoService historico) {
        this.produtos = produtos;
        this.movimentos = movimentos;
        this.regras = regras;
        this.historico = historico;
    }

    @Transactional(readOnly = true)
    public List<MovimentoEstoque> listar(UUID produto, LocalDate inicio, LocalDate fim) {
        return movimentos.doCatalogo(TenantContext.require()).stream().filter(m -> {
            LocalDate dia = m.getDia() == null ? m.getCriadoEm().atZone(Fuso.PADRAO).toLocalDate() : m.getDia();
            return (produto == null || produto.equals(m.getProdutoId())) && (inicio == null || !dia.isBefore(inicio)) && (fim == null || !dia.isAfter(fim));
        }).toList();
    }

    @Transactional(readOnly = true)
    public long saldo(UUID id) {
        produtos.buscar(id);
        return movimentos.findByTenantIdAndProdutoIdOrderByCriadoEmAscIdAsc(TenantContext.require(), id).stream()
                .mapToLong(MovimentoEstoque::getQuantidade).sum();
    }

    public Produto minimo(UsuarioLogado quem, UUID id, int minimo) {
        produtos.iniciarGravacao(quem, Permissao.ESTOQUE_LANCAR);
        Produto p = produtos.buscar(id);
        if (minimo < 0 || minimo > 9999999) throw ProdutoService.campo("estoqueMinimo", "O estoque mínimo deve ser um número de 0 em diante.");
        p.definirMinimo(minimo == 0 ? null : minimo);
        Map<String, Object> detalhes = new HashMap<>();
        detalhes.put("minimo", p.getMinimo());
        detalhes.put("unidade", p.getUnidade());
        historico.registrar(quem.usuarioId(), AcaoAuditoria.ESTOQUE_MINIMO, new Alvo("produto", id), detalhes);
        return p;
    }

    public long lancar(UsuarioLogado quem, UUID id, String tipo, int quantidade, String motivo, String observacao, LocalDate dia) {
        produtos.iniciarGravacao(quem, Permissao.ESTOQUE_LANCAR);
        if (id == null) throw ProdutoService.campo("produtoId", "Escolha o produto.");
        boolean ajuste = "ajuste".equals(tipo);
        if (!ajuste && !"entrada".equals(tipo)) throw ProdutoService.campo("tipo", "Escolha entrada ou ajuste.");
        if (quantidade == 0 || Math.abs((long) quantidade) > 9999999) throw ProdutoService.campo("quantidade", "Informe uma quantidade inteira diferente de zero.");
        if (!ajuste && quantidade < 0) throw ProdutoService.campo("quantidade", "Entrada é sempre positiva. Para tirar do estoque, use ajuste.");
        String razao = motivo == null ? "" : TextoJs.trim(Normalizer.normalize(motivo, Normalizer.Form.NFC));
        if (ajuste && razao.isEmpty()) throw ProdutoService.campo("motivo", "Informe o motivo do ajuste (ex.: perda, avaria, contagem).");
        if (razao.length() > 200) throw ProdutoService.campo("motivo", "O motivo pode ter até 200 caracteres.");
        if (TextoJs.temControle(razao)) throw ProdutoService.campo("motivo", "O motivo contém caracteres inválidos.");
        String obs = observacao == null ? "" : TextoJs.linha(observacao);
        if (obs.length() > 300) throw ProdutoService.campo("observacao", "A observação pode ter até 300 caracteres.");
        if (TextoJs.temControle(obs)) throw ProdutoService.campo("observacao", "A observação contém caracteres inválidos.");
        LocalDate hoje = LocalDate.now(Fuso.PADRAO);
        if (dia != null && dia.getYear() < 2000) throw ProdutoService.campo("dia", "Data inválida.");
        if (dia != null && dia.isAfter(hoje)) throw ProdutoService.campo("dia", "Data no futuro não é permitida.");
        Produto p = produtos.buscar(id);
        List<String> motivos = List.of(produtos.regras().getMotivos());
        if (ajuste && !motivos.contains(razao)) throw ErroDeRegra.noCampo("Escolha o motivo do ajuste: " + String.join(", ", motivos) + ".", "motivo", "Motivo fora da lista da loja.");
        long antes = saldo(id);
        if (antes + quantidade < 0) throw ErroDeRegra.de(409, "O ajuste deixaria o saldo de " + p.getNome() + " negativo (saldo atual " + MedidasProduto.formatar(antes, p.getUnidade()) + ").");
        LocalDate data = hoje.equals(dia) ? null : dia;
        movimentos.save(new MovimentoEstoque(id, tipo, quantidade, razao.isEmpty() ? null : razao, obs.isEmpty() ? null : obs, data, null));
        Map<String, Object> detalhes = new HashMap<>();
        detalhes.put("quantidade", quantidade);
        detalhes.put("unidade", p.getUnidade());
        detalhes.put("motivo", razao);
        if (!obs.isEmpty()) detalhes.put("observacao", obs);
        if (data != null) detalhes.put("dia", data.toString());
        historico.registrar(quem.usuarioId(), ajuste ? AcaoAuditoria.ESTOQUE_AJUSTE : AcaoAuditoria.ESTOQUE_ENTRADA, new Alvo("produto", id), detalhes);
        return antes + quantidade;
    }

    public void definirRegras(UsuarioLogado quem, List<String> unidades, List<String> motivos) {
        produtos.iniciarGravacao(quem, Permissao.LOJA_CONFIGURAR);
        boolean un = unidades.contains("un");
        boolean kg = unidades.contains("kg");
        if ((!un && !kg) || unidades.size() != (un ? 1 : 0) + (kg ? 1 : 0))
            throw ErroDeRegra.de(400, "Escolha pelo menos uma unidade de venda: un (unidade) ou kg (quilo).");
        if (motivos.isEmpty()) throw ErroDeRegra.de(400, "A lista precisa de pelo menos um item.");
        if (motivos.size() > 30) throw ErroDeRegra.de(400, "A lista pode ter até 30 itens.");
        String[] lista = motivos.stream().map(TextoJs::linha).toArray(String[]::new);
        Set<String> vistos = new HashSet<>();
        for (String item : lista) {
            if (item.length() < 2 || item.length() > 60 || TextoJs.temControle(item)) throw ErroDeRegra.de(400, "Cada item tem de 2 a 60 caracteres.");
            if (!vistos.add(item.toLowerCase(MedidasProduto.PT_BR))) throw ErroDeRegra.de(400, "\"" + item + "\" aparece mais de uma vez.");
        }
        RegrasEstoque atual = produtos.regras();
        List<String> secoes = new ArrayList<>();
        if (atual.isPorUnidade() != un || atual.isPorQuilo() != kg) secoes.add("produtos");
        if (!Arrays.equals(atual.getMotivos(), lista)) secoes.add("estoque");
        if (!secoes.isEmpty()) {
            atual.definir(un, kg, lista);
            regras.save(atual);
            historico.registrar(quem.usuarioId(), AcaoAuditoria.LOJA_REGRAS_ALTERADAS, null, Map.of("secoes", secoes));
        }
    }
}
