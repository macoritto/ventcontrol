package claseConectar;
import java.sql.Connection;

/**
 * Conexión para las pantallas que la piden con excepción; usa la misma configuración guardada que {@link conectar}.
 */
public class ConexionBD {

    private Connection conexion = null;

    public Connection getConexion() throws Exception{
        conexion = ConfigConexion.actual().abrir();
        return conexion;
    }

}//fin class
