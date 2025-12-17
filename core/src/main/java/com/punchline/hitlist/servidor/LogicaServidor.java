package com.punchline.hitlist.servidor;

import com.badlogic.gdx.math.Rectangle; // <--- FALTABA ESTO
import com.badlogic.gdx.utils.Array;
import com.punchline.hitlist.elementosJuego.Arma;
import com.punchline.hitlist.elementosJuego.MapaDisponible;
import com.punchline.hitlist.personajes.TipoPersonaje;
import com.punchline.hitlist.red.paquetes.*;
import com.punchline.hitlist.servidor.logica.EspadaLogica;
import com.punchline.hitlist.servidor.logica.MapaServidor;
import com.punchline.hitlist.servidor.logica.PersonajeLogica;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;

public class LogicaServidor {

    private PersonajeLogica p1;
    private PersonajeLogica p2;
    private MapaServidor mapa;

    private Array<EspadaLogica> espadasEnJuego;
    private float tiempoJuego = 60f;
    private boolean juegoTerminado = false;
    private int idGanador = 0;

    private Map<Integer, PaqueteInput> inputsActuales;

    private Random random;
    private float timerEspada = 0;
    private final float INTERVALO_ESPADA = 8f;

    public LogicaServidor() {
        inputsActuales = new HashMap<>();
        espadasEnJuego = new Array<>();
        random = new Random();
    }

    public void iniciarPartida(String nombreMapa, String tipoP1, String tipoP2) {
        String rutaTmx = buscarRutaTmx(nombreMapa);
        mapa = new MapaServidor(rutaTmx);

        TipoPersonaje tp1 = buscarTipoPersonaje(tipoP1);
        TipoPersonaje tp2 = buscarTipoPersonaje(tipoP2);

        p1 = new PersonajeLogica(tp1, mapa.spawnX - 30f, mapa.spawnY);
        p2 = new PersonajeLogica(tp2, mapa.spawnX + 30f, mapa.spawnY);

        espadasEnJuego.clear();
        tiempoJuego = 60f;
        juegoTerminado = false;
        idGanador = 0;

        System.out.println("LOGICA: Partida iniciada en " + nombreMapa);
    }

    public void procesarInput(PaqueteInput input) {
        inputsActuales.put(input.getIdJugador(), input);
    }

    public void actualizar(float delta) {
        if (juegoTerminado) return;

        aplicarInputs();

        p1.update(delta, mapa.getColisiones());
        p2.update(delta, mapa.getColisiones());

        verificarVacio(p1, 1);
        verificarVacio(p2, 2);

        if (juegoTerminado) return;

        actualizarEspadas(delta);
        verificarCombate();

        verificarAgarre(p1, obtenerInput(1).isAgarrar());
        verificarAgarre(p2, obtenerInput(2).isAgarrar());

        tiempoJuego -= delta;
        if (tiempoJuego <= 0) {
            tiempoJuego = 0;
            finalizarPorTiempo();
        }

        if (p1.estaMuerto()){ finalizarPartida(2);}
        if (p2.estaMuerto()){ finalizarPartida(1);}
    }

    private void aplicarInputs() {
        PaqueteInput in1 = obtenerInput(1);
        p1.manejarInput(in1.isSaltar(), in1.isIzquierda(), in1.isDerecha(), in1.isAtacar());

        PaqueteInput in2 = obtenerInput(2);
        p2.manejarInput(in2.isSaltar(), in2.isIzquierda(), in2.isDerecha(), in2.isAtacar());
    }

    private void actualizarEspadas(float delta) {
        timerEspada += delta;
        if (timerEspada >= INTERVALO_ESPADA) {
            spawnearEspada();
            timerEspada = 0;
        }

        for (int i = espadasEnJuego.size - 1; i >= 0; i--) {
            EspadaLogica espada = espadasEnJuego.get(i);
            espada.update(delta, mapa.getColisiones());

            if (!espada.isActiva()) {
                espadasEnJuego.removeIndex(i);
            }
        }
    }

    private void spawnearEspada() {
        float xBase = mapa.spawnX;
        float[] offsets = { -300f, 0f, 300f };
        float x = xBase + offsets[random.nextInt(3)];

        Arma[] armas = Arma.values();
        Arma armaElegida = armas[random.nextInt(armas.length)];

        espadasEnJuego.add(new EspadaLogica(x, mapa.spawnY, armaElegida));
    }

    private void verificarCombate() {
        if (p1.isAtacando() && p1.getHitboxAtaque().overlaps(p2.getHitbox())) {
            int dir = (p1.getHitbox().x < p2.getHitbox().x) ? 1 : -1;
            p2.recibirGolpe(p1.getFuerzaTotal(), dir);
        }

        if (p2.isAtacando() && p2.getHitboxAtaque().overlaps(p1.getHitbox())) {
            int dir = (p2.getHitbox().x < p1.getHitbox().x) ? 1 : -1;
            p1.recibirGolpe(p2.getFuerzaTotal(), dir);
        }
    }

    private void verificarAgarre(PersonajeLogica p, boolean intentandoAgarrar) {
        if (!intentandoAgarrar || p.tieneArma()) return;

        for (EspadaLogica espada : espadasEnJuego) {
            if (p.getHitbox().overlaps(espada.getArea())) {
                p.equiparArma(espada.getTipo());
                espada.destruir();
                return;
            }
        }
    }

    private void verificarVacio(PersonajeLogica p, int idPj) {
        // AQUÍ SE USABA RECTANGLE, QUE NO ESTABA IMPORTADO
        for (Rectangle vacio : mapa.getColisionesVacio()) {
            if (p.getHitbox().overlaps(vacio)) {
                p.sacarVida();
                if (p.estaMuerto()) {
                    finalizarPartida(idPj == 1 ? 2 : 1);
                } else {
                    float offsetX = (idPj == 1) ? -30f : 30f;
                    p.resetear(mapa.spawnX + offsetX, mapa.spawnY);
                }
                return;
            }
        }
    }

    private void finalizarPorTiempo() {
        if (p1.getVidas() < p2.getVidas()) finalizarPartida(2);
        else if (p2.getVidas() < p1.getVidas()) finalizarPartida(1);
        else finalizarPartida(-1);
    }

    public void finalizarPartida(int idGanador) {
        this.juegoTerminado = true;
        this.idGanador = idGanador;
        System.out.println("Partida finalizada. Ganador: Jugador " + idGanador);
    }

    public PaqueteEstado generarEstado() {
        ArrayList<DatosEspada> listaEspadas = new ArrayList<>();
        for (EspadaLogica e : espadasEnJuego) {
            listaEspadas.add(e.generarDatos());
        }

        return new PaqueteEstado(
            p1.generarDatos(),
            p2.generarDatos(),
            listaEspadas,
            tiempoJuego,
            juegoTerminado,
            idGanador
        );
    }

    private PaqueteInput obtenerInput(int id) {
        if (inputsActuales.containsKey(id)) {
            return inputsActuales.get(id);
        }

        return new PaqueteInput(id, false, false, false, false, false);
    }

    private String buscarRutaTmx(String nombreMapa) {
        for(MapaDisponible m : MapaDisponible.values()) {
            if(m.name().equals(nombreMapa)) return m.getmapaTmx();
        }
        return MapaDisponible.MAPA_YATE.getmapaTmx();
    }

    private TipoPersonaje buscarTipoPersonaje(String nombre) {
        for(TipoPersonaje t : TipoPersonaje.values()) {
            if(t.name().equals(nombre)){ return t;}
        }
        return TipoPersonaje.BILLIE_EILISH;
    }
}
