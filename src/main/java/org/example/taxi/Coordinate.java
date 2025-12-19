package org.example.taxi;

public class Coordinate { // класс точки на карте
    public final double x;
    public final double y;

    public Coordinate(double x, double y){
        if (!Double.isFinite(x) || !Double.isFinite(y)) { // Защита от Not a number/бесконечности
            throw new IllegalArgumentException("Coordinates must be finite");
        }
        this.x = x;
        this.y = y;
    }

    @Override
    public String toString() {
        return "(" + String.format("%.2f", x) + ", " + String.format("%.2f", y) + ")";
    }
}


