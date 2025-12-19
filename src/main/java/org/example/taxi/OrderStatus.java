package org.example.taxi;

public enum OrderStatus { // состояния заявки заказ такси
    CREATED, // Создана генератором
    QUEUED, // Поставлена в очередь
    ASSIGNED, // Назначена такси
    PICKUP_IN_PROGRESS, // Такси едет к клиенту
    TRIP_IN_PROGRESS, // Такси везёт клиента
    COMPLETED, // Завершена
    CANCELLED, // Отменена (ошибка/таймаут/нет такси)
    FAILED // Провалена (например, такси сломалось)
}

