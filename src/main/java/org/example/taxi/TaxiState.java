package org.example.taxi;

public enum TaxiState { // Состояния такси
    FREE, // Свободно
    RESERVED, // Зарезервировано диспетчером (чтобы не было гонок)
    TO_PICKUP, // Едет к клиенту
    TO_DESTINATION, // Везёт клиента
    OFFLINE, // Не в строю (низкий заряд / поломка)
    SHUTDOWN // Остановлено (завершение симуляции)
}
