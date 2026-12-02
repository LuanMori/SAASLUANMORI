// backend/ferramentas/roteiro-exemplo-usuarios.js — exemplo de roteiro para comparar-com-a-demo.js: a aba Usuários
// aberta e a janela "Novo usuário". Copie este arquivo para o módulo novo e troque a aba, a base e os estados.
// Os dois sistemas precisam começar com os mesmos dados (na aba Usuários: Ana, Caio, Bruno e Carla, como a demonstração).
const TOPO = ['.us > header', '.us > header h1', '.us > header p', '.us > header .botao'];
const EQUIPE = 'section[aria-labelledby=us-lista-titulo]';
const JANELA = ['.modal-caixa', '.modal-titulo', '.modal-sub', '.campo label', '.campo input', '.us-papel-cartao', '.modal-acoes .botao'];

module.exports = {
  aba: 'Usuários',
  base: '.us',
  // a senha provisória é sorteada: as 10 letras do sorteio viram <senha>
  mascarar: (t) => t.replace(/\b[a-hjkmnp-z2-9]{10}\b/g, '<senha>'),
  estados: [
    { nome: 'aba', foco: false, seletores: [...TOPO, EQUIPE, EQUIPE + ' thead th', EQUIPE + ' tbody td'] },
    {
      nome: 'novo usuario',
      base: '.modal-caixa',
      seletores: JANELA,
      antes: async (p) => {
        await p.click('.us > header .botao');
        await p.waitForSelector('.modal-caixa');
      },
    },
  ],
};
