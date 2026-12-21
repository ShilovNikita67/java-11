
package org.example;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class ChatServer {

    private static final Logger logger =
            LoggerFactory.getLogger(ChatServer.class);

    private static final int PORT =
            ConfigReader.getInt("server.port");

    private final ExecutorService clientPool =
            Executors.newCachedThreadPool();

    public void start() {
        try (ServerSocket serverSocket = new ServerSocket(PORT)) {

            logger.info("Сервер запущен на порту {}", PORT);

            while (true) {
                Socket clientSocket = serverSocket.accept();

                logger.info("Подключился клиент: {}",
                        clientSocket.getInetAddress());

                clientPool.execute(
                        new ClientHandler(clientSocket)
                );
            }

        } catch (IOException e) {
            logger.error("Ошибка работы сервера", e);
        } finally {
            clientPool.shutdown();
        }
    }

    public static void main(String[] args) {
        ChatServer server = new ChatServer();
        server.start();
    }
}
