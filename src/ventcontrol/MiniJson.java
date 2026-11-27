package ventcontrol;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Lector de JSON mínimo (el programa no trae ninguna librería de JSON). Devuelve Map, List, String, Long, Double,
 * Boolean o null. Alcanza para las respuestas de la tienda online.
 */
final class MiniJson {

    private final String s;
    private int i;

    private MiniJson(String s) {
        this.s = s;
    }

    static Object leer(String texto) {
        MiniJson p = new MiniJson(texto == null ? "" : texto);
        p.espacios();
        Object r = p.valor();
        p.espacios();
        if (p.i != p.s.length()) {
            throw new IllegalArgumentException("JSON inválido: sobra texto en la posición " + p.i);
        }
        return r;
    }

    /** Escapa un texto para meterlo entre comillas en un JSON que se arma a mano. */
    static String comillas(String t) {
        StringBuilder sb = new StringBuilder("\"");
        String x = t == null ? "" : t;
        for (int k = 0; k < x.length(); k++) {
            char c = x.charAt(k);
            switch (c) {
                case '"':
                    sb.append("\\\"");
                    break;
                case '\\':
                    sb.append("\\\\");
                    break;
                case '\n':
                    sb.append("\\n");
                    break;
                case '\r':
                    sb.append("\\r");
                    break;
                case '\t':
                    sb.append("\\t");
                    break;
                default:
                    if (c < 0x20) {
                        sb.append(String.format("\\u%04x", (int) c));
                    } else {
                        sb.append(c);
                    }
            }
        }
        return sb.append('"').toString();
    }

    private void espacios() {
        while (i < s.length() && Character.isWhitespace(s.charAt(i))) {
            i++;
        }
    }

    private Object valor() {
        if (i >= s.length()) {
            throw new IllegalArgumentException("JSON inválido: terminó antes de tiempo");
        }
        char c = s.charAt(i);
        if (c == '{') {
            return objeto();
        }
        if (c == '[') {
            return lista();
        }
        if (c == '"') {
            return texto();
        }
        if (s.startsWith("true", i)) {
            i += 4;
            return Boolean.TRUE;
        }
        if (s.startsWith("false", i)) {
            i += 5;
            return Boolean.FALSE;
        }
        if (s.startsWith("null", i)) {
            i += 4;
            return null;
        }
        return numero();
    }

    private Map<String, Object> objeto() {
        Map<String, Object> m = new LinkedHashMap<String, Object>();
        i++;
        espacios();
        if (s.charAt(i) == '}') {
            i++;
            return m;
        }
        while (true) {
            espacios();
            String k = texto();
            espacios();
            esperar(':');
            espacios();
            m.put(k, valor());
            espacios();
            char c = s.charAt(i++);
            if (c == '}') {
                return m;
            }
            if (c != ',') {
                throw new IllegalArgumentException("JSON inválido en la posición " + (i - 1));
            }
        }
    }

    private List<Object> lista() {
        List<Object> l = new ArrayList<Object>();
        i++;
        espacios();
        if (s.charAt(i) == ']') {
            i++;
            return l;
        }
        while (true) {
            espacios();
            l.add(valor());
            espacios();
            char c = s.charAt(i++);
            if (c == ']') {
                return l;
            }
            if (c != ',') {
                throw new IllegalArgumentException("JSON inválido en la posición " + (i - 1));
            }
        }
    }

    private void esperar(char c) {
        if (i >= s.length() || s.charAt(i) != c) {
            throw new IllegalArgumentException("JSON inválido: se esperaba '" + c + "' en la posición " + i);
        }
        i++;
    }

    private String texto() {
        esperar('"');
        StringBuilder sb = new StringBuilder();
        while (i < s.length()) {
            char c = s.charAt(i++);
            if (c == '"') {
                return sb.toString();
            }
            if (c != '\\') {
                sb.append(c);
                continue;
            }
            char e = s.charAt(i++);
            switch (e) {
                case 'n':
                    sb.append('\n');
                    break;
                case 'r':
                    sb.append('\r');
                    break;
                case 't':
                    sb.append('\t');
                    break;
                case 'b':
                    sb.append('\b');
                    break;
                case 'f':
                    sb.append('\f');
                    break;
                case 'u':
                    sb.append((char) Integer.parseInt(s.substring(i, i + 4), 16));
                    i += 4;
                    break;
                default:
                    sb.append(e);
            }
        }
        throw new IllegalArgumentException("JSON inválido: texto sin cerrar");
    }

    private Object numero() {
        int ini = i;
        while (i < s.length() && "+-0123456789.eE".indexOf(s.charAt(i)) >= 0) {
            i++;
        }
        String n = s.substring(ini, i);
        if (n.isEmpty()) {
            throw new IllegalArgumentException("JSON inválido en la posición " + ini);
        }
        if (n.indexOf('.') < 0 && n.indexOf('e') < 0 && n.indexOf('E') < 0) {
            return Long.valueOf(n);
        }
        return Double.valueOf(n);
    }
}
