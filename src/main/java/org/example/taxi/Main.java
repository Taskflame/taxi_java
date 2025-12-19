package org.example.taxi;

import java.util.ArrayList;
import java.util.List;
import java.util.Scanner;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

public class Main {

    public static void main(String[] args) throws Exception {

        Scanner sc = new Scanner(System.in);

        System.out.println("=== Taxi Simulation ===");

        System.out.print("City size (e.g. 100): ");
        double citySize = sc.nextDouble();

        System.out.print("Number of taxis: ");
        int taxiCount = sc.nextInt();

        System.out.print("Order queue capacity: ");
        int queueCapacity = sc.nextInt();

        System.out.print("Taxi speed (units/sec): ");
        double speed = sc.nextDouble();

        System.out.print("Simulation duration (seconds): ");
        int simSeconds = sc.nextInt();

        System.out.println("Starting simulation...\n");


        SimulationConfig cfg = new SimulationConfig(
                0, citySize,
                0, citySize,
                speed,          // скорость
                150,            // basePickupDelayMs
                3000,           // maxTripSleepMs
                queueCapacity,  // capacity очереди заказов
                300,            // assignTimeoutMs
                200,            // enqueueTimeoutMs
                100,            // battery max
                1,              // battery drain per unit
                15              // low battery threshold
        );


        BlockingQueue<Order> orderQueue = new LinkedBlockingQueue<>(queueCapacity);
        BlockingQueue<TaxiEvent> events = new LinkedBlockingQueue<>();


        List<Taxi> taxis = new ArrayList<>();
        for (int i = 1; i <= taxiCount; i++) {
            Coordinate start = new Coordinate(
                    Math.random() * citySize,
                    Math.random() * citySize
            );
            taxis.add(new Taxi(i, start, cfg, events));
        }


        Dispatcher dispatcher = new Dispatcher(cfg, orderQueue, events, taxis);
        ClientGenerator generator = new ClientGenerator(cfg, orderQueue);


        ExecutorService pool = Executors.newFixedThreadPool(taxiCount + 2);

        // запускаем такси
        for (Taxi t : taxis) {
            pool.submit(t);
        }

        // запускаем диспетчер и генератор
        pool.submit(dispatcher);
        pool.submit(generator);


        Thread.sleep(simSeconds * 1000L);


        System.out.println("\nStopping simulation...");
        generator.shutdown();
        dispatcher.shutdown();

        pool.shutdownNow();
        pool.awaitTermination(3, TimeUnit.SECONDS);

        System.out.println("Simulation finished.");
    }
}
