-- Produtos e estoque. Os códigos só pertencem ao catálogo enquanto o produto faz parte dele.
ALTER TABLE fornecedores ADD UNIQUE (tenant_id, id);

CREATE TABLE produtos (
    id uuid PRIMARY KEY,
    tenant_id uuid NOT NULL REFERENCES lojas(id),
    codigo_interno varchar(18) NOT NULL CHECK (codigo_interno ~ '^[0-9]{4,18}$'),
    nome varchar(120) NOT NULL CHECK (nome <> ''),
    codigo_barras varchar(64) CHECK (codigo_barras ~ '^[0-9]+$'),
    preco_centavos integer NOT NULL CHECK (preco_centavos > 0),
    marca varchar(60),
    peso_gramas integer CHECK (peso_gramas BETWEEN 1 AND 1000000),
    unidade varchar(2) NOT NULL CHECK (unidade IN ('un', 'kg')),
    fornecedor_id uuid,
    minimo integer CHECK (minimo BETWEEN 1 AND 9999999),
    ativo boolean NOT NULL DEFAULT true,
    excluido boolean NOT NULL DEFAULT false,
    CHECK (NOT excluido OR (NOT ativo AND minimo IS NULL)),
    UNIQUE (tenant_id, id),
    FOREIGN KEY (tenant_id, fornecedor_id) REFERENCES fornecedores(tenant_id, id),
    criado_em timestamptz(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    criado_por uuid,
    atualizado_em timestamptz(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    atualizado_por uuid
);
ALTER TABLE produtos ENABLE ROW LEVEL SECURITY;
ALTER TABLE produtos FORCE ROW LEVEL SECURITY;
CREATE POLICY produtos_tenant_isolation ON produtos
    USING (tenant_id = current_setting('app.tenant_id')::uuid)
    WITH CHECK (tenant_id = current_setting('app.tenant_id')::uuid);
GRANT SELECT, INSERT ON produtos TO saas_app;

CREATE TABLE movimentos_estoque (
    id uuid PRIMARY KEY,
    tenant_id uuid NOT NULL REFERENCES lojas(id),
    produto_id uuid NOT NULL,
    tipo varchar(16) NOT NULL,
    quantidade integer NOT NULL CHECK (quantidade <> 0),
    motivo varchar(200),
    observacao varchar(300),
    dia date,
    custo_unitario_centavos integer CHECK (custo_unitario_centavos IS NULL OR (custo_unitario_centavos > 0 AND tipo IN ('inicial', 'compra'))),
    CHECK ((tipo IN ('inicial','entrada','compra','cancelamento','devolucao') AND quantidade > 0)
        OR (tipo IN ('venda','estorno_compra') AND quantidade < 0) OR tipo = 'ajuste'),
    CHECK (tipo NOT IN ('inicial','entrada','ajuste') OR quantidade BETWEEN -9999999 AND 9999999),
    FOREIGN KEY (tenant_id, produto_id) REFERENCES produtos(tenant_id, id),
    criado_em timestamptz(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    criado_por uuid,
    atualizado_em timestamptz(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    atualizado_por uuid
);
ALTER TABLE movimentos_estoque ENABLE ROW LEVEL SECURITY;
ALTER TABLE movimentos_estoque FORCE ROW LEVEL SECURITY;
CREATE POLICY movimentos_estoque_tenant_isolation ON movimentos_estoque
    USING (tenant_id = current_setting('app.tenant_id')::uuid)
    WITH CHECK (tenant_id = current_setting('app.tenant_id')::uuid);
GRANT SELECT, INSERT ON movimentos_estoque TO saas_app;

CREATE TABLE regras_estoque (
    id uuid PRIMARY KEY,
    tenant_id uuid NOT NULL REFERENCES lojas(id),
    por_unidade boolean NOT NULL,
    por_quilo boolean NOT NULL,
    motivos text[] NOT NULL CHECK (cardinality(motivos) BETWEEN 1 AND 30),
    CHECK (por_unidade OR por_quilo),
    UNIQUE (tenant_id),
    criado_em timestamptz(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    criado_por uuid,
    atualizado_em timestamptz(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    atualizado_por uuid
);
ALTER TABLE regras_estoque ENABLE ROW LEVEL SECURITY;
ALTER TABLE regras_estoque FORCE ROW LEVEL SECURITY;
CREATE POLICY regras_estoque_tenant_isolation ON regras_estoque
    USING (tenant_id = current_setting('app.tenant_id')::uuid)
    WITH CHECK (tenant_id = current_setting('app.tenant_id')::uuid);
GRANT SELECT, INSERT ON regras_estoque TO saas_app;

CREATE UNIQUE INDEX produtos_codigo_catalogo ON produtos(tenant_id, codigo_interno) WHERE NOT excluido;
CREATE UNIQUE INDEX produtos_barras_catalogo ON produtos(tenant_id, codigo_barras) WHERE NOT excluido;
CREATE INDEX movimentos_produto ON movimentos_estoque(tenant_id, produto_id, criado_em, id);
CREATE UNIQUE INDEX movimentos_um_inicial ON movimentos_estoque(tenant_id, produto_id) WHERE tipo = 'inicial';
GRANT UPDATE (nome, codigo_barras, preco_centavos, marca, peso_gramas, unidade, fornecedor_id,
              minimo, ativo, excluido, atualizado_em, atualizado_por) ON produtos TO saas_app;
GRANT UPDATE (por_unidade, por_quilo, motivos, atualizado_em, atualizado_por) ON regras_estoque TO saas_app;
