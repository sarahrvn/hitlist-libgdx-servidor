package com.punchline.hitlist.servidor;

import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;

public class HiloBroadcast implements Runnable {
    private static final int PUERTO_BROADCAST = 25566;
    private static final String MENSAJE_BROADCAST = "HITLIST_SERVER";
    private volatile boolean ejecutando = true;
    private int puertoServidor;

    public HiloBroadcast(int puertoServidor) {
        this.puertoServidor = puertoServidor;
    }

    @Override
    public void run() {
        try (DatagramSocket socket = new DatagramSocket()) {
            socket.setBroadcast(true);

            // Mensaje: "HITLIST_SERVER:25565"
            String mensaje = MENSAJE_BROADCAST + ":" + puertoServidor;
            byte[] buffer = mensaje.getBytes();

            InetAddress broadcastAddress = InetAddress.getByName("255.255.255.255");

            System.out.println("Broadcast UDP iniciado en puerto " + PUERTO_BROADCAST);
            System.out.println("Enviando: " + mensaje);

            while (ejecutando) {
                try {
                    DatagramPacket packet = new DatagramPacket(
                        buffer, buffer.length, broadcastAddress, PUERTO_BROADCAST
                    );
                    socket.send(packet);

                    // Enviar broadcast cada 2 segundos
                    Thread.sleep(2000);
                } catch (InterruptedException e) {
                    break;
                } catch (Exception e) {
                    System.err.println("Error enviando broadcast: " + e.getMessage());
                }
            }
        } catch (Exception e) {
            System.err.println("Error iniciando broadcast: " + e.getMessage());
            e.printStackTrace();
        }

        System.out.println("Broadcast detenido");
    }

    public void detener() {
        ejecutando = false;
    }
}
