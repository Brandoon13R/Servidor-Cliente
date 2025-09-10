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
        // Espera y envía mensajes en bucle hasta que el usuario escriba "FIN"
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
        salida.close();
    }
}
