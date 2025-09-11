/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 */
package org.yourcompany.yourcliente;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.Socket;

/**
 *
 * @author brand
 */
public class Cliente {

    public static void main(String[] args) throws IOException {
        Socket salida = new Socket("localhost", 8080);
        PrintWriter escritor = new PrintWriter(salida.getOutputStream(), true);
        BufferedReader lector = new BufferedReader(new InputStreamReader(salida.getInputStream()));

        BufferedReader teclado = new BufferedReader(new InputStreamReader(System.in));                

        String cadena;
        String mensaje;
        
        System.out.println("Elige una opción: LOGIN o REGISTER");
        String opcion = teclado.readLine();
        escritor.println(opcion);

        if (opcion.equals("LOGIN")){
            System.out.println("Dame tu usuario:");
            String usuario = teclado.readLine();
            escritor.println(usuario);

            System.out.println("Dame tu contraseña:");
            String contraseña = teclado.readLine();
            escritor.println(contraseña);

            String respuesta = lector.readLine();
            if (respuesta.equals("LOGIN_SUCCESS")) {
                System.out.println("Login exitoso. Inicia a chatear.");

                while (true) {
                System.out.print("Escribe tu mensaje: ");
                cadena = teclado.readLine();
                
                if (cadena == null || cadena.equalsIgnoreCase("FIN")) {
                    break;
                }
                escritor.println(cadena);
                mensaje = lector.readLine();
                
                if (mensaje == null) {
                    System.out.println("El servidor cerró la conexión.");
                    break;
                }
            System.out.println("Respuesta del servidor: " + mensaje);
        }
            } else {
                System.out.println("Login fallido. Usuario o contraseña incorrectos.");
                salida.close();
                return;
            }

        } else if (opcion.equals("REGISTER")){
            System.out.println("Dame el nombre que quieres usar:");
            String nuevoUsuario = teclado.readLine();
            escritor.println(nuevoUsuario);

            System.out.println("Dame la contraseña que quieres usar:");
            String nuevaContraseña = teclado.readLine();
            escritor.println(nuevaContraseña);
            
            String respuestaRegistro = lector.readLine();
            if (respuestaRegistro.equals("REGISTER_SUCCESS")) {
                System.out.println("Registro exitoso. Ahora puedes iniciar sesión.");
            } else {
                System.out.println("El usuario ya existe. Intenta con otro nombre.");
            }    
        }
    salida.close();
}
}