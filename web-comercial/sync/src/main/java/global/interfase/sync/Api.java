package global.interfase.sync;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/** Cliente de la API de la web (siempre es el local el que llama; la nube nunca entra al local). */
final class Api {

    static final ObjectMapper JSON = new ObjectMapper();

    private final String base;
    private final String clave;

    Api(String base, String clave) {
        this.base = base;
        this.clave = clave;
    }

    JsonNode get(String ruta) throws IOException {
        return JSON.readTree(pedir("GET", ruta, null, null));
    }

    JsonNode post(String ruta, Object cuerpo) throws IOException {
        return JSON.readTree(pedir("POST", ruta, "application/json", JSON.writeValueAsBytes(cuerpo)));
    }

    void putImagen(String ruta, byte[] datos) throws IOException {
        pedir("PUT", ruta, "image/jpeg", datos);
    }

    private byte[] pedir(String metodo, String ruta, String tipo, byte[] cuerpo) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(base + ruta).openConnection();
        c.setConnectTimeout(15000);
        c.setReadTimeout(90000);
        c.setRequestMethod(metodo);
        c.setRequestProperty("X-Sync-Key", clave);
        c.setRequestProperty("Accept", "application/json");
        if (cuerpo != null) {
            c.setDoOutput(true);
            c.setRequestProperty("Content-Type", tipo);
            c.setFixedLengthStreamingMode(cuerpo.length);
            OutputStream os = c.getOutputStream();
            try {
                os.write(cuerpo);
            } finally {
                os.close();
            }
        }
        int cod = c.getResponseCode();
        InputStream in = cod >= 400 ? c.getErrorStream() : c.getInputStream();
        byte[] resp = in == null ? new byte[0] : leer(in);
        c.disconnect();
        if (cod >= 400) {
            String txt = new String(resp, "UTF-8");
            if (txt.length() > 300) {
                txt = txt.substring(0, 300);
            }
            String pista = cod == 401 ? " (la clave api.clave no coincide con SYNC_API_KEY del servidor)"
                    : cod == 503 ? " (el servidor no tiene configurada SYNC_API_KEY)" : "";
            throw new IOException("La API respondió " + cod + " en " + metodo + " " + ruta + pista + " " + txt);
        }
        return resp;
    }

    private static byte[] leer(InputStream in) throws IOException {
        try {
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) {
                bos.write(buf, 0, n);
            }
            return bos.toByteArray();
        } finally {
            in.close();
        }
    }
}
