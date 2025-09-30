/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 */
package org.yourcompany.yourcliente;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.Socket;
import java.net.UnknownHostException;

/**
 * Clase principal del cliente de chat.
 */
public class Cliente {

    public static void main(String[] args) {
        try (Socket socket = new Socket("localhost", 8080);
             PrintWriter escritor = new PrintWriter(socket.getOutputStream(), true);
             BufferedReader lector = new BufferedReader(new InputStreamReader(socket.getInputStream()));
             BufferedReader teclado = new BufferedReader(new InputStreamReader(System.in))) {

            // Fase de login/registro
            while (true) {
                System.out.println("Elige una opción: LOGIN o REGISTER (o 'SALIR' para terminar)");
                String opcion = teclado.readLine();
                if ("SALIR".equalsIgnoreCase(opcion)) return;

                if ("LOGIN".equalsIgnoreCase(opcion)) {
                    escritor.println("LOGIN");
                    if (handleLogin(teclado, escritor, lector)) break;
                } else if ("REGISTER".equalsIgnoreCase(opcion)) {
                    escritor.println("REGISTER");
                    handleRegister(teclado, escritor, lector);
                } else {
                    System.out.println("❌ Opción no válida.");
                }
            }

            // Fase de chat
            System.out.println("\n✅ ¡Conectado al chat!");
            System.out.println("======================================================");
            System.out.println("Comandos disponibles:");
            System.out.println("  - Enviar mensaje: @<usuario> <tu_mensaje>");
            System.out.println("  - Borrar mensaje: !delete <numero_linea>");
            System.out.println("  - Borrar historial: !delete_all");
            System.out.println("  - Borrar tu cuenta: !delete_account");
            System.out.println("  - Bloquear usuario: !block <usuario>");
            System.out.println("  - Desbloquear usuario: !unblock <usuario>");
            System.out.println("  - Salir: SALIR");
            System.out.println("======================================================");
            
            new Thread(new ServerListener(lector)).start();

            String userInput;
            while ((userInput = teclado.readLine()) != null) {
                if ("SALIR".equalsIgnoreCase(userInput)) {
                    socket.close();
                    break;
                }

                if (userInput.startsWith("@")) {
                    String[] parts = userInput.split(" ", 2);
                    if (parts.length == 2) {
                        String destinatario = parts[0].substring(1);
                        String mensaje = parts[1];
                        escritor.println("SEND " + destinatario + " " + mensaje);
                    } else {
                        System.out.println("❌ Formato incorrecto. Usa: @<usuario> <mensaje>");
                    }
                } else if (userInput.startsWith("!delete_all")) {
                    escritor.println("DELETE_HISTORY");
                } else if (userInput.startsWith("!delete_account")) {
                     if (deleteUser(teclado, escritor, lector)) {
                         break; 
                     }
                } else if (userInput.startsWith("!delete ")) {
                    escritor.println(userInput.replace("!delete", "DELETE_MESSAGE"));
                } else if (userInput.startsWith("!block ")) {
                    String[] parts = userInput.split(" ", 2);
                    if (parts.length == 2) {
                        escritor.println("BLOCK_USER " + parts[1]);
                    } else {
                        System.out.println("❌ Formato incorrecto. Usa: !block <usuario>");
                    }
                } else if (userInput.startsWith("!unblock ")) {
                    String[] parts = userInput.split(" ", 2);
                    if (parts.length == 2) {
                        escritor.println("UNBLOCK_USER " + parts[1]);
                    } else {
                        System.out.println("❌ Formato incorrecto. Usa: !unblock <usuario>");
                    }
                } else {
                    System.out.println("❌ Comando desconocido.");
                }
            }

        } catch (UnknownHostException e) {
            System.out.println("Servidor no encontrado.");
        } catch (IOException e) {
            System.out.println("Error de conexión con el servidor: " + e.getMessage());
        }
    }

    private static boolean handleLogin(BufferedReader teclado, PrintWriter escritor, BufferedReader lector) throws IOException {
        System.out.println("Usuario:");
        escritor.println(teclado.readLine());
        System.out.println("Contraseña:");
        escritor.println(teclado.readLine());

        String respuesta = lector.readLine();
        if ("LOGIN_SUCCESS".equals(respuesta)) {
            System.out.println("Login exitoso.");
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

    private static boolean deleteUser(BufferedReader teclado, PrintWriter escritor, BufferedReader lector) throws IOException {
        System.out.println("⚠️ ADVERTENCIA: Estás a punto de borrar tu cuenta permanentemente.");
        System.out.println("Introduce tu contraseña para confirmar:");
        String contraseña = teclado.readLine();

        escritor.println("DELETE_USER");
        escritor.println(contraseña);

        String respuesta = lector.readLine();
        if ("DELETE_USER_SUCCESS".equals(respuesta)) {
            System.out.println("✅ Cuenta eliminada con éxito. Adiós.");
            return true;
        } else if ("DELETE_USER_FAILURE_PASSWORD".equals(respuesta)) {
            System.out.println("❌ Contraseña incorrecta. La cuenta no ha sido eliminada.");
        } else {
            System.out.println("❌ Error del servidor. No se pudo eliminar la cuenta.");
        }
        return false;
    }

    /**
     * Clase interna para escuchar los mensajes del servidor.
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
                while ((serverMessage = lector.readLine()) != null) {
                    if (serverMessage.startsWith("MESSAGE_FROM")) {
                        System.out.println("\n" + serverMessage.replace("MESSAGE_FROM ", "📩 "));
                    } else if (serverMessage.equals("MESSAGE_SENT_SUCCESS")) {
                        System.out.println("✔️ Mensaje enviado.");
                    } else if (serverMessage.equals("MESSAGE_SENT_OFFLINE")) {
                        System.out.println("⭕ El usuario no está conectado. El mensaje se entregará cuando inicie sesión.");
                    } else if (serverMessage.equals("HISTORY_DELETED_SUCCESS")) {
                        System.out.println("✅ Historial de mensajes eliminado.");
                    } else if (serverMessage.equals("MESSAGE_DELETED_SUCCESS")) {
                        System.out.println("✅ Mensaje eliminado.");
                    } else if (serverMessage.equals("BLOCK_SUCCESS")) {
                        System.out.println("🚫 Usuario bloqueado correctamente.");
                    } else if (serverMessage.equals("UNBLOCK_SUCCESS")) {
                        System.out.println("👍 Usuario desbloqueado correctamente.");
                    } else if (serverMessage.equals("BLOCK_FAILURE_NOT_FOUND")) {
                        System.out.println("❌ No se puede bloquear: el usuario no existe.");
                    } else if (serverMessage.equals("BLOCK_FAILURE_SELF")) {
                        System.out.println("❌ No te puedes bloquear a ti mismo.");
                    } else if (serverMessage.equals("BLOCK_FAILURE_ALREADY_BLOCKED")) {
                         System.out.println("❌ Este usuario ya está en tu lista de bloqueados.");
                    } else if (serverMessage.equals("UNBLOCK_FAILURE")) {
                        System.out.println("❌ No se pudo desbloquear al usuario (quizás no estaba bloqueado).");
                    
                    // --- INICIO DE LA CORRECCIÓN ---
                    } else if (serverMessage.equals("MESSAGE_FAILURE_BLOCKED_BY_RECIPIENT")) {
                        System.out.println("❌ Tu mensaje no fue enviado porque el destinatario te ha bloqueado.");
                    } else if (serverMessage.equals("MESSAGE_FAILURE_YOU_BLOCKED_RECIPIENT")) {
                        System.out.println("❌ No puedes enviar mensajes a este usuario porque lo tienes bloqueado.");
                    // --- FIN DE LA CORRECCIÓN ---

                    } else {
                        System.out.println("[INFO] " + serverMessage);
                    }
                }
            } catch (IOException e) {
                System.out.println("\nConexión con el servidor perdida.");
            }
        }
    }
}