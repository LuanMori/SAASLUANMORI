package com.saasluanmori.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import org.hibernate.annotations.DynamicUpdate;

@Entity
@DynamicUpdate
@Table(name = "regras_estoque")
public class RegrasEstoque extends BaseTenantEntity {

    @Column(name = "por_unidade")
    private boolean porUnidade;

    @Column(name = "por_quilo")
    private boolean porQuilo;

    @Column(name = "motivos")
    private String[] motivos;

    protected RegrasEstoque() {
    }

    public static RegrasEstoque padrao() {
        RegrasEstoque r = new RegrasEstoque();
        r.definir(true, true, new String[]{"Perda ou avaria", "Produto vencido", "Correção de contagem", "Outro"});
        return r;
    }

    public void definir(boolean un, boolean kg, String[] lista) {
        porUnidade = un;
        porQuilo = kg;
        motivos = lista.clone();
    }

    public boolean isPorUnidade() {
        return porUnidade;
    }

    public boolean isPorQuilo() {
        return porQuilo;
    }

    public String[] getMotivos() {
        return motivos.clone();
    }
}
