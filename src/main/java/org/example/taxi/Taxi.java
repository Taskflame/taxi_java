
package org.example.taxi;

import java.util.concurrent.ArrayBlockingQueue; // Личный почтовый ящик для одного такси
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger; // Батарея
import java.util.concurrent.atomic.AtomicReference; // атомарная ссылка на объект. Храним состояние и позицию

public final class Taxi implements Runnable {

    private final long id;
    private final SimulationConfig cfg; // Конфигурация симуляции: скорость, батарея, таймауты
    private final BlockingQueue<TaxiEvent> eventsOut; // такси пишет в очередь события - диспетчер читает

    private final AtomicReference<TaxiState> state; // Текущее состояние такси -> диспетчер и такси могут менять/читать состояние без гонок
    private final AtomicReference<Coordinate> position;

    private final ArrayBlockingQueue<Order> inbox; // Диспетчер назначает заказ → кладёт его в inbox этого такси.
    private final AtomicInteger battery; // заряд батареи

    public Taxi(long id, Coordinate startPos, SimulationConfig cfg, BlockingQueue<TaxiEvent> eventsOut) {
        this.id = id;
        this.cfg = cfg;
        this.eventsOut = eventsOut;

        this.state = new AtomicReference<>(TaxiState.FREE);
        this.position = new AtomicReference<>(startPos);

        this.inbox = new ArrayBlockingQueue<>(1); // inbox на 1 заказ: одновременно такси может выполнять только один заказ
        this.battery = new AtomicInteger(cfg.taxiBatteryMax); // начальный заряд
    }

    public long getId() {
        return id;
    }

    public TaxiState getState() {
        return state.get();
    }

    public Coordinate getPosition() {
        return position.get();
    }

    public int getBattery() {
        return battery.get();
    }

    public boolean tryReserve() {
        return state.compareAndSet(TaxiState.FREE, TaxiState.RESERVED);
        // Чтобы два заказа не назначились одному такси, диспетчер делает "захват".
        // Поменять состояние на RESERVED только если оно сейчас FREE.
    }

    public void releaseReservationIfAny() {
        state.compareAndSet(TaxiState.RESERVED, TaxiState.FREE);
        // откатываем, если диспетчер по какой-либо причине не смог положить заказ
    }

    public boolean assignOrder(Order order, long timeoutMs) throws InterruptedException {
        return inbox.offer(order, timeoutMs, TimeUnit.MILLISECONDS);
        // Пытаемся передать заказ этому такси -> ждём максимум timeoutMs миллисекунд
        // true  -> заказ реально положился в inbox этого такси
        // false -> за timeout место так и не освободилось (такси занято)
    }

    // главный цикл жизни такси
    @Override
    public void run() {
        Log.info("Taxi#" + id + " started at " + getPosition());

        while (true) {
            try {
                Order order = inbox.take(); // если в inbox ничего нет → поток засыпает и ждёт

                // если поток прервали, корректно завершаем работу
                if (Thread.currentThread().isInterrupted()) {
                    state.set(TaxiState.SHUTDOWN);
                    Log.info("Taxi#" + id + " interrupted -> shutdown");
                    return;
                }

                if (state.get() == TaxiState.OFFLINE) { // если такси OFFLINE — отказать
                    order.setStatus(OrderStatus.FAILED); // чтобы заказ не зависал "в воздухе"
                    eventsOut.offer(new TaxiEvent(id, order.id, TaxiEventType.ASSIGNMENT_REJECTED, "Taxi is OFFLINE"));
                    continue;
                }

                // назначили изначальный статус заказа -> такси в состоянии поездки за клиентом
                order.setStatus(OrderStatus.ASSIGNED);
                state.set(TaxiState.TO_PICKUP);

                // едем к клиенту
                Coordinate pos0 = position.get();
                double distToPickup = Distance.euclid(pos0, order.from); // Считаем расстояние “такси → точка подачи”
                long pickupSleep = cfg.basePickupDelayMs + cfg.sleepMsForDistance(distToPickup);
                // время подъезда -> с задержкой + время, пропорциональное расстоянию

                order.setStatus(OrderStatus.PICKUP_IN_PROGRESS);

                Log.info("Taxi#" + id + " -> pickup " + order.from + " (dist=" +
                        String.format("%.2f", distToPickup) + ", sleep=" + pickupSleep + "ms) for " + order);

                drainBattery(distToPickup);          // тратим заряд на подъезд
                if (maybeBatteryEmpty("on route to pickup", order)) return; // если батарея села — завершаем
                sleepInterruptibly(pickupSleep);     // имитируем, что едем (sleep)

                position.set(order.from); // приехали к клиенту

                // везём клиента
                state.set(TaxiState.TO_DESTINATION); // Состояние такси: “везу к месту назначения”.
                double tripDist = Distance.euclid(order.from, order.to); // Расстояние “подача → назначение”
                long tripSleep = cfg.sleepMsForDistance(tripDist);       // Время поездки — пропорционально расстоянию
                order.setStatus(OrderStatus.TRIP_IN_PROGRESS);           // в пути

                Log.info("Taxi#" + id + " -> destination " + order.to + " (dist=" +
                        String.format("%.2f", tripDist) + ", sleep=" + tripSleep + "ms) for " + order);

                drainBattery(tripDist);              // тратим заряд на поездку
                if (maybeBatteryEmpty("during trip", order)) return; // проверяем, не села ли батарея
                sleepInterruptibly(tripSleep);       // имитируем поездку (sleep)

                // доехали
                position.set(order.to);
                order.setStatus(OrderStatus.COMPLETED);
                state.set(TaxiState.FREE);

                eventsOut.offer(new TaxiEvent(id, order.id, TaxiEventType.TRIP_COMPLETED, "OK"));
                // сообщаем диспетчеру об окончании поездки

                Log.info("Taxi#" + id + " completed " + order + ", battery=" + battery.get());

                if (battery.get() <= cfg.lowBatteryThreshold) { // проверка низкой батареи
                    state.set(TaxiState.OFFLINE); // такси уходит в OFFLINE (диспетчер больше не будет его брать)
                    eventsOut.offer(new TaxiEvent(id, order.id, TaxiEventType.LOW_BATTERY, "battery=" + battery.get()));
                    Log.info("Taxi#" + id + " -> OFFLINE (low battery)");
                }

            } catch (InterruptedException ie) {
                // сюда попадаем, если interrupt произошёл во время take()/sleep()/offer с ожиданием
                Thread.currentThread().interrupt();
                state.set(TaxiState.SHUTDOWN);
                Log.info("Taxi#" + id + " interrupted while waiting/working -> shutdown");
                return;

            } catch (RuntimeException re) {
                // любая непредвиденная ошибка
                state.set(TaxiState.OFFLINE);
                Log.err("Taxi#" + id + " crashed -> OFFLINE", re);
                eventsOut.offer(new TaxiEvent(id, -1, TaxiEventType.TAXI_BROKE, "RuntimeException: " + re.getMessage()));
            }
        }
    }

    private void sleepInterruptibly(long ms) throws InterruptedException { // Если время сна 0 или отрицательное — просто ничего не делаем
        if (ms <= 0) return;
        Thread.sleep(ms);
    }

    private void drainBattery(double distance) {
        int drain = (int) Math.ceil(distance) * cfg.batteryDrainPerUnit;
        int left = battery.addAndGet(-drain);
        if (left < 0) battery.set(0);
    }

    private boolean maybeBatteryEmpty(String phase, Order order) {
        // Проверяем, не села ли батарея
        if (battery.get() == 0) {
            state.set(TaxiState.OFFLINE);

            String msg = "Battery empty " + phase;

            order.setStatus(OrderStatus.FAILED); // заказ не должен оставаться "в пути"
            eventsOut.offer(new TaxiEvent(id, order.id, TaxiEventType.LOW_BATTERY, msg));

            Log.info("Taxi#" + id + " -> OFFLINE (battery empty)"); // логируем причину

            return true; // сигнал run(): дальше этот заказ продолжать нельзя
        }

        return false;
    }
}
