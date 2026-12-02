# Instruções para o Codex neste projeto

Estas são as mesmas regras do `CLAUDE.md`, escritas para você. Se um dia os dois divergirem, vale o `CLAUDE.md`, e você
avisa o Luan.

- Converse em português.
- **A sua ordem de serviço está em `docs/migracao/08-ORDEM-DE-SERVICO-CODEX.md`.** Ela diz o que já foi feito, o que
  falta, como fazer cada módulo, como comparar com a demonstração e quando parar.
- **Reconstrução em Java (desde 26/11/2026).** O sistema novo fica em `backend/` (Java 21, Spring Boot, Thymeleaf e
  HTMX): todo arquivo novo vai para lá. O sistema antigo foi movido para `legacy/` (`legacy/web`, `legacy/api`,
  `legacy/core`, `legacy/demo` e `legacy/raiz`) e é **somente leitura**: consulte para reconstruir, nunca modifique nem
  execute. O último commit antes da mudança é o `a7979e3` (tag `pre-demolicao`).
- No começo de cada sessão, leia nesta ordem:
  1. `docs/migracao/PROMPT-MESTRE.md`, o contrato da reconstrução;
  2. `CLAUDE.md`, que tem precedência sobre o prompt mestre;
  3. `docs/migracao/07-STATUS-MODULOS.md`, o andamento;
  4. `docs/migracao/08-ORDEM-DE-SERVICO-CODEX.md`, a sua ordem de serviço;
  5. `docs/migracao/09-REFERENCIA-NOVA.md`, o que mudou com o HTML novo do Luan.
- **Toda mudança vai para o git:**
  - `mvn -f backend/pom.xml verify` verde e `node scripts/varrer-segredos.mjs` limpo antes de qualquer commit;
  - commit e push numa branch `migration/*` que sai do `teste-local-windows`;
  - pull request de volta para o `teste-local-windows`;
  - a `main` só quando o Luan pedir.
- **A demonstração `legacy/demo/sistema-padrao-demo.html` é a referência congelada para comparar o visual**: não se
  regera.
  - Exceção autorizada pelo Luan (27/11/2026): ela pode ser aberta no navegador só para olhar e tirar fotos de tela ao
    lado do sistema novo (a comparação lado a lado de cada módulo). Nada nela é alterado, e o resto do `legacy/`
    continua sem ser executado.
- **Referência nova (decisão do Luan em 02/12/2026):** o HTML que o Luan mandou,
  `docs/migracao/referencia/sistema-padrao-loja-sem-lua.html`, vale para tudo o que
  `docs/migracao/09-REFERENCIA-NOVA.md` cobre, menos as decisões D8 a D10 dele. Ele não se altera nem se regera, e pode
  ser aberto no navegador do mesmo jeito, só para olhar e comparar.
- **Cor principal:** verde `#0b7f55`. A barra lateral é cópia da do DaniPets V9.3.3.
- **Abas que ainda não foram trabalhadas ficam em branco até chegar a vez delas.** A aba Suporte deixou de ser assim em
  02/12/2026: como no HTML novo do Luan, ela mostra o texto e o e-mail do suporte (`09-REFERENCIA-NOVA.md` §3.2).
- **Nada de** TODO, FIXME, stub, mock ou placeholder no código entregue. Nunca chute, nunca assuma, nunca invente: na
  dúvida, pare e pergunte ao Luan.
- **Fase 6 (deploy) só com autorização explícita do Luan.**
- **Não rode o prettier.** Não ponha senhas, tokens ou dados pessoais no repositório nem em serviços de fora.

## Lembrete pedido pelo Luan (13/11/2026)

As **pendências da Visão geral ainda não foram definidas**. Enquanto `docs/PENDENCIAS.md` disser
"Status: A DEFINIR", **termine cada resposta lembrando disso e sugerindo pendências** (a lista está no arquivo), de
preferência as ligadas à aba que estiver sendo trabalhada no momento.
