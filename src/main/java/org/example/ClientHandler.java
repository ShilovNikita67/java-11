
package org.example;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.Socket;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

public class ClientHandler implements Runnable {

    private static final Logger logger =
            LoggerFactory.getLogger(ClientHandler.class);

    private static final ConcurrentMap<String, ClientHandler> clients =
            new ConcurrentHashMap<>();

    private final Socket socket;
    private PrintWriter out;
    private String username;

    public ClientHandler(Socket socket) {
        this.socket = socket;
    }

    @Override
    public void run() {
        try (
                BufferedReader in = new BufferedReader(
                        new InputStreamReader(socket.getInputStream())
                );
                PrintWriter writer = new PrintWriter(
                        socket.getOutputStream(), true
                )
        ) {
            out = writer;

            username = in.readLine();

            if (username == null || username.trim().isEmpty()
                    || username.contains(" ")) {
                out.println("Некорректное имя пользователя.");
                return;
            }

            username = username.trim();

            if (clients.putIfAbsent(username, this) != null) {
                out.println("Это имя уже занято!");
                return;
            }

            logger.info("Пользователь {} подключился", username);

            broadcast("[SERVER -> ALL]: "
                    + username + " присоединился к чату!");

            String message;

            while ((message = in.readLine()) != null) {

                if (message.equalsIgnoreCase("/exit")) {
                    break;
                }

                if (message.equals("/users")) {
                    sendUsers();
                } else if (message.startsWith("/all ")) {
                    sendBroadcast(message.substring(5));
                } else if (message.startsWith("/to ")) {
                    sendPrivateMessage(message);
                } else {
                    out.println("Неизвестная команда.");
                }
            }

        } catch (IOException e) {
            logger.error("Ошибка обработки клиента", e);
        } finally {
            if (username != null && clients.remove(username, this)) {
                broadcast("[SERVER -> ALL]: "
                        + username + " покинул чат!");

                logger.info("Пользователь {} отключился", username);
            }

            try {
                socket.close();
            } catch (IOException e) {
                logger.error("Ошибка закрытия соединения", e);
            }
        }
    }

    private void sendUsers() {
        StringBuilder result = new StringBuilder("/users ");

        for (String name : clients.keySet()) {
            if (!name.equals(username)) {
                result.append(name).append(",");
            }
        }

        out.println(result);
    }

    private void sendBroadcast(String text) {
        String formattedMessage =
                "[" + username + " -> ALL]: " + text;

        logger.info("Входящее сообщение: отправитель={}, получатель=ALL, текст={}",
                username, text);

        broadcast(formattedMessage);
    }

    private void sendPrivateMessage(String message) {
        String[] parts = message.split(" ", 3);

        if (parts.length < 3) {
            out.println("Использование: /to имя сообщение");
            return;
        }

        String recipientName = parts[1];
        String text = parts[2];

        ClientHandler recipient = clients.get(recipientName);

        if (recipient == null) {
            out.println("Пользователь не найден.");
            return;
        }

        String formattedMessage =
                "[" + username + " -> " + recipientName + "]: " + text;

        recipient.out.println(formattedMessage);

        logger.info("Входящее сообщение: отправитель={}, получатель={}, текст={}",
                username, recipientName, text);
    }

    private void broadcast(String message) {
        for (ClientHandler client : clients.values()) {
            client.out.println(message);
        }
    }
}
