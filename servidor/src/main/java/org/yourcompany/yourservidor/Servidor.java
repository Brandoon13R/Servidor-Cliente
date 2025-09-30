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
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Clase principal del servidor de chat.
 * Escucha conexiones entrantes de clientes y las maneja en hilos separados.
 */
public class Servidor {
    
    // Almacena los flujos de salida de cada cliente conectado.
    private static Map<String, PrintWriter> clientWriters = new ConcurrentHashMap<>();
    
    // Almacena la lista de usuarios bloqueados por cada usuario.
    // Clave: Nombre del usuario que bloquea. Valor: Lista de usuarios bloqueados.
    private static Map<String, List<String>> blockedUsers = new ConcurrentHashMap<>();

    /**
     * Método principal que inicia el servidor.
     */
    public static void main(String[] args) throws IOException {
        System.out.println("Servidor de chat iniciado...");
        loadBlockedUsers(); // Carga la lista de bloqueados al iniciar
        try (ServerSocket socketEspecial = new ServerSocket(8080)) {
            while (true) {
                new ClientHandler(socketEspecial.accept()).start();
            }
        }
    }
    
    /**
     * Carga las relaciones de bloqueo desde el archivo bloqueados.txt.
     */
    private static void loadBlockedUsers() {
        File file = new File("bloqueados.txt");
        if (!file.exists()) return;

        try (BufferedReader reader = new BufferedReader(new FileReader(file))) {
            String line;
            while ((line = reader.readLine()) != null) {
                String[] parts = line.split(":");
                if (parts.length == 2) {
                    String blocker = parts[0];
                    String blocked = parts[1];
                    blockedUsers.computeIfAbsent(blocker, k -> new ArrayList<>()).add(blocked);
                }
            }
        } catch (IOException e) {
            System.out.println("Error al cargar el archivo de usuarios bloqueados: " + e.getMessage());
        }
    }

    /**
     * Clase interna que maneja la comunicación con un único cliente.
     */
    private static class ClientHandler extends Thread {
        private final Socket socket;
        private PrintWriter escritor;
        private BufferedReader lectorSocket;
        private String usuarioActual;

        public ClientHandler(Socket socket) {
            this.socket = socket;
        }

        @Override
        public void run() {
            try {
                System.out.println("Cliente conectado desde " + socket.getInetAddress());
                lectorSocket = new BufferedReader(new InputStreamReader(socket.getInputStream()));
                escritor = new PrintWriter(socket.getOutputStream(), true);

                // Bucle de autenticación
                while (true) {
                    String comando = lectorSocket.readLine();
                    if (comando == null) return;

                    if (comando.equals("LOGIN")) {
                        if (handleLogin()) break;
                    } else if (comando.equals("REGISTER")) {
                        handleRegister();
                    }
                }

                System.out.println(usuarioActual + " se ha conectado.");
                clientWriters.put(usuarioActual, escritor);

                // Bucle principal de comandos
                String entrada;
                while ((entrada = lectorSocket.readLine()) != null) {
                    if (entrada.startsWith("SEND ")) {
                        handleSendMessage(entrada);
                    } else if (entrada.startsWith("DELETE_MESSAGE ")) {
                        handleDeleteMessage(entrada);
                    } else if (entrada.equals("DELETE_HISTORY")) {
                        handleDeleteHistory();
                    } else if (entrada.equals("DELETE_USER")) {
                        deleteUser();
                    } else if (entrada.startsWith("BLOCK_USER ")) {
                        handleBlockUser(entrada);
                    } else if (entrada.startsWith("UNBLOCK_USER ")) {
                        handleUnblockUser(entrada);
                    } else {
                        escritor.println("ERROR_UNKNOWN_COMMAND");
                    }
                }
            } catch (IOException e) {
                System.out.println("Error en la conexión con el cliente: " + e.getMessage());
            } finally {
                if (usuarioActual != null) {
                    System.out.println(usuarioActual + " se ha desconectado.");
                    clientWriters.remove(usuarioActual);
                }
                try {
                    socket.close();
                } catch (IOException e) { /* Ignorar */ }
            }
        }
        
        /**
         * Maneja el bloqueo de un usuario.
         */
        private void handleBlockUser(String entrada) throws IOException {
            String userToBlock = entrada.split(" ", 2)[1];
            
            // Evitar que un usuario se bloquee a sí mismo
            if (usuarioActual.equals(userToBlock)) {
                escritor.println("BLOCK_FAILURE_SELF");
                return;
            }

            // Verificar si el usuario a bloquear existe
            if (!userExists(userToBlock)) {
                escritor.println("BLOCK_FAILURE_NOT_FOUND");
                return;
            }

            // Añadir a la lista de bloqueados y guardar en archivo
            List<String> blockedList = blockedUsers.computeIfAbsent(usuarioActual, k -> new ArrayList<>());
            if (!blockedList.contains(userToBlock)) {
                blockedList.add(userToBlock);
                saveBlockedUsers();
                escritor.println("BLOCK_SUCCESS");
            } else {
                escritor.println("BLOCK_FAILURE_ALREADY_BLOCKED");
            }
        }

        /**
         * Maneja el desbloqueo de un usuario.
         */
        private void handleUnblockUser(String entrada) throws IOException {
            String userToUnblock = entrada.split(" ", 2)[1];
            List<String> blockedList = blockedUsers.get(usuarioActual);

            if (blockedList != null && blockedList.remove(userToUnblock)) {
                saveBlockedUsers();
                escritor.println("UNBLOCK_SUCCESS");
            } else {
                escritor.println("UNBLOCK_FAILURE");
            }
        }

        /**
         * Guarda el mapa de usuarios bloqueados en el archivo "bloqueados.txt".
         */
        private synchronized void saveBlockedUsers() {
            try (PrintWriter writer = new PrintWriter(new FileWriter("bloqueados.txt", false))) {
                for (Map.Entry<String, List<String>> entry : blockedUsers.entrySet()) {
                    String blocker = entry.getKey();
                    for (String blocked : entry.getValue()) {
                        writer.println(blocker + ":" + blocked);
                    }
                }
            } catch (IOException e) {
                System.out.println("Error al guardar el archivo de bloqueados: " + e.getMessage());
            }
        }
        
        /**
         * Verifica si un usuario ha sido bloqueado por otro.
         * @param recipient El que podría haber bloqueado.
         * @param sender El que podría estar bloqueado.
         * @return true si el sender está bloqueado por el recipient.
         */
        private boolean isBlocked(String recipient, String sender) {
            List<String> blockedList = blockedUsers.get(recipient);
            return blockedList != null && blockedList.contains(sender);
        }

        // Dentro de la clase ClientHandler en Servidor.java

        private void handleSendMessage(String entrada) {
        String[] partes = entrada.split(" ", 3);
        if (partes.length < 3) {
            escritor.println("ERROR_INVALID_SEND_FORMAT");
            return;
        }
        String destinatario = partes[1];
        String mensaje = partes[2];

        // VERIFICACIÓN 1: ¿El destinatario me ha bloqueado? (Esta ya la tenías)
        if (isBlocked(destinatario, usuarioActual)) {
            escritor.println("MESSAGE_FAILURE_BLOCKED_BY_RECIPIENT"); // Le cambiamos el nombre para ser más claros
            return;
        }

        // VERIFICACIÓN 2: ¿Yo (remitente) he bloqueado a este destinatario? (Esta es la nueva)
        if (isBlocked(usuarioActual, destinatario)) {
            escritor.println("MESSAGE_FAILURE_YOU_BLOCKED_RECIPIENT");
            return;
        }

        // El resto del código sigue igual...
        String mensajeCompleto = "MESSAGE_FROM " + usuarioActual + ": " + mensaje;
        guardarMensaje(usuarioActual, "Yo a " + destinatario + ": " + mensaje);
    
        PrintWriter writerDestinatario = clientWriters.get(destinatario);
        if (writerDestinatario != null) {
            writerDestinatario.println(mensajeCompleto);
            guardarMensaje(destinatario, "De " + usuarioActual + ": " + mensaje);
            escritor.println("MESSAGE_SENT_SUCCESS");
        } else {
            guardarMensaje(destinatario, "[PENDIENTE] De " + usuarioActual + ": " + mensaje);
            escritor.println("MESSAGE_SENT_OFFLINE");
            }
        }

        private boolean userExists(String username) {
            File file = new File("usuariosContraseñas.txt");
            if (!file.exists()) return false;
            try (BufferedReader reader = new BufferedReader(new FileReader(file))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    String[] parts = line.split(":");
                    if (parts.length > 0 && parts[0].equals(username)) {
                        return true;
                    }
                }
            } catch (IOException e) {
                return false;
            }
            return false;
        }

        // --- El resto de tus métodos (handleLogin, handleRegister, deleteUser, etc.) ---
        // --- permanecen igual que en tu última versión. ---

        private void deleteUser() throws IOException {
            String contraseña = lectorSocket.readLine();
            boolean esValida = verificarCredenciales(usuarioActual, contraseña);
            if (esValida) {
                if (eliminarCredencialesUsuario(usuarioActual)) {
                    eliminarHistorial(usuarioActual);
                    escritor.println("DELETE_USER_SUCCESS");
                    clientWriters.remove(usuarioActual);
                    socket.close();
                } else {
                    escritor.println("DELETE_USER_FAILURE_SERVER");
                }
            } else {
                escritor.println("DELETE_USER_FAILURE_PASSWORD");
            }
        }

        private boolean verificarCredenciales(String usuario, String contraseña) {
            try (BufferedReader lectorArchivo = new BufferedReader(new FileReader("usuariosContraseñas.txt"))) {
                String linea;
                while ((linea = lectorArchivo.readLine()) != null) {
                    String[] partes = linea.split(":");
                    if (partes.length == 2 && partes[0].equals(usuario) && partes[1].equals(contraseña)) {
                        return true;
                    }
                }
            } catch (IOException e) {
                System.out.println("Error al leer el archivo de credenciales: " + e.getMessage());
            }
            return false;
        }

        private boolean eliminarCredencialesUsuario(String usuarioAEliminar) {
            File archivo = new File("usuariosContraseñas.txt");
            List<String> lineasConservadas = new ArrayList<>();
            try (BufferedReader reader = new BufferedReader(new FileReader(archivo))) {
                String lineaActual;
                while ((lineaActual = reader.readLine()) != null) {
                    if (!lineaActual.startsWith(usuarioAEliminar + ":")) {
                        lineasConservadas.add(lineaActual);
                    }
                }
            } catch (IOException e) {
                System.out.println("Error al leer archivo para eliminar usuario: " + e.getMessage());
                return false;
            }
            try (PrintWriter writer = new PrintWriter(new FileWriter(archivo, false))) {
                for (String linea : lineasConservadas) {
                    writer.println(linea);
                }
            } catch (IOException e) {
                System.out.println("Error al escribir archivo para eliminar usuario: " + e.getMessage());
                return false;
            }
            return true;
        }

        private boolean handleLogin() throws IOException {
            String usuario = lectorSocket.readLine();
            String contraseña = lectorSocket.readLine();
            if (verificarCredenciales(usuario, contraseña)) {
                escritor.println("LOGIN_SUCCESS");
                this.usuarioActual = usuario;
                enviarHistorial();
                return true;
            } else {
                escritor.println("LOGIN_FAILURE");
                return false;
            }
        }
        
        private void handleRegister() throws IOException {
             String usuario = lectorSocket.readLine();
             String contraseña = lectorSocket.readLine();
             if (userExists(usuario)) {
                 escritor.println("REGISTER_FAILURE");
             } else {
                 try (PrintWriter escritorArchivo = new PrintWriter(new FileWriter("usuariosContraseñas.txt", true))) {
                     escritorArchivo.println(usuario + ":" + contraseña);
                     escritor.println("REGISTER_SUCCESS");
                 }
             }
        }

        private void handleDeleteMessage(String entrada) {
            try {
                int lineaAEliminar = Integer.parseInt(entrada.split(" ")[1]);
                if (eliminarMensaje(usuarioActual, lineaAEliminar)) {
                    escritor.println("MESSAGE_DELETED_SUCCESS");
                } else {
                    escritor.println("MESSAGE_DELETED_FAILURE");
                }
            } catch (Exception e) {
                escritor.println("MESSAGE_DELETED_FAILURE");
            }
        }

        private void handleDeleteHistory() {
            if (eliminarHistorial(usuarioActual)) {
                escritor.println("HISTORY_DELETED_SUCCESS");
            } else {
                escritor.println("HISTORY_DELETED_FAILURE");
            }
        }
        
        private void enviarHistorial() {
            File archivoHistorial = new File("mensajes_" + usuarioActual + ".txt");
            if (archivoHistorial.exists()) {
                try (BufferedReader lectorHistorial = new BufferedReader(new FileReader(archivoHistorial))) {
                    String mensajeHistorial;
                    while ((mensajeHistorial = lectorHistorial.readLine()) != null) {
                        escritor.println(mensajeHistorial);
                    }
                } catch (IOException e) {
                    e.printStackTrace();
                }
            }
            escritor.println("END_OF_HISTORY");
        }

        private void guardarMensaje(String usuario, String mensaje) {
            try (PrintWriter escritorMensajes = new PrintWriter(new FileWriter("mensajes_" + usuario + ".txt", true))) {
                escritorMensajes.println(mensaje);
            } catch (IOException e) {
                e.printStackTrace();
            }
        }

        private boolean eliminarMensaje(String usuario, int lineaAEliminar) {
            File archivo = new File("mensajes_" + usuario + ".txt");
            if (!archivo.exists()) return false;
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
            if (lineaAEliminar < 1 || lineaAEliminar > lineas.size()) return false;
            lineas.remove(lineaAEliminar - 1);
            try (PrintWriter pw = new PrintWriter(new FileWriter(archivo, false))) {
                for (String l : lineas) {
                    pw.println(l);
                }
            } catch (IOException e) {
                e.printStackTrace();
                return false;
            }
            return true;
        }

        private boolean eliminarHistorial(String usuario) {
            File archivo = new File("mensajes_" + usuario + ".txt");
            return archivo.exists() && archivo.delete();
        }
    }
}