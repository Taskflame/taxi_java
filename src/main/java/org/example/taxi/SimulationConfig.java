package org.example.taxi;

public final class SimulationConfig { // тут у меня лежат настройки симуляции (какой город, как быстро ездит такси...)
    public final double minX;
    public final double maxX;
    public final double minY;
    public final double maxY;

    public final double taxiSpeedUnitsPerSec; // Скорость такси (условные единицы/сек)
    public final long basePickupDelayMs; // Базовая задержка подъезда
    public final long maxTripSleepMs; // Ограничитель сна, чтобы симуляция не висла

    public final int orderQueueCapacity; // Вместимость очереди заказов
    public final long assignTimeoutMs; // Таймаут назначения заказа такси
    public final long enqueueTimeoutMs; // Таймаут постановки заявки в очередь

    public final int taxiBatteryMax; // Максимальный заряд батареи - параметр, который у такси  ресурс, который расходуется при езде. Когда заряд низкий/нулевой — такси не должно продолжать брать заказы
    public final int batteryDrainPerUnit; // Расход батареи на 1 единицу расстояния
    public final int lowBatteryThreshold; // Порог низкого заряда

    public SimulationConfig(
            double minX, double maxX,
            double minY, double maxY,
            double taxiSpeedUnitsPerSec,
            long basePickupDelayMs,
            long maxTripSleepMs,
            int orderQueueCapacity,
            long assignTimeoutMs,
            long enqueueTimeoutMs,
            int taxiBatteryMax,
            int batteryDrainPerUnit,
            int lowBatteryThreshold
    ) {
        this.minX = minX; // Сохраняем границы
        this.maxX = maxX;
        this.minY = minY;
        this.maxY = maxY;

        this.orderQueueCapacity = orderQueueCapacity;
        this.assignTimeoutMs = assignTimeoutMs;
        this.enqueueTimeoutMs = enqueueTimeoutMs;
        this.taxiSpeedUnitsPerSec = taxiSpeedUnitsPerSec;
        this.taxiBatteryMax = taxiBatteryMax;
        this.batteryDrainPerUnit = batteryDrainPerUnit;
        this.lowBatteryThreshold = lowBatteryThreshold;
        this.basePickupDelayMs = basePickupDelayMs;
        this.maxTripSleepMs = maxTripSleepMs;
    }

    public boolean isInside(double x, double y) { // Проверка, что координаты внутри города
        return x >= minX && x <= maxX && y >= minY && y <= maxY;
    }

    public long sleepMsForDistance(double distance) {     // Перевод расстояния в время сна
        double seconds = distance / taxiSpeedUnitsPerSec; // Время = путь / скорость
        long ms = (long) (seconds * 1000.0);              // Переводим в миллисекунды
        if (ms < 0) ms = 0;                               // На всякий случай (не должно быть отриц)
        return Math.min(ms, maxTripSleepMs);              // Ограничиваем сверху
    }

}
