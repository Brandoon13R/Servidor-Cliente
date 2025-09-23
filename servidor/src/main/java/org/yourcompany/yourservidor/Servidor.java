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

/**
 * Clase principal del servidor de chat.
 * Escucha conexiones entrantes de clientes y las maneja en hilos separados.
 */
public class Servidor {
    
    // Mapa thread-safe para almacenar los flujos de salida de cada cliente conectado.
    // La clave es el nombre de usuario y el valor es el PrintWriter para enviarle mensajes.
    // ConcurrentHashMap permite modificaciones seguras desde múltiples hilos.
    private static Map<String, PrintWriter> clientWriters = new ConcurrentHashMap<>();

    /**
     * Método principal que inicia el servidor.
     * @param args Argumentos de la línea de comandos (no se utilizan).
     * @throws IOException Si ocurre un error de E/S al abrir el socket.
     */
    public static void main(String[] args) throws IOException {
        System.out.println("Servidor de chat iniciado...");
        // Se crea un ServerSocket en el puerto 8080 que escuchará las conexiones.
        try (ServerSocket socketEspecial = new ServerSocket(8080)) {
            // Bucle infinito para aceptar conexiones de clientes de forma continua.
            while (true) {
                // El método accept() bloquea la ejecución hasta que un cliente se conecta.
                // Por cada conexión, se crea y se inicia un nuevo hilo ClientHandler.
                new ClientHandler(socketEspecial.accept()).start();
            }
        }
    }

    /**
     * Clase interna que maneja la comunicación con un único cliente en un hilo separado.
     * Cada instancia de ClientHandler es un hilo independiente.
     */
    private static class ClientHandler extends Thread {
        private final Socket socket; // Socket para la comunicación con el cliente.
        private PrintWriter escritor; // Flujo para enviar datos al cliente.
        private BufferedReader lectorSocket; // Flujo para leer datos del cliente.
        private String usuarioActual; // Nombre del usuario una vez autenticado.

        /**
         * Constructor que inicializa el manejador con el socket del cliente.
         * @param socket El socket de la conexión del cliente.
         */
        public ClientHandler(Socket socket) {
            this.socket = socket;
        }

        /**
         * Lógica principal del hilo del cliente. Se ejecuta cuando se llama a start().
         */
        @Override
        public void run() {
            try {
                System.out.println("Cliente conectado desde " + socket.getInetAddress());
                // Inicializa los flujos de entrada y salida para comunicarse con el cliente.
                lectorSocket = new BufferedReader(new InputStreamReader(socket.getInputStream()));
                escritor = new PrintWriter(socket.getOutputStream(), true);

                // Bucle de autenticación: se repite hasta que el login es exitoso.
                while (true) {
                    String comando = lectorSocket.readLine();
                    if (comando == null) return; // Si el cliente se desconecta, termina el hilo.

                    if (comando.equals("LOGIN")) {
                        if (handleLogin()) {
                            break; // Autenticación exitosa, se sale del bucle.
                        }
                    } else if (comando.equals("REGISTER")) {
                        handleRegister();
                    }
                }

                // Una vez autenticado, se registra al usuario en el mapa de clientes conectados.
                System.out.println(usuarioActual + " se ha conectado.");
                clientWriters.put(usuarioActual, escritor);

                // Bucle principal para procesar los mensajes y comandos del cliente.
                String entrada;
                while ((entrada = lectorSocket.readLine()) != null) {
                    if (entrada.startsWith("SEND ")) {
                        handleSendMessage(entrada);
                    } else if (entrada.startsWith("DELETE_MESSAGE ")) {
                        handleDeleteMessage(entrada);
                    } else if (entrada.equals("DELETE_HISTORY")) {
                        handleDeleteHistory();
                    } else {
                        // Si el comando no es reconocido, se notifica al cliente.
                        escritor.println("ERROR_UNKNOWN_COMMAND");
                    }
                }

            } catch (IOException e) {
                System.out.println("Error en la conexión con el cliente: " + e.getMessage());
            } finally {
                // Bloque de limpieza que se ejecuta siempre, incluso si hay una excepción.
                if (usuarioActual != null) {
                    // Si el usuario estaba logueado, se le elimina del mapa de conectados.
                    System.out.println(usuarioActual + " se ha desconectado.");
                    clientWriters.remove(usuarioActual);
                }
                try {
                    // Se cierra el socket para liberar los recursos.
                    socket.close();
                } catch (IOException e) {
                    // Ignorar la excepción al cerrar.
                }
            }
        }

        /**
         * Procesa la solicitud de LOGIN de un cliente.
         * @return true si el login fue exitoso, false en caso contrario.
         * @throws IOException Si hay un error de lectura.
         */
        private boolean handleLogin() throws IOException {
            String usuario = lectorSocket.readLine();
            String contraseña = lectorSocket.readLine();
            boolean encontrado = false;

            // Busca las credenciales en el archivo de usuarios.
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
                // Si el archivo no existe, el login no puede ser exitoso.
                encontrado = false;
            }

            if (encontrado) {
                escritor.println("LOGIN_SUCCESS");
                this.usuarioActual = usuario;
                enviarHistorial(); // Envía el historial de mensajes al cliente.
                return true;
            } else {
                escritor.println("LOGIN_FAILURE");
                return false;
            }
        }

        /**
         * Procesa la solicitud de REGISTER de un cliente.
         * @throws IOException Si hay un error de lectura/escritura.
         */
        private void handleRegister() throws IOException {
            String usuario = lectorSocket.readLine();
            String contraseña = lectorSocket.readLine();
            boolean usuarioExistente = false;

            File archivoUsuarios = new File("usuariosContraseñas.txt");
            if (archivoUsuarios.exists()) {
                // Verifica si el nombre de usuario ya está en uso.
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
                // Si no existe, añade el nuevo usuario al archivo.
                try (PrintWriter escritorArchivo = new PrintWriter(new FileWriter(archivoUsuarios, true))) {
                    escritorArchivo.println(usuario + ":" + contraseña);
                }
                escritor.println("REGISTER_SUCCESS");
            }
        }

        /**
         * Procesa y enruta un mensaje enviado por un cliente a otro o al servidor.
         * @param entrada El comando completo, ej: "SEND usuario_destino mensaje".
         */
        private void handleSendMessage(String entrada) {
            // Divide la entrada en "SEND", "destinatario", "mensaje".
            String[] partes = entrada.split(" ", 3);
            if (partes.length < 3) {
                escritor.println("ERROR_INVALID_SEND_FORMAT");
                return;
            }
            String destinatario = partes[1];
            String mensaje = partes[2];

            // Caso especial: el mensaje es para el servidor.
            if ("server".equalsIgnoreCase(destinatario)) {
                System.out.println("Mensaje para el Servidor de parte de [" + usuarioActual + "]: " + mensaje);
                String respuestaServidor = "El servidor recibió tu mensaje: '" + mensaje + "'";
                escritor.println("MESSAGE_FROM Servidor: " + respuestaServidor);
                
                // Guarda la conversación en el historial del usuario.
                guardarMensaje(usuarioActual, "Yo a Servidor: " + mensaje);
                guardarMensaje(usuarioActual, "De Servidor: " + respuestaServidor);
                return; // Termina el método aquí.
            }

            // Mensaje para otro usuario.
            String mensajeCompleto = "MESSAGE_FROM " + usuarioActual + ": " + mensaje;
            guardarMensaje(usuarioActual, "Yo a " + destinatario + ": " + mensaje);
            
            PrintWriter writerDestinatario = clientWriters.get(destinatario);
            if (writerDestinatario != null) {
                // Si el destinatario está conectado, se le envía el mensaje en tiempo real.
                writerDestinatario.println(mensajeCompleto);
                guardarMensaje(destinatario, "De " + usuarioActual + ": " + mensaje);
                escritor.println("MESSAGE_SENT_SUCCESS");
            } else {
                // Si está desconectado, se guarda el mensaje para su próxima sesión.
                guardarMensaje(destinatario, "[PENDIENTE] De " + usuarioActual + ": " + mensaje);
                escritor.println("MESSAGE_SENT_OFFLINE");
            }
        }
        
        /**
         * Maneja la solicitud de eliminar un mensaje específico del historial.
         * @param entrada Comando con el número de línea a eliminar.
         */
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

        /**
         * Maneja la solicitud de eliminar todo el historial de mensajes del usuario.
         */
        private void handleDeleteHistory() {
            if (eliminarHistorial(usuarioActual)) {
                escritor.println("HISTORY_DELETED_SUCCESS");
            } else {
                escritor.println("HISTORY_DELETED_FAILURE");
            }
        }

        /**
         * Lee el archivo de historial del usuario y se lo envía línea por línea.
         */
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
            // Envía una marca final para que el cliente sepa que el historial ha terminado.
            escritor.println("END_OF_HISTORY");
        }

        /**
         * Guarda una línea de mensaje en el archivo de historial de un usuario.
         * @param usuario El nombre del usuario cuyo historial se modificará.
         * @param mensaje El mensaje a guardar.
         */
        private void guardarMensaje(String usuario, String mensaje) {
            try (PrintWriter escritorMensajes = new PrintWriter(new FileWriter("mensajes_" + usuario + ".txt", true))) {
                escritorMensajes.println(mensaje);
            } catch (IOException e) {
                e.printStackTrace();
            }
        }

        /**
         * Elimina una línea específica del archivo de historial de un usuario.
         * @param usuario El usuario afectado.
         * @param lineaAEliminar El número de la línea a borrar (empezando en 1).
         * @return true si se eliminó con éxito.
         */
        private boolean eliminarMensaje(String usuario, int lineaAEliminar) {
            File archivo = new File("mensajes_" + usuario + ".txt");
            if (!archivo.exists()) return false;
            
            // Lee todas las líneas del archivo a una lista en memoria.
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

            // Valida el número de línea y elimina la línea correspondiente.
            if (lineaAEliminar < 1 || lineaAEliminar > lineas.size()) return false;
            lineas.remove(lineaAEliminar - 1);
            
            // Sobrescribe el archivo con el contenido actualizado de la lista.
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

        /**
         * Elimina completamente el archivo de historial de un usuario.
         * @param usuario El nombre del usuario cuyo historial será borrado.
         * @return true si el archivo fue eliminado con éxito.
         */
        private boolean eliminarHistorial(String usuario) {
            File archivo = new File("mensajes_" + usuario + ".txt");
            return archivo.exists() && archivo.delete();
        }
    }
}