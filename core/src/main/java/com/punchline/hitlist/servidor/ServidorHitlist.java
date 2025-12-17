package com.punchline.hitlist.servidor;

import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.Gdx;
import com.punchline.hitlist.red.PaqueteRed;
import com.punchline.hitlist.red.paquetes.*;
import com.punchline.hitlist.elementosJuego.MapaDisponible;
import com.punchline.hitlist.personajes.TipoPersonaje;

import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;

public class ServidorHitlist extends ApplicationAdapter {
    private static final int PUERTO = 25565;
    private static final int TIMEOUT_JUGADOR = 80000;
    private static final float TIEMPO_SELECCION_PERSONAJE = 40f;
    private static final float TIEMPO_SELECCION_MAPA = 40f;

    private DatagramSocket socket;
    private LogicaServidor logica;
    private HiloReceptor hiloReceptor;
    private HiloBroadcast hiloBroadcast;

    private volatile boolean ejecutando = false;
    private Map<String, InfoJugador> jugadoresConectados;
    private Map<Integer, Long> ultimaActividad;

    // Estados del servidor
    private enum EstadoServidor {
        ESPERANDO_JUGADORES,
        SELECCION_PERSONAJES,
        SELECCION_MAPA,
        PARTIDA_EN_CURSO,
        PARTIDA_FINALIZADA
    }
    private EstadoServidor estadoActual = EstadoServidor.ESPERANDO_JUGADORES;

    // Selecciones de los jugadores
    private String personajeJ1 = null;
    private String personajeJ2 = null;
    private String mapaJ1 = null;
    private String mapaJ2 = null;

    // Temporizadores
    private float tiempoSeleccionRestante = 0;
    private float tiempoDesdeFinPartida = 0;
    private static final float TIEMPO_REINICIO = 3f;

    private Random random = new Random();

    @Override
    public void create() {
        jugadoresConectados = new ConcurrentHashMap<>();
        ultimaActividad = new ConcurrentHashMap<>();
        logica = new LogicaServidor();

        try {
            socket = new DatagramSocket(PUERTO);
            ejecutando = true;

            System.out.println("╔════════════════════════════════════════════════════════╗");
            System.out.println("║     SERVIDOR HITLIST INICIADO EN PUERTO " + PUERTO + "       ║");
            System.out.println("║     MODO GRÁFICO (Ventana) PARA FÍSICAS               ║");
            System.out.println("╚════════════════════════════════════════════════════════╝");
            System.out.println();
            System.out.println("Esperando guerreros...");

            hiloReceptor = new HiloReceptor(this, socket);
            new Thread(hiloReceptor, "Receptor-Thread").start();

            hiloBroadcast = new HiloBroadcast(PUERTO);
            new Thread(hiloBroadcast, "Broadcast-Thread").start();

        } catch (Exception e) {
            e.printStackTrace();
            Gdx.app.exit();
        }
    }

    @Override
    public void render() {
        if (!ejecutando) return;

        float delta = Gdx.graphics.getDeltaTime();
        verificarTimeouts();

        switch (estadoActual) {
            case ESPERANDO_JUGADORES:
                // Esperando que se conecten 2 jugadores
                break;

            case SELECCION_PERSONAJES:
                actualizarSeleccionPersonajes(delta);
                break;

            case SELECCION_MAPA:
                actualizarSeleccionMapa(delta);
                break;

            case PARTIDA_EN_CURSO:
                if (jugadoresConectados.size() == 2) {
                    try {
                        logica.actualizar(delta);
                        enviarEstadoATodos();

                        PaqueteEstado estado = logica.generarEstado();
                        if (estado.isJuegoTerminado()) {
                            finalizarPartida();
                        }
                    } catch (Exception e) {
                        System.err.println("Error en Loop Principal: " + e.getMessage());
                        e.printStackTrace();
                    }
                } else if (jugadoresConectados.size() == 1) {
                    System.out.println("Un jugador se desconectó durante la partida");
                    InfoJugador ganador = jugadoresConectados.values().iterator().next();
                    logica.finalizarPartida(ganador.id);
                    notificarVictoriaPorDesconexion(ganador.id);
                    finalizarPartida();
                } else {
                    finalizarPartida();
                }
                break;

            case PARTIDA_FINALIZADA:
                tiempoDesdeFinPartida += delta;
                if (tiempoDesdeFinPartida >= TIEMPO_REINICIO) {
                    reiniciarServidor();
                }
                break;
        }
    }

    private void actualizarSeleccionPersonajes(float delta) {
        tiempoSeleccionRestante -= delta;

        // Enviar actualización de tiempo cada frame
        enviarTiempoSeleccion("PERSONAJE");

        if (tiempoSeleccionRestante <= 0 || (personajeJ1 != null && personajeJ2 != null)) {
            // Asignar personajes random si no eligieron
            if (personajeJ1 == null){ personajeJ1 = obtenerPersonajeAleatorio();}
            if (personajeJ2 == null){ personajeJ2 = obtenerPersonajeAleatorio();}

            System.out.println("Personajes seleccionados:");
            System.out.println("   J1: " + personajeJ1);
            System.out.println("   J2: " + personajeJ2);

            // Pasar a selección de mapa
            estadoActual = EstadoServidor.SELECCION_MAPA;
            tiempoSeleccionRestante = TIEMPO_SELECCION_MAPA;
        }
    }

    private void actualizarSeleccionMapa(float delta) {
        tiempoSeleccionRestante -= delta;

        enviarTiempoSeleccion("MAPA");

        if (tiempoSeleccionRestante <= 0 || (mapaJ1 != null && mapaJ2 != null)) {
            // Asignar mapas random si no eligieron
            if (mapaJ1 == null){ mapaJ1 = obtenerMapaAleatorio();}
            if (mapaJ2 == null){ mapaJ2 = obtenerMapaAleatorio();}

            // Sortear entre los dos mapas elegidos
            String mapaFinal = random.nextBoolean() ? mapaJ1 : mapaJ2;

            System.out.println("Mapas seleccionados:");
            System.out.println("   J1: " + mapaJ1);
            System.out.println("   J2: " + mapaJ2);
            System.out.println("Mapa sorteado: " + mapaFinal);

            // Iniciar partida
            iniciarLogicaJuego(mapaFinal, personajeJ1, personajeJ2);
        }
    }

    private void enviarTiempoSeleccion(String etapa) {
        PaqueteTiempoSeleccion paquete = new PaqueteTiempoSeleccion(
            tiempoSeleccionRestante, etapa,
            personajeJ1, personajeJ2, mapaJ1, mapaJ2
        );

        for (InfoJugador jug : jugadoresConectados.values()) {
            enviarPaquete(paquete, jug.direccion, jug.puerto);
        }
    }

    private String obtenerPersonajeAleatorio() {
        TipoPersonaje[] personajes = TipoPersonaje.values();
        return personajes[random.nextInt(personajes.length)].name();
    }

    private String obtenerMapaAleatorio() {
        MapaDisponible[] mapas = MapaDisponible.values();
        return mapas[random.nextInt(mapas.length)].name();
    }

    public void procesarPaquete(PaqueteRed paquete, InetAddress ip, int puerto) {
        String key = ip.getHostAddress() + ":" + puerto;

        if (jugadoresConectados.containsKey(key)) {
            InfoJugador info = jugadoresConectados.get(key);
            ultimaActividad.put(info.id, System.currentTimeMillis());
        }

        if (paquete instanceof PaqueteSeleccionPersonaje) {
            manejarSeleccionPersonaje((PaqueteSeleccionPersonaje) paquete);
        } else if (paquete instanceof PaqueteSeleccionMapa) {
            manejarSeleccionMapa((PaqueteSeleccionMapa) paquete);
        } else {
            switch (paquete.getTipo()) {
                case CONEXION:
                    manejarConexion(ip, puerto);
                    break;

                case DESCONEXION:
                    if (paquete instanceof PaqueteDesconexion) {
                        manejarDesconexion(ip, puerto, (PaqueteDesconexion) paquete);
                    }
                    break;

                case INPUT_JUGADOR:
                    if (paquete instanceof PaqueteInput && estadoActual == EstadoServidor.PARTIDA_EN_CURSO) {
                        logica.procesarInput((PaqueteInput) paquete);
                    }
                    break;
            }
        }
    }

    private void manejarSeleccionPersonaje(PaqueteSeleccionPersonaje paquete) {
        if (estadoActual != EstadoServidor.SELECCION_PERSONAJES) return;

        int id = paquete.getIdJugador();
        String personaje = paquete.getPersonajeElegido();

        if (id == 1) {
            personajeJ1 = personaje;
            System.out.println("Jugador 1 eligió: " + personaje);
        } else if (id == 2) {
            personajeJ2 = personaje;
            System.out.println("Jugador 2 eligió: " + personaje);
        }
    }

    private void manejarSeleccionMapa(PaqueteSeleccionMapa paquete) {
        if (estadoActual != EstadoServidor.SELECCION_MAPA) return;

        int id = paquete.getIdJugador();
        String mapa = paquete.getMapaElegido();

        if (id == 1) {
            mapaJ1 = mapa;
            System.out.println("Jugador 1 eligió: " + mapa);
        } else if (id == 2) {
            mapaJ2 = mapa;
            System.out.println("Jugador 2 eligió: " + mapa);
        }
    }

    private void manejarConexion(InetAddress ip, int puerto) {
        String key = ip.getHostAddress() + ":" + puerto;

        if (jugadoresConectados.containsKey(key)) {
            return;
        }

        if (estadoActual != EstadoServidor.ESPERANDO_JUGADORES) {
            System.out.println("Servidor en partida, rechazando a: " + key);
            enviarPaquete(new PaqueteConexion(-1, false), ip, puerto);
            return;
        }

        if (jugadoresConectados.size() >= 2) {
            System.out.println("Servidor lleno, rechazando a: " + key);
            enviarPaquete(new PaqueteConexion(-1, false), ip, puerto);
            return;
        }

        int nuevoId = jugadoresConectados.size() + 1;
        InfoJugador info = new InfoJugador(ip, puerto, nuevoId);
        jugadoresConectados.put(key, info);
        ultimaActividad.put(nuevoId, System.currentTimeMillis());

        System.out.println("JUGADOR " + nuevoId + " CONECTADO [" + key + "]");
        enviarPaquete(new PaqueteConexion(nuevoId, true), ip, puerto);

        if (jugadoresConectados.size() == 2) {
            // Iniciar selección de personajes
            System.out.println();
            System.out.println("╔════════════════════════════════════════════════════════╗");
            System.out.println("║      INICIANDO SELECCIÓN DE PERSONAJES (40s)           ║");
            System.out.println("╚════════════════════════════════════════════════════════╝");

            estadoActual = EstadoServidor.SELECCION_PERSONAJES;
            tiempoSeleccionRestante = TIEMPO_SELECCION_PERSONAJE;
            personajeJ1 = null;
            personajeJ2 = null;
            mapaJ1 = null;
            mapaJ2 = null;
        }
    }

    private void manejarDesconexion(InetAddress ip, int puerto, PaqueteDesconexion paquete) {
        String key = ip.getHostAddress() + ":" + puerto;

        if (jugadoresConectados.containsKey(key)) {
            InfoJugador info = jugadoresConectados.get(key);
            System.out.println("JUGADOR " + info.id + " DESCONECTADO [Razón: " + paquete.getRazon() + "]");

            jugadoresConectados.remove(key);
            ultimaActividad.remove(info.id);

            if (estadoActual == EstadoServidor.PARTIDA_EN_CURSO) {
                if (jugadoresConectados.size() == 1) {
                    InfoJugador ganador = jugadoresConectados.values().iterator().next();
                    logica.finalizarPartida(ganador.id);
                    notificarVictoriaPorDesconexion(ganador.id);
                }
                finalizarPartida();
            } else {
                // Si se desconecta durante selección, reiniciar
                System.out.println("Desconexión durante selección. Reiniciando...");
                reiniciarServidor();
            }
        }
    }

    private void verificarTimeouts() {
        if (estadoActual == EstadoServidor.ESPERANDO_JUGADORES ||
            estadoActual == EstadoServidor.PARTIDA_FINALIZADA ||
            estadoActual == EstadoServidor.SELECCION_PERSONAJES ||
            estadoActual == EstadoServidor.SELECCION_MAPA) return;

        long ahora = System.currentTimeMillis();

        for (Map.Entry<String, InfoJugador> entry : jugadoresConectados.entrySet()) {
            InfoJugador info = entry.getValue();
            Long ultimaVez = ultimaActividad.get(info.id);

            if (ultimaVez != null && (ahora - ultimaVez) > TIMEOUT_JUGADOR) {
                System.out.println("TIMEOUT: Jugador " + info.id + " no responde");
                manejarDesconexion(info.direccion, info.puerto,
                    new PaqueteDesconexion(info.id, "TIMEOUT"));
                break;
            }
        }
    }

    private void notificarVictoriaPorDesconexion(int idGanador) {
        System.out.println("Victoria por abandono para Jugador " + idGanador);
        try {
            Thread.sleep(100);
            enviarEstadoATodos();
        } catch (InterruptedException e) {
            e.printStackTrace();
        }
    }

    private void iniciarLogicaJuego(String nombreMapa, String tipoP1, String tipoP2) {
        System.out.println();
        System.out.println("╔════════════════════════════════════════════════════════╗");
        System.out.println("║                 CARGANDO ARENA...                      ║");
        System.out.println("╚════════════════════════════════════════════════════════╝");

        try {
            logica.iniciarPartida(nombreMapa, tipoP1, tipoP2);

            PaqueteInicioPartida paqueteInicio = new PaqueteInicioPartida(
                tipoP1, tipoP2, nombreMapa
            );

            for (InfoJugador jug : jugadoresConectados.values()) {
                enviarPaquete(paqueteInicio, jug.direccion, jug.puerto);
            }

            estadoActual = EstadoServidor.PARTIDA_EN_CURSO;
            System.out.println("Partida Iniciada. ¡QUE COMIENCE LA BATALLA!");

        } catch (Exception e) {
            System.err.println("ERROR FATAL AL INICIAR PARTIDA: " + e.getMessage());
            e.printStackTrace();
        }
    }

    private void finalizarPartida() {
        System.out.println();
        System.out.println("═══════════════════════════════════════════════════════");
        System.out.println("                PARTIDA FINALIZADA ");
        System.out.println("═══════════════════════════════════════════════════════");

        estadoActual = EstadoServidor.PARTIDA_FINALIZADA;
        tiempoDesdeFinPartida = 0;
        enviarEstadoATodos();
    }

    private void reiniciarServidor() {
        System.out.println();
        System.out.println("Reiniciando servidor para nueva partida...");
        System.out.println();

        jugadoresConectados.clear();
        ultimaActividad.clear();
        logica = new LogicaServidor();
        estadoActual = EstadoServidor.ESPERANDO_JUGADORES;

        personajeJ1 = null;
        personajeJ2 = null;
        mapaJ1 = null;
        mapaJ2 = null;

        System.out.println("Servidor reiniciado");
        System.out.println("Esperando nuevos guerreros...");
        System.out.println();
    }

    private void enviarEstadoATodos() {
        PaqueteEstado estado = logica.generarEstado();
        for (InfoJugador jug : jugadoresConectados.values()) {
            enviarPaquete(estado, jug.direccion, jug.puerto);
        }
    }

    private void enviarPaquete(PaqueteRed paquete, InetAddress ip, int puerto) {
        try {
            byte[] data = paquete.serializar();
            DatagramPacket packet = new DatagramPacket(data, data.length, ip, puerto);
            socket.send(packet);
        } catch (Exception e) {
            System.err.println("Error enviando paquete: " + e.getMessage());
        }
    }

    @Override
    public void dispose() {
        ejecutando = false;

        System.out.println();
        System.out.println("Cerrando servidor...");

        for (InfoJugador jug : jugadoresConectados.values()) {
            enviarPaquete(new PaqueteDesconexion(0, "SERVIDOR_CERRADO"),
                jug.direccion, jug.puerto);
        }

        if (hiloBroadcast != null) {
            hiloBroadcast.detener();
        }

        if (hiloReceptor != null) {
            hiloReceptor.detener();
        }

        if (socket != null && !socket.isClosed()) {
            socket.close();
        }

        System.out.println("Servidor cerrado correctamente");
    }
}
