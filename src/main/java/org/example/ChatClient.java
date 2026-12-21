
package org.example;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.Socket;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

public class ChatClient {

    private static final Logger logger =
            LoggerFactory.getLogger(ChatClient.class);

    private static final String HOST =
            ConfigReader.get("server.host");

    private static final int PORT =
            ConfigReader.getInt("server.port");

    private final BlockingQueue<String> userLists =
            new LinkedBlockingQueue<>();

    public void start() {
        try (BufferedReader console = new BufferedReader(
                new InputStreamReader(System.in))) {

            System.out.print("Введите ваш никнейм: ");
            String username = console.readLine();

            if (username == null || username.trim().isEmpty()) {
                System.out.println("Некорректный никнейм.");
                return;
            }

            try (
                    Socket socket = new Socket(HOST, PORT);
                    BufferedReader serverReader = new BufferedReader(
                            new InputStreamReader(socket.getInputStream())
                    );
                    PrintWriter serverWriter = new PrintWriter(
                            socket.getOutputStream(), true
                    )
            ) {
                serverWriter.println(username.trim());

                System.out.println("Подключение к чату успешно!");

                Thread receiver = new Thread(() -> {
                    try {
                        String message;

                        while ((message = serverReader.readLine()) != null) {
                            if (message.startsWith("/users ")) {
                                userLists.offer(message);
                            } else {
                                System.out.println();
                                System.out.println(message);
                            }
                        }

                    } catch (IOException e) {
                        logger.error("Ошибка получения сообщений", e);
                    }
                });

                receiver.setDaemon(true);
                receiver.start();

                boolean running = true;

                while (running) {
                    System.out.println();
                    System.out.println("===== МЕНЮ ЧАТА =====");
                    System.out.println("1. Широковещательное сообщение");
                    System.out.println("2. Личное сообщение");
                    System.out.println("3. Список пользователей");
                    System.out.println("4. Выход");
                    System.out.print("Выберите действие: ");

                    String choice = console.readLine();

                    if (choice == null) {
                        break;
                    }

                    switch (choice) {
                        case "1":
                            System.out.print("Введите сообщение: ");
                            String broadcast = console.readLine();

                            if (broadcast != null &&
                                    !broadcast.trim().isEmpty()) {
                                serverWriter.println("/all " + broadcast);
                            }
                            break;

                        case "2":
                            sendPrivateMessage(console, serverWriter);
                            break;

                        case "3":
                            requestUsers(serverWriter);
                            break;

                        case "4":
                            serverWriter.println("/exit");
                            running = false;
                            break;

                        default:
                            System.out.println("Неверный выбор.");
                    }
                }

                System.out.println("Вы отключились от чата.");

            } catch (IOException e) {
                logger.error("Не удалось подключиться к серверу", e);
                System.out.println("Ошибка подключения к серверу!");
            }

        } catch (IOException e) {
            logger.error("Ошибка чтения консоли", e);
        }
    }

    private void sendPrivateMessage(
            BufferedReader console,
            PrintWriter serverWriter
    ) throws IOException {

        List<String> users = requestUsers(serverWriter);

        if (users.isEmpty()) {
            System.out.println("Нет других пользователей в чате.");
            return;
        }

        System.out.println("Выберите получателя:");

        for (int i = 0; i < users.size(); i++) {
            System.out.println((i + 1) + ". " + users.get(i));
        }

        System.out.print("Номер пользователя: ");
        String choice = console.readLine();

        int number;

        try {
            number = Integer.parseInt(choice);
        } catch (NumberFormatException e) {
            System.out.println("Введите число.");
            return;
        }

        if (number < 1 || number > users.size()) {
            System.out.println("Неверный номер пользователя.");
            return;
        }

        String recipient = users.get(number - 1);

        System.out.print("Введите личное сообщение: ");
        String message = console.readLine();

        if (message != null && !message.trim().isEmpty()) {
            serverWriter.println("/to " + recipient + " " + message);
        }
    }

    private List<String> requestUsers(PrintWriter serverWriter) {
        userLists.clear();
        serverWriter.println("/users");

        try {
            String response = userLists.poll(5, TimeUnit.SECONDS);

            if (response == null) {
                System.out.println(
                        "Не удалось получить список пользователей."
                );
                return new ArrayList<>();
            }

            String users = response.substring("/users ".length());

            List<String> result = new ArrayList<>();

            if (!users.isEmpty()) {
                String[] names = users.split(",");

                for (String name : names) {
                    if (!name.isEmpty()) {
                        result.add(name);
                    }
                }
            }

            System.out.println("Подключённые пользователи:");

            if (result.isEmpty()) {
                System.out.println("Других пользователей нет.");
            } else {
                for (int i = 0; i < result.size(); i++) {
                    System.out.println(
                            (i + 1) + ". " + result.get(i)
                    );
                }
            }

            return result;

        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            logger.error("Ожидание списка пользователей прервано", e);
            return new ArrayList<>();
        }
    }

    public static void main(String[] args) {
        ChatClient client = new ChatClient();
        client.start();
    }
}
