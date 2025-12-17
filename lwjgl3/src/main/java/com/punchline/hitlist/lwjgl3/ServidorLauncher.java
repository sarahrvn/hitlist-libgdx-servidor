package com.punchline.hitlist.lwjgl3;

import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration;
import com.punchline.hitlist.servidor.ServidorHitlist;

public class ServidorLauncher {
    public static void main(String[] args) {
        if (StartupHelper.startNewJvmIfRequired()) return; // Ayuda en Mac/algunos sistemas

        Lwjgl3ApplicationConfiguration config = new Lwjgl3ApplicationConfiguration();
        config.setTitle("Servidor Hitlist (Consola)");

        // Hacemos una ventana chiquita para que no moleste
        config.setWindowedMode(400, 200);

        // Limitamos los FPS para que el servidor no consuma 100% de CPU
        config.setForegroundFPS
            (60);

        // Icono (opcional, usa el mismo del cliente o quita la línea)
        config.setWindowIcon("libgdx128.png", "libgdx64.png", "libgdx32.png", "libgdx16.png");

        // Arrancamos el servidor visualmente
        new Lwjgl3Application(new ServidorHitlist(), config);
    }
}
