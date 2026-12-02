package com.saasluanmori.repository;

import com.saasluanmori.domain.RegrasEstoque;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.repository.Repository;

public interface RegrasEstoqueRepository extends Repository<RegrasEstoque, UUID> {

    RegrasEstoque save(RegrasEstoque registro);

    Optional<RegrasEstoque> findByTenantId(UUID loja);
}
