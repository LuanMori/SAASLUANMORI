package com.saasluanmori.domain;

import java.util.Arrays;
import java.util.Optional;

/**
 * As ações gravadas no histórico, com o texto que a tela mostra ({@code legacy/core/src/auditoria.ts:16-119};
 * {@code docs/migracao/03-REGRAS-DE-NEGOCIO.md} §17). Cada módulo acrescenta as dele quando é reconstruído.
 */
public enum AcaoAuditoria {
    SESSAO_ENTROU("sessao.entrou", "Entrou no sistema"),
    SESSAO_SAIU("sessao.saiu", "Saiu do sistema"),
    SESSAO_SENHA_ERRADA("sessao.senha_errada", "Senha errada"),
    SESSAO_BLOQUEADO("sessao.bloqueado", "Bloqueado por senhas erradas"),
    // usuários (legacy/core/src/auditoria.ts:24-30); criado leva o papel e as funções, alterado leva os campos que mudaram
    USUARIO_CRIADO("usuario.criado", "Usuário criado"),
    USUARIO_ALTERADO("usuario.alterado", "Usuário alterado"),
    USUARIO_DESATIVADO("usuario.desativado", "Usuário desativado"),
    USUARIO_REATIVADO("usuario.reativado", "Usuário reativado"),
    USUARIO_SENHA_REDEFINIDA("usuario.senha_redefinida", "Senha redefinida pelo Dono ou Administrador"),
    USUARIO_SENHA_TROCADA("usuario.senha_trocada", "Trocou a própria senha"),
    USUARIO_DADOS_EXCLUIDOS("usuario.dados_excluidos", "Dados do usuário excluídos (LGPD)"),
    // Meu usuário (legacy/core/src/auditoria.ts:31); tirou a foto leva {"tirou": true}
    USUARIO_FOTO_ALTERADA("usuario.foto_alterada", "Foto do perfil alterada"),
    LOJA_REGRAS_ALTERADAS("loja.regras_alteradas", "Regras da loja alteradas"),
    PRODUTO_CRIADO("produto.criado", "Produto cadastrado"),
    PRODUTO_ALTERADO("produto.alterado", "Produto alterado"),
    PRODUTO_PRECO_ALTERADO("produto.preco_alterado", "Preço alterado"),
    PRODUTO_INATIVADO("produto.inativado", "Produto inativado"),
    PRODUTO_REATIVADO("produto.reativado", "Produto reativado"),
    PRODUTO_EXCLUIDO("produto.excluido", "Produto excluído"),
    ESTOQUE_ENTRADA("estoque.entrada", "Entrada de estoque"),
    ESTOQUE_AJUSTE("estoque.ajuste", "Ajuste de estoque"),
    ESTOQUE_MINIMO("estoque.minimo", "Estoque mínimo alterado"),
    // fornecedores (legacy/core/src/auditoria.ts:83-87); alterado leva os campos que mudaram
    FORNECEDOR_CADASTRADO("fornecedor.cadastrado", "Fornecedor cadastrado"),
    FORNECEDOR_ALTERADO("fornecedor.alterado", "Fornecedor alterado"),
    FORNECEDOR_DESATIVADO("fornecedor.desativado", "Fornecedor desativado"),
    FORNECEDOR_REATIVADO("fornecedor.reativado", "Fornecedor reativado");

    private final String chave;
    private final String texto;

    AcaoAuditoria(String chave, String texto) {
        this.chave = chave;
        this.texto = texto;
    }

    /** A chave gravada no banco ("sessao.entrou"). */
    public String chave() {
        return chave;
    }

    public String texto() {
        return texto;
    }

    /** A ação pela chave gravada no banco. */
    public static Optional<AcaoAuditoria> daChave(String chave) {
        return Arrays.stream(values()).filter(a -> a.chave.equals(chave)).findFirst();
    }
}
