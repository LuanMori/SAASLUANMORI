// backend/ferramentas/comparar-com-a-demo.js — comparação lado a lado de uma aba com a demonstração congelada (decisão D5).
//
// Uso: [DEMO_HTML=<outro html>] node backend/ferramentas/comparar-com-a-demo.js <roteiro.js> <pasta-das-fotos> <senha-da-ana-no-sistema-novo>
//
// A demonstração (legacy/demo/sistema-padrao-demo.html) só é ABERTA e FOTOGRAFADA: o arquivo não muda, e o que se grava
// nela fica só na memória deste navegador de teste. Nada mais do legacy/ é executado.
//
// O roteiro é um módulo que exporta:
//   aba        o texto do item da barra lateral (ex.: 'Usuários')
//   base       o seletor da parte da aba (ex.: '.us'); as posições são medidas a partir dele
//   estados    uma lista de { nome, seletores, antes? }:
//                - seletores: o que medir (tamanho, posição, cores, fonte, borda, opacidade, sombra, classe e texto);
//                - antes(p): o que fazer antes de medir (abrir uma janela, preencher, clicar), igual nos dois sistemas;
//                - base (opcional): de onde medir as posições neste estado. Numa janela, use '.modal-caixa': ela fica
//                  no meio da tela, e a faixa amarela da demonstração muda a altura da tela;
//                - foco: false (opcional) não compara o foco. Só no estado logo depois de abrir a aba: a demonstração
//                  troca a aba sem sair da página (o foco fica no botão da barra) e o sistema novo carrega a página da
//                  aba (decisão T20), e o foco começa no corpo.
//   mascarar   (opcional) função texto => texto, para valores que mudam entre os dois (sorteios, ids)
//
// As datas (dd/mm/aaaa) e as horas (hh:mm) já saem mascaradas. Cada estado vira duas fotos (demo-<n>-<nome>.png e
// novo-<n>-<nome>.png) e as diferenças são impressas elemento a elemento, com o foco no fim de cada estado.
// O sistema novo precisa estar rodando em http://localhost:8080 (ou NOVO_URL) com a loja de desenvolvimento (LOJA_DEV).
const path = require('path');
const { chromium } = require('playwright');

const [roteiroArq, dir, senhaAna] = process.argv.slice(2);
if (!roteiroArq || !dir || !senhaAna) {
  console.error('uso: node comparar-com-a-demo.js <roteiro.js> <pasta-das-fotos> <senha-da-ana-no-sistema-novo>');
  process.exit(2);
}
const roteiro = require(path.resolve(roteiroArq));
// DEMO_HTML: outro HTML de referência, como o docs/migracao/referencia/sistema-padrao-loja-sem-lua.html (09-REFERENCIA-NOVA.md)
const DEMO = 'file://' + path.resolve(process.env.DEMO_HTML || path.resolve(__dirname, '../../legacy/demo/sistema-padrao-demo.html'));
const NOVO = (process.env.NOVO_URL || 'http://localhost:8080') + '/entrar';

async function entrar(p, url, usuario, senha) {
  await p.goto(url);
  await p.waitForSelector('#entrada-usuario', { timeout: 20000 });
  await p.fill('#entrada-usuario', usuario);
  await p.fill('#entrada-senha', senha);
  await p.click('.entrada-botao');
  await p.waitForSelector('.sidebar', { timeout: 20000 });
  await p.waitForTimeout(500);
}

function medir(p, base, seletores) {
  return p.evaluate(([base, seletores]) => {
    const b0 = document.querySelector(base);
    if (!b0) return { _base: null };
    const r0 = b0.getBoundingClientRect();
    const datas = (t) => t.replace(/\d{2}:\d{2}|\d{2}\/\d{2}\/\d{4}/g, '#');
    const r = {};
    for (const s of seletores) {
      r[s] = [...document.querySelectorAll(s)].filter((el) => el.getClientRects().length > 0).map((el) => {
        const b = el.getBoundingClientRect();
        const cs = getComputedStyle(el);
        const marcavel = el.type === 'checkbox' || el.type === 'radio';
        const texto = el.tagName === 'INPUT' || el.tagName === 'SELECT' || el.tagName === 'TEXTAREA'
          ? `${el.type}:${marcavel ? (el.checked ? 'marcada' : 'vazia') + (el.disabled ? '/desligada' : '') : el.value}`
          : (el.innerText || '').trim().replace(/\s+/g, ' ');
        return [Math.round(b.width), Math.round(b.height), Math.round(b.x - r0.x), Math.round(b.y - r0.y)].join(' ')
          + ' | ' + [cs.color, cs.backgroundColor, cs.fontSize, cs.fontWeight, cs.fontFamily.slice(0, 20), cs.borderTopColor, cs.borderTopWidth,
            cs.borderRadius, cs.opacity, cs.boxShadow.slice(0, 40)].join(' ')
          + ' | ' + (typeof el.className === 'string' && el.className ? el.className + ' | ' : '') + datas(texto).slice(0, 90);
      });
    }
    return r;
  }, [base, seletores]);
}

const foco = (p) => p.evaluate(() => {
  const a = document.activeElement;
  return a ? `${a.tagName} ${a.id || ''} ${a.getAttribute('aria-label') || ''} ${(a.textContent || '').trim().slice(0, 30)}`.trim() : 'nada';
});

async function percorrer(p, prefixo) {
  const medidas = [];
  await p.locator('.sidebar .nav', { hasText: new RegExp(`^\\s*${roteiro.aba}\\s*$`) }).click();
  await p.waitForSelector(roteiro.base, { timeout: 20000 });
  await p.waitForTimeout(600);
  for (const [i, e] of roteiro.estados.entries()) {
    if (e.antes) await e.antes(p);
    await p.waitForTimeout(300);
    const m = await medir(p, e.base || roteiro.base, e.seletores);
    if (roteiro.mascarar) for (const s of Object.keys(m)) if (Array.isArray(m[s])) m[s] = m[s].map(roteiro.mascarar);
    medidas.push({ m, foco: await foco(p) });
    await p.locator(roteiro.base).first().screenshot({ path: `${dir}/${prefixo}-${String(i).padStart(2, '0')}-${e.nome.replace(/\W+/g, '-')}.png`, caret: 'initial' });
  }
  return medidas;
}

(async () => {
  const b = await chromium.launch();
  // a demonstração tem a faixa amarela de 43 px no alto: o sistema novo usa o tamanho da área do painel dela
  const demo = await (await b.newContext({ viewport: { width: 1440, height: 943 } })).newPage();
  await entrar(demo, DEMO, 'ana', 'demo1234');
  const painel = await demo.$eval('.painel-app', (e) => { const r = e.getBoundingClientRect(); return { width: Math.round(r.width), height: Math.round(r.height) }; });
  const novo = await (await b.newContext({ viewport: painel })).newPage();
  const erros = [];
  novo.on('pageerror', (e) => erros.push('pageerror: ' + e.message));
  novo.on('console', (msg) => { if (msg.type() === 'error' && !msg.text().includes('status of 4')) erros.push(msg.text()); });
  await entrar(novo, NOVO, 'ana', senhaAna);
  const md = await percorrer(demo, 'demo');
  const mn = await percorrer(novo, 'novo');
  let tudoIgual = true;
  roteiro.estados.forEach((e, i) => {
    let iguais = 0;
    console.log(`\n== ${e.nome}`);
    for (const s of e.seletores) {
      const xa = md[i].m[s] || [];
      const ya = mn[i].m[s] || [];
      if (JSON.stringify(xa) === JSON.stringify(ya)) { iguais++; continue; }
      tudoIgual = false;
      console.log(`DIFERE ${s} (demo ${xa.length}, novo ${ya.length})`);
      for (let k = 0; k < Math.max(xa.length, ya.length); k++) {
        if (xa[k] !== ya[k]) console.log(`   [${k}] demo: ${xa[k]}\n   [${k}] novo: ${ya[k]}`);
      }
    }
    console.log(`(${iguais} de ${e.seletores.length} iguais)`);
    if (e.foco === false) return;
    const f = md[i].foco === mn[i].foco;
    if (!f) tudoIgual = false;
    console.log(`${f ? 'IGUAL ' : 'DIFERE'} foco: demo=${md[i].foco} | novo=${mn[i].foco}`);
  });
  console.log('\nerros no sistema novo:', erros.length ? erros.join(' || ') : 'nenhum');
  console.log(tudoIgual && !erros.length ? 'RESULTADO: tudo igual' : 'RESULTADO: há diferenças (explique cada uma ou corrija)');
  await b.close();
  process.exit(tudoIgual && !erros.length ? 0 : 1);
})().catch((e) => { console.error('FALHOU:', e.message); process.exit(2); });
