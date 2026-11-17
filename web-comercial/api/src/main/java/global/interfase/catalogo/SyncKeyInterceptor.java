package global.interfase.catalogo;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/** Deja pasar a /api/sync/** solo a quien manda la clave correcta en el encabezado X-Sync-Key. */
@Configuration
class SyncKeyInterceptor implements WebMvcConfigurer, HandlerInterceptor {

    private final String clave;

    SyncKeyInterceptor(@Value("${catalogo.sync-key:}") String clave) {
        this.clave = clave == null ? "" : clave.trim();
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(this).addPathPatterns("/api/sync/**");
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        if (clave.length() < 20) {
            // sin clave configurada (o demasiado corta) la entrada de sincronización queda cerrada
            response.sendError(HttpServletResponse.SC_SERVICE_UNAVAILABLE, "Sincronización no configurada");
            return false;
        }
        String recibida = request.getHeader("X-Sync-Key");
        boolean ok = recibida != null && MessageDigest.isEqual(recibida.getBytes(StandardCharsets.UTF_8),
                clave.getBytes(StandardCharsets.UTF_8));
        if (!ok) {
            response.sendError(HttpServletResponse.SC_UNAUTHORIZED, "Clave inválida");
            return false;
        }
        return true;
    }
}
