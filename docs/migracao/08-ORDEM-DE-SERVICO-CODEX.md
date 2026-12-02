# Ordem de serviço para o Codex: terminar a reconstrução em Java + HTML + CSS

> Escrita em 02/12/2026 por quem chefiou a reconstrução até aqui (Fases 0 a 3 e os dois primeiros módulos da Fase 4), a
> pedido do Luan, dono do projeto. A partir daqui, o trabalho passa para o Codex.
>
> Este documento é a ordem de serviço: diz o que já existe, o que falta, como fazer, como provar que ficou certo e quando
> parar. Ele não substitui o contrato: **`PROMPT-MESTRE.md` e `CLAUDE.md` continuam valendo**, e o `CLAUDE.md` (com o
> `AGENTS.md`, que repete as regras dele) ganha de qualquer outro documento (regra 1.9). Se algo aqui contradisser
> os dois, valem eles, e você avisa o Luan.

---

## 0. Antes de escrever qualquer linha

Leia, nesta ordem, inteiros:

1. `AGENTS.md` (raiz): as regras do projeto para você.
2. `docs/migracao/PROMPT-MESTRE.md`: o contrato. As seções 1 (regras inegociáveis), 3 (template de módulo, na Fase 3)
   e 5 e 6 (início e fim de sessão).
3. `CLAUDE.md` (raiz): tem precedência sobre o prompt mestre.
4. `docs/migracao/07-STATUS-MODULOS.md`: o andamento e as decisões tomadas.
5. Este documento.
6. `docs/migracao/06-RISCOS-E-DECISOES.md`: as decisões D1 a D10 (do dono), T1 a T31 (técnicas), as divergências entre
   as fontes antigas e as pendências do dono. **Não decida de novo o que já está decidido.**
7. `docs/migracao/09-REFERENCIA-NOVA.md`: as mudanças do HTML novo do Luan (02/12/2026, decisão D7), módulo por
   módulo. Nas partes que ele cobre, vale sobre o `00` a `05`.

Depois, para cada módulo, as seções dele no `01` (telas), `02` (funcionalidades), `03` (regras e mensagens exatas),
`04` (design) e `05` (permissões). A tabela da seção 6 deste documento diz quais seções são de cada módulo.

---

## 1. O que é o projeto (resumo)

SaaS multiempresa de gestão de varejo (pet shop é o exemplo: "Pet Shop da Ana"). Cada **loja** (tenant) tem a própria
equipe, produtos, clientes, caixa, vendas e financeiro, e uma loja nunca vê os dados da outra.

O sistema antigo (React + NestJS + TypeScript) foi movido para `legacy/` e é **somente leitura**: você consulta, nunca
modifica e nunca executa. A única exceção é abrir `legacy/demo/sistema-padrao-demo.html` no navegador para olhar e
fotografar, ao lado do sistema novo (decisão D5). O sistema novo fica em `backend/` e tem de sair **igual** ao antigo
em funcionamento e visual, sem nada "para depois".

As fontes do comportamento antigo, da mais forte para a mais fraca (decisão 2.3 do prompt mestre):

1. `legacy/core/src/*.ts`: as regras puras. **É a autoridade máxima.**
2. `legacy/web/src/demo/apiLocal.ts`: como a demonstração grava e lê. Vale onde o core não fala.
3. `legacy/web/src/api.ts`: os tipos e as mensagens de rede.
4. `legacy/api/`: o servidor antigo. Só atendia login, usuários, histórico, produtos e saúde.

As telas (o HTML e o comportamento visual) estão em `legacy/web/src/painel/**/*.tsx`, e o CSS em
`legacy/web/src/estilos.css`, já copiado para `backend/src/main/resources/static/css/app.css`.

**Desde 02/12/2026, há uma referência nova** (decisão D7): o HTML que o Luan mandou,
`docs/migracao/referencia/sistema-padrao-loja-sem-lua.html`.
- Ele é a demonstração congelada com mudanças: foto, observação e ficha do produto, "Ver mais", lotes que bloqueiam a
  venda, a chave do pedido, CPF que não vai para a tela, a cópia com senha, a taxa do cartão absorvida pela loja, o
  Suporte com conteúdo e a loja à noite na entrada.
- O `09-REFERENCIA-NOVA.md` descreve cada mudança, com a mensagem exata, e as exceções decididas pelo Luan (D8 a D10).
- Nas partes que o `09` cobre, a referência é esse HTML; no resto, os dois HTML são iguais.

Quando as fontes divergirem: o `03-REGRAS-DE-NEGOCIO.md` aprovado já decidiu a maioria dos casos. O que ele não
decidir vai para a seção 3 do `06`, com arquivo e linha das duas fontes. Se a decisão não for óbvia pela ordem acima,
**pare e pergunte ao Luan**.

---

## 2. O que já foi feito (tudo mesclado em `teste-local-windows`)

| Entrega | PR | Testes | O que tem |
|---|---|---|---|
| Fase 0 | [#3](https://github.com/LuanMori/SAASLUANMORI/pull/3) | — | antigo em `legacy/` (git mv), esqueleto do `backend/`, CI novo |
| Fase 1 | [#6](https://github.com/LuanMori/SAASLUANMORI/pull/6) | — | a especificação: `00` a `07` em `docs/migracao/` |
| Fase 2 | [#7](https://github.com/LuanMori/SAASLUANMORI/pull/7) e [#8](https://github.com/LuanMori/SAASLUANMORI/pull/8) | 53 | `V1__fundacao.sql` (lojas, usuários, sessões, histórico, RLS, Adm. Sup, trava de usuários); login scrypt; sessão em cookie; CSRF; CSP; entrada; "Crie a sua senha"; moldura (barra lateral, tema, inatividade); comandos `db:*` |
| Fase 3, Fornecedores | [#9](https://github.com/LuanMori/SAASLUANMORI/pull/9) | 36 | **o módulo de referência**: `V2__create_fornecedores.sql`, a aba Compras com o cartão Fornecedores |
| Meu usuário | [#10](https://github.com/LuanMori/SAASLUANMORI/pull/10) | 16 | `V3__meu_usuario.sql` (foto), perfil, entradas e saídas, trocar a senha |
| Usuários | [#11](https://github.com/LuanMori/SAASLUANMORI/pull/11) | 70 | a equipe, "O que cada papel pode fazer", o histórico e as cinco janelas |
| Passagem para o Codex | [#12](https://github.com/LuanMori/SAASLUANMORI/pull/12) | — | este documento, o `AGENTS.md` e a ferramenta da comparação |
| Referência nova | [#13](https://github.com/LuanMori/SAASLUANMORI/pull/13) e o PR dos ajustes (`migration/referencia-nova-ajustes`) | — | o `09`, o HTML novo e as peças dele em `docs/migracao/referencia/`, as decisões D7 a D10 e T30 e T31 |

São 175 testes, todos verdes, contra um PostgreSQL de verdade. Cada módulo foi comparado lado a lado com a
demonstração e ficou igual. As diferenças que sobraram estão explicadas: frações de pixel (T27), a faixa amarela da
demonstração, horários e valores sorteados.

A branch `migration/modulo-produtos-estoque` já existe no GitHub. Em 02/12/2026, ela já tinha o começo de Produtos e
estoque (a V4, as entidades, os serviços e os testes), feito antes da referência nova. Antes de continuar, traga o
`teste-local-windows` para ela (`git merge origin/teste-local-windows`):
- o `06` vai conflitar na tabela das decisões do dono: fique com a sua D6 e com as D7 a D10 do `teste-local-windows`,
  nessa ordem;
- o `07` também pode conflitar.

Depois, confira o módulo contra o `09` §3.3 e §3.4.

---

## 3. O que falta (o seu serviço)

Na ordem, um módulo por vez, cada um com branch, pull request e merge próprios:

| # | Módulo | Branch | Observação |
|---|---|---|---|
| 0 | Retrabalho da referência nova: a entrada à noite e o cartão do Suporte (`09` §5) | `migration/retrabalho-referencia-nova` | pequeno e independente de Produtos e estoque: se Produtos já estiver em andamento, faça o 0 logo depois |
| 1 | Produtos e estoque | `migration/modulo-produtos-estoque` | já criada; inclui a foto, a observação, a ficha, o "Ver mais" e o vendável (`09` §3.3) |
| 2 | Clientes (cadastro, busca, conta, fiado e LGPD) | `migration/modulo-clientes` | |
| 3 | Frente de caixa (venda, desconto e autorização, cancelamento, devolução, carrinho) | `migration/modulo-frente-de-caixa` | o maior; mexe em estoque, cliente e (depois) caixa e financeiro |
| 4 | Caixa do dia (com a trava nas outras operações e o fechamento automático) | `migration/modulo-caixa-do-dia` | traz a trava do dia fechado para Produtos e Frente de caixa |
| 5 | Compras e contas a pagar | `migration/modulo-compras` | completa a aba Compras (T24): os cartões com aviso viram conteúdo e o "+ Registrar compra" volta |
| 6 | Fidelidade (cashback, cupom de retorno, aba Retorno, mensagens, regras do programa) | `migration/modulo-fidelidade` | |
| 7 | Vale-troca | `migration/modulo-vale-troca` | |
| 8 | Financeiro | `migration/modulo-financeiro` | a taxa do cartão absorvida pela loja e as taxas só com o Dono (`09` §3.7); a P10 ainda aberta |
| 9 | Visão geral (cartões do dia e pendências) | `migration/modulo-visao-geral` | as pendências seguem `docs/PENDENCIAS.md` (P5) |
| 10 | Relatórios (com o Excel) | `migration/modulo-relatorios` | planilha montada no servidor (T9) |
| 11 | Dados e backup (dados e regras da loja, logo e descrição na barra lateral, planilhas, cópia de segurança, vendas antigas) | `migration/modulo-dados-backup` | o logo e a descrição entram na barra lateral e na entrada (falta conhecida desde a Fase 2); a cópia com senha (`09` §3.9, T30); **para na P9** (o limite da cópia) se o Luan ainda não tiver decidido |
| 12 | Ferramentas do Adm. Sup (atualizações e avisos, ajustes da loja, visões sob medida, manutenção, registro de erros) | `migration/modulo-adm-sup` | traz os limites de usuários e de produtos ativos (03 §5.4): cadastrar ou reativar acima deles dá 409 |
| 13 | Suporte | — | o cartão com o texto e o e-mail chega no item 0; as ferramentas do Adm. Sup dentro da aba chegam no item 12 (`09` §3.2). Marque no `07` quando os dois estiverem prontos |
| 14 | Fase 5: testes E2E (Playwright em `backend/e2e/`, workflow `e2e.yml`) | `migration/fase-5-e2e` | os fluxos do prompt mestre e cada fluxo do `01` |
| — | Fase 6: deploy | — | **NÃO FAÇA.** Só com autorização explícita do Luan |

Os efeitos de um módulo sobre outro já pronto entram no PR do módulo que chega depois, com os testes dos dois lados. Por
exemplo, a trava do Caixa do dia na venda e no ajuste de estoque, ou o "liberado pelo Dono" num dia fechado. Enquanto o
módulo que dá o efeito não existe, nada é simulado: a parte dele não aparece, ou mostra o aviso da T23. Anote no `07` o
que cada módulo deixou para o próximo.

---

## 4. As regras que não se negociam (resumo; o texto completo está no prompt mestre)

1. **Igual ao antigo em tudo.** Cada tela, botão, janela, validação, mensagem (palavra por palavra, com a pontuação),
   atalho de teclado, foco e comportamento automático. O visual também: cores, fontes, espaçamentos, estados (hover,
   foco, desligado, "Salvando…", erro, vazio) e tema escuro.
2. **Zero TODO, FIXME, stub, mock, placeholder** ou "implementar depois" no código entregue. Nenhum botão que não faz
   nada. Se não dá para fazer igual, **pare e avise**. Não entregue pela metade.
3. **`legacy/` é somente leitura e não se executa.** Nem `npm install`, nem `npm test`, nem rodar a API antiga. A
   demonstração só é aberta no navegador para olhar e fotografar, e nunca é regerada.
4. **Isolamento em duas camadas em toda tabela de loja:** `tenant_id` na aplicação (por `BaseTenantEntity` e
   `TenantContext`) e RLS no banco (`ENABLE` + `FORCE ROW LEVEL SECURITY` e a policy `<tabela>_tenant_isolation`).
   Cada módulo tem um teste de isolamento por SQL direto.
5. **`mvn -f backend/pom.xml verify` verde e `node scripts/varrer-segredos.mjs` limpo antes de cada commit.** A
   compilação usa `-Xlint:all -Werror`: qualquer aviso para o build.
6. **Git:**
   - branch `migration/*` que sai do `teste-local-windows`, com pull request para o `teste-local-windows`;
   - a `main` não recebe nada, nunca, sem o Luan pedir;
   - um módulo é uma branch, um PR e um merge;
   - nunca termine uma sessão sem commit e push: se estiver incompleto, um commit `wip(<escopo>): <o que falta>`, e nunca
     um merge de WIP.
7. **Português do Brasil** no código, nos commits, nos testes, nas mensagens e nos documentos. Os termos técnicos
   consagrados (Controller, Service, Repository) ficam em inglês.
8. **Nunca chute, nunca assuma, nunca invente.** Faltou informação, achou comportamento antigo que não está na
   especificação ou a decisão é ambígua: **pare** e escreva ao Luan o que falta, com arquivo e linha.
9. **Segredos:** nenhuma senha, token ou chave no repositório. Os dados pessoais do Luan não vão para serviço de fora.
10. **Não rode o prettier** nem reformate arquivos que você não mudou.
11. **Termine cada resposta ao Luan** lembrando que as pendências da Visão geral estão "A DEFINIR"
    (`docs/PENDENCIAS.md`) e sugerindo as ligadas à aba do momento. A regra é do `CLAUDE.md` e vale enquanto o arquivo
    disser "Status: A DEFINIR".

---

## 5. Como o `backend/` está organizado (e o que copiar)

```
backend/
  pom.xml                                   Spring Boot 3.3.13, Java 21, Thymeleaf, HTMX 1.9.12 (WebJar), Security,
                                            JPA, Flyway, PostgreSQL, Bouncy Castle (scrypt), ICU4J (ordem alfabética)
  ferramentas/                              comparação lado a lado com a demonstração (seção 8)
  src/main/java/com/saasluanmori/
    config/     segurança, sessão, CSRF, origem, loja por transação (TenantContext, TenantTransactionManager)
    domain/     entidades e REGRAS PURAS (Regras*.java), sem Spring: o equivalente do legacy/core
    repository/ Spring Data, sempre por tenantId; TravaDaLoja (trava por loja e assunto)
    service/    @Service com as regras de gravação, o histórico e as permissões
    web/        Controllers, montagem das linhas da tela (Tela*.java), leitura dos formulários (Formulario*.java)
    comando/    comandos de administração db:seed, db:usuario, db:suporte, db:app-role
  src/main/resources/
    db/migration/V1__fundacao.sql, V2__create_fornecedores.sql, V3__meu_usuario.sql
    templates/  painel.html (moldura), fragmentos/, compras/, meu-usuario/, usuarios/
    static/css/app.css                      cópia do estilos.css antigo (não invente CSS: copie regra por regra)
    static/js/  htmx-config.js, janela.js, formulario.js, painel.js, tema.js, usuarios.js, foto.js...
  src/test/java/com/saasluanmori/
    teste/      BancoDeTeste (recria o banco de teste), DadosDeTeste (lojas e pessoas por SQL), TesteComBanco
```

### 5.1 As peças que todo módulo usa (já prontas; não reescreva)

| Peça | Onde | Para quê |
|---|---|---|
| `BaseTenantEntity` | `domain/` | id UUID v7, `tenant_id` tirado do `TenantContext` no `@PrePersist`, criado/atualizado em/por |
| `TenantContext` | `config/` | a loja e a pessoa da transação; `require()` falha sem loja |
| `ComLoja.executar(loja, usuario, () -> ...)` | `service/` | abre a transação já com a loja e a pessoa no banco (`set_config('app.tenant_id', ..., true)`) |
| `TravaDaLoja.travar("<assunto>")` | `repository/` | `pg_advisory_xact_lock` por `<assunto>:<loja>`; use em toda conferência do tipo "já existe" e em sequências e saldos (T16) |
| `ErroDeRegra` | `service/` | recusa com status, mensagem EXATA, código e erros por campo (`ErroDeRegra.de`, `noCampo`) |
| `Resultado<T>` e `ErroCampo` | `domain/` | o resultado de uma validação pura (`ok`/`falhou`) |
| `HistoricoService` e `AcaoAuditoria` | `service/`, `domain/` | grava o histórico na mesma transação; toda ação nova entra no enum com o texto do `legacy/core/src/auditoria.ts` |
| `DescricaoDoHistorico` | `domain/` | o texto e o resumo de cada linha do histórico; o resumo de cada ação nova entra nele |
| `Permissoes`, `Permissao`, `Papel` | `domain/` | quem pode o quê (o `05` e o `legacy/core/src/permissoes.ts`) |
| `OrdemAlfabetica` | `domain/` | a ordem do navegador (ICU pt-BR, T13). Nunca use `Collator` nem `String.compareTo` para nomes |
| `NegadoPeloBanco` e `NegacaoDoBanco` | `service/`, `web/` | a negação do banco vira 403 "Você não tem permissão para fazer isso." (T29) |
| `PainelController.RECONSTRUIDAS` | `web/` | as abas prontas. **Acrescente a do módulo** quando ele chegar (senão a aba mostra o aviso da T23) |
| `Menu`, `Moldura` | `web/` | a barra lateral e o que cada papel vê |
| `janela.js` | `static/js/` | a janela por cima da tela: foco no primeiro campo, Tab preso, Esc e clique fora fecham, o foco volta ao botão que abriu |
| `formulario.js` | `static/js/` | "Salvando…" no botão (`data-salvando`) e as marcas dos campos com erro |
| `htmx-config.js` | `static/js/` | as recusas 400/403/404/409/422/429 aparecem na tela; a falta de rede mostra as mensagens do antigo |

### 5.2 O template de um módulo (copie o de Fornecedores e o de Usuários)

Para cada módulo, nesta ordem:

1. **Migração** `V<n>__<modulo>.sql`, só se o módulo tiver tabela nova. O próximo número é o **V4**. Veja o
   `V2__create_fornecedores.sql` como modelo. A migração precisa ter:
   - `tenant_id UUID NOT NULL REFERENCES lojas(id)`, mais `criado_em`, `criado_por`, `atualizado_em` e `atualizado_por`;
   - `ALTER TABLE ... ENABLE ROW LEVEL SECURITY` e `... FORCE ROW LEVEL SECURITY`;
   - `CREATE POLICY "<tabela>_tenant_isolation" ON "<tabela>" FOR ALL USING ("tenant_id" = current_setting('app.tenant_id')::uuid)
     WITH CHECK ("tenant_id" = current_setting('app.tenant_id')::uuid);`, na forma exata do V2;
   - os `GRANT` mínimos para a `saas_app`. Sem `DELETE` onde nada se apaga, e sem `UPDATE` em `tenant_id`, `id`,
     `criado_em` e `criado_por`;
   - as conferências no banco (`CHECK`) dos formatos e limites que o `03` fixa;
   - movimentos (estoque, caixa, financeiro, histórico) são **só de acréscimo**: a `saas_app` não tem `UPDATE` nem
     `DELETE` neles. Corrigir é lançar outro movimento.

   A conferência ao subir (`config/ConferenciaDoBanco.java`) recusa tabela de loja sem RLS forçado. Rode o servidor
   para confirmar.
2. **Regras puras** em `domain/Regras<Modulo>.java`: a tradução **linha a linha** do `legacy/core/src/<modulo>.ts`, com
   as mesmas validações, a mesma ordem e as mesmas mensagens. Cada regra cita no Javadoc o arquivo e a linha antigos.
3. **Entidade** `extends BaseTenantEntity`, com Bean Validation, e o **repositório** com `findByTenantId...`.
4. **Serviço** com `ComLoja`, a permissão conferida primeiro, `TravaDaLoja` onde houver "já existe", sequência ou saldo, e
   o histórico na mesma transação. Quem faz é relido do banco (siga o `UsuarioService`).
5. **Controller e templates**. O HTML é o mesmo do `.tsx` antigo: mesmas tags, classes, `aria-*`, textos e ordem.
   Copie a estrutura do JSX elemento por elemento. Use o HTMX nos formulários e nas janelas, como em
   `UsuariosController` e `templates/usuarios/` (seção 7).
6. **Testes** (o mínimo; veja `FornecedorServiceTest`, `IsolamentoUsuariosTest`, `TelaUsuariosTest`):
   - um teste por regra do `03` do módulo, com a mensagem exata;
   - os casos-limite do `03` §21: zero, negativo, repetido, limite de tamanho, acentos e Unicode, caracteres de
     controle, nulos e espaços;
   - CRUD feliz;
   - **isolamento por SQL direto** (`DadosDeTeste.executar` / `BancoDeTeste.conectar`), conferindo que:
     - sem loja, o banco recusa;
     - a outra loja não vê nada;
     - não se muda o `tenant_id`;
     - o que não pode ser apagado não é apagado;
   - permissões: cada papel sem a permissão recebe a recusa exata, e o Personalizado com e sem a função;
   - a tela: o HTML que sai (classes, textos, atributos), os fragmentos do HTMX e os status de cada recusa;
   - concorrência onde houver trava (dois cadastros ao mesmo tempo, como no `UsuarioServiceTest`).
7. **Verificação**:
   - `mvn -f backend/pom.xml verify` verde;
   - o servidor sobe (`java -jar`);
   - o RLS conferido pelo `psql` no banco de desenvolvimento: sem loja dá erro; a outra loja não vê; apagar e mudar a loja
     são recusados;
   - a **comparação lado a lado** com a demonstração em todos os estados, nos temas claro e escuro (seção 8).
8. **Documentos**:
   - o `07`: a linha do módulo, o bloco da sessão e as decisões do dia;
   - o `06`: toda decisão técnica nova (T30 em diante) e toda divergência entre as fontes, com arquivo e linha.
9. **Commit, push, PR, CI verde e merge** (seção 9).

---

## 6. Por onde começar cada módulo (as fontes)

As seções do `03` e do `01` são as do índice deles. O `legacy/web/src/painel/` está abreviado como `painel/`.

| Módulo | 03 (regras) | 01 (telas) | Core antigo (`legacy/core/src/`) | Telas antigas |
|---|---|---|---|---|
| Produtos e estoque | §5.3 (regras do estoque e unidades), §6, §7, §21 | §8 | `produto.ts`, `estoque.ts`, `quantidade.ts`, `dinheiro.ts`, `texto.ts`, `configuracao.ts`, `compra.ts:511-531` (custo médio) | `painel/TelaProdutosEstoque.tsx`, `painel/produtos/ModalProduto.tsx`, `painel/produtos/ModaisEstoque.tsx` |
| Clientes | §12, §21 | §10 | `cliente.ts`, `fiado.ts` | `painel/TelaClientes.tsx`, `painel/clientes/ModaisCliente.tsx`, `ResumoClientes.tsx` |
| Frente de caixa | §10 | §6 | `venda.ts`, `vale.ts` (uso do vale) | `painel/TelaFrenteCaixa.tsx`, `painel/caixa/*` (Modal, ModalCliente, ModalDesconto, ModalDevolucao, ModalSenha, ModalVale, `carrinho.ts`) |
| Caixa do dia | §11 | §7 | `caixa.ts` | `painel/TelaCaixaDoDia.tsx`, `usarViradaDoDia.ts` |
| Compras e contas a pagar | §9 | §9 | `compra.ts` | `painel/TelaCompras.tsx`, `painel/compras/ModalCompra.tsx`, `ModaisCompra.tsx` |
| Fidelidade | §13 | §10 (abas Retorno e Regras) | `fidelidade.ts` | `painel/clientes/AbaRetorno.tsx`, `AbaRegras.tsx`, `ModalWhatsapp.tsx` |
| Vale-troca | §14 | §6 e §10 | `vale.ts` | `painel/caixa/ModalVale.tsx` e as partes do vale nas telas |
| Financeiro | §15 | §11 | `financeiro.ts` | `painel/TelaFinanceiro.tsx`, `painel/financeiro/ModaisFinanceiro.tsx`, `nomesDasContas.ts` |
| Visão geral | §16.1 | §5 | `venda.ts` (resumos) | `painel/TelaVisaoGeral.tsx`, `CardPendencias.tsx`, `PendenciasDoInicio.tsx`, `pendencias.ts`, `regrasPendencias.ts` |
| Relatórios | §16.2 | §12 | `visoes.ts` | `painel/TelaRelatorios.tsx`, `painel/relatorios/*` |
| Dados e backup | §5.1, §5.2, §18 | §14 | `loja.ts`, `copiaDaLoja.ts`, `importacao.ts`, `modelosDePlanilha.ts`, `vendasAntigas.ts` | `painel/TelaDadosBackup.tsx`, `painel/dados/ParteImportarExportar.tsx`, `planilhasDeCadastro.ts` |
| Ferramentas do Adm. Sup | §5.4, §19 | §14 (parte do Adm. Sup) | `recursosDaLoja.ts`, `comunicados.ts`, `manutencao.ts`, `visoes.ts` | `painel/dados/ParteAdmSup.tsx`, `CartaoVisoes.tsx`, `CartaoManutencao.tsx`, `painel/registroDeErros.tsx` |

Em todos: `legacy/web/src/demo/apiLocal.ts` (a gravação na demonstração), o `05` (permissões), o `04` (design), o
`03` §17 (o histórico de cada ação) e §20 (como cada operação grava). **E a parte do módulo no `09-REFERENCIA-NOVA.md`
(§3): ela vale sobre o `01` a `05`.** Os testes antigos (`legacy/core/test/*.test.ts` e
`legacy/web/src/painel/*.test.tsx`) são uma lista pronta de casos que os seus testes têm de cobrir.

### 6.1 O que já foi levantado de Produtos e estoque

A leitura parou aqui. Confira tudo no `03` §7, que é a autoridade, e no `09` §3.3 e §3.4, que acrescentam:
- a observação e a foto;
- a lista de 5 com "Ver mais";
- a ficha;
- a coluna "Saldo físico / vendável";
- o `apurarLotes`, que entra já neste módulo.

- Campos do cadastro: nome, codigoBarras, precoCentavos, marca, pesoGramas, unidade, estoqueInicial,
  custoInicialCentavos e fornecedorId. A alteração não tem estoqueInicial nem custo.
- O código interno é formatado com 4 dígitos (`formatarCodigoInterno`), até 18. Use a trava `produtos:codigos:<loja>`,
  a mesma do servidor antigo (`legacy/api/src/produtos/codigos.ts:9-22`).
- "Produto parecido": nome e marca normalizados (NFC, trim, espaços juntados, minúsculas pt-BR) e peso igual.
- Estoque por movimentos (`estoque.ts`). Os tipos e os nomes estão em `NOME_MOVIMENTO_ESTOQUE`:
  - `inicial` "Estoque inicial", `entrada` "Entrada", `compra` "Compra", `estorno_compra` "Compra estornada";
  - `ajuste` "Ajuste", `venda` "Venda", `cancelamento` "Venda cancelada", `devolucao` "Devolução".
- O saldo é a soma dos movimentos. Nada se apaga; corrigir é ajustar.
- Limites: quantidade e mínimo até 9.999.999 (unidades, ou gramas no produto vendido por kg); motivo até 200;
  observação até 300.
- Situação (`situacaoEstoque`): `negativo` (menor que 0), `zerado` (0), `baixo` (no mínimo ou abaixo, só com mínimo
  maior que 0) e `ok`.
- `validarMovimentoManual`, com as mensagens exatas do arquivo. A data vem no formato AAAA-MM-DD, real, de 2000 em
  diante e nunca no futuro.
  - A data de um dia com o caixa já fechado pede a liberação do Dono. **Isso chega com o módulo Caixa do dia**: em
    Produtos e estoque, sem o Caixa, não existe dia fechado. Anote no `07`.
- `composicaoDoSaldo`, o "Como o saldo é calculado": inicial + compras (menos as estornadas) + entradas − vendas +
  cancelamentos + devoluções ± ajustes.
- `produtoTemHistorico`: o movimento `inicial` não conta. Produto com história não é excluído (só inativado) e não
  muda de unidade.
- Os motivos de ajuste vêm das regras da loja (`estoque.motivosAjuste`). O padrão é "Perda ou avaria", "Produto
  vencido", "Correção de contagem" e "Outro". As unidades (`produtos.unidades`) têm o padrão un e kg (03 §5.3). O
  botão "Regras do estoque" pede `loja.configurar`.
  - Precisa de uma tabela de regras da loja, ou da parte dela que este módulo usa. Desenhe pensando no módulo Dados e
    backup, que traz o resto das regras.
- O limite de produtos ativos chega com o módulo Ferramentas do Adm. Sup.

---

## 7. As convenções da tela (o que mais dá trabalho para acertar)

Estão na T22 do `06`. As que mais pegam:

- **Janelas** entram no fim da parte (`hx-swap="beforeend"`). Uma resposta pode entrar no lugar da própria janela
  (`HX-Retarget: closest .modal-fundo` e `HX-Reswap: outerHTML`): vira outra janela ou chega vazia e a janela fecha.
- **Pedaços que voltam por fora** usam `hx-swap-oob="true"` (por id) ou `outerHTML:section[aria-labelledby=...]`. O
  aviso e o erro do alto têm os marcadores `data-aviso-da-parte` e `data-erro-da-parte`.
- **Recusas:**
  - os erros de tela (validação antes de mandar, como o React fazia) voltam com **422** e os avisos de cada campo
    (`campo-com-erro`, `aria-invalid="true"`);
  - os erros do servidor voltam com o status do antigo (400, 403, 404, 409, 429) e o aviso geral.
- **Foco:** a janela abre com o foco no primeiro campo que se pode focar. Os campos escondidos (`type=hidden`) **não**
  contam (foi um defeito real, corrigido). Ao fechar, o foco volta ao botão que abriu; se o botão foi trocado, ao
  equivalente (`data-foco`).
- **O que a tela antiga mostrava só às vezes** fica num `<template>` e entra quando precisa. Não use `[hidden]`
  brigando com o CSS copiado.
- **Thymeleaf:**
  - `th:replace` tem precedência sobre `th:each` e `th:if` no mesmo elemento: envolva com `th:block`;
  - `th:attr` põe os atributos no fim do elemento;
  - a ordem de `th:checked` e `th:disabled` não é fixa, e os testes têm de aceitar as duas.
- **Botões de ação numa linha só, sem espaço entre eles** quando o JSX antigo não tinha espaço (o espaço muda a largura).
- **CSP rígida** (T6): nada de `style="..."` nem `<script>` embutido. Todo JS vai em `static/js/`, ligado por
  atributos `data-*`.
- **Dinheiro, quantidade e datas** (T13, 03 §6):
  - os mesmos arredondamentos e textos do JavaScript ("R$ 1.234,56", "1,5 kg");
  - o fuso da loja (`domain/Fuso.java`);
  - teste contra os textos do antigo.
- **Um formulário só manda texto** (T25). Um campo repetido conta como "Envie um texto.". O `_csrf` não entra no
  "Campo não permitido.".
- **Sorteios** (senha provisória, código do vale) com `SecureRandom` no servidor (T15).
- **Ids** UUID versão 7 (`UuidV7`) (T17).

---

## 8. A comparação lado a lado com a demonstração (obrigatória em cada módulo)

A ferramenta está no repositório e foi testada: deu "tudo igual" na aba Usuários.

- `backend/ferramentas/comparar-com-a-demo.js`: abre a demonstração e o sistema novo no Chromium do Playwright, faz os
  mesmos passos nos dois e mede cada elemento (tamanho, posição, cores, fonte, borda, opacidade, sombra, classe, texto e
  foco). Imprime as diferenças e salva as fotos dos dois.
- `backend/ferramentas/roteiro-exemplo-usuarios.js`: o exemplo de roteiro. Para o seu módulo, copie o exemplo para
  `backend/ferramentas/roteiro-<modulo>.js` e escreva os estados: a aba vazia, com dados, cada janela vazia, com os
  avisos de cada campo, com a recusa do servidor, depois de salvar, o tema escuro, e o que mais o `01` listar.

Como rodar:

1. Suba o banco e o sistema novo, com a loja de desenvolvimento igual à da demonstração. Os dados de partida da
   demonstração estão em `legacy/web/src/demo/` e na faixa amarela dela. Cadastre os mesmos dados nos dois **pelas
   telas**, ou monte a loja de desenvolvimento com o mesmo conteúdo por SQL (só no banco de desenvolvimento).
2. Rode o comando abaixo:

```bash
DEMO_HTML=docs/migracao/referencia/sistema-padrao-loja-sem-lua.html node backend/ferramentas/comparar-com-a-demo.js backend/ferramentas/roteiro-<modulo>.js /tmp/comparacao "<senha da ana no sistema novo>"
```

Sem `DEMO_HTML`, a ferramenta abre a demonstração congelada. Com o HTML novo, que é o certo desde 02/12/2026
(`09` §0), a descrição do Vendedor e a coluna dele em "O que cada papel pode fazer" ficam diferentes por causa da D8. A
ferramenta foi testada assim, com o HTML novo, na aba Usuários e na janela "Novo usuário": a única diferença foi a
descrição do Vendedor.

3. Tem de terminar com `RESULTADO: tudo igual`. Cada diferença que sobrar precisa de uma explicação aceita, escrita no
   PR. Só valem as explicações abaixo; qualquer outra coisa é defeito e se corrige:
   - frações de pixel nas letras de um texto com valor no meio (T27);
   - a faixa amarela da demonstração (desloca as coisas uma fração de pixel e soma 43 px na altura da tela). A
     ferramenta já usa, no sistema novo, o tamanho da área do painel da demonstração;
   - valores sorteados e horários: use `mascarar` no roteiro. Os dois sistemas precisam entrar no mesmo minuto, porque
     os dígitos da hora mudam a largura das colunas;
   - o foco logo depois de abrir a aba (`foco: false` no primeiro estado). A demonstração troca a aba sem sair da
     página, e o sistema novo carrega a página da aba (T20).
4. Confira também o tema escuro (clique no botão do tema nos dois, com o mesmo roteiro) e anexe as fotos principais ao
   PR, lado a lado.

Precisa de Node 22 e do Playwright com o Chromium (`require('playwright')`). Se o Playwright não estiver instalado,
instale-o **fora do repositório** e nunca o junte ao `legacy/`.

---

## 9. Ambiente, build e git

### 9.1 Ambiente

- Java 21 (Temurin), Maven 3.9, Node 22 (só para a varredura de segredos e a comparação) e PostgreSQL 16 (15 ou mais
  novo).
- Testes: `mvn -f backend/pom.xml verify`. Eles recriam sozinhos o banco `saasluanmori_teste`, conectando como
  administrador do PostgreSQL por `SAAS_TESTE_PG_URL`, `SAAS_TESTE_PG_USUARIO` e `SAAS_TESTE_PG_SENHA`. O padrão é
  `jdbc:postgresql://localhost:5432/postgres` com `postgres`/`postgres`, igual ao CI.
- O sistema rodando (desenvolvimento): o README, "Como rodar o sistema novo". O resumo:
  - crie o banco `saasluanmori` com a role dona `saas_dono` (não superusuário) e defina as variáveis da tabela do README;
  - para usar a loja de desenvolvimento sem domínio, defina `LOJA_DEV=<subdomínio>`, `COOKIE_SEGURO=false` e
    `SAAS_DB_DEFINIR_SENHA_APP=true`;
  - gere o jar com `mvn -q -f backend/pom.xml package -DskipTests`;
  - rode `java -jar backend/target/backend-0.1.0-SNAPSHOT.jar db:seed` (com `SEED_LOJAS`) e `db:usuario`;
  - rode `java -jar backend/target/backend-0.1.0-SNAPSHOT.jar` e abra `http://localhost:8080/entrar`;
  - **gerou o jar de novo** (o `verify` também gera): reinicie o servidor.
- As senhas de desenvolvimento ficam **só nas variáveis de ambiente da sua máquina**, nunca num arquivo do repositório.

### 9.2 Commit e PR

1. Antes de cada commit: `mvn -f backend/pom.xml verify` verde e `node scripts/varrer-segredos.mjs` limpo.
2. Commits pequenos, em português, no formato `feat(<modulo>): ...`, `docs(<modulo>): ...`, `fix(<modulo>): ...` ou
   `wip(<modulo>): ...`.
3. Push com `git push -u origin migration/modulo-<nome>`.
4. Abra o PR para o **`teste-local-windows`** (nunca para a `main`). O corpo segue o dos PRs #9 a #11:
   - o que entrou: banco, regras, serviço, tela;
   - quantos testes e de quê;
   - a comparação com a demonstração: os estados e o resultado, com as fotos;
   - o RLS pelo `psql`;
   - as decisões novas (T30 em diante) e as divergências;
   - o que ficou para outro módulo, e por quê.
5. Espere o CI ficar verde (os dois trabalhos: `segredos` e `backend`). Depois, faça o merge (merge commit, como nos
   anteriores) e sincronize o `teste-local-windows` local.
6. O próximo módulo sai do `teste-local-windows` já com o merge.

---

## 10. Armadilhas em que já caímos (não repita)

| O que aconteceu | Como evitar |
|---|---|
| O foco da janela de editar ia para um campo escondido | o seletor de foco exclui `[type=hidden]` (já corrigido no `janela.js`); a comparação confere o foco de cada janela |
| `buscar` com id nulo devolvia nulo | id nulo ou inexistente é 404 com a mensagem do antigo ("... não encontrado.") |
| Os testes esperavam a ordem errada das chaves do JSON gravado | o `jsonb::text` do PostgreSQL ordena as chaves por tamanho e depois por byte |
| A ordem alfabética do Java não batia com a do navegador | `OrdemAlfabetica` (ICU4J), sempre |
| `th:replace` engoliu um `th:each` | envolva com `th:block` |
| Um ajudante só para teste foi parar no código de produção | o código de produção não tem nada que só o teste usa |
| A medida da tela escura saiu errada porque a tela foi medida com um cartão aberto | meça o tamanho da tela logo depois de entrar, como a ferramenta já faz |
| Teste de concorrência com a expectativa errada | escreva o cenário real (os dois pedidos ao mesmo tempo, os dois com permissão) e confira o estado final no banco |
| O servidor velho continuou rodando com o jar antigo | depois de cada `package` ou `verify`, reinicie o servidor antes de comparar |
| Uma consulta de leitura não achava nada | toda leitura de loja precisa de transação com a loja (`ComLoja`); sem ela, o RLS esconde tudo (e isso está certo) |

---

## 11. Quando parar e chamar o Luan

Pare, faça o commit WIP com push e escreva ao Luan quando:

- a especificação não disser como algo funciona e as fontes antigas não decidirem (ou decidirem diferente uma da
  outra, sem o `03` ter fixado);
- precisar de algo que vai contra uma decisão já tomada (D1 a D10, T1 a T31);
- chegar a uma pendência ainda aberta que trava o módulo: a P9 (o limite da cópia) trava o módulo Dados e backup. A P10
  e a P11 não travam: até o Luan decidir, repita a referência;
- precisar de uma biblioteca fora do `pom.xml` atual. As duas de fora da lista 2.8 (Bouncy Castle e ICU4J) foram
  decididas; a terceira precisa de autorização. Para o Excel dos Relatórios, a biblioteca é uma decisão: proponha
  uma (ex.: Apache POI) com o motivo e espere;
- algo do módulo depender de um módulo que ainda não chegou e você não souber se mostra o aviso (T23), esconde ou
  espera;
- o `verify` ou o CI não ficar verde e você não souber por quê;
- for a hora da Fase 6.

As pendências do lado do dono continuam abertas (não são suas; não tente resolver):

- P1: enviar a tag `pre-demolicao`;
- P2: proteger a `main`;
- P3: o ensaio Java com Auth0 que só existe na `main` (PRs #4 e #5, **não mexa**);
- P4: a linha do Spring Boot;
- P5: as pendências da Visão geral;
- P9: o limite da cópia de segurança;
- P10: a função da baixa do cartão que sobrou na lista;
- P11: os pontos fracos menores achados nos testes de 02/12.

---

## 12. Como você reporta

Ao fim de cada módulo (e de cada sessão), em português, curto:

```
Módulo: <nome> | PR: <link> | CI: verde/vermelho
Feito: <o que entrou>
Testes: <n novos> (<total>) — regras, isolamento por SQL, permissões, tela, concorrência
Comparação: <n estados> iguais à demonstração, claro e escuro; diferenças explicadas: <lista ou "nenhuma">
Decisões novas: <T30...> | Divergências: <...>
Ficou para outro módulo: <...>
Próximo: <módulo>
Lembrete: pendências da Visão geral "A DEFINIR" — sugestão para esta aba: <números de docs/PENDENCIAS.md>
```

---

## 13. Definição de pronto de cada módulo (todos os itens, sem exceção)

- [ ] Todas as telas, janelas, botões, mensagens e atalhos do módulo no `01` e no `02` existem e funcionam como no
      antigo.
- [ ] Todas as regras do `03` do módulo têm código e teste, com a mensagem exata.
- [ ] Todas as mudanças do `09` do módulo também (com as exceções D8 a D10), e a comparação foi feita com o HTML novo.
- [ ] As tabelas novas têm `tenant_id`, RLS ligado e forçado, a policy `<tabela>_tenant_isolation` e os `GRANT`
      mínimos; o teste de isolamento por SQL direto passa; o `psql` confirma.
- [ ] Permissões conferidas por papel e pelo Personalizado (`05`).
- [ ] O histórico grava cada ação do módulo (03 §17), e a aba Usuários mostra o texto e o resumo certos.
- [ ] A comparação lado a lado termina "tudo igual" (ou só com as diferenças aceitas da seção 8), nos temas claro e
      escuro.
- [ ] Zero TODO/FIXME/stub/mock/placeholder (`git grep -nwE "TODO|FIXME|XXX|stub|mock" backend/src/main` vazio; o atributo `placeholder` do HTML, o texto de exemplo dentro do campo, é do design e não conta).
- [ ] `mvn -f backend/pom.xml verify` verde, varredura de segredos limpa, CI verde.
- [ ] `PainelController.RECONSTRUIDAS` com a aba (se a aba inteira ficou pronta).
- [ ] `07` e `06` atualizados.
- [ ] PR mesclado no `teste-local-windows`.

O projeto inteiro só termina quando a seção 7 do prompt mestre estiver toda marcada. Parte dela (30 dias em produção,
E2E em homologação) depende da Fase 6, que é do Luan.
