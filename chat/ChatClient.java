package chat;

import javafx.application.Application;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.stage.Stage;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

/**
 * JavaFX-клиент чата.
 */
public class ChatClient extends Application {

    private final ListView<String> messages = new ListView<>();
    private final TextField hostField = new TextField("localhost");
    private final TextField portField = new TextField(String.valueOf(ChatServer.PORT));
    private final TextField nameField = new TextField("Гость");
    private final Button connectButton = new Button("Подключиться");
    private final TextField inputField = new TextField();
    private final Button sendButton = new Button("Отправить");

    private Socket socket;
    private PrintWriter out;

    public static void main(String[] args) {
        launch(args);
    }

    @Override
    public void start(Stage stage) {
        portField.setPrefColumnCount(5);
        HBox top = new HBox(8,
                new Label("Хост:"), hostField,
                new Label("Порт:"), portField,
                new Label("Имя:"), nameField,
                connectButton);
        top.setPadding(new Insets(8));

        inputField.setPromptText("Введите сообщение и нажмите Enter");
        HBox.setHgrow(inputField, Priority.ALWAYS);
        HBox bottom = new HBox(8, inputField, sendButton);
        bottom.setPadding(new Insets(8));

        BorderPane root = new BorderPane(messages, top, null, bottom, null);
        BorderPane.setMargin(messages, new Insets(0, 8, 0, 8));

        connectButton.setOnAction(e -> toggleConnection());
        sendButton.setOnAction(e -> sendMessage());
        inputField.setOnAction(e -> sendMessage());
        setConnected(false);

        stage.setTitle("JavaFX Чат");
        stage.setScene(new Scene(root, 720, 480));
        stage.setOnCloseRequest(e -> disconnect());
        stage.show();
    }

    private void toggleConnection() {
        if (socket != null) {
            disconnect();
            return;
        }
        String host = hostField.getText().strip();
        String name = nameField.getText().strip();
        int port;
        try {
            port = Integer.parseInt(portField.getText().strip());
        } catch (NumberFormatException ex) {
            addMessage("! Неверный порт");
            return;
        }
        if (name.isEmpty()) {
            addMessage("! Введите имя");
            return;
        }

        connectButton.setDisable(true);
        // подключаемся в фоне, чтобы не блокировать интерфейс
        Thread.ofVirtual().start(() -> {
            try {
                Socket s = new Socket(host, port);
                PrintWriter w = new PrintWriter(s.getOutputStream(), true, StandardCharsets.UTF_8);
                w.println(name);
                Platform.runLater(() -> {
                    socket = s;
                    out = w;
                    setConnected(true);
                    addMessage("* Подключено к " + host + ":" + port);
                    inputField.requestFocus();
                });
                listen(s);
            } catch (IOException ex) {
                Platform.runLater(() -> {
                    addMessage("! Не удалось подключиться: " + ex.getMessage());
                    setConnected(false);
                });
            }
        });
    }

    /** Читает входящие сообщения сервера до разрыва соединения. */
    private void listen(Socket s) {
        try (BufferedReader in = new BufferedReader(
                new InputStreamReader(s.getInputStream(), StandardCharsets.UTF_8))) {
            String line;
            while ((line = in.readLine()) != null) {
                String msg = line;
                Platform.runLater(() -> addMessage(msg));
            }
        } catch (IOException ignored) {
            // соединение закрыто
        }
        Platform.runLater(() -> {
            if (socket == s) {
                socket = null;
                out = null;
                setConnected(false);
                addMessage("* Соединение закрыто");
            }
        });
    }

    private void sendMessage() {
        String text = inputField.getText().strip();
        if (text.isEmpty() || out == null) {
            return;
        }
        out.println(text);
        inputField.clear();
    }

    private void disconnect() {
        Socket s = socket;
        socket = null;
        out = null;
        if (s != null) {
            try {
                s.close();
            } catch (IOException ignored) {
            }
            addMessage("* Отключено");
        }
        setConnected(false);
    }

    private void setConnected(boolean connected) {
        connectButton.setDisable(false);
        connectButton.setText(connected ? "Отключиться" : "Подключиться");
        hostField.setDisable(connected);
        portField.setDisable(connected);
        nameField.setDisable(connected);
        inputField.setDisable(!connected);
        sendButton.setDisable(!connected);
    }

    private void addMessage(String message) {
        messages.getItems().add(message);
        messages.scrollTo(messages.getItems().size() - 1);
    }
}