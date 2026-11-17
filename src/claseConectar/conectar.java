package claseConectar;
import java.sql.Connection;
import javax.swing.JOptionPane;

/**
 * Abre la conexión con la base de datos usando la configuración guardada (ver {@link ConfigConexion}).
 */
public class conectar {
    Connection conect = null;
        public Connection conexion(){
            ConfigConexion c = ConfigConexion.actual();
            try{
                conect = c.abrir();
            }catch(Exception e){
                JOptionPane.showMessageDialog(null, "No se pudo conectar con la base de datos (" + c.host + ":" + c.puerto + "/" + c.base + ").\n"
                        + e.getMessage() + "\n\nPuede cambiar los datos con el acceso directo \"Configurar conexión\".",
                        "Base de datos", JOptionPane.ERROR_MESSAGE);
            }
            return conect;
        }

}
