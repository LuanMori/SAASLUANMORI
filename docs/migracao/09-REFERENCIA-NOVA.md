# 09 — A referência nova: o HTML do Luan de 02/12/2026

> Decisão do Luan em 02/12/2026 (D7 do `06`): **as mudanças do HTML que ele enviou entram na reconstrução.** Este
> documento diz exatamente o que mudou, módulo por módulo, com as mensagens, os limites e o visual, e o que **não** entra
> (o que só existe porque a demonstração não tem servidor).
>
> Precedência: o `CLAUDE.md` vale sobre o prompt mestre, que vale sobre este documento. Este documento vale sobre o
> `00` a `05` **nas partes que ele cobre**. Onde este documento não fala, continuam valendo o `03` e os outros, e a
> demonstração congelada: nesses pontos, o HTML novo é igual a ela.

## 0. Os arquivos e como usar

| Arquivo (em `docs/migracao/referencia/`) | O que é |
|---|---|
| `sistema-padrao-loja-sem-lua.html` | o HTML do Luan, sem nenhuma mudança (SHA-256 `e6b0f83e66a1a3d79bdb1b8923303b7e669730b9b3c1995973fefbd30571e095`). É a referência de tudo o que este documento cobre |
| `diferencas-por-declaracao.diff` | as diferenças **completas** entre a demonstração congelada e o HTML novo, declaração por declaração |
| `declaracoes-novas.js` | o código das 28 declarações que só existem no HTML novo |
| `ilustracao-loja-a-noite.svg` | a ilustração da loja à noite, extraída do HTML novo (é uma constante). Serve para o teste byte a byte, como o `IlustracaoLojaTest` faz com a do dia |

**Como o diff foi feito.**
- O código minificado dos dois HTML foi lido pelo `acorn` 8.14.0 e reimpresso pelo `astring` 1.9.0, o que tira a
  formatação e os comentários. As declarações de topo foram comparadas uma a uma.
- Resultado: 1092 declarações na demonstração e 1118 no HTML novo.
  - 1041 iguais;
  - 49 mudaram;
  - 28 novas;
  - 2 saíram: `_r`, a conta antiga dos lotes, e `j_`, a fila antiga de gravação.
- Os nomes minificados são os mesmos nos dois HTML. Para achar uma declaração, busque por `function nome(` ou
  `nome=`. Os nomes que aparecem neste documento (como `apurarLotes`) são os do HTML novo.
- O CSS foi comparado regra por regra: 19 regras novas e 1 que saiu (§3.12).

**A comparação visual (D5).** O HTML novo pode ser aberto no navegador só para olhar e tirar fotos de tela, como a
demonstração congelada. Nada nele é alterado, e ele nunca é regerado.
- Nas partes que este documento cobre, a comparação lado a lado é com o HTML novo.
- No resto, os dois HTML são iguais; use o HTML novo, para pegar tudo.
- A ferramenta `backend/ferramentas/comparar-com-a-demo.js` aceita o arquivo pela variável `DEMO_HTML` (§6).

## 1. As decisões do Luan sobre a referência nova (02/12/2026)

| # | Decisão | Efeito |
|---|---|---|
| D7 | **Todas as mudanças do HTML novo entram na reconstrução**, menos as decididas abaixo | este documento |
| D8 | **O Vendedor continua cadastrando produto novo**, como na demonstração congelada | o HTML novo tirou `produtos.cadastrar` do Vendedor (declaração `se`); **isso não entra**. Para o Vendedor, o botão "+ Cadastrar produto" aparece e funciona, como na demonstração congelada. `backend/.../domain/Permissoes.java` fica como está. Esta decisão não diz quem mais vê o botão sem ter a função (por exemplo, o Personalizado sem ela): essa pergunta continua aberta. Na comparação com o HTML novo, a descrição do Vendedor ("… abrir e fechar o caixa, cadastrar e consultar clientes e cadastrar produto novo.") e a coluna dele em "O que cada papel pode fazer" ficam diferentes por causa desta decisão; nesses dois pontos, vale a demonstração congelada |
| D9 | **O logo da loja é conferido como a foto do produto** | o arquivo que não abre como imagem é recusado com **"Não foi possível abrir o logo. Escolha uma imagem PNG, JPEG ou WebP válida."** O texto é o da foto do produto com "o logo" no lugar de "a foto". Nos dois HTML, o logo aceitava um texto renomeado para `.png` e ficava quebrado na barra e na entrada (§4) |
| D10 | **A cópia de segurança aceita mais que 50 MB** no sistema novo | o valor ainda não foi decidido: pendência **P9** do `06`. Até o Luan decidir, o módulo Dados e backup para neste ponto (regra 1.8) |

## 2. O que NÃO entra: só existe porque a demonstração não tem servidor

Estas mudanças trocam a forma de a demonstração guardar os dados no navegador. O sistema novo guarda no PostgreSQL, com
transação e RLS. Elas **não** entram:

- o armazenamento no IndexedDB (`bancoDemo`, `cacheDemo`, `escritasDemo`, `filaDemo`, `sinalDemo`, `abrirBancoDemo`,
  `lerBancoDemo`, `transacaoDemo`, `mapaDeRegistros`, `erroDeGravacao`), a migração do localStorage e as mudanças em
  `C_`, `E_`, `k_`, `M_`, `P_`, `vv`, `oy` (o botão "Tentar gravar de novo") e na instrução final (abertura do banco
  antes de desenhar a tela);
- o banco por pasta do arquivo e o "Apagar os dados da demonstração" recarregando a página (`fy`);
- `pv`: o Adm. Sup criando a equipe de exemplo ao entrar;
- o histórico sem o corte dos 2.000 registros (`lv`). O sistema novo já guarda tudo (T8);
- o diagnóstico de espaço sem o limite de 5 MB (`limiteBytes: null` em `ny`): o limite era o do localStorage.

Tudo o que é regra, tela ou mensagem entra, mesmo quando mora dentro da API da demonstração (`ny`). Isso inclui a chave do
pedido da venda (§3.5): ela usa o `sessionStorage` do navegador, e no sistema novo o carrinho também fica no navegador
(T12).

## 3. O que muda, módulo por módulo

### 3.1 Entrada (já reconstruída: retrabalho)

- **Tema escuro: a loja à noite.**
  - No tema escuro, a ilustração é `imagemDaLojaANoite` = `"data:image/svg+xml," + encodeURIComponent(ilustracaoDaLojaANoite())`;
    no claro, continua a do dia (`nh`).
  - A ilustração da noite parte da do dia (`eh()`, já reproduzida em `web/IlustracaoLoja.java`) e faz, nesta ordem:
    1. troca as cores pelo mapa `cores`;
    2. acrescenta as `defs` (`vidro-quente`, `luz-na-calcada`, `halo`, `luz-difusa`) e o céu com 6 estrelas logo depois
       da abertura do `<svg>`;
    3. acrescenta a luz na calçada depois da sombra (a elipse que vem antes do primeiro `<polygon>`);
    4. acrescenta as duas arandelas e a marca iluminada antes do `</svg>`.
  - O código está em `declaracoes-novas.js` (`ilustracaoDaLojaANoite`). Ele usa as funções `Bm`, `Um`, `Ym` e `Gm.medio`
    da ilustração do dia.
  - O resultado tem de ser **igual byte a byte** a `referencia/ilustracao-loja-a-noite.svg` (14.072 caracteres). Ponha o
    arquivo em `backend/src/test/resources/` e escreva o teste junto com a função, como no `IlustracaoLojaTest`.
- **A imagem acompanha o tema** (T31 do `06`). No React, o `src` do mesmo `<img>` muda quando a pessoa troca o tema na
  entrada. No sistema novo:
  - o `static/js/tema.js` troca o `src`, sem recarregar a página;
  - as duas imagens vêm do servidor (hoje a do dia já vem de `IlustracaoController`);
  - continua um `<img>` só, como no React.
- **CSS** (§3.12):
  - entra `:root[data-tema=escuro] .entrada-vitrine-ilustracao:before { background:radial-gradient(ellipse at 65% 22%,#2a455b 0%,#1c3449 45%,#172c39 74%,#152a2f 100%) }`;
  - sai `:root[data-tema=escuro] .entrada-vitrine-ilustracao img { filter:brightness(.9)saturate(.95) }`.
- **O logo da loja no selo** (`nh`, `uy`, `dy`).
  - Com logo, o selo mostra `<img class="entrada-logo-da-loja" src="<logo>" alt="">` no lugar do ícone e o nome da loja
    ao lado. CSS: `.entrada-loja-selo .entrada-logo-da-loja {…}` (§3.12).
  - Chega com o módulo **Dados e backup**, que traz o logo da loja; até lá, nenhuma loja tem logo e a entrada fica como
    está.
  - O logo da Loja A não aparece na entrada da Loja B (conferido nos testes de 02/12).

### 3.2 Suporte (reconstruída em branco: retrabalho)

A aba deixa de ser em branco (`TelaSuporteDemo`; o `CLAUDE.md` foi atualizado). O conteúdo:

```html
<div class="rel db">
  <header class="vg-topo"><h1>Suporte</h1></header>
  <section class="card db-card">
    <p>Precisa de ajuda? Fale com o suporte do Nome da empresa.</p>
    <a href="mailto:suporte@nomedaempresa.com.br">suporte@nomedaempresa.com.br</a>
  </section>
  <!-- só para quem tem suporte.ferramentas (o Adm. Sup): as ferramentas do Adm. Sup, o mesmo componente de
       Dados e backup → Adm. Sup (tf) -->
</div>
```

- Os textos já estão em `web/Marca.java` (`SUPORTE_TEXTO`, `SUPORTE_EMAIL`), os mesmos da caixa do Suporte da entrada.
- As ferramentas do Adm. Sup dentro desta aba chegam com o módulo **Ferramentas do Adm. Sup**. Até lá, o Adm. Sup vê só o
  cartão; nada é simulado.

### 3.3 Produtos e estoque (o próximo módulo)

**Campos novos: observação e foto** (`Pi`, `Fi`, `Mi`, `qi`, `Ji`, `lerDetalhesDoProduto`, `bh`). Valem no cadastro e
na alteração.

- **Observação**
  - Na janela: o rótulo é "Observação (opcional)" (`#prod-observacao`), com `maxlength` 300 e o placeholder
    "Ex.: Remédio para pulgas, caixa laranja". Observação e foto são os dois últimos campos da janela: no cadastro, vêm
    depois do custo do estoque inicial; na alteração, depois do fornecedor.
  - Regra: o texto passa por NFC, perde os espaços das pontas e tem os espaços seguidos juntados; vazio vira `null`.
  - Mensagens do servidor:
    - "Informe a observação em texto." (não é texto);
    - "Informe uma observação de até 300 caracteres, sem caracteres de controle." (mais de 300, ou com caractere de
      controle).
- **Foto**
  - Na janela:
    - o rótulo é "Foto do produto (opcional)" (`#prod-foto`, `type=file`, aceita `image/png,image/jpeg,image/webp`);
    - a dica é "PNG, JPEG ou WebP de até 5 MB." (`#prod-foto-dica`);
    - enquanto a foto é preparada, aparece "Preparando a foto…" (`role=status`), e o campo, o "Remover foto" e o botão
      de salvar ficam desligados;
    - com foto, aparece a prévia `<img class="foto-produto-mini" alt="Prévia da foto do produto">` e o botão "Remover
      foto";
    - o erro vai num `<span class="campo-erro" role="alert">`.
  - A redução é feita no navegador, pela mesma rotina da foto do perfil (`Uu`, já reproduzida em `static/js/foto.js`).
    As opções são `lado: 384`, sem cortar em quadrado, e `maxCaracteres: 150000`. Depois da redução, a imagem é
    **decodificada** para conferir se abre. Mensagens, nesta ordem:
    1. "Escolha uma imagem PNG, JPEG ou WebP." (outro tipo);
    2. "A imagem passa de 5 MB. Escolha uma menor.";
    3. "A foto continua muito grande após a redução. Escolha uma imagem menor.";
    4. "Não foi possível abrir a foto. Escolha uma imagem PNG, JPEG ou WebP válida."
  - Regra do servidor (`Ys`, a mesma da foto do perfil, já em `domain/FotoDoPerfil.java`):
    - formato `data:image/(png|jpeg|webp);base64,…`, até 150.000 caracteres;
    - mensagens "A foto precisa ser uma imagem PNG, JPEG ou WebP." e "A foto é grande demais. Use uma imagem menor (até 100 KB).".
  - Nos testes de 02/12, uma foto realista virou um JPEG de 384 × 288 com uns 17.600 caracteres.
  - A foto escolhida com erro não é gravada: se a pessoa clicar em "Cadastrar produto" com o erro na tela, o produto é
    cadastrado **sem** foto, como no HTML novo.

**A lista** (`wh`):
- **Busca**
  - procura também na observação;
  - o placeholder passa a "Nome, marca, código ou observação" (o `aria-label` continua "Buscar produto");
  - digitar na busca recolhe a lista.
- **Lista recolhida**
  - mostra os 5 primeiros;
  - com mais de 5, aparece embaixo da tabela o botão "Ver mais" / "Ver menos", com `aria-expanded` e
    `aria-controls="pe-tabela-produtos"`, num `div.pe-expandir-lista`;
  - a tabela ganha `id="pe-tabela-produtos"`;
  - o contador diz "N de M produtos" quando a lista está cortada, e "M produto" ou "M produtos" quando não está. Antes,
    era "M cadastrados".
- **Coluna "Estoque"**
  - passa a se chamar "Saldo físico / vendável";
  - a célula mostra o saldo físico (o botão "Como o saldo é calculado", como antes) e, num `<small class="suave">`,
    " / <vendável>".
  - O vendável vem de `apurarLotes` (§3.4). Sem compra com validade, ele é o saldo, nunca abaixo de zero. Por isso
    **`apurarLotes` entra já neste módulo**: sem o módulo Compras, todo lote é sem validade.
- **Nome e observação**
  - o nome do produto vira um botão (`button.link.pe-abrir-produto`, `aria-label="Visualizar <nome>"`) que abre a ficha;
  - a observação aparece embaixo do nome, em até 2 linhas (`small.suave.pe-nota-produto`).
- **"Ver lotes e validades"**
  - novo botão no alto, antes de "Regras do estoque";
  - aparece para quem pode abrir a aba Compras e leva até ela, onde fica o cartão de validade dos lotes;
  - antes de o módulo Compras chegar, a aba Compras já existe (com os fornecedores), e o cartão dos lotes ainda não
    (T24).

**A ficha do produto** (`FichaDoProduto`, janela larga):
- **Título:** o nome do produto.
- **Com foto:** um botão-miniatura (`button.ficha-ampliar-foto`, `aria-label="Ampliar foto de <nome>"`,
  `title="Ampliar foto"`) com `<img class="foto-produto">`.
- **Dados** (`dl.ficha-produto-dados`), só os que têm valor:
  - Código interno;
  - Código de barras;
  - Marca;
  - Preço (com " /kg" no produto a granel);
  - Saldo físico;
  - Disponível para venda.
- **Observação:** um bloco `div.ficha-produto-nota` com `<strong>Observação</strong><p>…</p>`.
- **Botão:** "Fechar".
- **Foto ampliada**
  - ocupa a tela inteira, com fundo `#121416`;
  - o título passa a "Foto de <nome>", com o botão "Fechar foto" no canto, que recebe o foco;
  - Esc, ou "Fechar foto", volta para a ficha com o foco na miniatura; um segundo Esc fecha a ficha.
- **Visual:** as classes estão em §3.12.

**Importar e exportar produtos.** É parte do módulo Dados e backup (§3.9). Entra a coluna "Observação": modelo, importar
e exportar.

### 3.4 Compras: os lotes e a validade

- **`apurarLotes(compras, movimentos, hoje)`** substitui `_r`. O código está em `declaracoes-novas.js`. É a regra
  "o mais antigo sai primeiro" (PEPS):
  - os movimentos são lidos em ordem de `criadoEm`; cada entrada vira um lote, com a validade do item de compra quando
    vem de uma compra;
  - a saída tira primeiro do lote do próprio movimento (o estorno de um item de compra sai do lote dele) e depois dos
    mais antigos;
  - **a venda pula o lote já vencido no dia da venda.** A saída da venda grava `diaPEPS`, o dia da venda;
  - o cancelamento e a devolução voltam para os mesmos lotes de onde a venda tirou;
  - a saída maior que os lotes vira déficit, e a entrada seguinte cobre o déficit;
  - o resultado traz o **vendável** de cada produto (os lotes sem validade ou com validade de hoje em diante, menos o
    déficit, nunca abaixo de zero) e o saldo de cada lote.
- **O cartão "Validade: lotes vencidos ou vencendo em 30 dias"** (`vr`) mostra os lotes com saldo e validade até
  hoje + 30 dias, em ordem de validade, com a marca "vencido" (validade antes de hoje).
- **Dar baixa no lote** (`yr`): pode haver **várias baixas parciais** no mesmo lote.
  - Sai a mensagem "Este lote já teve baixa.".
  - Entra "A quantidade ultrapassa o saldo deste lote (<quantidade>)." (campo `quantidade`), quando a baixa passa do que
    resta no lote.
  - O resto das regras continua: "Lote não encontrado.", "Quantidade inválida.", o saldo do produto e a observação.
  - A baixa de 0 só marca o lote como conferido.
- **A venda confere o vendável** (`zt`, `Qe`, `mensagemEstoque`). A mensagem passa a ser "Estoque insuficiente para
  <nome>. Disponível para venda: <quantidade>." Quando o físico é maior que o vendável, ela acrescenta " Há unidades de
  lote vencido bloqueadas.".

### 3.5 Frente de caixa

- **Estoque**
  - a conferência usa o vendável, com a mensagem de §3.4;
  - quando a mensagem fala de lote vencido e a pessoa pode abrir Produtos e estoque, o aviso ganha o botão "Ir para
    Produtos e estoque" (`Mm`).
- **A chave do pedido: a mesma venda não é gravada duas vezes** (`Mm`, `Pt`, `criarVenda` em `ny`).
  - **No navegador:**
    - ao finalizar, a tela monta o pedido e a assinatura dele (`ks`: o JSON com as chaves em ordem alfabética, sem as
      indefinidas);
    - se não há tentativa guardada com a mesma assinatura, cria uma chave nova (`crypto.randomUUID()`) e guarda
      `{assinatura, chave}` em `sessionStorage`, na chave `<chave do carrinho>:pedido-em-curso`;
    - o pedido vai com `chavePedido`;
    - um segundo F2, clique ou Enter durante a gravação é ignorado;
    - o carrinho vazio apaga a tentativa guardada.
  - **No servidor:**
    - `chavePedido` é opcional e entra na lista de campos permitidos;
    - se vier, tem de casar com `^[A-Za-z0-9_-]{8,96}$`, senão: 400 "Identificador do pedido inválido.";
    - a assinatura é o SHA-256 em hexadecimal (`yv`) do `ks` do pedido já validado;
    - se já existe venda **do mesmo vendedor** com a mesma chave: com a mesma assinatura, devolve essa venda, sem gravar
      nada; com assinatura diferente, 409 "Este pedido já foi usado para outra venda.";
    - a venda guarda `chavePedido` e `assinaturaPedido`.
  - Nos testes de 02/12, F2 cinco vezes, duplo clique e recarregar a página no meio da gravação nunca duplicaram a venda.
- **Permissões**
  - criar a venda (`criarVenda`), devolver itens (`devolverItens`) e cancelar a venda (`cancelarVenda`) passam a exigir
    `vender` (`exigirVenda`);
  - buscar uma venda pelo número (`buscarVenda`): quem não tem `relatorios` só acha as vendas **de hoje** (as outras dão
    "Venda não encontrada.").
- **Devolução / cancelamento**
  - a janela busca a venda por `buscarVendaParaDevolucao`, que exige `vender` e devolve só o necessário (`wm`):
    - id, número, quando, situação, caixa;
    - o cliente, só com id e nome;
    - o nome de quem vendeu e o total;
    - os itens (nome, quantidade, unidade, preço);
    - os pagamentos (forma, valor);
    - as devoluções (linhas e estornos);
  - ela não devolve o CPF, o custo nem as autorizações.

### 3.6 Clientes

- **O CPF completo não vai para a tela** (`clienteParaTela`, `vm`).
  - Toda resposta de cliente vai sem o CPF, com `cpfMascarado` e `completo`. `completo` diz se o cadastro tem nome,
    telefone e CPF; é a conta que libera o fiado, feita no servidor.
  - O "Mostrar" da conta do cliente continua para quem tem `clientes.cpf` (`verCpfDoCliente`, histórico
    `cliente.cpf_visto`).
  - Na janela de alterar, o CPF vem vazio. **Deixar vazio mantém o CPF gravado**; preencher troca o CPF. Conferido nos
    testes de 02/12 com um CPF diferente do usado no código.
- **A planilha de clientes com CPF** (`clientesParaPlanilha`, `mp`).
  - Exige `dados` e `clientes`.
  - Com `clientes.cpf`, a planilha leva o CPF completo e o histórico grava `dados.planilha_exportada` com
    `{assunto: "Clientes com CPF", linhas}`.
  - Sem `clientes.cpf`, o CPF vai em branco, com o aviso que já existia: "Na planilha de clientes, o CPF vai em branco: o
    CPF completo é só para quem pode vê-lo.".
- **O atalho "Taxas" na aba Fiado** (`Su`): só para o Dono. Antes, era para quem tinha `financeiro`.
- **Receber fiado no cartão: a loja absorve a taxa** (`Eo`, `su`, `lu`).
  - A taxa é calculada sobre o valor recebido, e o líquido (valor − taxa) entra no banco na hora.
  - Antes, a taxa era cobrada do cliente, e havia baixa automática ou manual.
  - Saem as mensagens "O valor a cobrar passa do limite de um recebimento." e "Não foi possível calcular a taxa deste
    valor. Tente outro valor.".
  - O texto do cartão passa a "A loja absorve a taxa do cartão. O valor líquido entra <na conta bancária> na hora."
    (`sn('banco', …, 'em')`).

### 3.7 Financeiro

- **Taxas da maquininha** (`pu`, `Bp`, `ny`):
  - **Quem:** só o Dono altera. O servidor recusa os outros com 403 "Só o Dono pode alterar as taxas da maquininha.", e
    o botão some para quem não é Dono.
  - **Baixa:** a baixa do cartão é **sempre automática**.
    - Sai a escolha "Baixa do cartão" (automática ou manual) e saem os prazos "Débito cai em (dias)" e "Crédito cai em
      (dias)", com a mensagem "Prazo do débito/crédito: informe de 0 a 365 dias.".
    - O texto passa a "O líquido das vendas e dos recebimentos de fiado no cartão entra no banco na hora. A loja absorve
      a taxa."
  - **Venda e fiado no cartão:** entram sempre com baixa automática, e o líquido é o bruto menos a taxa
    (`liquidoCentavos`).
  - **Consequência:** "A receber" do cartão fica sempre zerado. A pendência 10 de `docs/PENDENCIAS.md` (cartão vencido
    sem confirmar) deixa de acontecer.
- **A função `financeiro.baixa_cartao`** ("Escolher se o cartão entra no banco na hora ou fica a receber") continua na
  lista de funções do HTML novo, mas não serve para mais nada. Pendência **P10** do `06`: até o Luan decidir, ela fica na
  lista, como no HTML novo.

### 3.8 Relatórios

- **Histórico:** a aba mostra todos os registros do período, não mais os 2.000 mais recentes (`$u`, `ed`).
- **Clientes:** a planilha usa o `cpfMascarado` (`bd`). O que aparece é igual ao de antes.

### 3.9 Dados e backup

- **Logo**
  - Enquanto a imagem é preparada, o botão de salvar diz "Preparando imagem…" e fica desligado (`wp`). A escolha do
    logo, o "Tirar o logo" e o salvar também ficam desligados.
  - O logo é conferido como a foto do produto (D9, §1). A redução continua a mesma (`xp`: lado 256, até
    `logoMaxCaracteres`, "O logo é grande demais. Use uma imagem menor (até 200 KB).").
- **O logo na entrada:** os dados públicos da loja, os que a entrada mostra, passam a levar o logo (`dy`, `uy`; §3.1).
- **A cópia de segurança é criptografada com uma senha** (`gp`, `protegerCopia`, `derivarChaveCopia`, `envelopeDaCopia`,
  `abrirCopiaProtegida`, `campoSenhaCopia`, `bytesParaBase64`):
  - **Tela:**
    - os campos são "Senha da cópia (mínimo de 12 caracteres)" e "Confirmar senha da cópia" (`type=password`,
      `autocomplete=new-password`);
    - "Baixar a cópia de segurança" só liga com a senha de 12 ou mais caracteres e a confirmação igual;
    - depois de baixar, os dois campos voltam vazios;
    - o texto do cartão passa a "Um arquivo com todos os dados da loja: cadastros, vendas, estoque, caixa, financeiro,
      fidelidade, vales-troca e o histórico. A cópia é criptografada. Guarde a senha separadamente para poder
      restaurá-la.".
  - **O arquivo:** um JSON (`JSON.stringify(…, null, 1)`) com estes campos:

    | Campo | Conteúdo |
    |---|---|
    | `formato` | `"sistema-padrao/copia-protegida-v1"` |
    | `sal` | 16 bytes em base64 (24 caracteres) |
    | `iv` | 12 bytes em base64 (16 caracteres) |
    | `conteudo` | base64 do AES-256-GCM da cópia de sempre (`JSON.stringify` da `sistema-padrao/copia-da-loja`, em UTF-8), com a etiqueta de 16 bytes no fim |

    - A chave é PBKDF2-HMAC-SHA256 com **600.000 iterações**, sobre a senha em UTF-8 **sem** normalizar.
    - Senha com menos de 12 caracteres: "Escolha uma senha de pelo menos 12 caracteres para a cópia.".
    - A cópia aberta com mais de 50 MB: "O arquivo passa do tamanho máximo de uma cópia de segurança (50 MB)." Esse
      limite vai mudar (D10/P9).
  - **Restaurar** (`_p`; só o Adm. Sup, em "Importar e exportar"):
    - **O arquivo:**
      - o tamanho máximo é o do envelope, `4 × ⌈(limite + 16) / 3⌉ + 1024` bytes;
      - o arquivo que não é JSON dá "Este arquivo não é uma cópia de segurança do sistema.";
      - a cópia antiga, sem senha, continua aceita.
    - **Cópia protegida:**
      - aparece "Senha para abrir a cópia" e o botão "Conferir cópia", desligado sem senha;
      - senha errada, envelope fora do formato ou conteúdo adulterado dão "Confira a senha da cópia e a integridade do
        arquivo.";
      - aberta, segue a conferência de sempre;
      - na prévia, aparece "A cópia dos dados atuais será protegida com a mesma senha do arquivo selecionado.".
    - **Cópia antiga, sem senha:** a prévia pede "Senha da cópia dos dados atuais (mínimo de 12 caracteres)" e
      "Confirmar senha da cópia dos dados atuais".
    - **Confirmar:** "Restaurar esta cópia" só liga com o "Entendi" marcado e, na cópia antiga, as duas senhas válidas.
    - **A cópia de antes:** antes de trocar os dados, o sistema baixa a cópia dos dados atuais, criptografada.
    - **Os produtos da cópia** passam pela mesma regra da observação e da foto (`Bs`). Um produto fora da regra dá "O
      arquivo foi alterado depois de gerado (ou está corrompido). Por segurança, ele não pode ser restaurado.".
  - **No sistema novo**, a cópia é montada e criptografada no servidor, com o mesmo envelope e os mesmos parâmetros.
    - A senha chega pelo formulário, por HTTPS, e não é gravada.
    - Dentro do envelope, a conferência continua a da T10: HMAC-SHA256 com a chave do servidor, para ninguém restaurar
      uma cópia montada fora do sistema.
    - Por isso, como a T10 já dizia, a cópia da demonstração não volta no sistema novo, e a do sistema novo não abre na
      demonstração.
    - Decisão T30 do `06`.
- **Planilhas** (`Hs`, `xc`, `Yf`): a coluna "Observação" entra no modelo de produtos ("Opcional. Até 300 caracteres."),
  na importação e na exportação.

### 3.10 Ferramentas do Adm. Sup

- **Avisos para a equipe:** "Mostrar até" passa a exigir uma data que existe no calendário (`Vc`). Por exemplo,
  31/02 é recusado com a mensagem de data inválida de sempre.
- **Aba Suporte:** as ferramentas do Adm. Sup também aparecem nela, para quem tem `suporte.ferramentas` (§3.2).

### 3.11 Sessão (fundação, pronta)

- A pessoa que **deixou de existir** no meio da sessão é tratada como desativada: 401 "Seu acesso a esta loja foi
  desativado. Fale com o Dono da loja.", código `sessao_encerrada` (`ny`: `!n || !n.ativo`).
- O Codex confere se já há teste disso na fundação (`SessaoServiceTest`); se não houver, acrescenta no PR do primeiro
  módulo.

### 3.12 O CSS novo

Regras que entram no `app.css`, iguais às do HTML novo:

```css
:root[data-tema=escuro] .entrada-vitrine-ilustracao:before{background:radial-gradient(ellipse at 65% 22%,#2a455b 0%,#1c3449 45%,#172c39 74%,#152a2f 100%)}
.pe-abrir-produto{text-align:start;overflow-wrap:anywhere;font:inherit;font-weight:600}
.pe-nota-produto{display:-webkit-box;-webkit-box-orient:vertical;-webkit-line-clamp:2;overflow:hidden;overflow-wrap:anywhere;font-weight:400}
.ficha-produto{overflow-wrap:anywhere}
.foto-produto{display:block;margin:0 auto;max-width:100%;max-height:15rem;object-fit:contain;border-radius:.5rem}
.ficha-produto-dados{display:grid;grid-template-columns:repeat(auto-fit,minmax(9rem,1fr));gap:1rem;margin:0}
.ficha-produto-dados dt{font-size:.85em;color:var(--suave)}
.ficha-produto-dados dd,.ficha-produto-nota p{margin:.2rem 0 0}
.foto-produto-edicao{display:flex;align-items:center;gap:.75rem;flex-wrap:wrap}
.foto-produto-mini{width:auto;height:auto;max-width:8rem;max-height:6rem;object-fit:contain;border-radius:.35rem}
.ficha-ampliar-foto{align-self:center;max-width:100%;padding:0;border:0;border-radius:.5rem;background:transparent;cursor:zoom-in}
.ficha-ampliar-foto:focus-visible{outline:3px solid var(--primaria);outline-offset:3px}
.modal-caixa:has(>.ficha-foto-ampliada){position:fixed;inset:0;box-sizing:border-box;width:100%;height:100%;max-width:none;max-height:none;border-radius:0;background:#121416;color:#fff;display:grid;grid-template-rows:auto minmax(0,1fr);overflow:hidden}
.modal-caixa:has(>.ficha-foto-ampliada)>.modal-titulo{align-self:center;padding-right:8rem;overflow-wrap:anywhere}
.ficha-foto-ampliada{display:grid;grid-template:minmax(0,1fr) / minmax(0,1fr);min-height:0;padding-top:1rem}
.ficha-foto-ampliada>button{position:absolute;right:1rem;top:1rem}
.ficha-foto-ampliada>img{display:block;width:100%;height:100%;min-height:0;object-fit:contain}
.pe-expandir-lista{display:flex;justify-content:center;padding:.75rem 1rem}
.entrada-loja-selo .entrada-logo-da-loja{display:block;flex:none;width:2.25rem;height:2.25rem;object-fit:contain;border-radius:.375rem}
```

Regra que sai: `:root[data-tema=escuro] .entrada-vitrine-ilustracao img{filter:brightness(.9)saturate(.95)}`.

Cada regra entra no PR do módulo que a usa:
- a da entrada, no retrabalho da entrada;
- as de produto, em Produtos e estoque;
- a do logo na entrada, em Dados e backup.

## 4. O que os testes de 02/12 acharam no HTML novo e o que fazer

Os testes simularam o uso com os 4 papéis e tentaram quebrar o sistema: 35 roteiros no Chromium, com a rede bloqueada.

| Achado | Onde | O que o sistema novo faz |
|---|---|---|
| Os dados ficam presos à pasta do arquivo | armazenamento da demonstração | não se aplica (servidor) |
| Com o IndexedDB bloqueado, nem a entrada funciona | armazenamento da demonstração | não se aplica |
| A cópia é recusada acima de 50 MB, sem aviso antes | Dados e backup | D10: limite maior; valor na P9 |
| O logo aceita um arquivo que não é imagem | Dados e backup (já era assim na demonstração congelada) | D9: confere como a foto |
| O botão "+ Cadastrar produto" aparece para o Vendedor, que não pode cadastrar | Produtos e estoque (o HTML novo tirou a função do Vendedor) | D8: o Vendedor pode, como antes (quem mais vê o botão sem a função continua em aberto) |
| A compra aceita validade 01/01/1900 sem aviso | Compras | igual ao HTML novo até o Luan decidir (P11) |
| Um caractere invisível no nome escapa do aviso de "produto parecido" | Produtos (já era assim) | igual (P11) |
| O nome da loja ou do produto aceita o caractere que inverte o texto (U+202E) | texto (já era assim) | igual (P11) |
| A cópia com senha curta ou diferente só desliga o botão, sem dizer por quê | Dados e backup | igual (P11) |
| A foto com erro e "Cadastrar" grava o produto sem a foto | Produtos | igual (§3.3) |
| A foto pequena fica esticada e borrada quando ampliada | Produtos (`object-fit:contain` no `100%`) | igual |
| "Joana foi cadastrado." (no masculino e só com o primeiro nome) | Clientes (já era assim) | igual (P11) |

**O que resistiu, e o sistema novo tem de resistir igual** (os testes de cada módulo cobrem):
- venda repetida;
- duas abas vendendo o último item, sem estoque negativo;
- lote vencido bloqueado, PEPS, baixa parcial, devolução e cancelamento com lotes;
- a virada da meia-noite, que fecha o caixa e vence o lote do dia;
- cópia com senha errada, adulterada, cortada ou que não é cópia, todas recusadas;
- restauração grande;
- ataques de texto e fórmulas, que não executam, e planilhas com texto;
- CPF oculto, e editar a cliente sem perder o CPF;
- o bloqueio por senhas erradas;
- o celular sem rolagem para os lados.

## 5. O que muda no trabalho que já estava pronto

| Parte pronta | Retrabalho | Quando |
|---|---|---|
| Entrada (Fase 2) | a loja à noite no tema escuro, a troca da imagem com o tema e o CSS de §3.1 | antes de Produtos e estoque, num PR pequeno (`migration/retrabalho-referencia-nova`), junto com o Suporte |
| Suporte (em branco) | o cartão de §3.2 (as ferramentas do Adm. Sup chegam com o módulo delas) | no mesmo PR |
| Usuários, Meu usuário, Fornecedores | nada (D8 mantém as funções do Vendedor; as outras mudanças não tocam neles) | — |

## 6. A comparação lado a lado com o HTML novo

`backend/ferramentas/comparar-com-a-demo.js` abre o arquivo da variável `DEMO_HTML` quando ela existe. Sem ela, abre a
demonstração congelada. Para o HTML novo:

```bash
DEMO_HTML=docs/migracao/referencia/sistema-padrao-loja-sem-lua.html node backend/ferramentas/comparar-com-a-demo.js backend/ferramentas/roteiro-<modulo>.js /tmp/comparacao "<senha da ana no sistema novo>"
```

Os usuários de teste e a senha (`demo1234`) são os mesmos da demonstração congelada. A demonstração começa com os dados
de exemplo; os dados ficam no navegador de teste e somem quando ele fecha.
