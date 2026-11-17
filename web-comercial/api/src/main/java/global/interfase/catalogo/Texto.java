package global.interfase.catalogo;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Normalización de texto para buscar sin importar mayúsculas ni tildes. */
final class Texto {

    private Texto() {
    }

    /** Minúsculas, sin tildes, solo letras y números separados por un espacio. */
    static String normalizar(String s) {
        if (s == null) {
            return "";
        }
        String n = Normalizer.normalize(s, Normalizer.Form.NFD).replaceAll("\\p{M}+", "");
        n = n.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9ñ]+", " ").trim();
        return n;
    }

    /** Palabras de una búsqueda (a lo sumo 8). */
    static List<String> palabras(String q) {
        List<String> r = new ArrayList<>();
        String n = normalizar(q);
        if (n.isEmpty()) {
            return r;
        }
        for (String p : n.split(" ")) {
            if (!p.isEmpty() && r.size() < 8) {
                r.add(p);
            }
        }
        return r;
    }

    /** Escapa % y _ para usarlo dentro de un LIKE ... ESCAPE '\'. */
    static String paraLike(String s) {
        return s.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}
