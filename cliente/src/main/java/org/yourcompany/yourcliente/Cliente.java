/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 */
package org.yourcompany.yourcliente;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.Socket;

public class Cliente {

    public static void main(String[] args) throws IOException {
        
        try (Socket salida = new Socket("localhost", 8080);
             PrintWriter escritor = new PrintWriter(salida.getOutputStream(), true);
             BufferedReader lector = new BufferedReader(new InputStreamReader(salida.getInputStream()));
             BufferedReader teclado = new BufferedReader(new InputStreamReader(System.in))) {

            String opcion;
            boolean loginExitoso = false;

            do {
                System.out.println("Elige una opción: LOGIN o REGISTER (o 'SALIR' para terminar)");
                opcion = teclado.readLine();
                
                // --- VULNERABILIDAD CORREGIDA AQUÍ ---
                // Validamos la opción antes de enviarla
                if (opcion.equals("LOGIN")) {
                    escritor.println(opcion); 
                    System.out.println("Dame tu usuario:");
                    String usuario = teclado.readLine();
                    escritor.println(usuario);

                    System.out.println("Dame tu contraseña:");
                    String contraseña = teclado.readLine();
                    escritor.println(contraseña);

                    String respuesta = lector.readLine();
                    if (respuesta.equals("LOGIN_SUCCESS")) {
                        System.out.println("Login exitoso.");
                        loginExitoso = true;
                        
                        System.out.println("--- Historial de Mensajes ---");
                        String mensajeHistorial;
                        while ((mensajeHistorial = lector.readLine()) != null && !mensajeHistorial.equals("END_OF_HISTORY")) {
                            System.out.println(mensajeHistorial);
                        }
                        System.out.println("-----------------------------");
                        
                        System.out.println("Ahora puedes empezar a chatear.");
                        System.out.println("Puedes usar '!delete <número>' para borrar un mensaje o '!delete_all' para borrar todo el historial.");

                        while (true) {
                            System.out.print("Escribe tu mensaje: ");
                            String cadena = teclado.readLine();

                            if (cadena == null || cadena.equalsIgnoreCase("FIN")) {
                                escritor.println("FIN");
                                break;
                            }
                            
                            if (cadena.startsWith("!delete_all")) {
                                escritor.println("DELETE_HISTORY");
                                String respuestaServidor = lector.readLine();
                                if ("HISTORY_DELETED_SUCCESS".equals(respuestaServidor)) {
                                    System.out.println("✅ Historial de mensajes eliminado exitosamente.");
                                } else {
                                    System.out.println("❌ Fallo al eliminar el historial de mensajes.");
                                }
                                continue;
                            }
                            
                            if (cadena.startsWith("!delete")) {
                                try {
                                    String[] partes = cadena.split(" ");
                                    if (partes.length > 1) {
                                        String lineaAEliminar = partes[1];
                                        escritor.println("DELETE_MESSAGE " + lineaAEliminar);
                                        String respuestaServidor = lector.readLine();
                                        if ("MESSAGE_DELETED_SUCCESS".equals(respuestaServidor)) {
                                            System.out.println("✅ Mensaje eliminado exitosamente.");
                                        } else {
                                            System.out.println("❌ Fallo al eliminar el mensaje. Verifica el número de línea.");
                                        }
                                    } else {
                                        System.out.println("❌ Comando incorrecto. Usa !delete <número_de_línea>.");
                                    }
                                } catch (NumberFormatException e) {
                                    System.out.println("❌ El número de línea no es válido.");
                                }
                                continue;
                            }

                            escritor.println(cadena);
                            String mensajeServidor = lector.readLine();

                            if (mensajeServidor == null || "CLOSING_CONNECTION".equals(mensajeServidor)) {
                                System.out.println("El servidor cerró la conexión.");
                                break;
                            }
                            System.out.println("Respuesta del servidor: " + mensajeServidor);
                        }
                    } else {
                        System.out.println("Login fallido. Usuario o contraseña incorrectos.");
                    }
                } else if (opcion.equals("REGISTER")) {
                    escritor.println(opcion);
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
                        System.out.println("Registro fallido. El usuario ya existe.");
                    }
                } else if (opcion.equals("SALIR")) {
                    escritor.println(opcion);
                    System.out.println("Saliendo del programa.");
                    break;
                } else {
                    System.out.println("Opción no válida. Por favor, elige 'LOGIN' o 'REGISTER'.");
                }
            } while (!loginExitoso);
        }
    }
}