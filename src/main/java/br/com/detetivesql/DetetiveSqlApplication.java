package br.com.detetivesql;

import br.com.detetivesql.config.BancoNaNuvem;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class DetetiveSqlApplication {

    public static void main(String[] args) {
        // Na publicação (docs/PUBLICAR.md), com DATABASE_URL definida, cria os usuários e os
        // bancos do jogo no Neon antes de subir e aponta as conexões para eles. No computador,
        // com o Docker, não faz nada.
        BancoNaNuvem.preparar(System.getenv()).forEach(System::setProperty);
        SpringApplication.run(DetetiveSqlApplication.class, args);
    }
}
