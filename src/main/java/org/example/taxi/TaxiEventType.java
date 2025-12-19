package org.example.taxi;

public enum TaxiEventType {         // Тип события от такси к диспетчеру
    TRIP_COMPLETED,                 // Поездка завершена
    TAXI_BROKE,                     // Такси "сломалось"
    LOW_BATTERY,                    // Низкий заряд
    ASSIGNMENT_REJECTED             // Не смог принять заказ (редкий кейс)
}
