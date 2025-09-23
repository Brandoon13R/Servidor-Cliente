/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 */
package org.yourcompany.yourservidor;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileNotFoundException;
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

public class Servidor {
    // Mapa thread-safe para almacenar los escritores de cada cliente conectado.
    // La clave es el nombre de usuario y el valor es el PrintWriter para enviarle mensajes.
    private static Map<String, PrintWriter> clientWriters = new ConcurrentHashMap<>();

    public static void main(String[] args) throws IOException {
        System.out.println("Servidor de chat iniciado...");
        try (ServerSocket socketEspecial = new ServerSocket(8080)) {
            while (true) {
                // Acepta una nueva conexión y la delega a un nuevo hilo ClientHandler.
                new ClientHandler(socketEspecial.accept()).start();
            }
        }
    }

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
                    if (comando == null) return; // Cliente se desconectó

                    if (comando.equals("LOGIN")) {
                        if (handleLogin()) {
                            break; // Autenticación exitosa, salir del bucle
                        }
                    } else if (comando.equals("REGISTER")) {
                        handleRegister();
                    }
                }

                // Una vez autenticado, se añade al mapa de clientes conectados
                System.out.println(usuarioActual + " se ha conectado.");
                clientWriters.put(usuarioActual, escritor);

                // Bucle principal para procesar mensajes del cliente
                String entrada;
                while ((entrada = lectorSocket.readLine()) != null) {
                    if (entrada.startsWith("SEND ")) {
                        handleSendMessage(entrada);
                    } else if (entrada.startsWith("DELETE_MESSAGE ")) {
                        handleDeleteMessage(entrada);
                    } else if (entrada.equals("DELETE_HISTORY")) {
                        handleDeleteHistory();
                    } else {
                        escritor.println("ERROR_UNKNOWN_COMMAND");
                    }
                }

            } catch (IOException e) {
                System.out.println("Error en la conexión con el cliente: " + e.getMessage());
            } finally {
                // Limpieza al desconectar el cliente
                if (usuarioActual != null) {
                    System.out.println(usuarioActual + " se ha desconectado.");
                    clientWriters.remove(usuarioActual);
                }
                try {
                    socket.close();
                } catch (IOException e) {
                    // Ignorar
                }
            }
        }

        private boolean handleLogin() throws IOException {
            String usuario = lectorSocket.readLine();
            String contraseña = lectorSocket.readLine();
            boolean encontrado = false;

            try (BufferedReader lectorArchivo = new BufferedReader(new FileReader("usuariosContraseñas.txt"))) {
                String linea;
                while ((linea = lectorArchivo.readLine()) != null) {
                    String[] partes = linea.split(":");
                    if (partes.length == 2 && partes[0].equals(usuario) && partes[1].equals(contraseña)) {
                        encontrado = true;
                        break;
                    }
                }
            } catch (FileNotFoundException e) {
                encontrado = false;
            }

            if (encontrado) {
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
            boolean usuarioExistente = false;

            File archivoUsuarios = new File("usuariosContraseñas.txt");
            if (archivoUsuarios.exists()) {
                try (BufferedReader lectorArchivo = new BufferedReader(new FileReader(archivoUsuarios))) {
                    String linea;
                    while ((linea = lectorArchivo.readLine()) != null) {
                        String[] partes = linea.split(":");
                        if (partes.length >= 1 && partes[0].equals(usuario)) {
                            usuarioExistente = true;
                            break;
                        }
                    }
                }
            }

            if (usuarioExistente) {
                escritor.println("REGISTER_FAILURE");
            } else {
                try (PrintWriter escritorArchivo = new PrintWriter(new FileWriter(archivoUsuarios, true))) {
                    escritorArchivo.println(usuario + ":" + contraseña);
                }
                escritor.println("REGISTER_SUCCESS");
            }
        }

        private void handleSendMessage(String entrada) {
            String[] partes = entrada.split(" ", 3);
            if (partes.length < 3) {
                escritor.println("ERROR_INVALID_SEND_FORMAT");
                return;
            }
            String destinatario = partes[1];
            String mensaje = partes[2];

            // **CAMBIO APLICADO AQUÍ**
            // Verificamos si el mensaje es para el servidor
            if ("server".equalsIgnoreCase(destinatario)) {
                System.out.println("Mensaje para el Servidor de parte de [" + usuarioActual + "]: " + mensaje);
                String respuestaServidor = "El servidor recibió tu mensaje: '" + mensaje + "'";
                escritor.println("MESSAGE_FROM Servidor: " + respuestaServidor);
                
                // Guardamos la conversación con el servidor en el historial del usuario
                guardarMensaje(usuarioActual, "Yo a Servidor: " + mensaje);
                guardarMensaje(usuarioActual, "De Servidor: " + respuestaServidor);
                return; // Terminamos el método aquí, ya que el mensaje fue procesado.
            }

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