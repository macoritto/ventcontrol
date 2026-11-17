package global.interfase.catalogo;

import java.util.List;

/** Datos que viajan entre la base, la API y la web. */
public final class Modelos {

    private Modelos() {
    }

    /** Lo que muestra una tarjeta del catálogo. */
    public record ProductoResumen(String codigo, String nombre, long precio, boolean disponible,
                                  String marca, String tipo, String imagen) {
    }

    /** Ficha completa de un producto. */
    public record ProductoDetalle(String codigo, String nombre, String descripcion, long precio, boolean disponible,
                                  String unidad, String codigoBarras, String marca, String tipo, String imagen) {
    }

    public record Pagina(List<ProductoResumen> items, long total, int pagina, int tam, int paginas) {
    }

    public record Faceta(String nombre, long cantidad) {
    }

    public record Filtros(List<Faceta> tipos, List<Faceta> marcas) {
    }

    /** Producto tal como lo manda el sincronizador del local. */
    public record ProductoSync(String codigo, String nombre, String descripcion, long precio, boolean disponible,
                               String unidad, String codigoBarras, String marca, String tipo, String imagenHash,
                               String huella) {
    }

    /** Qué tiene ya la nube: huella de cada producto e imágenes (hash/tam). */
    public record EstadoSync(java.util.Map<String, String> huellas, List<String> imagenes) {
    }

    public record ResultadoSync(int ocultados, int imagenesBorradas) {
    }

    public record ItemMapa(String codigo, String actualizado) {
    }
}
