import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.Locale;
import javafx.application.Application;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.image.ImageView;
import javafx.scene.image.WritableImage;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import javafx.stage.Stage;
import javax.imageio.ImageIO;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/** Окно для вложения текста в BMP и просмотра младших разрядов. */
public final class StegoApplication extends Application {
    /** Журнал событий приложения. */
    private static final Logger LOG = LogManager.getLogger(StegoApplication.class);
    /** Путь исходного изображения. */
    private final TextField sourcePath = new TextField();
    /** Путь изображения с сообщением. */
    private final TextField resultPath = new TextField();
    /** Ввод и просмотр сообщения. */
    private final TextArea message = new TextArea();
    /** Строка состояния операции. */
    private final Label status = new Label("Выберите исходное изображение BMP.");
    /** Четыре области просмотра изображений и младших битов. */
    private final ImageView[] previews = {new ImageView(), new ImageView(), new ImageView(), new ImageView()};
    /** Исходное изображение. */
    private BufferedImage original;
    /** Изображение с сообщением. */
    private BufferedImage encoded;
    /** Главное окно. */
    private Stage stage;

    /** Создаёт окно и связывает команды с обработчиками. */
    @Override public void start(Stage primaryStage) {
        stage = primaryStage;
        VBox root = new VBox(8, pathRow("Оригинал BMP:", sourcePath, false),
                pathRow("Изображение с текстом:", resultPath, true), imageGrid(), controls());
        root.setPadding(new Insets(10));
        stage.setTitle("Стеганография BMP — метод НЗБ");
        stage.setScene(new Scene(root, 1100, 800));
        stage.setMinWidth(760);
        stage.setMinHeight(600);
        stage.show();
        LOG.info("Приложение запущено");
    }

    /** Создаёт строку ввода пути и диалог выбора BMP-файла.
     * @param caption подпись поля
     * @param input поле пути
     * @param save признак выбора пути сохранения
     * @return строка элементов управления */
    private HBox pathRow(String caption, TextField input, boolean save) {
        Button browse = new Button("Обзор...");
        browse.setOnAction(event -> chooseFile(input, save));
        HBox.setHgrow(input, Priority.ALWAYS);
        return new HBox(8, new Label(caption), input, browse);
    }

    /** Заполняет поле путём, выбранным в файловом диалоге.
     * @param input поле для выбранного пути
     * @param save признак диалога сохранения */
    private void chooseFile(TextField input, boolean save) {
        FileChooser chooser = new FileChooser();
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("Изображения BMP", "*.bmp"));
        File file = save ? chooser.showSaveDialog(stage) : chooser.showOpenDialog(stage);
        if (file != null) input.setText(file.getAbsolutePath());
    }

    /** Формирует сетку из четырёх подписанных панелей просмотра.
     * @return сетка областей просмотра */
    private GridPane imageGrid() {
        GridPane grid = new GridPane();
        grid.setHgap(8);
        grid.setVgap(8);
        String[] names = {"Оригинал", "Изображение с вложением", "Младшие биты оригинала",
                "Младшие биты изображения с вложением"};
        for (int i = 0; i < previews.length; i++) {
            ImageView image = previews[i];
            image.setPreserveRatio(true);
            image.setSmooth(false);
            VBox pane = new VBox(4, new Label(names[i]), image);
            pane.setStyle("-fx-border-color: #b0b0b0; -fx-padding: 5;");
            image.fitWidthProperty().bind(pane.widthProperty().subtract(12));
            image.fitHeightProperty().bind(pane.heightProperty().subtract(32));
            grid.add(pane, i % 2, i / 2);
            GridPane.setHgrow(pane, Priority.ALWAYS);
            GridPane.setVgrow(pane, Priority.ALWAYS);
            pane.setMaxSize(Double.MAX_VALUE, Double.MAX_VALUE);
        }
        VBox.setVgrow(grid, Priority.ALWAYS);
        return grid;
    }

    /** Создаёт поле сообщения, команды и строку состояния.
     * @return панель управления */
    private VBox controls() {
        message.setPrefRowCount(3);
        message.setWrapText(true);
        HBox buttons = new HBox(8, button("Открыть оригинал", () -> runAction(this::loadOriginal)),
                button("Вложить и сохранить BMP", () -> runAction(this::embed)),
                button("Открыть результат и извлечь", () -> runAction(this::extract)));
        return new VBox(6, new Label("Текст для вложения / извлечённый текст"), message, buttons, status);
    }

    /** Создаёт кнопку и регистрирует действие при нажатии.
     * @param text подпись кнопки
     * @param action выполняемая команда
     * @return настроенная кнопка */
    private static Button button(String text, Runnable action) {
        Button button = new Button(text);
        button.setOnAction(event -> action.run());
        return button;
    }

    /** Обозначает действие, которое может завершиться ошибкой ввода-вывода. */
    @FunctionalInterface private interface CheckedAction {
        /** Выполняет выбранную операцию.
         * @throws IOException при ошибке ввода или вывода */
        void run() throws IOException;
    }

    /** Выполняет действие и выводит пользователю сообщение об ошибке.
     * @param action операция ввода-вывода */
    private void runAction(CheckedAction action) {
        try {
            action.run();
        } catch (IOException | InvalidPathException | SecurityException ex) {
            LOG.warn("Операция не выполнена: {}", ex.getMessage());
            status.setText("Ошибка: " + ex.getMessage());
            Alert alert = new Alert(Alert.AlertType.ERROR);
            alert.initOwner(stage);
            alert.setTitle("Ошибка");
            alert.setHeaderText(null);
            alert.setContentText(ex.getMessage());
            alert.showAndWait();
        }
    }

    /** Получает нормализованный путь из непустого поля.
     * @param field поле с путём
     * @return абсолютный нормализованный путь
     * @throws IOException если поле пустое */
    private static Path path(TextField field) throws IOException {
        String value = field.getText().trim();
        if (value.isEmpty()) throw new IOException("Укажите путь к файлу.");
        return Path.of(value).toAbsolutePath().normalize();
    }

    /** Проверяет сигнатуру и читает BMP стандартными средствами Java.
     * @param path путь к BMP
     * @return прочитанное изображение
     * @throws IOException если файл не является доступным изображением BMP */
    private static BufferedImage readBmp(Path path) throws IOException {
        try (InputStream input = Files.newInputStream(path)) {
            if (input.read() != 'B' || input.read() != 'M') throw new IOException("Файл не является BMP.");
        }
        BufferedImage image = ImageIO.read(path.toFile());
        if (image == null) throw new IOException("Не удалось прочитать изображение BMP.");
        return image;
    }

    /** Открывает оригинал, показывает его и доступный размер сообщения.
     * @throws IOException если изображение не удалось прочитать */
    private void loadOriginal() throws IOException {
        original = readBmp(path(sourcePath));
        encoded = null;
        refreshPreviews();
        status.setText("Оригинал открыт. Максимальный размер текста: " + StegoCodec.capacityBytes(original) + " байт UTF-8.");
        LOG.info("Оригинал BMP открыт, размер {}x{}", original.getWidth(), original.getHeight());
    }

    /** Встраивает введённый текст и сохраняет отдельный BMP без перезаписи.
     * @throws IOException если данные недопустимы или файл не удалось сохранить */
    private void embed() throws IOException {
        Path source = path(sourcePath);
        Path result = path(resultPath);
        if (!result.toString().toLowerCase(Locale.ROOT).endsWith(".bmp"))
            throw new IOException("Выходной файл должен иметь расширение .bmp.");
        if (source.equals(result) || (Files.exists(result) && Files.isSameFile(source, result)))
            throw new IOException("Исходный и выходной файлы должны отличаться.");
        if (Files.exists(result)) throw new IOException("Выходной файл уже существует. Выберите другое имя.");
        Path parent = result.getParent();
        if (parent == null || !Files.isDirectory(parent)) throw new IOException("Папка назначения не существует.");
        BufferedImage input = readBmp(source);
        BufferedImage output = StegoCodec.embed(input, message.getText());
        Path temporary = Files.createTempFile(parent, "stego-", ".bmp");
        try {
            if (!ImageIO.write(output, "bmp", temporary.toFile())) throw new IOException("Запись BMP недоступна.");
            Files.move(temporary, result);
        } finally {
            Files.deleteIfExists(temporary);
        }
        original = input;
        encoded = readBmp(result);
        refreshPreviews();
        status.setText("Сообщение вложено и сохранено: " + result);
        LOG.info("Сообщение вложено в BMP, размер {} байт", message.getText().getBytes(java.nio.charset.StandardCharsets.UTF_8).length);
    }

    /** Читает изображение результата и отображает восстановленный текст.
     * @throws IOException если файл или сообщение не удалось прочитать */
    private void extract() throws IOException {
        BufferedImage image = readBmp(path(resultPath));
        String text = StegoCodec.extract(image);
        encoded = image;
        message.setText(text);
        refreshPreviews();
        status.setText("Сообщение извлечено из BMP.");
        LOG.info("Сообщение извлечено из BMP");
    }

    /** Обновляет изображения и представления младших разрядов. */
    private void refreshPreviews() {
        BufferedImage[] images = {original, encoded, original == null ? null : StegoCodec.visualizeBits(original),
                encoded == null ? null : StegoCodec.visualizeBits(encoded)};
        for (int i = 0; i < previews.length; i++) previews[i].setImage(convert(images[i]));
    }

    /** Преобразует пиксели BufferedImage в представление JavaFX.
     * @param source исходное изображение или null
     * @return изображение JavaFX или null */
    private static WritableImage convert(BufferedImage source) {
        if (source == null) return null;
        WritableImage image = new WritableImage(source.getWidth(), source.getHeight());
        for (int y = 0; y < source.getHeight(); y++)
            for (int x = 0; x < source.getWidth(); x++) image.getPixelWriter().setArgb(x, y, source.getRGB(x, y));
        return image;
    }

    /** Фиксирует завершение работы приложения. */
    @Override public void stop() { LOG.info("Приложение завершено"); }

    /** Запускает графическое приложение.
     * @param args аргументы командной строки */
    public static void main(String[] args) { launch(args); }
}
