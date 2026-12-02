// As 28 declarações que só existem em docs/migracao/referencia/sistema-padrao-loja-sem-lua.html, reimpressas pelo astring 1.9.0
// (o código original está minificado no HTML; busque pelo nome). Explicação de cada uma em ../09-REFERENCIA-NOVA.md.
// Estas funções usam nomes minificados que já existiam na demonstração congelada (ex.: U formata quantidade, H formata dinheiro).


// ===== FichaDoProduto =====
function FichaDoProduto({produto, estoque, aoFechar}) {
  const [ampliada, setAmpliada] = l.useState(false);
  const miniatura = l.useRef(null);
  const fecharFoto = l.useRef(null);
  const estavaAmpliada = l.useRef(false);
  const exibirFoto = ampliada && Boolean(produto.foto);
  l.useLayoutEffect(() => {
    if (exibirFoto) fecharFoto.current?.focus(); else if (estavaAmpliada.current) miniatura.current?.focus();
    estavaAmpliada.current = exibirFoto;
  }, [exibirFoto]);
  const unidade = Ve(produto.unidade);
  const campos = [["Código interno", produto.codigoInterno], ["Código de barras", produto.codigoBarras], ["Marca", produto.marca], ["Preço", H(produto.precoCentavos) + (unidade === "kg" ? " /kg" : "")], ["Saldo físico", U(estoque.saldo, unidade)], ["Disponível para venda", U(estoque.saldoVendavel ?? Math.max(0, estoque.saldo), unidade)]];
  return q.jsx(vl, {
    titulo: exibirFoto ? "Foto de " + produto.nome : produto.nome,
    aoFechar: exibirFoto ? () => setAmpliada(false) : aoFechar,
    larga: true,
    children: exibirFoto ? q.jsxs("div", {
      className: "ficha-foto-ampliada",
      children: [q.jsx("button", {
        type: "button",
        className: "botao",
        ref: fecharFoto,
        onClick: () => setAmpliada(false),
        children: "Fechar foto"
      }), q.jsx("img", {
        src: produto.foto,
        alt: "Foto de " + produto.nome
      })]
    }) : q.jsxs("div", {
      className: "modal-form ficha-produto",
      children: [produto.foto && q.jsx("button", {
        type: "button",
        ref: miniatura,
        className: "ficha-ampliar-foto",
        "aria-label": "Ampliar foto de " + produto.nome,
        title: "Ampliar foto",
        onClick: () => setAmpliada(true),
        children: q.jsx("img", {
          className: "foto-produto",
          src: produto.foto,
          alt: "Foto de " + produto.nome
        })
      }), q.jsx("dl", {
        className: "ficha-produto-dados",
        children: campos.filter(([, valor]) => valor != null && valor !== "").map(([rotulo, valor]) => q.jsxs("div", {
          children: [q.jsx("dt", {
            children: rotulo
          }), q.jsx("dd", {
            children: valor
          })]
        }, rotulo))
      }), produto.observacao && q.jsxs("div", {
        className: "ficha-produto-nota",
        children: [q.jsx("strong", {
          children: "Observação"
        }), q.jsx("p", {
          children: produto.observacao
        })]
      }), q.jsx("div", {
        className: "modal-acoes",
        children: q.jsx("button", {
          type: "button",
          className: "botao",
          onClick: aoFechar,
          children: "Fechar"
        })
      })]
    })
  });
}

// ===== TelaSuporteDemo =====
function TelaSuporteDemo({api, operador, fuso, agora, aoMudar}) {
  return q.jsxs("div", {
    className: "rel db",
    children: [q.jsx("header", {
      className: "vg-topo",
      children: q.jsx("h1", {
        children: "Suporte"
      })
    }), q.jsxs("section", {
      className: "card db-card",
      children: [q.jsx("p", {
        children: d.suporte.texto
      }), q.jsx("a", {
        href: "mailto:" + d.suporte.email,
        children: d.suporte.email
      })]
    }), L(operador, "suporte.ferramentas") && q.jsx(tf, {
      api,
      fuso,
      agora,
      aoMudar
    })]
  });
}

// ===== abrirBancoDemo =====
function abrirBancoDemo() {
  if (!bancoDemo) bancoDemo = new Promise((resolve, reject) => {
    const id = location.protocol === "file:" ? location.pathname.replace(/[^/]*$/, "") : "";
    const abertura = indexedDB.open("sistema-padrao-demo-v2" + id, 1);
    abertura.onupgradeneeded = () => {
      const tabela = abertura.result.createObjectStore("registros", {
        keyPath: "chave"
      });
      const legado = x_();
      for (const chave of [...Object.values(R_), ...Object.values($), ...Object.values(Sv)]) {
        const valor = legado?.getItem(chave);
        if (valor != null) tabela.put({
          chave,
          valor
        });
      }
    };
    abertura.onsuccess = () => {
      const db = abertura.result;
      db.onversionchange = () => {
        db.close();
        bancoDemo = null;
      };
      resolve(db);
    };
    abertura.onerror = () => reject(abertura.error);
  }).catch(erro => {
    bancoDemo = null;
    throw erroDeGravacao(erro);
  });
  return bancoDemo;
}

// ===== abrirCopiaProtegida =====
async function abrirCopiaProtegida(envelope, senha) {
  try {
    if (typeof envelope.sal !== "string" || envelope.sal.length !== 24 || typeof envelope.iv !== "string" || envelope.iv.length !== 16 || typeof envelope.conteudo !== "string" || envelope.conteudo.length > limiteEnvelopeBytes) throw Error();
    const sal = G_(envelope.sal), iv = G_(envelope.iv);
    if (sal.length !== 16 || iv.length !== 12) throw Error();
    const chave = await derivarChaveCopia(senha, sal);
    const dados = await crypto.subtle.decrypt({
      name: "AES-GCM",
      iv
    }, chave, G_(envelope.conteudo));
    return new TextDecoder().decode(dados);
  } catch {
    throw Error("Confira a senha da cópia e a integridade do arquivo.");
  }
}

// ===== apurarLotes =====
function apurarLotes(compras, movimentos, hoje) {
  const validades = new Map(compras.flatMap(compra => compra.itens.map((item, linha) => [compra.id + ":" + linha, item.validade])));
  const porProduto = new Map();
  const saldoPorLote = new Map();
  const saidasPorVenda = new Map();
  for (const movimento of [...movimentos].sort((a, b) => a.criadoEm.localeCompare(b.criadoEm))) {
    const {produtoId, quantidade, tipo, vendaId, compraId, compraLinha} = movimento;
    const chave = compraId == null ? null : compraId + ":" + compraLinha;
    const venda = vendaId == null ? null : vendaId + ":" + produtoId;
    if (!porProduto.has(produtoId)) porProduto.set(produtoId, {
      lotes: [],
      deficit: 0
    });
    const estoque = porProduto.get(produtoId);
    if (quantidade > 0) {
      let restante = quantidade;
      if (venda && (tipo === "cancelamento" || tipo === "devolucao")) {
        for (const saida of saidasPorVenda.get(venda) ?? []) {
          const devolvida = Math.min(restante, saida.quantidade);
          saida.lote.saldo += devolvida;
          saida.quantidade -= devolvida;
          restante -= devolvida;
          if (!restante) break;
        }
      }
      if (restante > 0) {
        const lote = {
          saldo: restante,
          validade: validades.get(chave)
        };
        estoque.lotes.push(lote);
        if (chave) saldoPorLote.set(chave, lote);
      }
      for (const lote of estoque.lotes) {
        if (!estoque.deficit) break;
        const compensado = Math.min(lote.saldo, estoque.deficit);
        lote.saldo -= compensado;
        estoque.deficit -= compensado;
      }
    } else if (quantidade < 0) {
      let restante = -quantidade;
      const alvo = saldoPorLote.get(chave);
      const lotes = alvo ? [alvo, ...estoque.lotes.filter(lote => lote !== alvo)] : estoque.lotes;
      const saidas = [];
      for (const lote of lotes) {
        if (!restante) break;
        if (tipo === "venda" && movimento.diaPEPS && lote.validade && lote.validade < movimento.diaPEPS) continue;
        const retirada = Math.min(lote.saldo, restante);
        lote.saldo -= retirada;
        restante -= retirada;
        if (retirada && tipo === "venda") saidas.push({
          lote,
          quantidade: retirada
        });
      }
      if (venda && saidas.length) saidasPorVenda.set(venda, [...saidasPorVenda.get(venda) ?? [], ...saidas]);
      estoque.deficit += restante;
    }
  }
  const vendavel = new Map();
  for (const [produtoId, estoque] of porProduto) {
    const valido = estoque.lotes.reduce((saldo, lote) => saldo + (!lote.validade || lote.validade >= hoje ? lote.saldo : 0), 0);
    vendavel.set(produtoId, Math.max(0, valido - estoque.deficit));
  }
  return {
    vendavel,
    saldoPorLote
  };
}

// ===== bancoDemo =====
var bancoDemo;

// ===== bytesParaBase64 =====
function bytesParaBase64(bytes) {
  const partes = [];
  for (let pos = 0; pos < bytes.length; pos += 24576) {
    partes.push(btoa(String.fromCharCode(...bytes.subarray(pos, pos + 24576))));
  }
  return partes.join("");
}

// ===== cacheDemo =====
var cacheDemo;

// ===== campoSenhaCopia =====
function campoSenhaCopia(rotulo, valor, alterar, desabilitado, nova = false) {
  return q.jsxs("label", {
    className: "campo",
    children: [rotulo, q.jsx("input", {
      type: "password",
      value: valor,
      autoComplete: nova ? "new-password" : "off",
      disabled: desabilitado,
      onChange: evento => alterar(evento.target.value)
    })]
  });
}

// ===== clienteParaTela =====
function clienteParaTela(cliente) {
  const {cpf, ...dados} = cliente;
  return {
    ...dados,
    cpfMascarado: ia(cpf),
    completo: Qi(cliente)
  };
}

// ===== derivarChaveCopia =====
async function derivarChaveCopia(senha, sal) {
  const base = await crypto.subtle.importKey("raw", new TextEncoder().encode(senha), "PBKDF2", false, ["deriveKey"]);
  return crypto.subtle.deriveKey({
    name: "PBKDF2",
    hash: "SHA-256",
    salt: sal,
    iterations: 600000
  }, base, {
    name: "AES-GCM",
    length: 256
  }, false, ["encrypt", "decrypt"]);
}

// ===== envelopeDaCopia =====
function envelopeDaCopia(texto) {
  let valor;
  try {
    valor = JSON.parse(texto.replace(/^\uFEFF/, ""));
  } catch {
    throw Error(Es.naoE);
  }
  return valor?.formato === formatoCifrado ? valor : null;
}

// ===== erroDeGravacao =====
function erroDeGravacao(erro) {
  const mensagem = v_(erro) ? c_ : l_;
  y_({
    tipo: "falhou",
    desde: new Date().toISOString(),
    mensagem
  });
  return new K(507, mensagem, [], "gravacao_recusada");
}

// ===== escritasDemo =====
var escritasDemo = null;

// ===== filaDemo =====
var filaDemo = Promise.resolve();

// ===== formatoCifrado =====
var formatoCifrado = "sistema-padrao/copia-protegida-v1";

// ===== ilustracaoDaLojaANoite =====
function ilustracaoDaLojaANoite() {
  const cores = {
    "#ffffff": "#748a9b",
    "#e6ede9": "#435969",
    "#f4f8f6": "#95a8b2",
    "#e3eae6": "#536c78",
    "#3cb97c": "#30755f",
    "#0a6b47": "#193f40",
    "#1f8f5c": "#28574f",
    "#2fa86c": "#33836f",
    "#3dbb7b": "#438776",
    "#6fd3a0": "#64a192",
    "#4cc58a": "#529482",
    "#f3d6a6": "#b49a77",
    "#e6bb7f": "#93795f",
    "#d2a265": "#695c52",
    "#c8955a": "#806b53",
    "#d3f0e1": "url(#vidro-quente)",
    "#b5e3cb": "#cf985b",
    "#0b7f55": "#081620"
  };
  const fachada = eh().replace(/(fill|stroke)="(#[a-fA-F0-9]{6})"/g, (original, atributo, cor) => cores[cor] ? atributo + '="' + cores[cor] + '"' : original);
  const luzes = `<defs>
    <linearGradient id="vidro-quente" x2="0" y2="1">
      <stop stop-color="#fff1b8"/><stop offset=".45" stop-color="#ffdb89"/><stop offset="1" stop-color="#eda65f"/>
    </linearGradient>
    <linearGradient id="luz-na-calcada" gradientUnits="userSpaceOnUse" x1="17" y1="110" x2="-43" y2="152">
      <stop stop-color="#ffd796" stop-opacity=".62"/><stop offset="1" stop-color="#e9a963" stop-opacity="0"/>
    </linearGradient>
    <radialGradient id="halo"><stop stop-color="#ffe6a1" stop-opacity=".32"/><stop offset="1" stop-color="#ffda87" stop-opacity="0"/></radialGradient>
    <filter id="luz-difusa" x="-35%" y="-50%" width="170%" height="200%"><feGaussianBlur stdDeviation="3"/></filter>
  </defs>`;
  const ceu = `<g fill="#c4d6e6">
    <circle cx="-141" cy="-43" r="1.4"/><circle cx="-106" cy="-87" r="1.7"/>
    <circle cx="-42" cy="-101" r="1"/><circle cx="76" cy="-105" r="1.5"/>
    <circle cx="142" cy="-56" r="1.1"/><circle cx="224" cy="-21" r="1.5"/>
    
  </g>`;
  const calcada = Bm([[101, 100, 0], [139, 100, 0], [158, 175, 0], [82, 175, 0]], "url(#luz-na-calcada)");
  const arandelas = [5, 145].map(x => Um(x, 100, 108, '<ellipse cx="0" cy="47" rx="12" ry="16" fill="url(#halo)"/><rect x="-2" y="43" width="4" height="7" rx="1.3" fill="#fff2c4"/>')).join("");
  const marcaIluminada = Um(50, 70, 170, '<g transform="translate(7 5)">' + Ym.replaceAll(Gm.medio, "#fff0b8") + '</g>');
  return fachada.replace(/(<svg[^>]*>)/, (_, inicio) => inicio + luzes + ceu).replace(/(<\/ellipse>|<ellipse[^>]+\/>)(?=<polygon)/, sombra => sombra + calcada).replace("</svg>", '<g filter="url(#luz-difusa)" opacity=".65">' + marcaIluminada + '</g>' + marcaIluminada + arandelas + '</svg>');
}

// ===== imagemDaLojaANoite =====
var imagemDaLojaANoite = "data:image/svg+xml," + encodeURIComponent(ilustracaoDaLojaANoite());

// ===== instrucao#2:ExpressionStatement =====
(document.title = `${d.nome} — demonstração`, S(), navigator.storage?.persist?.().catch(() => !1), (0, u.createRoot)(document.getElementById(`raiz`)).render((0, q.jsx)(l.StrictMode, {
  children: (0, q.jsx)(uy, {})
})));

// ===== lerBancoDemo =====
async function lerBancoDemo() {
  if (!p_ || escritasDemo) return;
  const db = await abrirBancoDemo();
  await new Promise((resolve, reject) => {
    const tx = db.transaction("registros", "readonly");
    const busca = tx.objectStore("registros").getAll();
    busca.onsuccess = () => {
      if (!escritasDemo) cacheDemo = mapaDeRegistros(busca.result);
    };
    tx.oncomplete = resolve;
    tx.onabort = () => reject(erroDeGravacao(tx.error));
  });
}

// ===== lerDetalhesDoProduto =====
function lerDetalhesDoProduto(dados, erros) {
  const detalhes = {};
  if (dados.observacao !== undefined) {
    const texto = dados.observacao;
    if (texto != null && typeof texto !== "string") {
      erros.push({
        campo: "observacao",
        mensagem: "Informe a observação em texto."
      });
    } else {
      const nota = (texto ?? "").normalize("NFC").trim().replace(/\s+/g, " ");
      if (nota.length > Mi.observacaoMax || B.test(nota)) {
        erros.push({
          campo: "observacao",
          mensagem: "Informe uma observação de até 300 caracteres, sem caracteres de controle."
        });
      } else detalhes.observacao = nota || null;
    }
  }
  if (dados.foto !== undefined) {
    const foto = Ys(dados.foto);
    if (foto.ok) detalhes.foto = foto.valor; else erros.push(...foto.erros);
  }
  return detalhes;
}

// ===== limiteCopiaBytes =====
var limiteCopiaBytes = 50 * 1024 * 1024;

// ===== limiteEnvelopeBytes =====
var limiteEnvelopeBytes = 4 * Math.ceil((limiteCopiaBytes + 16) / 3) + 1024;

// ===== mapaDeRegistros =====
function mapaDeRegistros(registros) {
  return new Map(registros.map(({chave, valor}) => [chave, valor]));
}

// ===== mensagemEstoque =====
function mensagemEstoque(nome, disponivel, unidade, fisico) {
  const bloqueado = fisico > disponivel ? " Há unidades de lote vencido bloqueadas." : "";
  return `Estoque insuficiente para ${nome}. Disponível para venda: ${U(Math.max(0, disponivel), unidade)}.${bloqueado}`;
}

// ===== protegerCopia =====
async function protegerCopia(copia, senha) {
  if (senha.length < 12) throw Error("Escolha uma senha de pelo menos 12 caracteres para a cópia.");
  const texto = new TextEncoder().encode(JSON.stringify(copia));
  if (texto.length > limiteCopiaBytes) throw Error(Es.grande);
  const sal = crypto.getRandomValues(new Uint8Array(16)), iv = crypto.getRandomValues(new Uint8Array(12));
  const chave = await derivarChaveCopia(senha, sal);
  const cifra = await crypto.subtle.encrypt({
    name: "AES-GCM",
    iv
  }, chave, texto);
  return ip({
    formato: formatoCifrado,
    sal: bytesParaBase64(sal),
    iv: bytesParaBase64(iv),
    conteudo: bytesParaBase64(new Uint8Array(cifra))
  });
}

// ===== sinalDemo =====
var sinalDemo = "saas-demo:alteracao-v2";

// ===== transacaoDemo =====
async function transacaoDemo(operacao) {
  if (!p_) return operacao();
  const db = await abrirBancoDemo();
  return new Promise((resolve, reject) => {
    const tx = db.transaction("registros", "readwrite");
    const tabela = tx.objectStore("registros");
    const busca = tabela.getAll();
    const alteracoes = new Map();
    let resultado, falha, aguardando = false;
    function concluir(valor, erro) {
      aguardando = false;
      resultado = valor;
      falha = erro;
    }
    function enfileirarGravacao() {
      if (aguardando) {
        const espera = tabela.count("__espera__");
        espera.onsuccess = enfileirarGravacao;
        return;
      }
      for (const [chave, valor] of alteracoes) tabela.put({
        chave,
        valor
      });
    }
    busca.onsuccess = () => {
      cacheDemo = mapaDeRegistros(busca.result);
      escritasDemo = alteracoes;
      try {
        const retorno = operacao();
        if (retorno && typeof retorno.then === "function") {
          aguardando = true;
          retorno.then(valor => concluir(valor), erro => concluir(undefined, erro));
        } else concluir(retorno);
      } catch (erro) {
        concluir(undefined, erro);
      }
      enfileirarGravacao();
    };
    tx.onabort = () => {
      escritasDemo = null;
      reject(erroDeGravacao(tx.error));
    };
    tx.oncomplete = () => {
      for (const [chave, valor] of alteracoes) cacheDemo.set(chave, valor);
      escritasDemo = null;
      if (alteracoes.size) {
        if (g_.tipo !== "ok") y_({
          tipo: "ok"
        });
        try {
          p_.setItem(sinalDemo, H_());
        } catch {}
      }
      if (falha) reject(falha); else resolve(resultado);
    };
  });
}
