package com.umkm.smartpos.presentation.common;

import javafx.scene.Node;
import javafx.scene.shape.SVGPath;

/** Ikon SVG ringan dan konsisten, tanpa aset bitmap. */
public final class IconFactory {

    private static final String HOME = "M12 3 L2 12 H5 V21 H9 V15 H15 V21 H19 V12 H22 Z";
    private static final String CART = "M3 4 H6 L8 15 H19 L21 7 H7 M9 20 A1.5 1.5 0 1 0 9 17 A1.5 1.5 0 1 0 9 20 M18 20 A1.5 1.5 0 1 0 18 17 A1.5 1.5 0 1 0 18 20";
    private static final String BOX = "M12 2 L21 7 V17 L12 22 L3 17 V7 Z M3 7 L12 12 L21 7 M12 12 V22";
    private static final String CHART = "M3 21 H23 M5 21 V11 H9 V21 H13 V4 H17 V21 H21 V14 H24";
    private static final String USERS = "M9 12 A4 4 0 1 0 9 4 A4 4 0 1 0 9 12 M2 20 C2 16 5 14 9 14 C13 14 16 16 16 20 M17 11 A3 3 0 1 0 17 5 M18 14 C21 15 22 17 22 20";
    private static final String SETTINGS = "M12 9 A3 3 0 1 0 12 15 A3 3 0 1 0 12 9 M11 2 H13 L14 5 L17 6 L20 4 L22 7 L19 10 L20 13 L17 15 L14 14 L13 18 L11 22 L9 18 L8 14 L5 15 L2 13 L3 10 L1 7 L4 5 L7 6 L8 2 Z";
    private static final String LOGOUT = "M10 17 L15 12 L10 7 M15 12 H3 M14 3 H20 V21 H14";
    private static final String SUN = "M12 7 A5 5 0 1 0 12 17 A5 5 0 1 0 12 7 M12 1 V3 M12 21 V23 M1 12 H3 M21 12 H23 M4 4 L6 6 M18 18 L20 20 M20 4 L18 6 M6 18 L4 20";
    private static final String MOON = "M20 15 A9 9 0 1 1 9 4 A7 7 0 0 0 20 15 Z";
    private static final String EYE = "M12 5 C7 5 3 9 1 12 C3 15 7 19 12 19 C17 19 21 15 23 12 C21 9 17 5 12 5 M12 9 A3 3 0 1 0 12 15 A3 3 0 1 0 12 9";
    private static final String LOCK = "M6 10 V7 A6 6 0 0 1 18 7 V10 M4 10 H20 V22 H4 Z M12 14 V18";
    private static final String REFRESH = "M20 12 A8 8 0 1 1 17 6 M20 4 V10 H14";
    private static final String COIN = "M12 2 A10 10 0 1 0 12 22 A10 10 0 1 0 12 2 M12 6 V18 M9 9 H14 A2 2 0 0 1 14 13 H10 A2 2 0 0 0 10 17 H15";

    private IconFactory() {
    }

    public static Node icon(String name, double size) {
        SVGPath path = new SVGPath();
        path.setContent(content(name));
        path.getStyleClass().add("icon");
        double max = Math.max(path.getLayoutBounds().getWidth(), path.getLayoutBounds().getHeight());
        if (max > 0) {
            double scale = size / max;
            path.setScaleX(scale);
            path.setScaleY(scale);
        }
        return path;
    }

    public static Node home(double size) {
        return icon("home", size);
    }

    public static Node cart(double size) {
        return icon("cart", size);
    }

    public static Node box(double size) {
        return icon("box", size);
    }

    public static Node chart(double size) {
        return icon("chart", size);
    }

    public static Node users(double size) {
        return icon("users", size);
    }

    public static Node settings(double size) {
        return icon("settings", size);
    }

    public static Node logout(double size) {
        return icon("logout", size);
    }

    public static Node sun(double size) {
        return icon("sun", size);
    }

    public static Node moon(double size) {
        return icon("moon", size);
    }

    public static Node eye(double size) {
        return icon("eye", size);
    }

    public static Node lock(double size) {
        return icon("lock", size);
    }

    public static Node refresh(double size) {
        return icon("refresh", size);
    }

    public static Node coin(double size) {
        return icon("coin", size);
    }

    private static String content(String name) {
        return switch (name == null ? "" : name.toLowerCase()) {
            case "home" -> HOME;
            case "cart" -> CART;
            case "box" -> BOX;
            case "chart" -> CHART;
            case "users" -> USERS;
            case "settings" -> SETTINGS;
            case "logout" -> LOGOUT;
            case "sun" -> SUN;
            case "moon" -> MOON;
            case "eye" -> EYE;
            case "lock" -> LOCK;
            case "refresh" -> REFRESH;
            case "coin" -> COIN;
            default -> BOX;
        };
    }
}
