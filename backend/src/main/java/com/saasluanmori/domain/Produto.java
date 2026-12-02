package com.saasluanmori.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.util.UUID;
import org.hibernate.annotations.DynamicUpdate;

@Entity
@DynamicUpdate
@Table(name = "produtos")
public class Produto extends BaseTenantEntity {

    @Column(name = "codigo_interno", updatable = false)
    private String codigoInterno;

    @Column(name = "nome")
    private String nome;

    @Column(name = "codigo_barras")
    private String codigoBarras;

    @Column(name = "preco_centavos")
    private int precoCentavos;

    @Column(name = "marca")
    private String marca;

    @Column(name = "peso_gramas")
    private Integer pesoGramas;

    @Column(name = "unidade")
    private String unidade;

    @Column(name = "fornecedor_id")
    private UUID fornecedorId;

    @Column(name = "minimo")
    private Integer minimo;

    @Column(name = "ativo")
    private boolean ativo;

    @Column(name = "excluido")
    private boolean excluido;

    protected Produto() {
    }

    public Produto(String codigoInterno, CadastroProduto cadastro) {
        this.codigoInterno = codigoInterno;
        this.ativo = true;
        copiar(cadastro);
    }

    public void aplicar(CadastroProduto cadastro) {
        copiar(cadastro);
    }

    private void copiar(CadastroProduto cadastro) {
        this.nome = cadastro.nome();
        this.codigoBarras = cadastro.codigoBarras();
        this.precoCentavos = cadastro.precoCentavos();
        this.marca = cadastro.marca();
        this.pesoGramas = cadastro.pesoGramas();
        this.unidade = cadastro.unidade();
        this.fornecedorId = cadastro.fornecedorId();
    }

    public CadastroProduto cadastro() {
        return new CadastroProduto(nome, codigoBarras, precoCentavos, marca, pesoGramas, unidade, fornecedorId);
    }

    public void definirMinimo(Integer valor) {
        minimo = valor;
    }

    public void definirAtivo(boolean valor) {
        ativo = valor;
    }

    public void excluir() {
        excluido = true;
        ativo = false;
        minimo = null;
    }

    public String getCodigoInterno() {
        return codigoInterno;
    }

    public String getNome() {
        return nome;
    }

    public String getCodigoBarras() {
        return codigoBarras;
    }

    public int getPrecoCentavos() {
        return precoCentavos;
    }

    public String getMarca() {
        return marca;
    }

    public Integer getPesoGramas() {
        return pesoGramas;
    }

    public String getUnidade() {
        return unidade;
    }

    public UUID getFornecedorId() {
        return fornecedorId;
    }

    public Integer getMinimo() {
        return minimo;
    }

    public boolean isAtivo() {
        return ativo;
    }

    public boolean isExcluido() {
        return excluido;
    }
}
