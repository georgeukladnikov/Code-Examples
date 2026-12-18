package chat;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Простой сервер чата: принимает подключения и рассылает каждое сообщение всем клиентам.
 * Протокол: первая строка от клиента — имя, далее каждая строка — сообщение.
 */
public class ChatServer {

    public static final int PORT = 5555;

    private final Set<PrintWriter> clients = ConcurrentHashMap.newKeySet();

    public static void main(String[] args) throws IOException {
        int port = args.length > 0 ? Integer.parseInt(args[0]) : PORT;
        new ChatServer().start(port);
    }

    public void start(int port) throws IOException {
        try (ServerSocket serverSocket = new ServerSocket(port)) {
            System.out.println("Сервер чата запущен на порту " + port);
            while (true) {
                Socket socket = serverSocket.accept();
                Thread.ofVirtual().start(() -> handleClient(socket));
            }
        }
    }

    private void handleClient(Socket socket) {
        String name = null;
        PrintWriter out = null;
        try (socket;
             BufferedReader in = new BufferedReader(
                     new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8))) {

            out = new PrintWriter(socket.getOutputStream(), true, StandardCharsets.UTF_8);

            name = in.readLine();
            if (name == null || name.isBlank()) {
                return;
            }
            name = name.strip();

            clients.add(out);
            broadcast("* " + name + " вошёл в чат");

            String line;
            while ((line = in.readLine()) != null) {
                if (!line.isBlank()) {
                    broadcast(name + ": " + line);
                }
            }
        } catch (IOException e) {
            // клиент отключился — это нормально
        } finally {
            if (out != null) {
                clients.remove(out);
            }
            if (name != null && !name.isBlank()) {
                broadcast("* " + name + " покинул чат");
            }
        }
    }

    private void broadcast(String message) {
        System.out.println(message);
        for (PrintWriter client : clients) {
            client.println(message);
        }
    }
}