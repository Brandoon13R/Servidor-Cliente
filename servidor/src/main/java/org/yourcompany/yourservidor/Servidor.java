/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 */
package org.yourcompany.yourservidor;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.ArrayList;
import java.util.List;

public class Servidor {
    public static void main(String[] args) throws IOException {
        boolean autenticado = false;
        String usuarioActual = null;

        try (ServerSocket socketEspecial = new ServerSocket(8080)) {
            System.out.println("Servidor esperando conexión en el puerto 8080...");
            try (Socket cliente = socketEspecial.accept()) {
                System.out.println("Cliente conectado.");

                PrintWriter escritor = new PrintWriter(cliente.getOutputStream(), true);
                BufferedReader lectorSocket = new BufferedReader(new InputStreamReader(cliente.getInputStream()));
                BufferedReader teclado = new BufferedReader(new InputStreamReader(System.in));

                String comando = lectorSocket.readLine();
                if (comando.equals("LOGIN")) {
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

                            // Lógica para enviar el historial de mensajes al cliente
                            File archivoHistorial = new File("mensajes_" + usuarioActual + ".txt");
                            if (archivoHistorial.exists()) {
                                try (BufferedReader lectorHistorial = new BufferedReader(new FileReader(archivoHistorial))) {
                                    String mensajeHistorial;
                                    while ((mensajeHistorial = lectorHistorial.readLine()) != null) {
                                        escritor.println(mensajeHistorial); 
                                    }
                                }
                            }
                            escritor.println("END_OF_HISTORY"); 
                        } else {
                            escritor.println("LOGIN_FAILURE");
                            cliente.close();
                            return;
                        }
                    }
                } else if (comando.equals("REGISTER")) {
                    String usuario = lectorSocket.readLine();
                    String contraseña = lectorSocket.readLine();
                    boolean usuarioExistente = false;

                    try (FileReader archivoLectura = new FileReader("usuariosContraseñas.txt");
                         BufferedReader lectorArchivo = new BufferedReader(archivoLectura)) {
                        String linea;
                        while ((linea = lectorArchivo.readLine()) != null) {
                            String[] partes = linea.split(":");
                            if (partes.length == 2 && partes[0].equals(usuario)) {
                                usuarioExistente = true;
                                break;
                            }
                        }
                    }

                    if (usuarioExistente) {
                        escritor.println("REGISTER_FAILURE");
                        cliente.close();
                        return;
                    } else {
                        try (FileWriter archivoEscritura = new FileWriter("usuariosContraseñas.txt", true);
                             PrintWriter escritorArchivo = new PrintWriter(archivoEscritura)) {
                            escritorArchivo.println(usuario + ":" + contraseña);
                        }
                        escritor.println("REGISTER_SUCCESS");
                    }
                }

                if (autenticado) {
                    String entrada;
                    String mensaje;
                    while ((entrada = lectorSocket.readLine()) != null) {
                        
                        if (entrada.startsWith("DELETE_MESSAGE")) {
                            try {
                                int lineaAEliminar = Integer.parseInt(entrada.split(" ")[1]);
                                boolean exito = eliminarMensaje(usuarioActual, lineaAEliminar);
                                if (exito) {
                                    escritor.println("MESSAGE_DELETED_SUCCESS");
                                } else {
                                    escritor.println("MESSAGE_DELETED_FAILURE");
                                }
                            } catch (NumberFormatException | ArrayIndexOutOfBoundsException e) {
                                escritor.println("MESSAGE_DELETED_FAILURE");
                            }
                            continue; // Continúa al siguiente ciclo para esperar otro comando
                        } else if (entrada.equals("DELETE_HISTORY")) {
                            boolean exito = eliminarHistorial(usuarioActual);
                            if (exito) {
                                escritor.println("HISTORY_DELETED_SUCCESS");
                            } else {
                                escritor.println("HISTORY_DELETED_FAILURE");
                            }
                            continue;
                        }

                        System.out.println("Mensaje de " + usuarioActual + ": " + entrada);
                        try (FileWriter archivoMensajes = new FileWriter("mensajes_" + usuarioActual + ".txt", true);
                             PrintWriter escritorMensajes = new PrintWriter(archivoMensajes)) {
                            escritorMensajes.println("CLIENTE >> " + entrada);
                        }

                        System.out.print("Servidor >> ");
                        mensaje = teclado.readLine();

                        try (FileWriter archivoMensajes = new FileWriter("mensajes_" + usuarioActual + ".txt", true);
                             PrintWriter escritorMensajes = new PrintWriter(archivoMensajes)) {
                            escritorMensajes.println("SERVIDOR >> " + mensaje);
                        }
                        escritor.println(mensaje);
                    }
                } else {
                    System.out.println("No se pudo autenticar al usuario. Cerrando conexión.");
                    escritor.println("CLOSING_CONNECTION");
                    cliente.close();
                    return;                  
                }
            }
        }
    }

    private static boolean eliminarMensaje(String usuario, int lineaAEliminar) {
        File archivo = new File("mensajes_" + usuario + ".txt");
        if (!archivo.exists()) {
            return false;
        }

        List<String> lineas = new ArrayList<>();
        try (BufferedReader br = new BufferedReader(new FileReader(archivo))) {
            String linea;
            while ((linea = br.readLine()) != null) {
                lineas.add(linea);
            }
        } catch (IOException e) {
            e.printStackTrace();
            return false;
        }

        if (lineaAEliminar < 1 || lineaAEliminar > lineas.size()) {
            return false;
        }

        lineas.remove(lineaAEliminar - 1);

        try (PrintWriter pw = new PrintWriter(new FileWriter(archivo))) {
            for (String l : lineas) {
                pw.println(l);
            }
        } catch (IOException e) {
            e.printStackTrace();
            return false;
        }

        return true;
    }

    private static boolean eliminarHistorial(String usuario) {
        File archivo = new File("mensajes_" + usuario + ".txt");
        return archivo.exists() && archivo.delete();
    }
}