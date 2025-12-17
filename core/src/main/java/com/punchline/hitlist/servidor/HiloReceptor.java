package com.punchline.hitlist.servidor;

import com.punchline.hitlist.red.PaqueteRed;
import java.net.DatagramPacket;
import java.net.DatagramSocket;

public class HiloReceptor implements Runnable {
    private ServidorHitlist servidor;
    private DatagramSocket socket;
    private volatile boolean ejecutando = true;

    public HiloReceptor(ServidorHitlist servidor, DatagramSocket socket) {
        this.servidor = servidor;
        this.socket = socket;
    }

    @Override
    public void run() {
        byte[] buffer = new byte[4096];

        while (ejecutando) {
            try {
                DatagramPacket packet = new DatagramPacket(buffer, buffer.length);
                socket.receive(packet);

                PaqueteRed paquete = PaqueteRed.deserializar(packet.getData());
                servidor.procesarPaquete(paquete, packet.getAddress(), packet.getPort());

            } catch (Exception e) {
                if (ejecutando) {
                    System.err.println("Error recibiendo paquete: " + e.getMessage());
                }
            }
        }
    }

    public void detener() {
        ejecutando = false;
    }
}
