package com.saasluanmori.web;

import com.saasluanmori.service.NegadoPeloBanco;
import jakarta.persistence.PersistenceException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.transaction.TransactionSystemException;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;

/**
 * A rede de segurança de toda tela: se a segunda barreira, no banco (a trava de usuários, o RLS ou um GRANT), negar uma
 * gravação que a aplicação deixou passar, a pessoa recebe a mensagem do servidor antigo, "Você não tem permissão para
 * fazer isso." ({@code legacy/api/src/http/filtro-erros.ts:47-51,83-86}; {@code docs/migracao/03-REGRAS-DE-NEGOCIO.md}
 * §3.4), e o caso fica no log como aviso ({@code banco_negou}). Num pedido do HTMX nada é trocado e a mensagem vai no
 * cabeçalho {@code X-Recusa}, que o {@code static/js/htmx-config.js} mostra onde o pedido saiu, como a tela antiga mostrava
 * a mensagem do erro; numa página inteira, a página de erro do 403. Os outros erros continuam como estavam (500).
 */
@ControllerAdvice
public class NegacaoDoBanco {

    private static final Logger LOG = LoggerFactory.getLogger(NegacaoDoBanco.class);

    /** O cabeçalho com a mensagem, codificada para caber num cabeçalho. */
    static final String CABECALHO = "X-Recusa";

    @ExceptionHandler({DataAccessException.class, TransactionSystemException.class, PersistenceException.class})
    public void negou(RuntimeException erro, HttpServletRequest req, HttpServletResponse res) throws IOException {
        if (!NegadoPeloBanco.negou(erro)) {
            // não é a negação do banco: o tratamento de sempre (a página de erro do 500)
            throw erro;
        }
        LOG.warn("banco_negou metodo={} rota={} erro={}", req.getMethod(), req.getRequestURI(), erro.getClass().getSimpleName());
        if ("true".equals(req.getHeader("HX-Request"))) {
            res.setStatus(HttpServletResponse.SC_FORBIDDEN);
            res.setHeader("HX-Reswap", "none");
            res.setHeader(CABECALHO, URLEncoder.encode(NegadoPeloBanco.MENSAGEM, StandardCharsets.UTF_8).replace("+", "%20"));
            return;
        }
        res.sendError(HttpServletResponse.SC_FORBIDDEN);
    }
}
