package org.example.taxi;

import java.time.Instant;
import java.util.Random;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

public final class ClientGenerator implements Runnable {

    private final SimulationConfig cfg;
    private final BlockingQueue<Order> orderQueue; // Общая очередь заказов
    private final AtomicBoolean running;            // Флаг остановки генератора
    private final AtomicLong idSeq;                 // Генерация уникальных id заказов
    private final Random rnd;

    public ClientGenerator(SimulationConfig cfg, BlockingQueue<Order> orderQueue) {
        this.cfg = cfg;
        this.orderQueue = orderQueue;
        this.running = new AtomicBoolean(true);
        this.idSeq = new AtomicLong(1);
        this.rnd = new Random(42); // фиксированный seed для воспроизводимости
    }

    public void shutdown() { // Остановка генератора
        running.set(false);
    }

    @Override
    public void run() {
        Log.info("ClientGenerator started");

        while (running.get() && !Thread.currentThread().isInterrupted()) {
            try {
                Order order = generateOrder(); // Создаём заказ

                boolean ok = orderQueue.offer(
                        order,
                        cfg.enqueueTimeoutMs,
                        TimeUnit.MILLISECONDS
                );

                if (ok) {
                    order.setStatus(OrderStatus.QUEUED);
                    Log.info("Generator enqueued " + order);
                } else {
                    order.setStatus(OrderStatus.CANCELLED);
                    Log.info("Generator dropped (queue full) " + order);
                }

                Thread.sleep(50 + rnd.nextInt(150)); // Пауза между клиентами

            } catch (InterruptedException ie) {
                Thread.currentThread().interrupt();
                Log.info("ClientGenerator interrupted -> stop");
                break;
            } catch (RuntimeException re) {
                Log.err("ClientGenerator error", re);
            }
        }

        Log.info("ClientGenerator stopped");
    }

    private Order generateOrder() {
        long id = idSeq.getAndIncrement();
        Instant now = Instant.now();

        Coordinate from = randomPoint();
        Coordinate to = randomPoint();

        return new Order(id, from, to, now);
    }

    private Coordinate randomPoint() {
        double x = cfg.minX + rnd.nextDouble() * (cfg.maxX - cfg.minX);
        double y = cfg.minY + rnd.nextDouble() * (cfg.maxY - cfg.minY);
        return new Coordinate(x, y);
    }
}
