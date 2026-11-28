// static/js/formulario.js — os formulários que vão pelo HTMX (decisão T22): enquanto o pedido vai, o botão de enviar fica
// desligado com o texto de [data-salvando] ("Salvando…"), e volta quando a resposta chega, como o "enviando" das telas
// antigas; um botão fora de formulário também pode ter o [data-salvando] dele ("Excluindo…"). Os avisos de cada campo
// chegam do servidor nos marcadores [data-erro-campo]; o campo com aviso ganha a classe campo-com-erro e o
// aria-invalid="true", como no React (legacy/web/src/painel/TelaCompras.tsx:416-422).
(function () {
  'use strict';

  // o botão que muda enquanto o pedido vai: o de enviar do formulário, ou o próprio botão com [data-salvando] ("Excluindo…")
  function botaoDe(elt) {
    if (!elt || !elt.matches) return null;
    if (elt.matches('button[data-salvando]')) return elt;
    return elt.matches('form[data-salvando]') ? elt.querySelector('button[type=submit]') : null;
  }

  document.addEventListener('htmx:beforeRequest', function (e) {
    var elt = e.detail.elt;
    var botao = botaoDe(elt);
    if (!botao) return;
    if (!botao.hasAttribute('data-texto')) botao.setAttribute('data-texto', botao.textContent);
    botao.disabled = true;
    botao.textContent = elt.getAttribute('data-salvando');
  });

  document.addEventListener('htmx:afterRequest', function (e) {
    var botao = botaoDe(e.detail.elt);
    if (!botao || !botao.hasAttribute('data-texto')) return;
    botao.disabled = false;
    botao.textContent = botao.getAttribute('data-texto');
    botao.removeAttribute('data-texto');
  });

  // "Mostrar as senhas" (FormTrocarSenha, legacy/web/src/painel/TrocarSenha.tsx:83-85): os campos [data-senha] do
  // formulário viram texto; a senha atual que o servidor apaga depois de uma recusa segue a marca
  function aplicarMostrar(caixa) {
    var form = caixa.closest('form');
    if (!form) return;
    var campos = form.querySelectorAll('input[data-senha]');
    for (var i = 0; i < campos.length; i++) campos[i].type = caixa.checked ? 'text' : 'password';
  }

  document.addEventListener('change', function (e) {
    if (e.target.matches && e.target.matches('.ts-mostrar input[type=checkbox]')) aplicarMostrar(e.target);
  });

  // qualquer falha no envio apaga a senha atual (setAtual(''), TrocarSenha.tsx:55)
  function apagarAtual(e) {
    var form = e.detail.elt;
    if (!form || !form.matches || !form.matches('form[data-salvando]')) return;
    var atual = form.querySelector('#ts-atual');
    if (atual) atual.value = '';
  }
  document.addEventListener('htmx:sendError', apagarAtual);
  document.addEventListener('htmx:responseError', apagarAtual);

  // depois que os avisos novos assentam (o HTMX troca os atributos só no fim da troca)
  document.addEventListener('htmx:afterSettle', function () {
    var mostrar = document.querySelectorAll('form[data-salvando] .ts-mostrar input[type=checkbox]');
    for (var m = 0; m < mostrar.length; m++) aplicarMostrar(mostrar[m]);
    var marcadores = document.querySelectorAll('[data-erro-campo]');
    for (var i = 0; i < marcadores.length; i++) {
      var campo = marcadores[i].closest('.campo');
      if (!campo) continue;
      var comErro = !marcadores[i].hidden;
      campo.classList.toggle('campo-com-erro', comErro);
      var entrada = campo.querySelector('input, select, textarea');
      if (entrada) entrada.setAttribute('aria-invalid', comErro ? 'true' : 'false');
    }
  });
})();
