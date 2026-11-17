package global.interfase.catalogo;

import java.util.concurrent.TimeUnit;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Fotos de los productos. El nombre es el hash de la foto, así que nunca cambia y se puede guardar en caché por años. */
@RestController
@RequestMapping("/api/imagenes")
class ImagenController {

    private final CatalogoDao dao;

    ImagenController(CatalogoDao dao) {
        this.dao = dao;
    }

    @GetMapping("/{hash}/{tam}")
    ResponseEntity<byte[]> imagen(@PathVariable("hash") String hash, @PathVariable("tam") String tam) {
        if (!hash.matches("[0-9a-f]{64}") || !(tam.equals("grande") || tam.equals("mini"))) {
            return ResponseEntity.notFound().build();
        }
        return dao.imagen(hash, tam)
                .map(b -> ResponseEntity.ok()
                        .contentType(MediaType.IMAGE_JPEG)
                        .eTag("\"" + hash + "-" + tam + "\"")
                        .cacheControl(CacheControl.maxAge(365, TimeUnit.DAYS).cachePublic().immutable())
                        .body(b))
                .orElseGet(() -> ResponseEntity.notFound().build());
    }
}
