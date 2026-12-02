package br.com.detetivesql.caso;

import java.util.List;

/**
 * Um caso da campanha. esquema é onde ficam as tabelas dele no banco do caso, e
 * tabelas lista os nomes delas. A história é a ficha que abre o caso. O
 * epílogo conta a solução: só vai para quem resolveu.
 */
public record Caso(int numero, String titulo, String lugar, String esquema, List<String> tabelas, String historia,
        String epilogo) {
}
