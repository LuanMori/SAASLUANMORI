package com.saasluanmori.repository;

import com.saasluanmori.domain.Produto;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.repository.Repository;

public interface ProdutoRepository extends Repository<Produto, UUID> {

    Produto save(Produto registro);

    List<Produto> findByTenantIdAndExcluidoFalse(UUID loja);

    List<Produto> findByTenantIdAndIdInAndExcluidoFalse(UUID loja, java.util.Collection<UUID> ids);

    Optional<Produto> findByTenantIdAndIdAndExcluidoFalse(UUID loja, UUID id);
}
