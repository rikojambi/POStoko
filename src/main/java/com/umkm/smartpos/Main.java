package com.umkm.smartpos;

/**
 * Entry point untuk JAR mandiri.
 *
 * <p>Kelas ini sengaja tidak extends {@code Application}: JavaFX menolak kelas utama yang
 * extends Application ketika dijalankan dari classpath/JAR tanpa module descriptor. Wrapper
 * ini memanggil {@link SmartPosApplication#main(String[])} setelah runtime JavaFX tersedia
 * di classpath dari fat JAR.</p>
 */
public final class Main {

    private Main() {
    }

    public static void main(String[] args) {
        SmartPosApplication.main(args);
    }
}
