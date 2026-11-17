package global.interfase.catalogo;

import javax.sql.DataSource;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;

/** API de solo lectura para la web comercial, más la entrada que usa el sincronizador del local. */
@SpringBootApplication
public class CatalogoApplication {

    public static void main(String[] args) {
        SpringApplication.run(CatalogoApplication.class, args);
    }

    @Bean
    CatalogoDao catalogoDao(DataSource ds) {
        return new CatalogoDao(ds);
    }
}
