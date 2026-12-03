package br.com.detetivesql.jogador;

import java.util.List;
import java.util.Optional;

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
 *
 * <p>Quem recebe um {@code Optional<Jogador>} (como o ranking, que é público)
 * atende todo mundo: sem token, ou com um token que não vale, o jogador vem
 * vazio.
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
        return parametro.getParameterType() == Jogador.class
                || parametro.getParameterType() == Optional.class
                        && parametro.nestedIfOptional().getNestedParameterType() == Jogador.class;
    }

    @Override
    public Object resolveArgument(MethodParameter parametro, ModelAndViewContainer modelo, NativeWebRequest pedido,
            WebDataBinderFactory binder) {
        Optional<String> token = token(pedido);
        if (parametro.getParameterType() == Optional.class) {
            return token.flatMap(jogadores::doToken);
        }
        if (token.isEmpty()) {
            throw new PedidoRecusadoException(
                    "Mande o token do jogador no cabeçalho Authorization: Bearer <token>.", HttpStatus.UNAUTHORIZED);
        }
        return jogadores.doToken(token.get())
                .orElseThrow(() -> new PedidoRecusadoException(
                        "Token inválido. Cadastre o jogador em POST /jogadores.", HttpStatus.UNAUTHORIZED));
    }

    private static Optional<String> token(NativeWebRequest pedido) {
        String cabecalho = pedido.getHeader(HttpHeaders.AUTHORIZATION);
        if (cabecalho == null || !cabecalho.startsWith(PREFIXO)) {
            return Optional.empty();
        }
        return Optional.of(cabecalho.substring(PREFIXO.length()).strip());
    }
}
