package global.interfase.catalogo;

import global.interfase.catalogo.Modelos.EstadoSync;
import global.interfase.catalogo.Modelos.ProductoSync;
import global.interfase.catalogo.Modelos.ResultadoSync;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Entrada del sincronizador que corre en el local. Protegida con la clave SYNC_API_KEY (ver SyncKeyInterceptor).
 * Orden de uso: estado, imágenes nuevas, productos nuevos o cambiados, cerrar (oculta los que ya no están).
 */
@RestController
@RequestMapping("/api/sync")
class SyncController {

    private static final int LOTE_MAX = 500;
    private static final int IMAGEN_MAX = 2 * 1024 * 1024;

    private final CatalogoDao dao;

    SyncController(CatalogoDao dao) {
        this.dao = dao;
    }

    @GetMapping("/estado")
    EstadoSync estado() {
        return dao.estado();
    }

    @PutMapping("/imagenes/{hash}/{tam}")
    ResponseEntity<Map<String, Object>> imagen(@PathVariable("hash") String hash, @PathVariable("tam") String tam,
                                               @RequestBody byte[] datos) {
        if (!hash.matches("[0-9a-f]{64}") || !(tam.equals("grande") || tam.equals("mini"))) {
            return ResponseEntity.badRequest().body(Map.of("error", "hash o tamaño inválido"));
        }
        if (datos.length == 0 || datos.length > IMAGEN_MAX) {
            return ResponseEntity.badRequest().body(Map.of("error", "la imagen está vacía o pesa más de 2 MB"));
        }
        dao.guardarImagen(hash, tam, datos);
        return ResponseEntity.ok(Map.of("guardada", true));
    }

    @PostMapping("/productos")
    ResponseEntity<Map<String, Object>> productos(@RequestBody List<ProductoSync> lote) {
        if (lote.size() > LOTE_MAX) {
            return ResponseEntity.badRequest().body(Map.of("error", "el lote tiene más de " + LOTE_MAX + " productos"));
        }
        return ResponseEntity.ok(Map.of("guardados", dao.guardarProductos(lote)));
    }

    @PostMapping("/cerrar")
    ResponseEntity<?> cerrar(@RequestBody List<String> vigentes) {
        if (vigentes.isEmpty()) {
            // evita que una lectura vacía del local oculte todo el catálogo
            return ResponseEntity.badRequest().body(Map.of("error", "la lista de productos vigentes está vacía"));
        }
        ResultadoSync r = dao.cerrar(new HashSet<>(vigentes));
        return ResponseEntity.ok(r);
    }
}
