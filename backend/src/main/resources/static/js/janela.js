// static/js/janela.js — a janela por cima da tela (legacy/web/src/painel/caixa/Modal.tsx:1-66): o foco vai para o primeiro
// campo, Tab não sai da janela, Esc fecha, apertar o mouse fora dela fecha, e o foco volta para onde estava. A janela
// chega pelo HTMX (o servidor monta o conteúdo) e entra como o último item da parte, como no React. "Cancelar" tem
// [data-fechar]. Se a parte inteira volta do servidor (deu certo), a janela some junto e o foco vai para o botão que a
// abriu, no conteúdo novo ([data-foco]); o mesmo vale para um botão da parte que a faz voltar (Desativar/Reativar) e
// para um pedaço trocado por fora (hx-swap-oob) com o foco dentro. A resposta pode entrar no lugar da própria janela:
// vira outra janela ("Usuário criado"), que devolve o foco para o mesmo botão, ou nada (a janela fecha). Uma janela
// com [data-ao-fechar] pede esse endereço ao fechar (o React recarregava a lista ao fechá-la).
(function () {
  'use strict';
  // os do Modal.tsx, menos os campos escondidos (a janela de editar guarda neles o que mostrou): eles não recebem o foco
  var FOCAVEIS = 'input:not([disabled]):not([type=hidden]), select:not([disabled]), textarea:not([disabled]), button:not([disabled]), [href], [tabindex]:not([tabindex="-1"])';
  var aberta = null;
  var trocada = null;
  var focoPendente = null;

  function aoTeclar(e) {
    if (!aberta) return;
    if (e.key === 'Escape') {
      e.preventDefault();
      e.stopPropagation();
      fechar(true);
      return;
    }
    if (e.key !== 'Tab') return;
    var lista = aberta.caixa.querySelectorAll(FOCAVEIS);
    if (lista.length === 0) return;
    var primeiro = lista[0];
    var ultimo = lista[lista.length - 1];
    if (e.shiftKey && document.activeElement === primeiro) {
      e.preventDefault();
      ultimo.focus();
    } else if (!e.shiftKey && document.activeElement === ultimo) {
      e.preventDefault();
      primeiro.focus();
    }
  }

  // o foco volta para o botão que abriu a janela; se ele foi trocado, para o equivalente no conteúdo novo
  function devolverFoco(a) {
    if (a.antes && document.body.contains(a.antes) && a.antes.focus) {
      a.antes.focus();
      return;
    }
    if (!a.chave) return;
    var alvo = document.querySelector('[data-foco="' + a.chave.replace(/"/g, '') + '"]');
    if (alvo && alvo.focus) alvo.focus();
  }

  function soltar() {
    var a = aberta;
    aberta = null;
    document.removeEventListener('keydown', aoTeclar, true);
    return a;
  }

  function fechar(devolver) {
    if (!aberta) return;
    var a = soltar();
    var parte = a.fundo.parentNode;
    if (parte) parte.removeChild(a.fundo);
    if (devolver) devolverFoco(a);
    var depois = a.fundo.getAttribute('data-ao-fechar');
    if (depois && parte && window.htmx) window.htmx.ajax('GET', depois, { source: parte, target: parte, swap: 'none', headers: { 'X-Recarregar': 'sim' } });
  }

  function abrir(fundo) {
    var caixa = fundo.querySelector('.modal-caixa');
    if (!caixa) return;
    if (aberta) {
      // já havia uma janela aberta (dois cliques): fica a primeira
      fundo.parentNode.removeChild(fundo);
      return;
    }
    var antes;
    var chave;
    if (trocada) {
      // a janela anterior virou esta: o foco volta, no fim, para o mesmo botão
      antes = trocada.antes;
      chave = trocada.chave;
      trocada = null;
    } else {
      antes = document.activeElement;
      chave = antes && antes.getAttribute ? antes.getAttribute('data-foco') : null;
    }
    aberta = { fundo: fundo, caixa: caixa, antes: antes, chave: chave };
    var primeiro = caixa.querySelector(FOCAVEIS);
    if (primeiro) primeiro.focus();
    document.addEventListener('keydown', aoTeclar, true);
    fundo.addEventListener('mousedown', function (e) {
      if (e.target === fundo && aberta && aberta.fundo === fundo) fechar(true);
    });
    caixa.addEventListener('click', function (e) {
      var alvo = e.target.closest ? e.target.closest('[data-fechar]') : null;
      if (alvo && caixa.contains(alvo) && aberta && aberta.fundo === fundo) fechar(true);
    });
  }

  document.addEventListener('htmx:load', function (e) {
    var elt = e.target;
    if (elt && elt.classList && elt.classList.contains('modal-fundo')) abrir(elt);
  });

  // com uma janela aberta, outro botão que abre janela não faz nada (setJanela só guarda uma)
  document.addEventListener('htmx:beforeRequest', function (e) {
    if (aberta && e.detail.elt && e.detail.elt.hasAttribute && e.detail.elt.hasAttribute('data-abre-janela')) e.preventDefault();
  });

  // a parte vai voltar inteira, ou a resposta entra no lugar da janela: guarda para onde o foco vai depois
  document.addEventListener('htmx:beforeSwap', function (e) {
    var alvo = e.detail.target;
    if (!e.detail.shouldSwap || !alvo || !alvo.contains) return;
    // no beforeSwap, detail.elt é o alvo da troca; quem fez o pedido fica em requestConfig.elt
    var elt = e.detail.requestConfig && e.detail.requestConfig.elt;
    var troca = (e.detail.xhr && e.detail.xhr.getResponseHeader('HX-Reswap')) || (elt && elt.getAttribute && elt.getAttribute('hx-swap')) || 'innerHTML';
    if (troca.indexOf('outerHTML') !== 0 && troca.indexOf('innerHTML') !== 0) return;
    if (aberta && alvo === aberta.fundo && troca.indexOf('outerHTML') === 0) {
      // a resposta entra no lugar da própria janela (o HTMX a tira): vira outra janela ou fecha
      trocada = soltar();
    } else if (aberta && alvo.contains(aberta.fundo)) {
      focoPendente = aberta.chave;
      fechar(false);
    } else if (!aberta && document.activeElement && alvo.contains(document.activeElement) && document.activeElement.getAttribute) {
      focoPendente = document.activeElement.getAttribute('data-foco');
    }
  });

  // um pedaço trocado por fora com o foco dentro (a lista recarregada): o foco vai para o equivalente no pedaço novo
  document.addEventListener('htmx:oobBeforeSwap', function (e) {
    var alvo = e.detail.target;
    var ativo = document.activeElement;
    if (alvo && alvo.contains && ativo && alvo.contains(ativo) && ativo.getAttribute && ativo.getAttribute('data-foco')) {
      focoPendente = ativo.getAttribute('data-foco');
    }
  });

  // a resposta entrou (antes de assentar): sem janela nova no lugar da anterior, o foco volta para o botão que a abriu
  document.addEventListener('htmx:afterRequest', function () {
    if (!trocada) return;
    if (document.querySelector('.modal-fundo')) return; // a janela nova abre em seguida (htmx:load) e herda o botão
    var a = trocada;
    trocada = null;
    devolverFoco(a);
  });

  document.addEventListener('htmx:afterSettle', function () {
    if (!focoPendente) return;
    var chave = focoPendente;
    focoPendente = null;
    var alvo = document.querySelector('[data-foco="' + chave.replace(/"/g, '') + '"]');
    if (alvo && alvo.focus) alvo.focus();
  });
})();
