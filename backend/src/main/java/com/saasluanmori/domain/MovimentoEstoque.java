package com.saasluanmori.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.time.LocalDate;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

@Entity
@Immutable
@Table(name = "movimentos_estoque")
public class MovimentoEstoque extends BaseTenantEntity {

    @Column(name = "produto_id", updatable = false)
    private UUID produtoId;

    @Column(name = "tipo", updatable = false)
    private String tipo;

    @Column(name = "quantidade", updatable = false)
    private int quantidade;

    @Column(name = "motivo", updatable = false)
    private String motivo;

    @Column(name = "observacao", updatable = false)
    private String observacao;

    @Column(name = "dia", updatable = false)
    private LocalDate dia;

    @Column(name = "custo_unitario_centavos", updatable = false)
    private Integer custoUnitarioCentavos;

    protected MovimentoEstoque() {
    }

    public MovimentoEstoque(UUID produtoId, String tipo, int quantidade, String motivo, String observacao, LocalDate dia, Integer custoUnitarioCentavos) {
        this.produtoId = produtoId;
        this.tipo = tipo;
        this.quantidade = quantidade;
        this.motivo = motivo;
        this.observacao = observacao;
        this.dia = dia;
        this.custoUnitarioCentavos = custoUnitarioCentavos;
    }

    public UUID getProdutoId() {
        return produtoId;
    }

    public String getTipo() {
        return tipo;
    }

    public int getQuantidade() {
        return quantidade;
    }

    public String getMotivo() {
        return motivo;
    }

    public String getObservacao() {
        return observacao;
    }

    public LocalDate getDia() {
        return dia;
    }

    public Integer getCustoUnitarioCentavos() {
        return custoUnitarioCentavos;
    }
}
