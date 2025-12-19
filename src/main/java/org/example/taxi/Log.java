package org.example.taxi;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter; // Форматирование времени

public final class Log {
    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("HH:mm:ss.SSS"); // общий формат времени
    private Log() { } // Запрещаем создание экземпляров

    public static synchronized void info(String msg) { // одновременно этот метод может выполнять только один поток
        String time = LocalDateTime.now().format(FMT); // берём текущее время
        String thread = Thread.currentThread().getName(); // получаем имя текущего потока
        System.out.println("[" + time + "][" + thread + "] " + msg); // Печатаем лог
    }

    public static synchronized void err(String msg, Throwable t) { // Лог ошибки + исключение
        info("ERROR: " + msg + " | " + t.getClass().getSimpleName() + ": " + t.getMessage());
    }

}
