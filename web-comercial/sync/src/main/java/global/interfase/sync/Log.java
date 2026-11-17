package global.interfase.sync;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.text.SimpleDateFormat;
import java.util.Date;

/** Registro simple a pantalla y a archivo (se reinicia al pasar 2 MB). */
final class Log {

    private static File archivo;

    private Log() {
    }

    static void archivo(File f) {
        archivo = f;
    }

    static synchronized void info(String m) {
        escribir(m);
    }

    static synchronized void error(String m, Throwable t) {
        escribir("ERROR: " + m + (t == null ? "" : " (" + (t.getMessage() == null ? t.toString() : t.getMessage()) + ")"));
    }

    private static void escribir(String m) {
        String linea = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(new Date()) + "  " + m;
        System.out.println(linea);
        if (archivo == null) {
            return;
        }
        try {
            boolean anexar = !(archivo.exists() && archivo.length() > 2L * 1024 * 1024);
            Writer w = new OutputStreamWriter(new FileOutputStream(archivo, anexar), "UTF-8");
            try {
                w.write(linea + System.getProperty("line.separator"));
            } finally {
                w.close();
            }
        } catch (IOException e) {
            // el registro es una comodidad: si no se puede escribir, ya salió por pantalla
        }
    }
}
