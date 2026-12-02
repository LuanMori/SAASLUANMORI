package com.saasluanmori.domain;

import java.util.UUID;

/** Os campos editáveis do produto, com preço em centavos e peso em gramas. */
public record CadastroProduto(String nome, String codigoBarras, int precoCentavos, String marca,
        Integer pesoGramas, String unidade, UUID fornecedorId) {
}
