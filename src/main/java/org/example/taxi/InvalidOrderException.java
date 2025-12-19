package org.example.taxi;

public class InvalidOrderException extends Exception { // Ошибка валидации заявки
    public InvalidOrderException(String message) {
        super(message); // Передаём текст ошибки в конструктор Exception, чтобы он сохранился и был доступен через getMessage()
    }
}
