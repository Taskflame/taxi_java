package org.example.taxi;

import java.time.Duration; // Показывает промежуток времени
import java.time.Instant;
import java.util.ArrayDeque; // Очередь pending. Используем для заказов, которые не удалось назначить сразу
import java.util.ArrayList;  // Список такси
import java.util.Comparator; // Сравнение по расстоянию
import java.util.List;
import java.util.concurrent.BlockingQueue; // Очередь заказов и событий
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean; // Нужен для остановки диспетчера (running)

public final class Dispatcher implements Runnable {

    private final SimulationConfig cfg;
    private final BlockingQueue<Order> orderQueue; // Общая очередь заказов
    private final BlockingQueue<TaxiEvent> events; // Очередь событий от такси
    private final List<Taxi> taxis;                // Список всех такси, которыми диспетчер может управлять
    private final AtomicBoolean running;
    private final ArrayDeque<Order> pending;       // Заказы, которые пока не удалось назначить
    private final Duration maxOrderAge;             // Если заказ слишком старый — отменяем

    public Dispatcher(
            SimulationConfig cfg,
            BlockingQueue<Order> orderQueue,
            BlockingQueue<TaxiEvent> events,
            List<Taxi> taxis
    ) {
        this.cfg = cfg;
        this.orderQueue = orderQueue;
        this.events = events;
        // Копируем список такси, чтобы изменения снаружи не повлияли на диспетчер
        this.taxis = new ArrayList<>(taxis);

        this.running = new AtomicBoolean(true); // Начальное состояние: диспетчер работает
        this.pending = new ArrayDeque<>();
        this.maxOrderAge = Duration.ofSeconds(30); // Максимальный возраст заказа — 30 секунд
    }

    public void shutdown() { // Метод остановки диспетчера
        running.set(false);
    }

    @Override
    public void run() {
        Log.info("Dispatcher started, taxis=" + taxis.size());

        while (running.get() && !Thread.currentThread().isInterrupted()) {
            try {
                // Обрабатываем события от такси
                TaxiEvent ev = events.poll(50, TimeUnit.MILLISECONDS); // Ждём событие максимум 50 мс
                if (ev != null) {
                    handleEvent(ev);
                }

                // Берём заказ: сначала из pending, иначе из общей очереди
                Order order = pollNextOrder();
                if (order == null) {
                    continue; // Нет заказов — идём на следующую итерацию
                }

                // Если заказ слишком старый — отменяем
                if (isTooOld(order)) {
                    order.setStatus(OrderStatus.CANCELLED);
                    Log.info("Dispatcher cancelled old " + order);
                    continue;
                }

                // Пытаемся назначить заказ
                boolean assigned = tryAssign(order);

                if (!assigned) {
                    // Если не получилось назначить — кладём в pending, чтобы попробовать позже
                    pending.addLast(order);
                    Thread.sleep(20); // Небольшая пауза, чтобы не крутить CPU
                }

            } catch (InterruptedException ie) { // Если диспетчер прервали
                Thread.currentThread().interrupt(); // Восстанавливаем флаг
                Log.info("Dispatcher interrupted -> stop");
                break;
            } catch (RuntimeException re) { // Непредвиденная ошибка
                Log.err("Dispatcher loop error", re);
            }
        }

        Log.info("Dispatcher stopped");
    }

    private Order pollNextOrder() throws InterruptedException { // Метод получения следующего заказа
        if (!pending.isEmpty()) {
            return pending.pollFirst(); // Сначала пробуем старые заказы
        }
        return orderQueue.poll(100, TimeUnit.MILLISECONDS); // Иначе ждём из общей очереди
    }

    private boolean isTooOld(Order order) { // Проверка возраста заявки
        Duration age = Duration.between(order.createdAt, Instant.now());
        return age.compareTo(maxOrderAge) > 0;
    }

    private void handleEvent(TaxiEvent ev) { // Обработка событий от такси
        Log.info("Dispatcher got " + ev);
        // Здесь можно добавить логику реакции на события (LOW_BATTERY, TAXI_BROKE и т.д.)
    }

    private boolean tryAssign(Order order) { // Главная логика: выбрать такси и назначить
        // Ищем кандидатов: только FREE
        Taxi best = chooseBestTaxi(order.from);

        if (best == null) { // Если свободных такси нет
            Log.info("Dispatcher: no FREE taxis for " + order);
            return false;
        }

        // Резервируем такси (FREE -> RESERVED). Если не вышло — кто-то уже забрал
        if (!best.tryReserve()) {
            Log.info("Dispatcher: race lost, taxi#" + best.getId() + " not reserved for " + order);
            return false;
        }

        // Пытаемся положить заказ в inbox такси
        try {
            boolean ok = best.assignOrder(order, cfg.assignTimeoutMs);
            if (!ok) {
                best.releaseReservationIfAny();
                Log.info("Dispatcher: assignment timeout to taxi#" + best.getId() + " for " + order);
                return false;
            }

            order.setStatus(OrderStatus.ASSIGNED);
            Log.info("Dispatcher assigned " + order + " to taxi#" + best.getId());
            return true;

        } catch (InterruptedException ie) {
            best.releaseReservationIfAny();
            Thread.currentThread().interrupt();
            return false;

        } catch (RuntimeException re) {
            best.releaseReservationIfAny();
            Log.err("Dispatcher failed assigning " + order + " to taxi#" + best.getId(), re);
            return false;
        }
    }

    private Taxi chooseBestTaxi(Coordinate pickup) { // Выбор ближайшего FREE такси
        // FREE — это снимок состояния, реальная защита от гонки — tryReserve()
        return taxis.stream()
                .filter(t -> t.getState() == TaxiState.FREE)
                .min(Comparator.comparingDouble(
                        t -> Distance.euclid(t.getPosition(), pickup)
                ))
                .orElse(null);
    }
}
