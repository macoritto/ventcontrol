package ventcontrol;

/*
 * To change this license header, choose License Headers in Project Properties.
 * To change this template file, choose Tools | Templates
 * and open the template in the editor.
 */

import claseConectar.conectar;
import javax.swing.table.DefaultTableModel;
import javax.swing.*;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.*;
import javax.swing.table.*;
import java.awt.event.WindowEvent;
import javax.swing.JOptionPane;
import java.util.Date;
import java.sql.ResultSet;
//import org.apache.log4j.Logger;
import java.awt.Color;
import java.text.DecimalFormat;
import java.awt.Component;
import java.awt.Font;
import java.awt.event.KeyEvent;
import javax.swing.JTable;
import javax.swing.table.DefaultTableCellRenderer;

/**
 *
 * @author Usuario
 */
public class buscarprodu extends JDialog {
    DefaultTableModel model;
    DefaultTableModel model1;
    DefaultComboBoxModel modeloRol;
    Integer band=0;
    String codid;
    String stockactu;
    String codp, nomp, telep, rucp, direccionp;
    public buscarprodu(menu menuprincipal, boolean modal) {
        super(menuprincipal, modal);
        initComponents();        
        addKeyListener(new java.awt.event.KeyAdapter() {
                public void keyReleased(KeyEvent evt) {
                if(evt.getKeyCode() == KeyEvent.VK_ESCAPE){
                        dispose();
                        System.out.print("jeje");
                } 
                }
            });
        this.setLocation(250, 100);  
        int contador=0;
         this.setTitle("Productos.");
         buscartxt.setDocument(new solomayusculas());
         buscartxt1.setDocument(new solomayusculas());
         buscartxt2.setDocument(new solomayusculas());
         buscardroga.setDocument(new solomayusculas());
         buscarobser.setDocument(new solomayusculas());
        cargar("", "", "","","");
        buscardroga.setVisible(false);
        //tablaproveedor.setDefaultRenderer(Object.class, new MiRender());
    }
    void cargar(String valor, String marca, String tipo, String droga, String observacion){
        String [] titulos ={"Cod","Nombre","P. Costo","P. Venta", "Stock","Marca","Tipo", "Lote", "Observacion"};
        String [] registros = new String[9];
        String sql, sql1,sql2;
        if(tipo.equals("") && marca.equals("") && droga.equals("") && observacion.equals("")){
                if(valor.equals("")){
                    sql="SELECT p.codprodu as codprodu, p.nomprodu as nomprodu,p.descrip as descrip, p.costo as costo, p.stock as stock, p.venta as venta, a.nombre as nombre, t.nombre as tnombre, d.nombre as dnombre FROM (SELECT * FROM producto WHERE coalesce(activo,true)) p JOIN marca a ON a.id_marca=p.marca INNER JOIN tipo t ON t.id=p.tipo_id INNER JOIN droga d ON d.id_droga=p.id_droga WHERE codprodu!='5' ORDER BY codprodu ";
                    System.out.print("entra en el simple LOS DOS VACIOS");
                }else{
                     sql="SELECT p.codprodu as codprodu, p.nomprodu as nomprodu, p.costo as costo, p.stock as stock,p.descrip as descrip, p.venta as venta, a.nombre as nombre, t.nombre as tnombre, d.nombre as dnombre FROM (SELECT * FROM producto WHERE coalesce(activo,true)) p inner join marca a on p.marca=a.id_marca INNER JOIN tipo t ON t.id=p.tipo_id INNER JOIN droga d ON d.id_droga=p.id_droga where UPPER(p.nomprodu) LIKE UPPER('%"+valor+"%') ORDER BY p.codprodu";
                    System.out.print("entra en el segundo LOS DOS VACIOS");
                }              
        }else{
            if(!tipo.equals("") && !marca.equals("") && !droga.equals("") && !observacion.equals("")){
                if(valor.equals("")){
                    sql="SELECT p.codprodu as codprodu, p.descrip as descrip, p.nomprodu as nomprodu, p.costo as costo, p.stock as stock, p.venta as venta, a.nombre as nombre, t.nombre as tnombre, d.nombre as dnombre FROM (SELECT * FROM producto WHERE coalesce(activo,true)) p JOIN marca a ON a.id_marca=p.marca INNER JOIN tipo t ON t.id=p.tipo_id INNER JOIN droga d ON d.id_droga=p.id_droga WHERE codprodu!='5' and UPPER(a.nombre) LIKE UPPER('%"+marca+"%') and UPPER(t.nombre) LIKE UPPER('%"+tipo+"%') and UPPER(d.nombre) LIKE UPPER('%"+droga+"%') and UPPER(p.descrip) LIKE UPPER('%"+observacion+"%') ORDER BY codprodu ";
                    System.out.print("entra en el simple LOS DOS LLENOS");
                }else{
                     sql="SELECT p.codprodu as codprodu, p.descrip as descrip, p.nomprodu as nomprodu, p.costo as costo, p.stock as stock, p.venta as venta, a.nombre as nombre, t.nombre as tnombre, d.nombre as dnombre FROM (SELECT * FROM producto WHERE coalesce(activo,true)) p inner join marca a on p.marca=a.id_marca INNER JOIN tipo t ON t.id=p.tipo_id INNER JOIN droga d ON d.id_droga=p.id_droga where UPPER(a.nombre) LIKE UPPER('%"+marca+"%') and UPPER(p.nomprodu) LIKE UPPER('%"+valor+"%') and UPPER(t.nombre) LIKE UPPER('%"+tipo+"%') and UPPER(d.nombre) LIKE UPPER('%"+droga+"%') and UPPER(p.descrip) LIKE UPPER('%"+observacion+"%') ORDER BY p.codprodu";
                    System.out.print("entra en el segundo ACAA LOS DOS LLENOS");
                }               
            }else{
                if(!marca.equals("")){
                    if(valor.equals("")){
                        sql="SELECT p.codprodu as codprodu, p.descrip as descrip, p.nomprodu as nomprodu, p.costo as costo, p.stock as stock, p.venta as venta, a.nombre as nombre, t.nombre as tnombre, d.nombre as dnombre FROM (SELECT * FROM producto WHERE coalesce(activo,true)) p JOIN marca a ON a.id_marca=p.marca INNER JOIN tipo t ON t.id=p.tipo_id INNER JOIN droga d ON d.id_droga=p.id_droga WHERE codprodu!='5' and UPPER(a.nombre) LIKE UPPER('%"+marca+"%') and UPPER(d.nombre) LIKE UPPER('%"+droga+"%') and UPPER(t.nombre) LIKE UPPER('%"+tipo+"%') and UPPER(p.descrip) LIKE UPPER('%"+observacion+"%') ORDER BY codprodu ";
                        System.out.print("entra en el simple marca LLENO");
                    }else{
                        sql="SELECT p.codprodu as codprodu, p.descrip as descrip, p.nomprodu as nomprodu, p.costo as costo, p.stock as stock, p.venta as venta, a.nombre as nombre, t.nombre as tnombre, d.nombre as dnombre FROM (SELECT * FROM producto WHERE coalesce(activo,true)) p inner join marca a on p.marca=a.id_marca INNER JOIN tipo t ON t.id=p.tipo_id INNER JOIN droga d ON d.id_droga=p.id_droga where UPPER(a.nombre) LIKE UPPER('%"+marca+"%') and UPPER(nomprodu) LIKE UPPER('%"+valor+"%') and UPPER(d.nombre) LIKE UPPER('%"+droga+"%') and UPPER(t.nombre) LIKE UPPER('%"+tipo+"%') and UPPER(p.descrip) LIKE UPPER('%"+observacion+"%') ORDER BY p.codprodu";
                        System.out.print("entra en el segundo marcaPRODUCTO LLENO");
                    }
                }else{
                    if(!tipo.equals("")){
                        if(valor.equals("")){
                            sql="SELECT p.codprodu as codprodu, p.descrip as descrip, p.nomprodu as nomprodu, p.costo as costo, p.stock as stock, p.venta as venta, a.nombre as nombre, t.nombre as tnombre, d.nombre as dnombre FROM (SELECT * FROM producto WHERE coalesce(activo,true)) p JOIN marca a ON a.id_marca=p.marca INNER JOIN tipo t ON t.id=p.tipo_id INNER JOIN droga d ON d.id_droga=p.id_droga WHERE codprodu!='5' and UPPER(t.nombre) LIKE UPPER('%"+tipo+"%') and UPPER(d.nombre) LIKE UPPER('%"+droga+"%') and UPPER(a.nombre) LIKE UPPER('%"+marca+"%') and UPPER(p.descrip) LIKE UPPER('%"+observacion+"%') ORDER BY codprodu ";
                            System.out.print("entra en el simple TIPO LLENO");
                        }else{
                            sql="SELECT p.codprodu as codprodu, p.descrip as descrip, p.nomprodu as nomprodu, p.costo as costo, p.stock as stock, p.venta as venta, a.nombre as nombre, t.nombre as tnombre, d.nombre as dnombre FROM (SELECT * FROM producto WHERE coalesce(activo,true)) p inner join marca a on p.marca=a.id_marca INNER JOIN tipo t ON t.id=p.tipo_id INNER JOIN droga d ON d.id_droga=p.id_droga where UPPER(nomprodu) LIKE UPPER('%"+valor+"%') and UPPER(t.nombre) LIKE UPPER('%"+tipo+"%') and UPPER(d.nombre) LIKE UPPER('%"+droga+"%') and UPPER(a.nombre) LIKE UPPER('%"+marca+"%') and UPPER(p.descrip) LIKE UPPER('%"+observacion+"%') ORDER BY p.codprodu";
                            System.out.print("entra en el segundo TIPO LLENO");
                        }
                    }else{
                        if(!observacion.equals("")){
                           if(valor.equals("")){
                                sql="SELECT p.codprodu as codprodu, p.descrip as descrip, p.nomprodu as nomprodu, p.costo as costo, p.stock as stock, p.venta as venta, a.nombre as nombre, t.nombre as tnombre, d.nombre as dnombre FROM (SELECT * FROM producto WHERE coalesce(activo,true)) p JOIN marca a ON a.id_marca=p.marca INNER JOIN tipo t ON t.id=p.tipo_id INNER JOIN droga d ON d.id_droga=p.id_droga WHERE codprodu!='5' and UPPER(t.nombre) LIKE UPPER('%"+tipo+"%') and UPPER(d.nombre) LIKE UPPER('%"+droga+"%') and UPPER(a.nombre) LIKE UPPER('%"+marca+"%') and UPPER(p.descrip) LIKE UPPER('%"+observacion+"%') ORDER BY codprodu ";
                                System.out.print("entra en el simple TIPO LLENO");
                            }else{
                                sql="SELECT p.codprodu as codprodu, p.descrip as descrip, p.nomprodu as nomprodu, p.costo as costo, p.stock as stock, p.venta as venta, a.nombre as nombre, t.nombre as tnombre, d.nombre as dnombre FROM (SELECT * FROM producto WHERE coalesce(activo,true)) p inner join marca a on p.marca=a.id_marca INNER JOIN tipo t ON t.id=p.tipo_id INNER JOIN droga d ON d.id_droga=p.id_droga where UPPER(nomprodu) LIKE UPPER('%"+valor+"%') and UPPER(t.nombre) LIKE UPPER('%"+tipo+"%') and UPPER(d.nombre) LIKE UPPER('%"+droga+"%') and UPPER(a.nombre) LIKE UPPER('%"+marca+"%') and UPPER(p.descrip) LIKE UPPER('%"+observacion+"%') ORDER BY p.codprodu";
                                System.out.print("entra en el segundo TIPO LLENO");
                            } 
                        }else{
                            if(valor.equals("")){
                                sql="SELECT p.codprodu as codprodu, p.descrip as descrip, p.nomprodu as nomprodu, p.costo as costo, p.stock as stock, p.venta as venta, a.nombre as nombre, t.nombre as tnombre, d.nombre as dnombre FROM (SELECT * FROM producto WHERE coalesce(activo,true)) p JOIN marca a ON a.id_marca=p.marca INNER JOIN tipo t ON t.id=p.tipo_id INNER JOIN droga d ON d.id_droga=p.id_droga WHERE codprodu!='5' and UPPER(d.nombre) LIKE UPPER('%"+droga+"%') and UPPER(t.nombre) LIKE UPPER('%"+tipo+"%') and UPPER(a.nombre) LIKE UPPER('%"+marca+"%') and UPPER(p.descrip) LIKE UPPER('%"+observacion+"%') ORDER BY codprodu ";
                                System.out.print("entra en el simple TIPO LLENO");
                            }else{
                                sql="SELECT p.codprodu as codprodu, p.descrip as descrip, p.nomprodu as nomprodu, p.costo as costo, p.stock as stock, p.venta as venta, a.nombre as nombre, t.nombre as tnombre, d.nombre as dnombre FROM (SELECT * FROM producto WHERE coalesce(activo,true)) p inner join marca a on p.marca=a.id_marca INNER JOIN tipo t ON t.id=p.tipo_id INNER JOIN droga d ON d.id_droga=p.id_droga where UPPER(nomprodu) LIKE UPPER('%"+valor+"%') and UPPER(d.nombre) LIKE UPPER('%"+droga+"%') and UPPER(t.nombre) LIKE UPPER('%"+tipo+"%') and UPPER(a.nombre) LIKE UPPER('%"+marca+"%') and UPPER(p.descrip) LIKE UPPER('%"+observacion+"%') ORDER BY p.codprodu";
                                System.out.print("entra en el segundo TIPO LLENO");
                            }
                        }
                        
                    }
                }
                
            }        
              
        }                
        model = new DefaultTableModel (null, titulos);        
        try{
                conectar cc = new conectar();
                Connection cn = cc.conexion(); 
                Statement st = cn.createStatement();
                ResultSet rs = st.executeQuery(sql);
                System.out.print(sql);
                DecimalFormat formateador = new DecimalFormat("###,###");
                while(rs.next()){
                    registros[0] = rs.getString("codprodu");
                    registros[1] = rs.getString("nomprodu");
                    registros[2] = formateador.format(Integer.parseInt(rs.getString("costo")));
                    registros[3] = formateador.format(Integer.parseInt(rs.getString("venta")));       
                    registros[4] = formateador.format(Double.parseDouble(rs.getString("stock")));   
                    //sql2="SELECT * FROM marca where id_marca='"+rs.getString("marca")+"'";
                    //st = cn.createStatement();
                    //ResultSet bs = st.executeQuery(sql2);
                    //while(bs.next()){
                        registros[5] = rs.getString("nombre");                       
                    //}                      
                    //sql1="SELECT * FROM tipo where id='"+rs.getString("tipo_id")+"'";
                    //System.out.print(sql1);
                    //st = cn.createStatement();
                    //ResultSet as = st.executeQuery(sql1);
                    //while(as.next()){
                        registros[6] = rs.getString("tnombre");
                        registros[7] = rs.getString("dnombre");
                        registros[8] = rs.getString("descrip");
                    //}
                    model.addRow(registros);                                                                 
                    //JTableHeader header = tablausu.getTableHeader();

                    //header.setForeground(Color.yellow);
                }                
                tablaproveedor.setModel(model);  
                tablaproveedor.getColumnModel().getColumn(0).setPreferredWidth(30);
                tablaproveedor.getColumnModel().getColumn(1).setPreferredWidth(280);
                tablaproveedor.getColumnModel().getColumn(2).setPreferredWidth(0);
                tablaproveedor.getColumnModel().getColumn(3).setPreferredWidth(60);
                tablaproveedor.getColumnModel().getColumn(4).setPreferredWidth(50);
                tablaproveedor.getColumnModel().getColumn(5).setPreferredWidth(100);
                tablaproveedor.getColumnModel().getColumn(6).setPreferredWidth(100);
                tablaproveedor.getColumnModel().getColumn(7).setPreferredWidth(100);
                tablaproveedor.getColumnModel().getColumn(8).setPreferredWidth(200);
                model.fireTableDataChanged();                                
                cn.close();
        }catch(SQLException ex){
                        JOptionPane.showMessageDialog(null, "");
        } 
       
    }
    void cargarci(String valor){
        String [] titulos ={"Cod","Nombre","P. Costo","P. Venta", "Stock","Marca", "Tipo"};
        String [] registros = new String[7];
        String sql, sql1, sql2;
        if(valor.equals("")){
            sql="SELECT * FROM producto where coalesce(activo,true) and codprodu!='10000'  ORDER BY codprodu";
            System.out.print("entra en el simple");
        }else{
            sql="SELECT * FROM producto where coalesce(activo,true) and codprodu='"+valor+"' and codprodu!='10000' ORDER BY codprodu";
            System.out.print("entra en el segundo");
        }                
        model = new DefaultTableModel (null, titulos);        
        conectar cc = new conectar();
        Connection cn = cc.conexion();
        try{                 
                Statement st = cn.createStatement();
                ResultSet rs = st.executeQuery(sql);
                System.out.print(sql);
                while(rs.next()){
                    registros[0] = rs.getString("codprodu");
                    registros[1] = rs.getString("nomprodu");
                    registros[2] = rs.getString("costo");
                    registros[3] = rs.getString("venta");        
                    registros[4] = rs.getString("stock");   
                    sql2="SELECT * FROM marca where id_marca='"+rs.getString("marca")+"'";
                    st = cn.createStatement();
                    ResultSet bs = st.executeQuery(sql2);
                    while(bs.next()){
                        registros[5] = bs.getString("nombre");                       
                    }      
                    sql1="SELECT * FROM tipo where id='"+rs.getString("tipo_id")+"'";
                    System.out.print(sql1);
                    st = cn.createStatement();
                    ResultSet as = st.executeQuery(sql1);
                    while(as.next()){
                        registros[6] = as.getString("nombre");                       
                    }                 
                    model.addRow(registros);                                                            
                    //JTableHeader header = tablausu.getTableHeader();

                    //header.setForeground(Color.yellow);
                }                     
                tablaproveedor.setModel(model);   
                tablaproveedor.getColumnModel().getColumn(0).setPreferredWidth(50);
                tablaproveedor.getColumnModel().getColumn(1).setPreferredWidth(300);
                tablaproveedor.getColumnModel().getColumn(2).setPreferredWidth(80);
                tablaproveedor.getColumnModel().getColumn(3).setPreferredWidth(80);
                model.fireTableDataChanged();                                
        }catch(SQLException ex){
                        JOptionPane.showMessageDialog(null, "");
        }         
        
    }
    void buscartipo(String tipo, String producto, String marca, String droga, String observacion){
        String [] titulos ={"Cod","Nombre","P. Costo","P. Venta", "Stock","Marca", "Tipo", "Lote", "Observacion"};
        String [] registros = new String[9];
        String sql, sql1, sql2;
        if(marca.equals("") && producto.equals("") && droga.equals("") && observacion.equals("")){
                if(tipo.equals("")){
                    sql="SELECT p.codprodu as codprodu, p.descrip as descrip, p.nomprodu as nomprodu, p.costo as costo, p.stock as stock, p.venta as venta, a.nombre as nombre, t.nombre as tnombre, d.nombre dnombre FROM (SELECT * FROM producto WHERE coalesce(activo,true)) p JOIN marca a ON a.id_marca=p.marca INNER JOIN tipo t ON t.id=p.tipo_id INNER JOIN droga d ON d.id_droga=p.id_droga WHERE codprodu!='5' ORDER BY codprodu ";
                    System.out.print("entra en el simple LOS DOS VACIOS");
                }else{
                     sql="SELECT p.codprodu as codprodu, p.descrip as descrip, p.nomprodu as nomprodu, p.costo as costo, p.stock as stock, p.venta as venta, a.nombre as nombre, t.nombre as tnombre, d.nombre as dnombre FROM (SELECT * FROM producto WHERE coalesce(activo,true)) p inner join marca a on p.marca=a.id_marca INNER JOIN droga d ON d.id_droga=p.id_droga INNER JOIN tipo t ON t.id=p.tipo_id where UPPER(t.nombre) LIKE UPPER('%"+tipo+"%') ORDER BY p.codprodu";
                    System.out.print("entra en el segundo LOS DOS VACIOS");
                }              
        }else{
            if(!producto.equals("") && !marca.equals("")&& !droga.equals("") && !observacion.equals("")){
                if(tipo.equals("")){
                    sql="SELECT p.codprodu as codprodu, p.descrip as descrip, p.nomprodu as nomprodu, p.costo as costo, p.stock as stock, p.venta as venta, a.nombre as nombre, t.nombre as tnombre, d.nombre as dnombre FROM (SELECT * FROM producto WHERE coalesce(activo,true)) p JOIN marca a ON a.id_marca=p.marca INNER JOIN tipo t ON t.id=p.tipo_id INNER JOIN droga d ON d.id_droga=p.id_droga WHERE codprodu!='5' and UPPER(nomprodu) LIKE UPPER('%"+producto+"%') and UPPER(a.nombre) LIKE UPPER('%"+marca+"%') and UPPER(d.nombre) LIKE UPPER('%"+droga+"%') and UPPER(p.descrip) LIKE UPPER('%"+observacion+"%') ORDER BY codprodu ";
                    System.out.print("entra en el simple LOS DOS LLENOS");
                }else{
                     sql="SELECT p.codprodu as codprodu, p.descrip as descrip, p.nomprodu as nomprodu, p.costo as costo, p.stock as stock, p.venta as venta, a.nombre as nombre, t.nombre as tnombre, d.nombre as dnombre FROM (SELECT * FROM producto WHERE coalesce(activo,true)) p inner join marca a on p.marca=a.id_marca INNER JOIN tipo t ON t.id=p.tipo_id INNER JOIN droga d ON d.id_droga=p.id_droga where UPPER(a.nombre) LIKE UPPER('%"+marca+"%') and UPPER(nomprodu) LIKE UPPER('%"+producto+"%') and UPPER(t.nombre) LIKE UPPER('%"+tipo+"%') and UPPER(d.nombre) LIKE UPPER('%"+droga+"%') and UPPER(p.descrip) LIKE UPPER('%"+observacion+"%') ORDER BY p.codprodu";
                    System.out.print("entra en el segundo ACAA LOS DOS LLENOS");
                }               
            }else{
                if(!producto.equals("")){
                    if(tipo.equals("")){
                        sql="SELECT p.codprodu as codprodu, p.descrip as descrip, p.nomprodu as nomprodu, p.costo as costo, p.stock as stock, p.venta as venta, a.nombre as nombre, t.nombre as tnombre, d.nombre as dnombre FROM (SELECT * FROM producto WHERE coalesce(activo,true)) p JOIN marca a ON a.id_marca=p.marca INNER JOIN tipo t ON t.id=p.tipo_id INNER JOIN droga d ON d.id_droga=p.id_droga WHERE codprodu!='5' and UPPER(nomprodu) LIKE UPPER('%"+producto+"%') and UPPER(d.nombre) LIKE UPPER('%"+droga+"%') and UPPER(a.nombre) LIKE UPPER('%"+marca+"%') and UPPER(p.descrip) LIKE UPPER('%"+observacion+"%') ORDER BY codprodu ";
                        System.out.print("entra en el simple PRODUCTO LLENO");
                    }else{
                        sql="SELECT p.codprodu as codprodu, p.descrip as descrip, p.nomprodu as nomprodu, p.costo as costo, p.stock as stock, p.venta as venta, a.nombre as nombre, t.nombre as tnombre, d.nombre as dnombre FROM (SELECT * FROM producto WHERE coalesce(activo,true)) p inner join marca a on p.marca=a.id_marca INNER JOIN tipo t ON t.id=p.tipo_id INNER JOIN droga d ON d.id_droga=p.id_droga where UPPER(t.nombre) LIKE UPPER('%"+tipo+"%') and UPPER(nomprodu) LIKE UPPER('%"+producto+"%') and UPPER(d.nombre) LIKE UPPER('%"+droga+"%') and UPPER(a.nombre) LIKE UPPER('%"+marca+"%') and UPPER(p.descrip) LIKE UPPER('%"+observacion+"%') ORDER BY p.codprodu";
                        System.out.print("entra en el segundo PRODUCTO LLENO");
                    }
                }else{
                    if(!marca.equals("")){
                        if(tipo.equals("")){
                            sql="SELECT p.codprodu as codprodu, p.descrip as descrip, p.nomprodu as nomprodu, p.costo as costo, p.stock as stock, p.venta as venta, a.nombre as nombre, t.nombre as tnombre, d.nombre as dnombre FROM (SELECT * FROM producto WHERE coalesce(activo,true)) p JOIN marca a ON a.id_marca=p.marca INNER JOIN tipo t ON t.id=p.tipo_id INNER JOIN droga d ON d.id_droga=p.id_droga WHERE codprodu!='5' and UPPER(a.nombre) LIKE UPPER('%"+marca+"%') and UPPER(nomprodu) LIKE UPPER('%"+producto+"%') and UPPER(d.nombre) LIKE UPPER('%"+droga+"%') and UPPER(p.descrip) LIKE UPPER('%"+observacion+"%') ORDER BY codprodu ";
                            System.out.print("entra en el simple TIPO LLENO");
                        }else{
                            sql="SELECT p.codprodu as codprodu, p.descrip as descrip, p.nomprodu as nomprodu, p.costo as costo, p.stock as stock, p.venta as venta, a.nombre as nombre, t.nombre as tnombre, d.nombre as dnombre FROM (SELECT * FROM producto WHERE coalesce(activo,true)) p inner join marca a on p.marca=a.id_marca INNER JOIN tipo t ON t.id=p.tipo_id INNER JOIN droga d ON d.id_droga=p.id_droga where UPPER(t.nombre) LIKE UPPER('%"+tipo+"%') and UPPER(a.nombre) LIKE UPPER('%"+marca+"%') and UPPER(nomprodu) LIKE UPPER('%"+producto+"%') and UPPER(d.nombre) LIKE UPPER('%"+droga+"%') and UPPER(p.descrip) LIKE UPPER('%"+observacion+"%') ORDER BY p.codprodu";
                            System.out.print("entra en el segundo TIPO LLENO");
                        }
                    }else{
                        if(!marca.equals("")){
                            if(tipo.equals("")){
                                    sql="SELECT p.codprodu as codprodu, p.descrip as descrip, p.nomprodu as nomprodu, p.costo as costo, p.stock as stock, p.venta as venta, a.nombre as nombre, t.nombre as tnombre, d.nombre as dnombre FROM (SELECT * FROM producto WHERE coalesce(activo,true)) p JOIN marca a ON a.id_marca=p.marca INNER JOIN tipo t ON t.id=p.tipo_id INNER JOIN droga d ON d.id_droga=p.id_droga WHERE codprodu!='5' and UPPER(t.nombre) LIKE UPPER('%"+tipo+"%') and UPPER(nomprodu) LIKE UPPER('%"+producto+"%') and UPPER(a.nombre) LIKE UPPER('%"+marca+"%') and UPPER(p.descrip) LIKE UPPER('%"+observacion+"%') ORDER BY codprodu ";
                                    System.out.print("entra en el simple TIPO LLENO");
                            }else{
                                sql="SELECT p.codprodu as codprodu, p.descrip as descrip, p.nomprodu as nomprodu, p.costo as costo, p.stock as stock, p.venta as venta, a.nombre as nombre, t.nombre as tnombre, d.nombre as dnombre FROM (SELECT * FROM producto WHERE coalesce(activo,true)) p inner join marca a on p.marca=a.id_marca INNER JOIN tipo t ON t.id=p.tipo_id INNER JOIN droga d ON d.id_droga=p.id_droga where UPPER(t.nombre) LIKE UPPER('%"+tipo+"%') and UPPER(d.nombre) LIKE UPPER('%"+droga+"%') and UPPER(nomprodu) LIKE UPPER('%"+producto+"%') and UPPER(a.nombre) LIKE UPPER('%"+marca+"%') and UPPER(p.descrip) LIKE UPPER('%"+observacion+"%') ORDER BY p.codprodu";
                                System.out.print("entra en el segundo TIPO LLENO");
                            }
                        }else{
                            if(tipo.equals("")){
                                sql="SELECT p.codprodu as codprodu, p.descrip as descrip, p.nomprodu as nomprodu, p.costo as costo, p.stock as stock, p.venta as venta, a.nombre as nombre, t.nombre as tnombre, d.nombre as dnombre FROM (SELECT * FROM producto WHERE coalesce(activo,true)) p JOIN marca a ON a.id_marca=p.marca INNER JOIN tipo t ON t.id=p.tipo_id INNER JOIN droga d ON d.id_droga=p.id_droga WHERE codprodu!='5' and UPPER(t.nombre) LIKE UPPER('%"+tipo+"%') and UPPER(nomprodu) LIKE UPPER('%"+producto+"%') and UPPER(a.nombre) LIKE UPPER('%"+marca+"%') and UPPER(p.descrip) LIKE UPPER('%"+observacion+"%') ORDER BY codprodu ";
                                System.out.print("entra en el simple TIPO LLENO");
                        }else{
                            sql="SELECT p.codprodu as codprodu, p.descrip as descrip, p.nomprodu as nomprodu, p.costo as costo, p.stock as stock, p.venta as venta, a.nombre as nombre, t.nombre as tnombre, d.nombre as dnombre FROM (SELECT * FROM producto WHERE coalesce(activo,true)) p inner join marca a on p.marca=a.id_marca INNER JOIN tipo t ON t.id=p.tipo_id INNER JOIN droga d ON d.id_droga=p.id_droga where UPPER(t.nombre) LIKE UPPER('%"+tipo+"%') and UPPER(d.nombre) LIKE UPPER('%"+droga+"%') and UPPER(nomprodu) LIKE UPPER('%"+producto+"%') and UPPER(a.nombre) LIKE UPPER('%"+marca+"%') and UPPER(p.descrip) LIKE UPPER('%"+observacion+"%') ORDER BY p.codprodu";
                            System.out.print("entra en el segundo TIPO LLENO");
                        }
                    }
                        
                    }
                }
                
            }
              
        }                   
        model = new DefaultTableModel (null, titulos);        
        conectar cc = new conectar();
        Connection cn = cc.conexion();
        try{                 
                Statement st = cn.createStatement();
                ResultSet rs = st.executeQuery(sql);
                System.out.print(sql);
               DecimalFormat formateador = new DecimalFormat("###,###");
                while(rs.next()){
                    registros[0] = rs.getString("codprodu");
                    registros[1] = rs.getString("nomprodu");
                    registros[2] = formateador.format(Integer.parseInt(rs.getString("costo")));
                    registros[3] = formateador.format(Integer.parseInt(rs.getString("venta")));       
                    registros[4] = formateador.format(Double.parseDouble(rs.getString("stock")));   
//                    sql2="SELECT * FROM marca where id_marca='"+rs.getString("marca")+"'";
//                    st = cn.createStatement();
//                    ResultSet bs = st.executeQuery(sql2);
//                    while(bs.next()){
                    registros[5] = rs.getString("nombre");                       
//                    }
                    //registros[5] = rs.getString("estante");                       
//                    sql1="SELECT * FROM tipo where id='"+rs.getString("tipo_id")+"'";
//                    System.out.print(sql1);
//                    st = cn.createStatement();
//                    ResultSet as = st.executeQuery(sql1);
//                    while(as.next()){
                    registros[6] = rs.getString("tnombre"); 
                    registros[7] = rs.getString("dnombre");
                    registros[8] = rs.getString("descrip");
//                    }
                    
                    
                    model.addRow(registros);                                                                 
                    //JTableHeader header = tablausu.getTableHeader();

                    //header.setForeground(Color.yellow);
                }                
                tablaproveedor.setModel(model);   
                tablaproveedor.getColumnModel().getColumn(0).setPreferredWidth(50);
                tablaproveedor.getColumnModel().getColumn(1).setPreferredWidth(300);
                tablaproveedor.getColumnModel().getColumn(2).setPreferredWidth(50);
                tablaproveedor.getColumnModel().getColumn(3).setPreferredWidth(50);
                tablaproveedor.getColumnModel().getColumn(4).setPreferredWidth(50);
                tablaproveedor.getColumnModel().getColumn(5).setPreferredWidth(100);
                tablaproveedor.getColumnModel().getColumn(6).setPreferredWidth(100);
                tablaproveedor.getColumnModel().getColumn(7).setPreferredWidth(100);
                tablaproveedor.getColumnModel().getColumn(8).setPreferredWidth(200);
                model.fireTableDataChanged();  
                cn.close();
        }catch(SQLException ex){
                        JOptionPane.showMessageDialog(null, "");
        }
}   
    void buscardroga(String droga, String producto, String marca, String tipo, String observacion){
        String [] titulos ={"Cod","Nombre","P. Costo","P. Venta", "Stock","Marca", "Tipo", "Lote", "Observacion"};
        String [] registros = new String[9];
        String sql, sql1, sql2;
        Double contador=0.0, sumacompra=0.0, sumaventa=0.0, aux1=0.0,aux2=0.0;
        if(marca.equals("") && producto.equals("") && tipo.equals("") && observacion.equals("")){
                if(droga.equals("")){
                    sql="SELECT p.codprodu as codprodu, p.descrip as descrip, p.nomprodu as nomprodu, p.costo as costo, p.stock as stock, p.venta as venta, a.nombre as nombre, t.nombre as tnombre, d.nombre dnombre FROM (SELECT * FROM producto WHERE coalesce(activo,true)) p JOIN marca a ON a.id_marca=p.marca INNER JOIN tipo t ON t.id=p.tipo_id INNER JOIN droga d ON d.id_droga=p.id_droga WHERE codprodu!='5' ORDER BY codprodu ";
                    System.out.print("entra en el simple LOS DOS VACIOS");
                }else{
                     sql="SELECT p.codprodu as codprodu, p.descrip as descrip, p.nomprodu as nomprodu, p.costo as costo, p.stock as stock, p.venta as venta, a.nombre as nombre, t.nombre as tnombre, d.nombre as dnombre FROM (SELECT * FROM producto WHERE coalesce(activo,true)) p inner join marca a on p.marca=a.id_marca INNER JOIN droga d ON d.id_droga=p.id_droga INNER JOIN tipo t ON t.id=p.tipo_id where UPPER(d.nombre) LIKE UPPER('%"+droga+"%') ORDER BY p.codprodu";
                    System.out.print("entra en el segundo LOS DOS VACIOS");
                }              
        }else{
            if(!producto.equals("") && !marca.equals("")&& !tipo.equals("") && !observacion.equals("")){
                if(droga.equals("")){
                    sql="SELECT p.codprodu as codprodu, p.descrip as descrip, p.nomprodu as nomprodu, p.costo as costo, p.stock as stock, p.venta as venta, a.nombre as nombre, t.nombre as tnombre, d.nombre as dnombre FROM (SELECT * FROM producto WHERE coalesce(activo,true)) p JOIN marca a ON a.id_marca=p.marca INNER JOIN tipo t ON t.id=p.tipo_id INNER JOIN droga d ON d.id_droga=p.id_droga WHERE codprodu!='5' and UPPER(nomprodu) LIKE UPPER('%"+producto+"%') and UPPER(a.nombre) LIKE UPPER('%"+marca+"%') and UPPER(t.nombre) LIKE UPPER('%"+tipo+"%') and UPPER(p.descrip) LIKE UPPER('%"+observacion+"%') ORDER BY codprodu ";
                    System.out.print("entra en el simple LOS DOS LLENOS");
                }else{
                     sql="SELECT p.codprodu as codprodu, p.descrip as descrip, p.nomprodu as nomprodu, p.costo as costo, p.stock as stock, p.venta as venta, a.nombre as nombre, t.nombre as tnombre, d.nombre as dnombre FROM (SELECT * FROM producto WHERE coalesce(activo,true)) p inner join marca a on p.marca=a.id_marca INNER JOIN tipo t ON t.id=p.tipo_id INNER JOIN droga d ON d.id_droga=p.id_droga where UPPER(a.nombre) LIKE UPPER('%"+marca+"%') and UPPER(nomprodu) LIKE UPPER('%"+producto+"%') and UPPER(t.nombre) LIKE UPPER('%"+tipo+"%') and UPPER(d.nombre) LIKE UPPER('%"+droga+"%') and UPPER(p.descrip) LIKE UPPER('%"+observacion+"%') ORDER BY p.codprodu";
                    System.out.print("entra en el segundo ACAA LOS DOS LLENOS");
                }               
            }else{
                if(!producto.equals("")){
                    if(droga.equals("")){
                        sql="SELECT p.codprodu as codprodu, p.descrip as descrip, p.nomprodu as nomprodu, p.costo as costo, p.stock as stock, p.venta as venta, a.nombre as nombre, t.nombre as tnombre, d.nombre as dnombre FROM (SELECT * FROM producto WHERE coalesce(activo,true)) p JOIN marca a ON a.id_marca=p.marca INNER JOIN tipo t ON t.id=p.tipo_id INNER JOIN droga d ON d.id_droga=p.id_droga WHERE codprodu!='5' and UPPER(nomprodu) LIKE UPPER('%"+producto+"%') and UPPER(t.nombre) LIKE UPPER('%"+tipo+"%') and UPPER(a.nombre) LIKE UPPER('%"+marca+"%') and UPPER(p.descrip) LIKE UPPER('%"+observacion+"%') ORDER BY codprodu ";
                        System.out.print("entra en el simple PRODUCTO LLENO");
                    }else{
                        sql="SELECT p.codprodu as codprodu, p.descrip as descrip, p.nomprodu as nomprodu, p.costo as costo, p.stock as stock, p.venta as venta, a.nombre as nombre, t.nombre as tnombre, d.nombre as dnombre FROM (SELECT * FROM producto WHERE coalesce(activo,true)) p inner join marca a on p.marca=a.id_marca INNER JOIN tipo t ON t.id=p.tipo_id INNER JOIN droga d ON d.id_droga=p.id_droga where UPPER(d.nombre) LIKE UPPER('%"+droga+"%') and UPPER(nomprodu) LIKE UPPER('%"+producto+"%') and UPPER(t.nombre) LIKE UPPER('%"+tipo+"%') and UPPER(a.nombre) LIKE UPPER('%"+marca+"%') and UPPER(p.descrip) LIKE UPPER('%"+observacion+"%') ORDER BY p.codprodu";
                        System.out.print("entra en el segundo PRODUCTO LLENO");
                    }
                }else{
                    if(!marca.equals("")){
                        if(droga.equals("")){
                            sql="SELECT p.codprodu as codprodu, p.descrip as descrip, p.nomprodu as nomprodu, p.costo as costo, p.stock as stock, p.venta as venta, a.nombre as nombre, t.nombre as tnombre, d.nombre as dnombre FROM (SELECT * FROM producto WHERE coalesce(activo,true)) p JOIN marca a ON a.id_marca=p.marca INNER JOIN tipo t ON t.id=p.tipo_id INNER JOIN droga d ON d.id_droga=p.id_droga WHERE codprodu!='5' and UPPER(a.nombre) LIKE UPPER('%"+marca+"%') and UPPER(nomprodu) LIKE UPPER('%"+producto+"%') and UPPER(t.nombre) LIKE UPPER('%"+tipo+"%') and UPPER(p.descrip) LIKE UPPER('%"+observacion+"%') ORDER BY codprodu ";
                            System.out.print("entra en el simple TIPO LLENO");
                        }else{
                            sql="SELECT p.codprodu as codprodu, p.descrip as descrip, p.nomprodu as nomprodu, p.costo as costo, p.stock as stock, p.venta as venta, a.nombre as nombre, t.nombre as tnombre, d.nombre as dnombre FROM (SELECT * FROM producto WHERE coalesce(activo,true)) p inner join marca a on p.marca=a.id_marca INNER JOIN tipo t ON t.id=p.tipo_id INNER JOIN droga d ON d.id_droga=p.id_droga where UPPER(d.nombre) LIKE UPPER('%"+droga+"%') and UPPER(a.nombre) LIKE UPPER('%"+marca+"%') and UPPER(nomprodu) LIKE UPPER('%"+producto+"%') and UPPER(a.nombre) LIKE UPPER('%"+marca+"%') and UPPER(p.descrip) LIKE UPPER('%"+observacion+"%') ORDER BY p.codprodu";
                            System.out.print("entra en el segundo TIPO LLENO");
                        }
                    }else{
                        if(!observacion.equals("")){
                            if(droga.equals("")){
                                sql="SELECT p.codprodu as codprodu, p.descrip as descrip, p.nomprodu as nomprodu, p.costo as costo, p.stock as stock, p.venta as venta, a.nombre as nombre, t.nombre as tnombre, d.nombre as dnombre FROM (SELECT * FROM producto WHERE coalesce(activo,true)) p JOIN marca a ON a.id_marca=p.marca INNER JOIN tipo t ON t.id=p.tipo_id INNER JOIN droga d ON d.id_droga=p.id_droga WHERE codprodu!='5' and UPPER(t.nombre) LIKE UPPER('%"+tipo+"%') and UPPER(nomprodu) LIKE UPPER('%"+producto+"%') and UPPER(a.nombre) LIKE UPPER('%"+marca+"%') and UPPER(p.descrip) LIKE UPPER('%"+observacion+"%') ORDER BY codprodu ";
                                System.out.print("entra en el simple TIPO LLENO");
                            }else{
                                sql="SELECT p.codprodu as codprodu, p.descrip as descrip, p.nomprodu as nomprodu, p.costo as costo, p.stock as stock, p.venta as venta, a.nombre as nombre, t.nombre as tnombre, d.nombre as dnombre FROM (SELECT * FROM producto WHERE coalesce(activo,true)) p inner join marca a on p.marca=a.id_marca INNER JOIN tipo t ON t.id=p.tipo_id INNER JOIN droga d ON d.id_droga=p.id_droga where UPPER(t.nombre) LIKE UPPER('%"+tipo+"%') and UPPER(d.nombre) LIKE UPPER('%"+droga+"%') and UPPER(nomprodu) LIKE UPPER('%"+producto+"%') and UPPER(a.nombre) LIKE UPPER('%"+marca+"%') and UPPER(p.descrip) LIKE UPPER('%"+observacion+"%') ORDER BY p.codprodu";
                                System.out.print("entra en el segundo TIPO LLENO");
                            }
                        }else{
                            if(droga.equals("")){
                                sql="SELECT p.codprodu as codprodu, p.descrip as descrip, p.nomprodu as nomprodu, p.costo as costo, p.stock as stock, p.venta as venta, a.nombre as nombre, t.nombre as tnombre, d.nombre as dnombre FROM (SELECT * FROM producto WHERE coalesce(activo,true)) p JOIN marca a ON a.id_marca=p.marca INNER JOIN tipo t ON t.id=p.tipo_id INNER JOIN droga d ON d.id_droga=p.id_droga WHERE codprodu!='5' and UPPER(t.nombre) LIKE UPPER('%"+tipo+"%') and UPPER(nomprodu) LIKE UPPER('%"+producto+"%') and UPPER(a.nombre) LIKE UPPER('%"+marca+"%') and UPPER(p.descrip) LIKE UPPER('%"+observacion+"%') ORDER BY codprodu ";
                                System.out.print("entra en el simple TIPO LLENO");
                            }else{
                                sql="SELECT p.codprodu as codprodu, p.descrip as descrip, p.nomprodu as nomprodu, p.costo as costo, p.stock as stock, p.venta as venta, a.nombre as nombre, t.nombre as tnombre, d.nombre as dnombre FROM (SELECT * FROM producto WHERE coalesce(activo,true)) p inner join marca a on p.marca=a.id_marca INNER JOIN tipo t ON t.id=p.tipo_id INNER JOIN droga d ON d.id_droga=p.id_droga where UPPER(t.nombre) LIKE UPPER('%"+tipo+"%') and UPPER(d.nombre) LIKE UPPER('%"+droga+"%') and UPPER(nomprodu) LIKE UPPER('%"+producto+"%') and UPPER(a.nombre) LIKE UPPER('%"+marca+"%') and UPPER(p.descrip) LIKE UPPER('%"+observacion+"%') ORDER BY p.codprodu";
                                System.out.print("entra en el segundo TIPO LLENO");
                            }
                        }
                        
                    }
                }
                
            }        
              
        }              
        model = new DefaultTableModel (null, titulos){
        @Override
        public boolean isCellEditable(int row, int col)
        {
            return false;
        }
        };
        conectar cc = new conectar();
        Connection cn = cc.conexion();
        try{                 
                Statement st = cn.createStatement();
                ResultSet rs = st.executeQuery(sql);
                System.out.print(sql);
               DecimalFormat formateador = new DecimalFormat("###,###");
                while(rs.next()){
                    registros[0] = rs.getString("codprodu");
                    registros[1] = rs.getString("nomprodu");
                    registros[2] = formateador.format(Integer.parseInt(rs.getString("costo")));
                    contador=contador+1;
                    aux1 =Integer.parseInt(rs.getString("costo"))*Double.parseDouble(rs.getString("stock"));
                    sumacompra=sumacompra+aux1;                   
                    registros[3] = formateador.format(Integer.parseInt(rs.getString("venta")));   
                    aux2=Integer.parseInt(rs.getString("venta"))*Double.parseDouble(rs.getString("stock"));
                    sumaventa=sumaventa+aux2;
                    registros[3] = formateador.format(Integer.parseInt(rs.getString("venta")));       
                    registros[4] = formateador.format(Double.parseDouble(rs.getString("stock")));   
//                    sql2="SELECT * FROM marca where id_marca='"+rs.getString("marca")+"'";
//                    st = cn.createStatement();
//                    ResultSet bs = st.executeQuery(sql2);
//                    while(bs.next()){
                        registros[5] = rs.getString("nombre");                       
//                    }
                    //registros[5] = rs.getString("estante");                       
//                    sql1="SELECT * FROM tipo where id='"+rs.getString("tipo_id")+"'";
//                    System.out.print(sql1);
//                    st = cn.createStatement();
//                    ResultSet as = st.executeQuery(sql1);
//                    while(as.next()){
                        registros[6] = rs.getString("tnombre");                       
                        registros[7] = rs.getString("dnombre"); 
                        registros[8] = rs.getString("descrip"); 
//                    }                                      
                    model.addRow(registros);                                                                 
                    //JTableHeader header = tablausu.getTableHeader();

                    //header.setForeground(Color.yellow);
                }                
                //nroproductos.setText(formateador.format(contador));
                //montocompra.setText(formateador.format(sumacompra));
                //montoventa.setText(formateador.format(sumaventa));
                tablaproveedor.setModel(model);
                tablaproveedor.getColumnModel().getColumn(0).setPreferredWidth(50);
                tablaproveedor.getColumnModel().getColumn(1).setPreferredWidth(300);
                tablaproveedor.getColumnModel().getColumn(2).setPreferredWidth(50);
                tablaproveedor.getColumnModel().getColumn(3).setPreferredWidth(50);
                tablaproveedor.getColumnModel().getColumn(4).setPreferredWidth(50);
                tablaproveedor.getColumnModel().getColumn(5).setPreferredWidth(100);
                tablaproveedor.getColumnModel().getColumn(6).setPreferredWidth(100);
                tablaproveedor.getColumnModel().getColumn(7).setPreferredWidth(100);
                tablaproveedor.getColumnModel().getColumn(8).setPreferredWidth(200);
                model.fireTableDataChanged();  
                cn.close();
        }catch(SQLException ex){
                        JOptionPane.showMessageDialog(null, "");
        } 
        //view.setEnabled(false);
        //delete.setEnabled(false);
        
    }
    void buscarobser(String observacion, String producto, String marca, String tipo, String droga){
        String [] titulos ={"Cod","Nombre","P. Costo","P. Venta", "Stock","Marca", "Tipo", "Lote", "Observacion"};
        String [] registros = new String[9];
        String sql, sql1, sql2;
        Double contador=0.0, sumacompra=0.0, sumaventa=0.0, aux1=0.0,aux2=0.0;
        if(marca.equals("") && producto.equals("") && tipo.equals("") && droga.equals("")){
                if(observacion.equals("")){
                    sql="SELECT p.codprodu as codprodu, p.descrip as descrip, p.nomprodu as nomprodu, p.costo as costo, p.stock as stock, p.venta as venta, a.nombre as nombre, t.nombre as tnombre, d.nombre dnombre FROM (SELECT * FROM producto WHERE coalesce(activo,true)) p JOIN marca a ON a.id_marca=p.marca INNER JOIN tipo t ON t.id=p.tipo_id INNER JOIN droga d ON d.id_droga=p.id_droga WHERE codprodu!='5' ORDER BY codprodu ";
                    System.out.print("entra en el simple LOS DOS VACIOS");
                }else{
                     sql="SELECT p.codprodu as codprodu, p.descrip as descrip, p.nomprodu as nomprodu, p.costo as costo, p.stock as stock, p.venta as venta, a.nombre as nombre, t.nombre as tnombre, d.nombre as dnombre FROM (SELECT * FROM producto WHERE coalesce(activo,true)) p inner join marca a on p.marca=a.id_marca INNER JOIN droga d ON d.id_droga=p.id_droga INNER JOIN tipo t ON t.id=p.tipo_id where UPPER(p.descrip) LIKE UPPER('%"+observacion+"%') ORDER BY p.codprodu";
                    System.out.print("entra en el segundo LOS DOS VACIOS");
                }              
        }else{
            if(!producto.equals("") && !marca.equals("")&& !tipo.equals("") && !droga.equals("")){
                if(observacion.equals("")){
                    sql="SELECT p.codprodu as codprodu, p.descrip as descrip, p.nomprodu as nomprodu, p.costo as costo, p.stock as stock, p.venta as venta, a.nombre as nombre, t.nombre as tnombre, d.nombre as dnombre FROM (SELECT * FROM producto WHERE coalesce(activo,true)) p JOIN marca a ON a.id_marca=p.marca INNER JOIN tipo t ON t.id=p.tipo_id INNER JOIN droga d ON d.id_droga=p.id_droga WHERE codprodu!='5' and UPPER(nomprodu) LIKE UPPER('%"+producto+"%') and UPPER(a.nombre) LIKE UPPER('%"+marca+"%') and UPPER(t.nombre) LIKE UPPER('%"+tipo+"%') and UPPER(d.nombre) LIKE UPPER('%"+droga+"%') ORDER BY codprodu ";
                    System.out.print("entra en el simple LOS DOS LLENOS");
                }else{
                     sql="SELECT p.codprodu as codprodu, p.descrip as descrip, p.nomprodu as nomprodu, p.costo as costo, p.stock as stock, p.venta as venta, a.nombre as nombre, t.nombre as tnombre, d.nombre as dnombre FROM (SELECT * FROM producto WHERE coalesce(activo,true)) p inner join marca a on p.marca=a.id_marca INNER JOIN tipo t ON t.id=p.tipo_id INNER JOIN droga d ON d.id_droga=p.id_droga where UPPER(a.nombre) LIKE UPPER('%"+marca+"%') and UPPER(nomprodu) LIKE UPPER('%"+producto+"%') and UPPER(t.nombre) LIKE UPPER('%"+tipo+"%') and UPPER(d.nombre) LIKE UPPER('%"+droga+"%') and UPPER(p.descrip) LIKE UPPER('%"+observacion+"%') ORDER BY p.codprodu";
                    System.out.print("entra en el segundo ACAA LOS DOS LLENOS");
                }               
            }else{
                if(!producto.equals("")){
                    if(observacion.equals("")){
                        sql="SELECT p.codprodu as codprodu, p.descrip as descrip, p.nomprodu as nomprodu, p.costo as costo, p.stock as stock, p.venta as venta, a.nombre as nombre, t.nombre as tnombre, d.nombre as dnombre FROM (SELECT * FROM producto WHERE coalesce(activo,true)) p JOIN marca a ON a.id_marca=p.marca INNER JOIN tipo t ON t.id=p.tipo_id INNER JOIN droga d ON d.id_droga=p.id_droga WHERE codprodu!='5' and UPPER(nomprodu) LIKE UPPER('%"+producto+"%') and UPPER(t.nombre) LIKE UPPER('%"+tipo+"%') and UPPER(a.nombre) LIKE UPPER('%"+marca+"%') and UPPER(d.droga) LIKE UPPER('%"+droga+"%') ORDER BY codprodu ";
                        System.out.print("entra en el simple PRODUCTO LLENO");
                    }else{
                        sql="SELECT p.codprodu as codprodu, p.descrip as descrip, p.nomprodu as nomprodu, p.costo as costo, p.stock as stock, p.venta as venta, a.nombre as nombre, t.nombre as tnombre, d.nombre as dnombre FROM (SELECT * FROM producto WHERE coalesce(activo,true)) p inner join marca a on p.marca=a.id_marca INNER JOIN tipo t ON t.id=p.tipo_id INNER JOIN droga d ON d.id_droga=p.id_droga where UPPER(d.nombre) LIKE UPPER('%"+droga+"%') and UPPER(nomprodu) LIKE UPPER('%"+producto+"%') and UPPER(t.nombre) LIKE UPPER('%"+tipo+"%') and UPPER(a.nombre) LIKE UPPER('%"+marca+"%') and UPPER(p.descrip) LIKE UPPER('%"+observacion+"%') ORDER BY p.codprodu";
                        System.out.print("entra en el segundo PRODUCTO LLENO");
                    }
                }else{
                    if(!marca.equals("")){
                        if(observacion.equals("")){
                            sql="SELECT p.codprodu as codprodu, p.descrip as descrip, p.nomprodu as nomprodu, p.costo as costo, p.stock as stock, p.venta as venta, a.nombre as nombre, t.nombre as tnombre, d.nombre as dnombre FROM (SELECT * FROM producto WHERE coalesce(activo,true)) p JOIN marca a ON a.id_marca=p.marca INNER JOIN tipo t ON t.id=p.tipo_id INNER JOIN droga d ON d.id_droga=p.id_droga WHERE codprodu!='5' and UPPER(a.nombre) LIKE UPPER('%"+marca+"%') and UPPER(nomprodu) LIKE UPPER('%"+producto+"%') and UPPER(t.nombre) LIKE UPPER('%"+tipo+"%') and UPPER(d.droga) LIKE UPPER('%"+droga+"%') ORDER BY codprodu ";
                            System.out.print("entra en el simple TIPO LLENO");
                        }else{
                            sql="SELECT p.codprodu as codprodu, p.descrip as descrip, p.nomprodu as nomprodu, p.costo as costo, p.stock as stock, p.venta as venta, a.nombre as nombre, t.nombre as tnombre, d.nombre as dnombre FROM (SELECT * FROM producto WHERE coalesce(activo,true)) p inner join marca a on p.marca=a.id_marca INNER JOIN tipo t ON t.id=p.tipo_id INNER JOIN droga d ON d.id_droga=p.id_droga where UPPER(d.nombre) LIKE UPPER('%"+droga+"%') and UPPER(a.nombre) LIKE UPPER('%"+marca+"%') and UPPER(nomprodu) LIKE UPPER('%"+producto+"%') and UPPER(a.nombre) LIKE UPPER('%"+marca+"%') and UPPER(p.descrip) LIKE UPPER('%"+observacion+"%') ORDER BY p.codprodu";
                            System.out.print("entra en el segundo TIPO LLENO");
                        }
                    }else{
                        if(!droga.equals("")){
                            if(observacion.equals("")){
                                sql="SELECT p.codprodu as codprodu, p.descrip as descrip, p.nomprodu as nomprodu, p.costo as costo, p.stock as stock, p.venta as venta, a.nombre as nombre, t.nombre as tnombre, d.nombre as dnombre FROM (SELECT * FROM producto WHERE coalesce(activo,true)) p JOIN marca a ON a.id_marca=p.marca INNER JOIN tipo t ON t.id=p.tipo_id INNER JOIN droga d ON d.id_droga=p.id_droga WHERE codprodu!='5' and UPPER(t.nombre) LIKE UPPER('%"+tipo+"%') and UPPER(nomprodu) LIKE UPPER('%"+producto+"%') and UPPER(a.nombre) LIKE UPPER('%"+marca+"%') and UPPER(d.nombre) LIKE UPPER('%"+droga+"%') ORDER BY codprodu ";
                                System.out.print("entra en el simple TIPO LLENO");
                            }else{
                                sql="SELECT p.codprodu as codprodu, p.descrip as descrip, p.nomprodu as nomprodu, p.costo as costo, p.stock as stock, p.venta as venta, a.nombre as nombre, t.nombre as tnombre, d.nombre as dnombre FROM (SELECT * FROM producto WHERE coalesce(activo,true)) p inner join marca a on p.marca=a.id_marca INNER JOIN tipo t ON t.id=p.tipo_id INNER JOIN droga d ON d.id_droga=p.id_droga where UPPER(t.nombre) LIKE UPPER('%"+tipo+"%') and UPPER(d.nombre) LIKE UPPER('%"+droga+"%') and UPPER(nomprodu) LIKE UPPER('%"+producto+"%') and UPPER(a.nombre) LIKE UPPER('%"+marca+"%') and UPPER(p.descrip) LIKE UPPER('%"+observacion+"%') ORDER BY p.codprodu";
                                System.out.print("entra en el segundo TIPO LLENO");
                            }
                        }else{
                            if(observacion.equals("")){
                                sql="SELECT p.codprodu as codprodu, p.descrip as descrip, p.nomprodu as nomprodu, p.costo as costo, p.stock as stock, p.venta as venta, a.nombre as nombre, t.nombre as tnombre, d.nombre as dnombre FROM (SELECT * FROM producto WHERE coalesce(activo,true)) p JOIN marca a ON a.id_marca=p.marca INNER JOIN tipo t ON t.id=p.tipo_id INNER JOIN droga d ON d.id_droga=p.id_droga WHERE codprodu!='5' and UPPER(t.nombre) LIKE UPPER('%"+tipo+"%') and UPPER(nomprodu) LIKE UPPER('%"+producto+"%') and UPPER(a.nombre) LIKE UPPER('%"+marca+"%') and UPPER(d.nombre) LIKE UPPER('%"+droga+"%') ORDER BY codprodu ";
                                System.out.print("entra en el simple TIPO LLENO");
                            }else{
                                sql="SELECT p.codprodu as codprodu, p.descrip as descrip, p.nomprodu as nomprodu, p.costo as costo, p.stock as stock, p.venta as venta, a.nombre as nombre, t.nombre as tnombre, d.nombre as dnombre FROM (SELECT * FROM producto WHERE coalesce(activo,true)) p inner join marca a on p.marca=a.id_marca INNER JOIN tipo t ON t.id=p.tipo_id INNER JOIN droga d ON d.id_droga=p.id_droga where UPPER(t.nombre) LIKE UPPER('%"+tipo+"%') and UPPER(d.nombre) LIKE UPPER('%"+droga+"%') and UPPER(nomprodu) LIKE UPPER('%"+producto+"%') and UPPER(a.nombre) LIKE UPPER('%"+marca+"%') and UPPER(p.descrip) LIKE UPPER('%"+observacion+"%') ORDER BY p.codprodu";
                                System.out.print("entra en el segundo TIPO LLENO");
                            }
                        }
                        
                    }
                }
                
            }        
              
        }              
        model = new DefaultTableModel (null, titulos){
        @Override
        public boolean isCellEditable(int row, int col)
        {
            return false;
        }
        };
        conectar cc = new conectar();
        Connection cn = cc.conexion();
        try{                 
                Statement st = cn.createStatement();
                ResultSet rs = st.executeQuery(sql);
                System.out.print(sql);
               DecimalFormat formateador = new DecimalFormat("###,###");
                while(rs.next()){
                    registros[0] = rs.getString("codprodu");
                    registros[1] = rs.getString("nomprodu");
                    registros[2] = formateador.format(Integer.parseInt(rs.getString("costo")));
                    contador=contador+1;
                    aux1 =Integer.parseInt(rs.getString("costo"))*Double.parseDouble(rs.getString("stock"));
                    sumacompra=sumacompra+aux1;                   
                    registros[3] = formateador.format(Integer.parseInt(rs.getString("venta")));   
                    aux2=Integer.parseInt(rs.getString("venta"))*Double.parseDouble(rs.getString("stock"));
                    sumaventa=sumaventa+aux2;
                    registros[3] = formateador.format(Integer.parseInt(rs.getString("venta")));       
                    registros[4] = formateador.format(Double.parseDouble(rs.getString("stock")));   
//                    sql2="SELECT * FROM marca where id_marca='"+rs.getString("marca")+"'";
//                    st = cn.createStatement();
//                    ResultSet bs = st.executeQuery(sql2);
//                    while(bs.next()){
                        registros[5] = rs.getString("nombre");                       
//                    }
                    //registros[5] = rs.getString("estante");                       
//                    sql1="SELECT * FROM tipo where id='"+rs.getString("tipo_id")+"'";
//                    System.out.print(sql1);
//                    st = cn.createStatement();
//                    ResultSet as = st.executeQuery(sql1);
//                    while(as.next()){
                        registros[6] = rs.getString("tnombre");                       
                        registros[7] = rs.getString("dnombre"); 
                        registros[8] = rs.getString("descrip"); 
//                    }                                      
                    model.addRow(registros);                                                                 
                    //JTableHeader header = tablausu.getTableHeader();

                    //header.setForeground(Color.yellow);
                }                
                //nroproductos.setText(formateador.format(contador));
                //montocompra.setText(formateador.format(sumacompra));
                //montoventa.setText(formateador.format(sumaventa));
                tablaproveedor.setModel(model);
                tablaproveedor.getColumnModel().getColumn(0).setPreferredWidth(50);
                tablaproveedor.getColumnModel().getColumn(1).setPreferredWidth(300);
                tablaproveedor.getColumnModel().getColumn(2).setPreferredWidth(50);
                tablaproveedor.getColumnModel().getColumn(3).setPreferredWidth(50);
                tablaproveedor.getColumnModel().getColumn(4).setPreferredWidth(50);
                tablaproveedor.getColumnModel().getColumn(5).setPreferredWidth(100);
                tablaproveedor.getColumnModel().getColumn(6).setPreferredWidth(100);
                tablaproveedor.getColumnModel().getColumn(7).setPreferredWidth(100);
                tablaproveedor.getColumnModel().getColumn(8).setPreferredWidth(200);
                model.fireTableDataChanged();  
                cn.close();
        }catch(SQLException ex){
                        JOptionPane.showMessageDialog(null, "");
        } 
        //view.setEnabled(false);
        //delete.setEnabled(false);
        
    }
    void buscarmarca(String valor, String nombre, String tipo, String droga, String observacion){
        String [] titulos ={"Cod","Nombre","P. Costo","P. Venta", "Stock","Marca", "Tipo", "Lote", "Observacion"};
        String [] registros = new String[9];
        String sql, sql1, sql2;
        if(nombre.equals("") && tipo.equals("") && droga.equals("") && observacion.equals("")){
                if(valor.equals("")){
                    sql="SELECT p.codprodu as codprodu, p.descrip as descrip, p.nomprodu as nomprodu, p.costo as costo, p.stock as stock, p.venta as venta, a.nombre as nombre, t.nombre as tnombre, d.nombre dnombre FROM (SELECT * FROM producto WHERE coalesce(activo,true)) p JOIN marca a ON a.id_marca=p.marca INNER JOIN tipo t ON t.id=p.tipo_id INNER JOIN droga d ON d.id_droga=p.id_droga WHERE codprodu!='5' ORDER BY codprodu ";
                    System.out.print("entra en el simple LOS DOS VACIOS");
                }else{
                     sql="SELECT p.codprodu as codprodu, p.descrip as descrip, p.nomprodu as nomprodu, p.costo as costo, p.stock as stock, p.venta as venta, a.nombre as nombre, t.nombre as tnombre, d.nombre as dnombre FROM (SELECT * FROM producto WHERE coalesce(activo,true)) p inner join marca a on p.marca=a.id_marca INNER JOIN droga d ON d.id_droga=p.id_droga INNER JOIN tipo t ON t.id=p.tipo_id where UPPER(a.nombre) LIKE UPPER('%"+valor+"%') ORDER BY p.codprodu";
                    System.out.print("entra en el segundo LOS DOS VACIOS");
                }              
        }else{
            if(!nombre.equals("") && !tipo.equals("")&& !droga.equals("") && !observacion.equals("")){
                if(valor.equals("")){
                    sql="SELECT p.codprodu as codprodu, p.descrip as descrip, p.nomprodu as nomprodu, p.costo as costo, p.stock as stock, p.venta as venta, a.nombre as nombre, t.nombre as tnombre, d.nombre as dnombre FROM (SELECT * FROM producto WHERE coalesce(activo,true)) p JOIN marca a ON a.id_marca=p.marca INNER JOIN tipo t ON t.id=p.tipo_id INNER JOIN droga d ON d.id_droga=p.id_droga WHERE codprodu!='5' and UPPER(nomprodu) LIKE UPPER('%"+nombre+"%') and UPPER(t.nombre) LIKE UPPER('%"+tipo+"%') and UPPER(d.nombre) LIKE UPPER('%"+droga+"%') and UPPER(p.descrip) LIKE UPPER('%"+observacion+"%') ORDER BY codprodu ";
                    System.out.print("entra en el simple LOS DOS LLENOS");
                }else{
                     sql="SELECT p.codprodu as codprodu, p.descrip as descrip, p.nomprodu as nomprodu, p.costo as costo, p.stock as stock, p.venta as venta, a.nombre as nombre, t.nombre as tnombre, d.nombre as dnombre FROM (SELECT * FROM producto WHERE coalesce(activo,true)) p inner join marca a on p.marca=a.id_marca INNER JOIN tipo t ON t.id=p.tipo_id INNER JOIN droga d ON d.id_droga=p.id_droga where UPPER(a.nombre) LIKE UPPER('%"+valor+"%') and UPPER(nomprodu) LIKE UPPER('%"+nombre+"%') and UPPER(t.nombre) LIKE UPPER('%"+tipo+"%') and UPPER(d.nombre) LIKE UPPER('%"+droga+"%') and UPPER(p.descrip) LIKE UPPER('%"+observacion+"%') ORDER BY p.codprodu";
                    System.out.print("entra en el segundo ACAA LOS DOS LLENOS");
                }               
            }else{
                if(!nombre.equals("")){
                    if(valor.equals("")){
                        sql="SELECT p.codprodu as codprodu, p.descrip as descrip, p.nomprodu as nomprodu, p.costo as costo, p.stock as stock, p.venta as venta, a.nombre as nombre, t.nombre as tnombre, d.nombre as dnombre FROM (SELECT * FROM producto WHERE coalesce(activo,true)) p JOIN marca a ON a.id_marca=p.marca INNER JOIN tipo t ON t.id=p.tipo_id INNER JOIN droga d ON d.id_droga=p.id_droga WHERE codprodu!='5' and UPPER(nomprodu) LIKE UPPER('%"+nombre+"%') and UPPER(d.nombre) LIKE UPPER('%"+droga+"%') and UPPER(t.nombre) LIKE UPPER('%"+tipo+"%') and UPPER(p.descrip) LIKE UPPER('%"+observacion+"%') ORDER BY codprodu ";
                        System.out.print("entra en el simple PRODUCTO LLENO");
                    }else{
                        sql="SELECT p.codprodu as codprodu, p.descrip as descrip, p.nomprodu as nomprodu, p.costo as costo, p.stock as stock, p.venta as venta, a.nombre as nombre, t.nombre as tnombre, d.nombre as dnombre FROM (SELECT * FROM producto WHERE coalesce(activo,true)) p inner join marca a on p.marca=a.id_marca INNER JOIN tipo t ON t.id=p.tipo_id INNER JOIN droga d ON d.id_droga=p.id_droga where UPPER(a.nombre) LIKE UPPER('%"+valor+"%') and UPPER(nomprodu) LIKE UPPER('%"+nombre+"%') and UPPER(d.nombre) LIKE UPPER('%"+droga+"%') and UPPER(t.nombre) LIKE UPPER('%"+tipo+"%') and UPPER(p.descrip) LIKE UPPER('%"+observacion+"%') ORDER BY p.codprodu";
                        System.out.print("entra en el segundo PRODUCTO LLENO");
                    }
                }else{
                    if(!tipo.equals("")){
                        if(valor.equals("")){
                            sql="SELECT p.codprodu as codprodu, p.descrip as descrip, p.nomprodu as nomprodu, p.costo as costo, p.stock as stock, p.venta as venta, a.nombre as nombre, t.nombre as tnombre, d.nombre as dnombre FROM (SELECT * FROM producto WHERE coalesce(activo,true)) p JOIN marca a ON a.id_marca=p.marca INNER JOIN tipo t ON t.id=p.tipo_id INNER JOIN droga d ON d.id_droga=p.id_droga WHERE codprodu!='5' and UPPER(t.nombre) LIKE UPPER('%"+tipo+"%') and UPPER(nomprodu) LIKE UPPER('%"+nombre+"%') and UPPER(d.nombre) LIKE UPPER('%"+droga+"%') and UPPER(p.descrip) LIKE UPPER('%"+observacion+"%') ORDER BY codprodu ";
                            System.out.print("entra en el simple TIPO LLENO");
                        }else{
                            sql="SELECT p.codprodu as codprodu, p.descrip as descrip, p.nomprodu as nomprodu, p.costo as costo, p.stock as stock, p.venta as venta, a.nombre as nombre, t.nombre as tnombre, d.nombre as dnombre FROM (SELECT * FROM producto WHERE coalesce(activo,true)) p inner join marca a on p.marca=a.id_marca INNER JOIN tipo t ON t.id=p.tipo_id INNER JOIN droga d ON d.id_droga=p.id_droga where UPPER(a.nombre) LIKE UPPER('%"+valor+"%') and UPPER(t.nombre) LIKE UPPER('%"+tipo+"%') and UPPER(nomprodu) LIKE UPPER('%"+nombre+"%') and UPPER(d.nombre) LIKE UPPER('%"+droga+"%') and UPPER(p.descrip) LIKE UPPER('%"+observacion+"%') ORDER BY p.codprodu";
                            System.out.print("entra en el segundo TIPO LLENO");
                        }
                    }else{
                        if(!observacion.equals("")){
                            if(valor.equals("")){
                            sql="SELECT p.codprodu as codprodu, p.descrip as descrip, p.nomprodu as nomprodu, p.costo as costo, p.stock as stock, p.venta as venta, a.nombre as nombre, t.nombre as tnombre, d.nombre as dnombre FROM (SELECT * FROM producto WHERE coalesce(activo,true)) p JOIN marca a ON a.id_marca=p.marca INNER JOIN tipo t ON t.id=p.tipo_id INNER JOIN droga d ON d.id_droga=p.id_droga WHERE codprodu!='5' and UPPER(d.nombre) LIKE UPPER('%"+droga+"%') and UPPER(nomprodu) LIKE UPPER('%"+nombre+"%') and UPPER(t.nombre) LIKE UPPER('%"+tipo+"%') and UPPER(p.descrip) LIKE UPPER('%"+observacion+"%') ORDER BY codprodu ";
                            System.out.print("entra en el simple TIPO LLENO");
                        }else{
                            sql="SELECT p.codprodu as codprodu, p.descrip as descrip, p.nomprodu as nomprodu, p.costo as costo, p.stock as stock, p.venta as venta, a.nombre as nombre, t.nombre as tnombre, d.nombre as dnombre FROM (SELECT * FROM producto WHERE coalesce(activo,true)) p inner join marca a on p.marca=a.id_marca INNER JOIN tipo t ON t.id=p.tipo_id INNER JOIN droga d ON d.id_droga=p.id_droga where UPPER(a.nombre) LIKE UPPER('%"+valor+"%') and UPPER(d.nombre) LIKE UPPER('%"+droga+"%') and UPPER(nomprodu) LIKE UPPER('%"+nombre+"%') and UPPER(t.nombre) LIKE UPPER('%"+tipo+"%') and UPPER(p.descrip) LIKE UPPER('%"+observacion+"%') ORDER BY p.codprodu";
                            System.out.print("entra en el segundo TIPO LLENO");
                        }
                        }else{
                            if(valor.equals("")){
                                sql="SELECT p.codprodu as codprodu, p.descrip as descrip, p.nomprodu as nomprodu, p.costo as costo, p.stock as stock, p.venta as venta, a.nombre as nombre, t.nombre as tnombre, d.nombre as dnombre FROM (SELECT * FROM producto WHERE coalesce(activo,true)) p JOIN marca a ON a.id_marca=p.marca INNER JOIN tipo t ON t.id=p.tipo_id INNER JOIN droga d ON d.id_droga=p.id_droga WHERE codprodu!='5' and UPPER(d.nombre) LIKE UPPER('%"+droga+"%') and UPPER(nomprodu) LIKE UPPER('%"+nombre+"%') and UPPER(t.nombre) LIKE UPPER('%"+tipo+"%') ORDER BY codprodu ";
                                System.out.print("entra en el simple TIPO LLENO");
                             }else{
                                sql="SELECT p.codprodu as codprodu, p.descrip as descrip, p.nomprodu as nomprodu, p.costo as costo, p.stock as stock, p.venta as venta, a.nombre as nombre, t.nombre as tnombre, d.nombre as dnombre FROM (SELECT * FROM producto WHERE coalesce(activo,true)) p inner join marca a on p.marca=a.id_marca INNER JOIN tipo t ON t.id=p.tipo_id INNER JOIN droga d ON d.id_droga=p.id_droga where UPPER(a.nombre) LIKE UPPER('%"+valor+"%') and UPPER(d.nombre) LIKE UPPER('%"+droga+"%') and UPPER(nomprodu) LIKE UPPER('%"+nombre+"%') and UPPER(t.nombre) LIKE UPPER('%"+tipo+"%') ORDER BY p.codprodu";
                                System.out.print("entra en el segundo TIPO LLENO");
                            }
                        }
                        
                    }
                }
                
            }        
              
        }                
        model = new DefaultTableModel (null, titulos);        
        conectar cc = new conectar();
        Connection cn = cc.conexion();
        try{                 
                Statement st = cn.createStatement();
                ResultSet rs = st.executeQuery(sql);
                System.out.print(sql);
               DecimalFormat formateador = new DecimalFormat("###,###");
                while(rs.next()){
                    registros[0] = rs.getString("codprodu");
                    registros[1] = rs.getString("nomprodu");
                    registros[2] = formateador.format(Integer.parseInt(rs.getString("costo")));
                    registros[3] = formateador.format(Integer.parseInt(rs.getString("venta")));       
                    registros[4] = formateador.format(Double.parseDouble(rs.getString("stock")));   
//                    sql2="SELECT * FROM marca where id_marca='"+rs.getString("marca")+"'";
//                    st = cn.createStatement();
//                    ResultSet bs = st.executeQuery(sql2);
//                    while(bs.next()){
                    registros[5] = rs.getString("nombre");                       
//                    }
                    //registros[5] = rs.getString("estante");                       
//                    sql1="SELECT * FROM tipo where id='"+rs.getString("tipo_id")+"'";
//                    System.out.print(sql1);
//                    st = cn.createStatement();
//                    ResultSet as = st.executeQuery(sql1);
//                    while(as.next()){
                    registros[6] = rs.getString("tnombre");
                    registros[7] = rs.getString("dnombre");
                    registros[8] = rs.getString("descrip");
//                    }                                       
                    model.addRow(registros);                                                                 
                    //JTableHeader header = tablausu.getTableHeader();
                    //header.setForeground(Color.yellow);
                }                
                tablaproveedor.setModel(model);   
                tablaproveedor.getColumnModel().getColumn(0).setPreferredWidth(50);
                tablaproveedor.getColumnModel().getColumn(1).setPreferredWidth(300);
                tablaproveedor.getColumnModel().getColumn(2).setPreferredWidth(50);
                tablaproveedor.getColumnModel().getColumn(3).setPreferredWidth(50);
                tablaproveedor.getColumnModel().getColumn(4).setPreferredWidth(50);
                tablaproveedor.getColumnModel().getColumn(5).setPreferredWidth(100);
                tablaproveedor.getColumnModel().getColumn(6).setPreferredWidth(100);
                tablaproveedor.getColumnModel().getColumn(7).setPreferredWidth(100);
                tablaproveedor.getColumnModel().getColumn(8).setPreferredWidth(200);
                model.fireTableDataChanged();  
                cn.close();
        }catch(SQLException ex){
                        JOptionPane.showMessageDialog(null, "");
        }
}
    
    public static void model(DefaultTableModel modelo){
        tablaproveedor.setModel(modelo);
        modelo.fireTableDataChanged();   
        tablaproveedor.repaint();
        System.out.print("hola");
    }    
    public class MiRender extends DefaultTableCellRenderer
    {
       public Component getTableCellRendererComponent(JTable table,
          Object value,
          boolean isSelected,
          boolean hasFocus,
          int row,
          int column)
       {
          super.getTableCellRendererComponent (table, value, isSelected, hasFocus, row, column);
          int FilaSelec = tablaproveedor.getSelectedRow();
             this.setHorizontalAlignment(javax.swing.SwingConstants.CENTER);                   
          return this;
       }
    }
    /**
     * This method is called from within the constructor to initialize the form.
     * WARNING: Do NOT modify this code. The content of this method is always
     * regenerated by the Form Editor.
     */
    @SuppressWarnings("unchecked")
    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {

        jScrollPane1 = new javax.swing.JScrollPane();
        tablaproveedor = new javax.swing.JTable();
        buscartxt = new javax.swing.JTextField();
        jLabel1 = new javax.swing.JLabel();
        search = new javax.swing.JLabel();
        buscartxt1 = new javax.swing.JTextField();
        jLabel3 = new javax.swing.JLabel();
        jLabel4 = new javax.swing.JLabel();
        buscartxt2 = new javax.swing.JTextField();
        buscardroga = new javax.swing.JTextField();
        jLabel6 = new javax.swing.JLabel();
        buscarobser = new javax.swing.JTextField();
        fondo = new javax.swing.JLabel();
        menu = new javax.swing.JMenuBar();
        jMenu1 = new javax.swing.JMenu();
        jSeparator5 = new javax.swing.JPopupMenu.Separator();
        jMenuItem4 = new javax.swing.JMenuItem();

        setDefaultCloseOperation(javax.swing.WindowConstants.DISPOSE_ON_CLOSE);
        setResizable(false);
        addWindowListener(new java.awt.event.WindowAdapter() {
            public void windowOpened(java.awt.event.WindowEvent evt) {
                // Forzamos un repintado apenas la ventana termina de abrirse: en algunos
                // entornos (drivers de video/D3D en Windows) el primer pintado de los
                // componentes estilizados no se completa hasta que ocurre un repintado
                // adicional, y esto evita depender de que el usuario pase el mouse encima.
                javax.swing.SwingUtilities.invokeLater(new Runnable() {
                    public void run() {
                        getContentPane().repaint();
                    }
                });
            }
            public void windowClosed(java.awt.event.WindowEvent evt) {
                formWindowClosed(evt);
            }
            public void windowClosing(java.awt.event.WindowEvent evt) {
                formWindowClosing(evt);
            }
            public void windowIconified(java.awt.event.WindowEvent evt) {
                formWindowIconified(evt);
            }
        });
        addComponentListener(new java.awt.event.ComponentAdapter() {
            public void componentHidden(java.awt.event.ComponentEvent evt) {
                formComponentHidden(evt);
            }
        });
        getContentPane().setLayout(new org.netbeans.lib.awtextra.AbsoluteLayout());

        tablaproveedor.setBackground(new java.awt.Color(0, 102, 153));
        tablaproveedor.setFont(new java.awt.Font("Khmer UI", 1, 11)); // NOI18N
        tablaproveedor.setForeground(new java.awt.Color(240, 240, 240));
        tablaproveedor.setModel(new javax.swing.table.DefaultTableModel(
            new Object [][] {
                {},
                {},
                {},
                {}
            },
            new String [] {

            }
        ));
        tablaproveedor.setSelectionBackground(new java.awt.Color(0, 0, 0));
        tablaproveedor.addMouseListener(new java.awt.event.MouseAdapter() {
            public void mouseClicked(java.awt.event.MouseEvent evt) {
                tablaproveedorMouseClicked(evt);
            }
        });
        tablaproveedor.addKeyListener(new java.awt.event.KeyAdapter() {
            public void keyPressed(java.awt.event.KeyEvent evt) {
                tablaproveedorKeyPressed(evt);
            }
        });
        jScrollPane1.setViewportView(tablaproveedor);

        getContentPane().add(jScrollPane1, new org.netbeans.lib.awtextra.AbsoluteConstraints(30, 80, 1020, 390));

        buscartxt.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                buscartxtActionPerformed(evt);
            }
        });
        buscartxt.addKeyListener(new java.awt.event.KeyAdapter() {
            public void keyReleased(java.awt.event.KeyEvent evt) {
                buscartxtKeyReleased(evt);
            }
        });
        getContentPane().add(buscartxt, new org.netbeans.lib.awtextra.AbsoluteConstraints(70, 30, 260, 40));

        jLabel1.setFont(new java.awt.Font("Khmer UI", 1, 12)); // NOI18N
        jLabel1.setForeground(new java.awt.Color(240, 240, 240));
        jLabel1.setText("POR TIPO");
        getContentPane().add(jLabel1, new org.netbeans.lib.awtextra.AbsoluteConstraints(510, 10, -1, -1));

        search.setIcon(new javax.swing.ImageIcon(getClass().getResource("/images/research.png"))); // NOI18N
        getContentPane().add(search, new org.netbeans.lib.awtextra.AbsoluteConstraints(30, 30, 40, 40));

        buscartxt1.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                buscartxt1ActionPerformed(evt);
            }
        });
        buscartxt1.addKeyListener(new java.awt.event.KeyAdapter() {
            public void keyReleased(java.awt.event.KeyEvent evt) {
                buscartxt1KeyReleased(evt);
            }
        });
        getContentPane().add(buscartxt1, new org.netbeans.lib.awtextra.AbsoluteConstraints(510, 30, 180, 40));

        jLabel3.setFont(new java.awt.Font("Khmer UI", 1, 12)); // NOI18N
        jLabel3.setForeground(new java.awt.Color(240, 240, 240));
        jLabel3.setText("POR NOMBRE");
        getContentPane().add(jLabel3, new org.netbeans.lib.awtextra.AbsoluteConstraints(70, 10, -1, -1));

        jLabel4.setFont(new java.awt.Font("Khmer UI", 1, 12)); // NOI18N
        jLabel4.setForeground(new java.awt.Color(240, 240, 240));
        jLabel4.setText("POR MARCA");
        getContentPane().add(jLabel4, new org.netbeans.lib.awtextra.AbsoluteConstraints(340, 10, -1, -1));

        buscartxt2.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                buscartxt2ActionPerformed(evt);
            }
        });
        buscartxt2.addKeyListener(new java.awt.event.KeyAdapter() {
            public void keyReleased(java.awt.event.KeyEvent evt) {
                buscartxt2KeyReleased(evt);
            }
        });
        getContentPane().add(buscartxt2, new org.netbeans.lib.awtextra.AbsoluteConstraints(340, 30, 160, 40));

        buscardroga.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                buscardrogaActionPerformed(evt);
            }
        });
        buscardroga.addKeyListener(new java.awt.event.KeyAdapter() {
            public void keyReleased(java.awt.event.KeyEvent evt) {
                buscardrogaKeyReleased(evt);
            }
        });
        getContentPane().add(buscardroga, new org.netbeans.lib.awtextra.AbsoluteConstraints(880, 30, 170, 40));

        jLabel6.setFont(new java.awt.Font("Khmer UI", 1, 12)); // NOI18N
        jLabel6.setForeground(new java.awt.Color(240, 240, 240));
        jLabel6.setText("POR DESCRIPCION");
        getContentPane().add(jLabel6, new org.netbeans.lib.awtextra.AbsoluteConstraints(700, 10, -1, -1));

        buscarobser.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                buscarobserActionPerformed(evt);
            }
        });
        buscarobser.addKeyListener(new java.awt.event.KeyAdapter() {
            public void keyReleased(java.awt.event.KeyEvent evt) {
                buscarobserKeyReleased(evt);
            }
        });
        getContentPane().add(buscarobser, new org.netbeans.lib.awtextra.AbsoluteConstraints(700, 30, 170, 40));

        fondo.setIcon(new javax.swing.ImageIcon(getClass().getResource("/images/azul2.jpg"))); // NOI18N
        getContentPane().add(fondo, new org.netbeans.lib.awtextra.AbsoluteConstraints(0, 0, 1060, 490));

        jMenu1.setIcon(new javax.swing.ImageIcon(getClass().getResource("/images/menusys.png"))); // NOI18N
        jMenu1.setText("Acciones");
        jMenu1.setFont(new java.awt.Font("Khmer UI", 1, 12)); // NOI18N
        jMenu1.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jMenu1ActionPerformed(evt);
            }
        });
        jMenu1.add(jSeparator5);

        jMenuItem4.setAccelerator(javax.swing.KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_ESCAPE, 0));
        jMenuItem4.setFont(new java.awt.Font("Khmer UI", 1, 12)); // NOI18N
        jMenuItem4.setIcon(new javax.swing.ImageIcon(getClass().getResource("/images/door.png"))); // NOI18N
        jMenuItem4.setText("Salir");
        jMenuItem4.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jMenuItem4ActionPerformed(evt);
            }
        });
        jMenu1.add(jMenuItem4);

        menu.add(jMenu1);

        setJMenuBar(menu);

        pack();
    }// </editor-fold>//GEN-END:initComponents

    private void formWindowClosed(java.awt.event.WindowEvent evt) {//GEN-FIRST:event_formWindowClosed
        
    }//GEN-LAST:event_formWindowClosed

    private void formWindowClosing(java.awt.event.WindowEvent evt) {//GEN-FIRST:event_formWindowClosing
        
    }//GEN-LAST:event_formWindowClosing

    private void formComponentHidden(java.awt.event.ComponentEvent evt) {//GEN-FIRST:event_formComponentHidden
        
    }//GEN-LAST:event_formComponentHidden

    private void formWindowIconified(java.awt.event.WindowEvent evt) {//GEN-FIRST:event_formWindowIconified
//        menu m = menu.getInstance();
//        m.setEnabled(true);
//        m.show();
    }//GEN-LAST:event_formWindowIconified
    
    private void buscartxtActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_buscartxtActionPerformed
        // TODO add your handling code here:
    }//GEN-LAST:event_buscartxtActionPerformed

    private void buscartxtKeyReleased(java.awt.event.KeyEvent evt) {//GEN-FIRST:event_buscartxtKeyReleased
        cargar(buscartxt.getText(), buscartxt2.getText(), buscartxt1.getText(), buscardroga.getText(), buscarobser.getText());
    }//GEN-LAST:event_buscartxtKeyReleased

    private void tablaproveedorMouseClicked(java.awt.event.MouseEvent evt) {//GEN-FIRST:event_tablaproveedorMouseClicked
        int FilaSelec = tablaproveedor.getSelectedRow();
        String codigo;
        if(FilaSelec>=0)            
        {
            this.codid = tablaproveedor.getValueAt(FilaSelec, 0).toString();
            this.stockactu = tablaproveedor.getValueAt(FilaSelec, 4).toString();
            
//            compra c;
//            menu mimenu;
//            mimenu = new menu();
//            c = new compra(mimenu, true);
//            c.cargarprov(codigo);
            this.dispose();
            
        }    
    }//GEN-LAST:event_tablaproveedorMouseClicked

    private void buscartxt1ActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_buscartxt1ActionPerformed
        // TODO add your handling code here:
    }//GEN-LAST:event_buscartxt1ActionPerformed

    private void buscartxt1KeyReleased(java.awt.event.KeyEvent evt) {//GEN-FIRST:event_buscartxt1KeyReleased
        buscartipo(buscartxt1.getText(), buscartxt.getText(), buscartxt2.getText(), buscardroga.getText() , buscarobser.getText());
    }//GEN-LAST:event_buscartxt1KeyReleased

    private void buscartxt2ActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_buscartxt2ActionPerformed
        // TODO add your handling code here:
    }//GEN-LAST:event_buscartxt2ActionPerformed

    private void buscartxt2KeyReleased(java.awt.event.KeyEvent evt) {//GEN-FIRST:event_buscartxt2KeyReleased
        buscarmarca(buscartxt2.getText(), buscartxt.getText(), buscartxt1.getText(), buscardroga.getText(), buscarobser.getText());
    }//GEN-LAST:event_buscartxt2KeyReleased

    private void tablaproveedorKeyPressed(java.awt.event.KeyEvent evt) {//GEN-FIRST:event_tablaproveedorKeyPressed
        if(evt.getKeyCode() == KeyEvent.VK_ENTER){
            int FilaSelec = tablaproveedor.getSelectedRow();
            String codigo;
            if(FilaSelec>=0){
                this.codid = tablaproveedor.getValueAt(FilaSelec, 0).toString();
                this.stockactu = tablaproveedor.getValueAt(FilaSelec, 4).toString();
            
//            compra c;
//            menu mimenu;
//            mimenu = new menu();
//            c = new compra(mimenu, true);
//            c.cargarprov(codigo);
            this.dispose();
            
        }    
        } 
    }//GEN-LAST:event_tablaproveedorKeyPressed

    private void jMenuItem4ActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_jMenuItem4ActionPerformed
        this.dispose();
    }//GEN-LAST:event_jMenuItem4ActionPerformed

    private void jMenu1ActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_jMenu1ActionPerformed
        // TODO add your handling code here:
    }//GEN-LAST:event_jMenu1ActionPerformed

    private void buscardrogaActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_buscardrogaActionPerformed
        // TODO add your handling code here:
    }//GEN-LAST:event_buscardrogaActionPerformed

    private void buscardrogaKeyReleased(java.awt.event.KeyEvent evt) {//GEN-FIRST:event_buscardrogaKeyReleased
        buscardroga(buscardroga.getText(), buscartxt.getText(), buscartxt2.getText(), buscartxt1.getText(), buscarobser.getText());
    }//GEN-LAST:event_buscardrogaKeyReleased

    private void buscarobserActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_buscarobserActionPerformed
        // TODO add your handling code here:
    }//GEN-LAST:event_buscarobserActionPerformed

    private void buscarobserKeyReleased(java.awt.event.KeyEvent evt) {//GEN-FIRST:event_buscarobserKeyReleased
        buscarobser(buscarobser.getText(), buscartxt.getText(), buscartxt2.getText(), buscartxt1.getText(), buscardroga.getText());
    }//GEN-LAST:event_buscarobserKeyReleased

    /**
     * @param args the command line arguments
     */
    public static void main(String args[]) {
        /* Set the Nimbus look and feel */
        //<editor-fold defaultstate="collapsed" desc=" Look and feel setting code (optional) ">
        /* If Nimbus (introduced in Java SE 6) is not available, stay with the default look and feel.
         * For details see http://download.oracle.com/javase/tutorial/uiswing/lookandfeel/plaf.html 
         */
        try {
            for (javax.swing.UIManager.LookAndFeelInfo info : javax.swing.UIManager.getInstalledLookAndFeels()) {
                if ("Nimbus".equals(info.getName())) {
                    javax.swing.UIManager.setLookAndFeel(info.getClassName());
                    break;
                }
            }
        } catch (ClassNotFoundException ex) {
            java.util.logging.Logger.getLogger(proveedor.class.getName()).log(java.util.logging.Level.SEVERE, null, ex);
        } catch (InstantiationException ex) {
            java.util.logging.Logger.getLogger(proveedor.class.getName()).log(java.util.logging.Level.SEVERE, null, ex);
        } catch (IllegalAccessException ex) {
            java.util.logging.Logger.getLogger(proveedor.class.getName()).log(java.util.logging.Level.SEVERE, null, ex);
        } catch (javax.swing.UnsupportedLookAndFeelException ex) {
            java.util.logging.Logger.getLogger(proveedor.class.getName()).log(java.util.logging.Level.SEVERE, null, ex);
        }
        //</editor-fold>

        /* Create and display the form */
//        java.awt.EventQueue.invokeLater(new Runnable() {
//            public void run() {
//                new proveedor().setVisible(true);
//            }
//        });
    }

    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.JTextField buscardroga;
    private javax.swing.JTextField buscarobser;
    private javax.swing.JTextField buscartxt;
    private javax.swing.JTextField buscartxt1;
    private javax.swing.JTextField buscartxt2;
    private javax.swing.JLabel fondo;
    private javax.swing.JLabel jLabel1;
    private javax.swing.JLabel jLabel3;
    private javax.swing.JLabel jLabel4;
    private javax.swing.JLabel jLabel6;
    private javax.swing.JMenu jMenu1;
    private javax.swing.JMenuItem jMenuItem4;
    public static javax.swing.JScrollPane jScrollPane1;
    private javax.swing.JPopupMenu.Separator jSeparator5;
    private javax.swing.JMenuBar menu;
    private javax.swing.JLabel search;
    public static javax.swing.JTable tablaproveedor;
    // End of variables declaration//GEN-END:variables
}
