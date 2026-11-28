package com.saasluanmori.repository;

import com.saasluanmori.domain.Usuario;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Os usuários da loja. Toda consulta filtra pela loja (regra 1.5); o RLS do banco confere de novo. */
public interface UsuarioRepository extends JpaRepository<Usuario, UUID> {

    Optional<Usuario> findByTenantIdAndUsuario(UUID tenantId, String usuario);

    Optional<Usuario> findByTenantIdAndId(UUID tenantId, UUID id);

    /** Todos os usuários da loja, na ordem do cadastro (a tela Usuários ordena depois por situação e nome). */
    List<Usuario> findByTenantIdOrderByCriadoEmAscIdAsc(UUID tenantId);

    /** Os usuários da loja com esses ids (os nomes do histórico). */
    List<Usuario> findByTenantIdAndIdIn(UUID tenantId, Collection<UUID> ids);

    /**
     * Lê o usuário TRAVANDO a linha ({@code FOR UPDATE}) até o fim da transação: duas tentativas ao mesmo tempo não
     * contam a mesma senha errada uma vez só ({@code legacy/api/src/auth/sessoes.ts:14-22}).
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from Usuario u where u.tenantId = :tenantId and u.id = :id")
    Optional<Usuario> travar(@Param("tenantId") UUID tenantId, @Param("id") UUID id);

    /**
     * A foto do perfil (aba Meu usuário). Fica fora da entidade: o cadastro é lido no login e a cada pedido, e a foto
     * (até 150.000 caracteres) só é preciso na tela.
     */
    @Query(value = "SELECT foto FROM usuarios WHERE tenant_id = :tenantId AND id = :id", nativeQuery = true)
    Optional<String> fotoDe(@Param("tenantId") UUID tenantId, @Param("id") UUID id);

    /** Troca a foto ({@code null} = tira); quem troca é a própria pessoa. Devolve quantas linhas mudaram. */
    @Modifying
    @Query(value = "UPDATE usuarios SET foto = :foto, atualizado_em = :agora, atualizado_por = :id WHERE tenant_id = :tenantId AND id = :id",
            nativeQuery = true)
    int definirFoto(@Param("tenantId") UUID tenantId, @Param("id") UUID id, @Param("foto") String foto, @Param("agora") Instant agora);

    /** Apaga a foto (exclusão dos dados, LGPD); quem fez e quando ficam na alteração do cadastro, na mesma transação. */
    @Modifying(flushAutomatically = true)
    @Query(value = "UPDATE usuarios SET foto = NULL WHERE tenant_id = :tenantId AND id = :id", nativeQuery = true)
    int apagarFoto(@Param("tenantId") UUID tenantId, @Param("id") UUID id);
}
