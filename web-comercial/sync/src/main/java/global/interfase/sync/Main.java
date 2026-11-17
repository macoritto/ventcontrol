package global.interfase.sync;

import java.io.File;

/**
 * Sincronizador del catálogo: lee la vista producto_web del sistema del local y la copia a la web.
 *
 * Uso:  java -jar ventcontrol-sync.jar [--una-vez] [--config ruta\sync.properties]
 * Sin --una-vez queda corriendo y repite cada "intervalo.minutos".
 */
public final class Main {

    private Main() {
    }

    public static void main(String[] args) throws Exception {
        boolean unaVez = false;
        File cfgFile = new File("sync.properties");
        for (int i = 0; i < args.length; i++) {
            if ("--una-vez".equals(args[i])) {
                unaVez = true;
            } else if ("--config".equals(args[i]) && i + 1 < args.length) {
                cfgFile = new File(args[++i]);
            } else {
                System.err.println("Uso: java -jar ventcontrol-sync.jar [--una-vez] [--config ruta\\sync.properties]");
                System.exit(2);
            }
        }
        Config cfg;
        try {
            cfg = Config.cargar(cfgFile);
        } catch (Exception e) {
            System.err.println("Configuración: " + e.getMessage());
            System.exit(2);
            return;
        }
        Log.archivo(cfg.archivoLog);
        Log.info("Sincronizador iniciado. Web: " + cfg.apiUrl + (unaVez ? " (una sola vez)" : ", cada " + cfg.intervaloMinutos + " min"));
        int fallos = 0;
        while (true) {
            try {
                Sincronizador.Resumen r = new Sincronizador(cfg).ejecutar();
                Log.info("Listo: " + r);
                fallos = 0;
            } catch (Exception e) {
                fallos++;
                Log.error("No se pudo sincronizar", e);
                if (unaVez) {
                    System.exit(1);
                }
            }
            if (unaVez) {
                return;
            }
            // si falló, reintenta antes (máx. el intervalo normal)
            long espera = fallos == 0 ? cfg.intervaloMinutos : Math.min(cfg.intervaloMinutos, 2L * fallos);
            Thread.sleep(espera * 60L * 1000L);
        }
    }
}
