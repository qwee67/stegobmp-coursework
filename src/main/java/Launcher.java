/** Запускает программу стеганографии через Gradle или исполняемый JAR. */
public final class Launcher {
    /** Запрет создания экземпляра служебного класса. */
    private Launcher() { }

    /** Передаёт управление точке входа графического приложения.
     * @param args аргументы командной строки */
    public static void main(String[] args) {
        StegoApplication.main(args);
    }
}
