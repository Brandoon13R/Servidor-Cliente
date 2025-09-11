/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 */
package org.yourcompany.yourservidor;
import java.io.BufferedReader;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.ServerSocket;
import java.net.Socket;
/**
 *
 * @author brand
 */
public class Servidor {
    public static void main(String[] args) throws IOException {
        boolean autenticado = false;
        String usuarioActual = null;
        try (ServerSocket socketEspecial = new ServerSocket(8080)) {
            try (Socket cliente = socketEspecial.accept()) {

                PrintWriter escritor = new PrintWriter(cliente.getOutputStream(), true);
                BufferedReader lectorSocket = new BufferedReader(new InputStreamReader(
                        cliente.getInputStream()));
                BufferedReader teclado = new BufferedReader(new InputStreamReader(System.in));

                String comando = lectorSocket.readLine();
                if (comando.equals("LOGIN")){
            
        String usuario = lectorSocket.readLine();
        String contraseña = lectorSocket.readLine();
        boolean encontrado = false;

            try (FileReader archivoLectura = new FileReader("usuariosContraseñas.txt");
                 BufferedReader lectorArchivo = new BufferedReader(archivoLectura)) {

                String linea;
                while ((linea = lectorArchivo.readLine()) != null) {
                    String[] partes = linea.split(":");
                    if (partes.length == 2) {
                        String usuarioArchivo = partes[0];
                        String contraseñaArchivo = partes[1];
                        if (usuario.equals(usuarioArchivo) && contraseña.equals(contraseñaArchivo)) {
                            encontrado = true;
                            break;
                        }
                    }
                }
                if (encontrado) {
                    escritor.println("LOGIN_SUCCESS");
                    autenticado = true;

                    usuarioActual = usuario;

                    while (true) {
                        try (FileReader registroMensaje = new FileReader("registroMensajes.txt");
                             BufferedReader lectorRegistro = new BufferedReader(registroMensaje)) {
                            String mensajeRegistro;
                            System.out.println("Mensajes anteriores:");
                            while ((mensajeRegistro = lectorRegistro.readLine()) != null) {
                                System.out.println(mensajeRegistro);
                            }
                        }
                    }

                } else {
                    escritor.println("LOGIN_FAILURE");
                }
            }
        } else if (comando.equals("REGISTER")){
            try (FileWriter archivo = new FileWriter("usuariosContraseñas.txt", true);
                 PrintWriter escritorArchivo = new PrintWriter(archivo)) {

                String usuario = lectorSocket.readLine();
                String contraseña = lectorSocket.readLine();
                escritorArchivo.println(usuario + ":" + contraseña);
            }
        }
        
        if(autenticado){
            String entrada;
            String mensaje;
            while ((entrada = lectorSocket.readLine()) != null) {
                System.out.println(entrada.toUpperCase());
                mensaje = teclado.readLine();
                escritor.println(mensaje);
            }
        } else{
            System.out.println("No se pudo autenticar al usuario. Cerrando conexión.");
            escritor.println("CLOSING_CONNECTION");
            cliente.close();
            return;
            }
        }
        socketEspecial.close();
        }
    }
}