package br.com.detetivesql.jogador;

import java.util.List;

import br.com.detetivesql.api.PedidoRecusadoException;

import org.springframework.context.annotation.Configuration;
import org.springframework.core.MethodParameter;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Todo endpoint que recebe um {@link Jogador} só atende quem mandar um token
 * válido no cabeçalho {@code Authorization: Bearer <token>}. Sem isso, o
 * pedido é recusado com 401.
 */
@Configuration(proxyBeanMethods = false)
class JogadorDoToken implements HandlerMethodArgumentResolver, WebMvcConfigurer {

    private static final String PREFIXO = "Bearer ";

    private final Jogadores jogadores;

    JogadorDoToken(Jogadores jogadores) {
        this.jogadores = jogadores;
    }

    @Override
    public void addArgumentResolvers(List<HandlerMethodArgumentResolver> resolvers) {
        resolvers.add(this);
    }

    @Override
    public boolean supportsParameter(MethodParameter parametro) {
        return parametro.getParameterType() == Jogador.class;
    }

    @Override
    public Jogador resolveArgument(MethodParameter parametro, ModelAndViewContainer modelo, NativeWebRequest pedido,
            WebDataBinderFactory binder) {
        String cabecalho = pedido.getHeader(HttpHeaders.AUTHORIZATION);
        if (cabecalho == null || !cabecalho.startsWith(PREFIXO)) {
            throw new PedidoRecusadoException(
                    "Mande o token do jogador no cabeçalho Authorization: Bearer <token>.", HttpStatus.UNAUTHORIZED);
        }
        return jogadores.doToken(cabecalho.substring(PREFIXO.length()).strip())
                .orElseThrow(() -> new PedidoRecusadoException(
                        "Token inválido. Cadastre o jogador em POST /jogadores.", HttpStatus.UNAUTHORIZED));
    }
}
