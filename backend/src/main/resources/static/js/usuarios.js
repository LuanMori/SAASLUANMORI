// static/js/usuarios.js — a aba Usuários (legacy/web/src/painel/TelaUsuarios.tsx): o que a tela antiga fazia sem falar
// com o servidor. O papel em cartões (EscolhaDoPapel, :383-423): o cartão marcado fica destacado e o Personalizado traz
// o acesso tela por tela, numa janela mais larga; sem ele, o acesso sai da janela (fica guardado, com o que estava
// marcado, e não vai junto no envio). O acesso tela por tela (AcessoDoPersonalizado, :436-493): marcar a tela dá o acesso
// a ela e libera os extras; desmarcar tira os extras. O login vira minúsculas enquanto se digita (:551). "Ver" e
// "Esconder" mostram a matriz de permissões (:296-350). Desativar e reativar somem com os avisos do alto na hora (:85-89).
(function () {
  'use strict';

  // o acesso do Personalizado da janela: na janela, ou guardado fora dela
  function painelDe(form) {
    var naJanela = form.querySelector('fieldset.us-acesso');
    if (naJanela) return naJanela;
    if (form._painelDoAcesso) return form._painelDoAcesso;
    var marcador = form.querySelector('template[data-acesso]');
    return marcador ? marcador.content.querySelector('fieldset.us-acesso') : null;
  }

  function aplicarPapel(form) {
    var marcado = form.querySelector('.us-papel input[type=radio]:checked');
    var cartoes = form.querySelectorAll('.us-papel-cartao');
    for (var i = 0; i < cartoes.length; i++) cartoes[i].classList.toggle('us-papel-on', !!marcado && cartoes[i].contains(marcado));
    var marcador = form.querySelector('template[data-acesso]');
    if (!marcador) return; // quem edita a si mesmo não tem o acesso na janela
    var personalizado = !!marcado && marcado.value === 'personalizado';
    var painel = painelDe(form);
    if (!painel) return;
    if (personalizado && !form.contains(painel)) {
      marcador.parentNode.insertBefore(painel, marcador);
      form._painelDoAcesso = null;
    } else if (!personalizado && form.contains(painel)) {
      form._painelDoAcesso = painel;
      painel.parentNode.removeChild(painel);
    }
    var caixa = form.closest('.modal-caixa');
    if (caixa) caixa.classList.toggle('modal-larga', personalizado);
  }

  // uma tela do Personalizado: os extras só ficam liberados com o acesso a ela marcado
  function aplicarTela(tela) {
    var acesso = tela.querySelector('input[data-acesso-da-tela]');
    var marcada = !!acesso && acesso.checked;
    var liberada = !acesso || marcada;
    tela.classList.toggle('us-acesso-on', marcada);
    var extras = tela.querySelectorAll('.us-acesso-extras label');
    for (var i = 0; i < extras.length; i++) {
      var caixa = extras[i].querySelector('input');
      if (!liberada) caixa.checked = false;
      caixa.disabled = !liberada;
      if (liberada) extras[i].removeAttribute('class');
      else extras[i].className = 'us-acesso-off';
    }
  }

  document.addEventListener('change', function (e) {
    var el = e.target;
    if (!el.matches) return;
    if (el.matches('form[data-usuario] .us-papel input[type=radio]')) aplicarPapel(el.closest('form'));
    else if (el.matches('form[data-usuario] input[data-acesso-da-tela]')) aplicarTela(el.closest('.us-acesso-tela'));
  });

  // setUsuario(e.target.value.toLowerCase()): o campo recebe o texto em minúsculas
  document.addEventListener('input', function (e) {
    var el = e.target;
    if (!el.matches || !el.matches('input[data-minusculas]')) return;
    var minusculas = el.value.toLowerCase();
    if (el.value !== minusculas) el.value = minusculas;
  });

  // "Ver" / "Esconder": a matriz entra logo abaixo do título e sai
  document.addEventListener('click', function (e) {
    var botao = e.target.closest ? e.target.closest('[data-ver-permissoes]') : null;
    if (!botao) return;
    var cartao = botao.closest('section');
    var aberta = botao.getAttribute('aria-expanded') === 'true';
    if (aberta) {
      var tabela = cartao.querySelector(':scope > .tabela-caixa');
      if (tabela) tabela.parentNode.removeChild(tabela);
    } else {
      var modelo = cartao.querySelector('template[data-permissoes]');
      cartao.insertBefore(modelo.content.cloneNode(true), modelo);
    }
    botao.setAttribute('aria-expanded', aberta ? 'false' : 'true');
    botao.textContent = aberta ? 'Ver' : 'Esconder';
  });

  function esconder(p) {
    p.hidden = true;
    p.removeAttribute('class');
    p.removeAttribute('role');
    p.textContent = '';
  }

  // setErro(null); setAviso(null): ao desativar ou reativar, os avisos do alto somem antes da resposta
  document.addEventListener('htmx:beforeRequest', function (e) {
    var elt = e.detail.elt;
    if (!elt || !elt.hasAttribute || !elt.hasAttribute('data-limpa-avisos')) return;
    var parte = elt.closest('.us');
    if (!parte) return;
    var avisos = parte.querySelectorAll('#us-aviso, #us-erro');
    for (var i = 0; i < avisos.length; i++) esconder(avisos[i]);
  });

  // depois de uma resposta, os avisos de cada campo são os novos (setErros): o do acesso guardado fora da janela some
  document.addEventListener('htmx:afterRequest', function (e) {
    var form = e.detail.elt;
    if (!form || !form.matches || !form.matches('form[data-usuario]')) return;
    var painel = painelDe(form);
    if (!painel || form.contains(painel)) return;
    var aviso = painel.querySelector('#us-erro-permissoes');
    if (aviso) esconder(aviso);
  });
})();
