package com.saasluanmori.repository;

import com.saasluanmori.domain.MovimentoEstoque;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

public interface MovimentoEstoqueRepository extends Repository<MovimentoEstoque, UUID> {

    MovimentoEstoque save(MovimentoEstoque registro);

    List<MovimentoEstoque> findByTenantIdAndProdutoIdOrderByCriadoEmAscIdAsc(UUID loja, UUID produto);

    boolean existsByTenantIdAndProdutoIdAndTipoNot(UUID loja, UUID produto, String tipo);

    @Query("select m from MovimentoEstoque m join Produto p on m.produtoId = p.id and p.tenantId = m.tenantId "
            + "where m.tenantId = :loja and not p.excluido order by m.criadoEm desc, m.id desc")
    List<MovimentoEstoque> doCatalogo(UUID loja);
}
