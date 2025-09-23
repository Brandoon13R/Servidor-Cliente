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
 * Clase principal del cliente de chat.
 * Se conecta al servidor y maneja la entrada del usuario y los mensajes entrantes.
 */
public class Cliente {

    /**
     * Método principal que inicia el cliente.
     * @param args Argumentos de la línea de comandos (no se utilizan).
     */
    public static void main(String[] args) {
        // Se establecen los recursos de red y E/S dentro de un try-with-resources
        // para asegurar que se cierren automáticamente al final.
        try (Socket socket = new Socket("localhost", 8080);
             PrintWriter escritor = new PrintWriter(socket.getOutputStream(), true);
             BufferedReader lector = new BufferedReader(new InputStreamReader(socket.getInputStream()));
             BufferedReader teclado = new BufferedReader(new InputStreamReader(System.in))) {

            // --- FASE DE LOGIN / REGISTRO ---
            // Bucle que se repite hasta que el usuario inicie sesión correctamente.
            while (true) {
                System.out.println("Elige una opción: LOGIN o REGISTER (o 'SALIR' para terminar)");
                String opcion = teclado.readLine();

                if ("SALIR".equalsIgnoreCase(opcion)) {
                    System.out.println("Saliendo del programa.");
                    return; // Termina la aplicación.
                }

                if ("LOGIN".equalsIgnoreCase(opcion)) {
                    escritor.println("LOGIN");
                    if (handleLogin(teclado, escritor, lector)) {
                        break; // Si el login es exitoso, se rompe el bucle para empezar a chatear.
                    }
                } else if ("REGISTER".equalsIgnoreCase(opcion)) {
                    escritor.println("REGISTER");
                    handleRegister(teclado, escritor, lector);
                } else {
                    System.out.println("❌ Opción no válida.");
                }
            }

            // --- FASE DE CHAT ---
            // Una vez logueado, se muestran las instrucciones.
            System.out.println("\n✅ ¡Conectado al chat!");
            System.out.println("======================================================");
            System.out.println("Comandos disponibles:");
            System.out.println("  - Para enviar un mensaje a un usuario: @<usuario> <tu_mensaje>");
            System.out.println("  - Para hablar con el servidor: @server <tu_mensaje>");
            System.out.println("  - Para borrar un mensaje: !delete <numero_linea>");
            System.out.println("  - Para borrar tu historial: !delete_all");
            System.out.println("  - Para salir: SALIR");
            System.out.println("======================================================");

            // Se crea e inicia un hilo separado para escuchar los mensajes del servidor.
            // Esto permite recibir mensajes de forma asíncrona mientras el usuario escribe.
            new Thread(new ServerListener(lector)).start();

            // El hilo principal se dedica a leer la entrada del usuario y enviarla al servidor.
            String userInput;
            while ((userInput = teclado.readLine()) != null) {
                if ("SALIR".equalsIgnoreCase(userInput)) {
                    socket.close(); // Cierra la conexión.
                    break; // Sale del bucle y termina el programa.
                }
                
                // Analiza la entrada del usuario para determinar el comando a enviar.
                if (userInput.startsWith("@")) {
                    String[] parts = userInput.split(" ", 2);
                    if (parts.length == 2) {
                        String destinatario = parts[0].substring(1); // Quita el '@'.
                        String mensaje = parts[1];
                        escritor.println("SEND " + destinatario + " " + mensaje);
                    } else {
                        System.out.println("❌ Formato incorrecto. Usa: @<usuario> <mensaje>");
                    }
                } else if (userInput.startsWith("!delete_all")) {
                    escritor.println("DELETE_HISTORY");
                } else if (userInput.startsWith("!delete")) {
                    escritor.println(userInput.replace("!delete", "DELETE_MESSAGE"));
                } else {
                    System.out.println("❌ Comando desconocido. Para enviar un mensaje, usa @<usuario> <mensaje>");
                }
            }

        } catch (IOException e) {
            System.out.println("Error de conexión con el servidor: " + e.getMessage());
        }
    }

    /**
     * Gestiona el proceso de inicio de sesión.
     * @return true si el login fue exitoso.
     */
    private static boolean handleLogin(BufferedReader teclado, PrintWriter escritor, BufferedReader lector) throws IOException {
        System.out.println("Usuario:");
        escritor.println(teclado.readLine());
        System.out.println("Contraseña:");
        escritor.println(teclado.readLine());

        String respuesta = lector.readLine();
        if ("LOGIN_SUCCESS".equals(respuesta)) {
            System.out.println("Login exitoso.");
            // Muestra el historial de mensajes recibido del servidor.
            System.out.println("\n--- Historial de Mensajes ---");
            String mensajeHistorial;
            while (!"END_OF_HISTORY".equals(mensajeHistorial = lector.readLine())) {
                System.out.println(mensajeHistorial);
            }
            System.out.println("-----------------------------\n");
            return true;
        } else {
            System.out.println("Login fallido. Usuario o contraseña incorrectos.");
            return false;
        }
    }

    /**
     * Gestiona el proceso de registro de un nuevo usuario.
     */
    private static void handleRegister(BufferedReader teclado, PrintWriter escritor, BufferedReader lector) throws IOException {
        System.out.println("Elige un nuevo nombre de usuario:");
        escritor.println(teclado.readLine());
        System.out.println("Elige una nueva contraseña:");
        escritor.println(teclado.readLine());

        String respuesta = lector.readLine();
        if ("REGISTER_SUCCESS".equals(respuesta)) {
            System.out.println("✅ Registro exitoso. Ahora puedes iniciar sesión.");
        } else {
            System.out.println("❌ Registro fallido. El usuario ya existe.");
        }
    }

    /**
     * Clase interna que se ejecuta en un hilo separado para escuchar los mensajes del servidor.
     */
    private static class ServerListener implements Runnable {
        private final BufferedReader lector;

        public ServerListener(BufferedReader lector) {
            this.lector = lector;
        }

        @Override
        public void run() {
            try {
                String serverMessage;
                // Bucle infinito que lee y procesa mensajes del servidor.
                while ((serverMessage = lector.readLine()) != null) {
                    // Formatea y muestra los diferentes tipos de mensajes del servidor.
                    if (serverMessage.startsWith("MESSAGE_FROM")) {
                        System.out.println("\n" + serverMessage.replace("MESSAGE_FROM ", "📩 "));
                    } else if (serverMessage.equals("MESSAGE_SENT_SUCCESS")) {
                        System.out.println("✔️ Mensaje enviado.");
                    } else if (serverMessage.equals("MESSAGE_SENT_OFFLINE")) {
                        System.out.println("⭕ El usuario no está conectado. El mensaje se entregará cuando inicie sesión.");
                    } else if (serverMessage.equals("HISTORY_DELETED_SUCCESS")){
                        System.out.println("✅ Historial de mensajes eliminado.");
                    } else if (serverMessage.equals("MESSAGE_DELETED_SUCCESS")) {
                        System.out.println("✅ Mensaje eliminado. Refresca tu historial para ver los cambios.");
                    } else {
                        // Para cualquier otra notificación del servidor.
                        System.out.println("[INFO] " + serverMessage);
                    }
                }
            } catch (IOException e) {
                // Esto suele ocurrir cuando el socket se cierra o el servidor se cae.
                System.out.println("\nConexión con el servidor perdida.");
            }
        }
    }
}