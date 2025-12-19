package org.example.taxi;

public class Distance { // класс показывает расстояние между двумя координатами
    private Distance() {}

    public static double euclid(Coordinate a, Coordinate b) { // считает расттояние с помощью Евклидовой формулы. Она нужна, чтобы вЕвклидово расстояние
        double dx = a.x - b.x;
        double dy = a.y - b.y;
        return Math.sqrt(dx * dx + dy * dy);
    }

}
