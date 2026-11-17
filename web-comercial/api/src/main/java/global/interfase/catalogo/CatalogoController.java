package global.interfase.catalogo;

import global.interfase.catalogo.Modelos.Filtros;
import global.interfase.catalogo.Modelos.ItemMapa;
import global.interfase.catalogo.Modelos.Pagina;
import global.interfase.catalogo.Modelos.ProductoDetalle;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Consultas públicas del catálogo. */
@RestController
@RequestMapping("/api")
class CatalogoController {

    private final CatalogoDao dao;

    CatalogoController(CatalogoDao dao) {
        this.dao = dao;
    }

    @GetMapping("/productos")
    Pagina productos(@RequestParam(name = "q", required = false) String q,
                     @RequestParam(name = "tipo", required = false) String tipo,
                     @RequestParam(name = "marca", required = false) String marca,
                     @RequestParam(name = "disponibles", defaultValue = "false") boolean disponibles,
                     @RequestParam(name = "orden", required = false) String orden,
                     @RequestParam(name = "pagina", defaultValue = "1") int pagina,
                     @RequestParam(name = "tam", defaultValue = "24") int tam) {
        return dao.buscar(q, tipo, marca, disponibles, orden, pagina, tam);
    }

    @GetMapping("/productos/{codigo}")
    ResponseEntity<ProductoDetalle> producto(@PathVariable("codigo") String codigo) {
        return dao.producto(codigo)
                .map(p -> ResponseEntity.ok().cacheControl(CacheControl.noCache()).body(p))
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @GetMapping("/filtros")
    Filtros filtros() {
        return dao.filtros();
    }

    @GetMapping("/mapa")
    List<ItemMapa> mapa() {
        return dao.mapa();
    }

    /** Para que el servidor o el monitoreo sepan que la API y la base responden y cuándo se actualizó el catálogo. */
    @GetMapping("/salud")
    Map<String, Object> salud() {
        Map<String, Object> r = new LinkedHashMap<>();
        r.put("estado", "ok");
        r.put("ultimaSincronizacion", dao.ultimaSync());
        return r;
    }
}
