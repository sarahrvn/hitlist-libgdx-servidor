package com.punchline.hitlist.servidor.logica;

import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.utils.Array;
import com.punchline.hitlist.personajes.TipoPersonaje;
import com.punchline.hitlist.elementosJuego.Arma;
import com.punchline.hitlist.red.paquetes.DatosPersonaje;

public class PersonajeLogica {
    private Rectangle boundingBox;
    private float velocidadX = 0;
    private float velocidadY = 0;
    private boolean mirandoDerecha = true;

    private TipoPersonaje tipo;
    private int vidas = 3;
    private float danioAcumulado = 0;
    private Arma armaEquipada = null;

    private final float GRAVEDAD = -1500;
    private final float VELOCIDAD_SALTO = 540;
    private float velocidadCaminar;
    private int saltosDisponibles = 2;
    private boolean enElSuelo = false;

    private boolean atacando = false;
    private Rectangle hitboxAtaque;
    private float tiempoAtaque = 0;
    private float tiempoCooldown = 0;
    private final float DURACION_GOLPE = 0.5f;
    private final float COOLDOWN_GOLPE = 1f;

    private String estadoActual = "idle";
    private boolean intentandoMoverse = false;

    public PersonajeLogica(TipoPersonaje tipo, float x, float y) {
        this.tipo = tipo;
        this.boundingBox = new Rectangle(x, y, 40, 80);
        this.hitboxAtaque = new Rectangle(0, 0, 40, 40);
        recalcularStats();
    }

    public void update(float delta, Array<Rectangle> colisiones) {
        velocidadY += GRAVEDAD * delta;

        boundingBox.x += velocidadX * delta;
        checkColisionX(colisiones);

        boundingBox.y += velocidadY * delta;
        checkColisionY(colisiones);

        updateCombate(delta);
        actualizarEstadoAnimacion();

        velocidadX = 0;
        intentandoMoverse = false;
    }

    public void manejarInput(boolean arriba, boolean izquierda, boolean derecha, boolean atacar) {
        if (izquierda) {
            velocidadX = -velocidadCaminar;
            mirandoDerecha = false;
            intentandoMoverse = true;
        }
        if (derecha) {
            velocidadX = velocidadCaminar;
            mirandoDerecha = true;
            intentandoMoverse = true;
        }
        if (arriba){ saltar();}
        if (atacar){ intentarAtacar();}
    }

    private void saltar() {
        if (saltosDisponibles > 0) {
            velocidadY = VELOCIDAD_SALTO;
            saltosDisponibles--;
            enElSuelo = false;
        }
    }

    private void intentarAtacar() {
        if (!atacando && tiempoCooldown <= 0) {
            atacando = true;
            tiempoAtaque = 0;
            posicionarHitbox();
        }
    }

    private void updateCombate(float delta) {
        if (tiempoCooldown > 0) tiempoCooldown -= delta;

        if (atacando) {
            tiempoAtaque += delta;
            posicionarHitbox();
            if (tiempoAtaque >= DURACION_GOLPE) {
                atacando = false;
                tiempoCooldown = COOLDOWN_GOLPE;
            }
        }
    }

    private void posicionarHitbox() {
        if (mirandoDerecha)
            hitboxAtaque.setPosition(boundingBox.x + boundingBox.width, boundingBox.y + 20);
        else
            hitboxAtaque.setPosition(boundingBox.x - hitboxAtaque.getWidth(), boundingBox.y + 20);
    }

    private void checkColisionX(Array<Rectangle> colisiones) {
        for (Rectangle colision : colisiones) {
            if (boundingBox.overlaps(colision)) {
                if (velocidadX > 0) boundingBox.x = colision.x - boundingBox.width;
                else if (velocidadX < 0) boundingBox.x = colision.x + colision.width;
                break;
            }
        }
    }

    private void checkColisionY(Array<Rectangle> colisiones) {
        enElSuelo = false;
        for (Rectangle colision : colisiones) {
            if (boundingBox.overlaps(colision)) {
                if (velocidadY < 0) {
                    boundingBox.y = colision.y + colision.height;
                    enElSuelo = true;
                    saltosDisponibles = 2;
                    velocidadY = 0;
                } else if (velocidadY > 0) {
                    boundingBox.y = colision.y - boundingBox.height;
                    velocidadY = 0;
                }
                break;
            }
        }
    }

    public void recibirGolpe(int fuerzaAtacante, int direccionEmpuje) {
        float defensaVal = (tipo.getDefensa() + (armaEquipada != null ? armaEquipada.getModDefensa() : 0));
        float reduccion = defensaVal * 0.5f;
        float danio = (10 + fuerzaAtacante * 2) - reduccion;
        if (danio < 1) danio = 1;

        this.danioAcumulado += danio;
        float factorVuelo = 1f + (danioAcumulado / 40f);
        this.velocidadX = (100f + fuerzaAtacante * 40f) * factorVuelo * direccionEmpuje;
        this.velocidadY = (50f + fuerzaAtacante * 20f) * factorVuelo;
        this.enElSuelo = false;
    }

    public void sacarVida() {
        if (vidas > 0) vidas--;
    }

    public void equiparArma(Arma arma) {
        this.armaEquipada = arma;
        recalcularStats();
    }

    private void recalcularStats() {
        int vBase = tipo.getVelocidad();
        int modV = (armaEquipada != null) ? armaEquipada.getModVelocidad() : 0;
        this.velocidadCaminar = 100f + ((vBase + modV) * 30f);
    }

    private void actualizarEstadoAnimacion() {
        if (atacando){ estadoActual = "golpe1";}
        else if (intentandoMoverse){
            System.out.println("corriendo");
            estadoActual = "correr";}
        else{ estadoActual = "idle";}
    }

    public DatosPersonaje generarDatos() {
        String nombreArma = (armaEquipada != null) ? armaEquipada.name() : "";
        return new DatosPersonaje(
            boundingBox.x, boundingBox.y,
            mirandoDerecha,
            estadoActual,
            (armaEquipada != null),
            nombreArma,
            vidas
        );
    }

    public Rectangle getHitbox() { return boundingBox; }
    public Rectangle getHitboxAtaque() { return hitboxAtaque; }
    public boolean isAtacando() { return atacando; }
    public int getFuerzaTotal() {
        return tipo.getFuerza() + (armaEquipada != null ? armaEquipada.getModFuerza() : 0);
    }
    public int getVidas() {
        return this.vidas;
    }
    public boolean tieneArma() { return armaEquipada != null; }
    public boolean estaMuerto() { return vidas <= 0; }
    public void resetear(float x, float y) {
        boundingBox.setPosition(x, y);
        velocidadX = 0; velocidadY = 0;
        danioAcumulado = 0;
        armaEquipada = null;
        recalcularStats();
    }
}
