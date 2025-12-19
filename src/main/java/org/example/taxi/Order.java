package org.example.taxi;
import java.time.Instant; // тек. время
import java.util.concurrent.atomic.AtomicReference; // потокобезопасный статус. нужен, чтобы несколько потоков могли безопасно читать, менять статус

public class Order { // модель заявки
    public final long id; // id заявки
    public final Coordinate from; // координаты отправления
    public final Coordinate to; // координаты назначения
    public final Instant createdAt; // время создания

    private final AtomicReference<OrderStatus> status; // потокобезопасный контейнер

    public Order(long id, Coordinate from, Coordinate to, Instant createdAt){
        this.id = id;
        this.from = from;
        this.to = to;
        this.createdAt = createdAt;
        this.status = new AtomicReference<>(OrderStatus.CREATED); // Начальный статус
    }

    public OrderStatus getStatus() {
        return status.get();
    }

    public void setStatus(OrderStatus s) {
        status.set(s);
    }

    public boolean compareAndSetStatus(OrderStatus expected, OrderStatus update) {
        return status.compareAndSet(expected, update); //проверка + запись делаются как одно действие
    }

    @Override
    public String toString() {                       // Удобное отображение
        return "Order#" + id + " " + from + " -> " + to + " [" + getStatus() + "]";
    }
}
