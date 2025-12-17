package com.punchline.hitlist.servidor.logica;

import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.utils.Array;
import com.punchline.hitlist.elementosJuego.Arma;
import com.punchline.hitlist.red.paquetes.DatosEspada;

public class EspadaLogica {
    private Rectangle boundingBox;
    private float velocidadY = 0;
    private final float GRAVEDAD = -1000;
    private boolean activa = true;
    private Arma tipo;

    public EspadaLogica(float x, float y, Arma tipo) {
        this.tipo = tipo;
        this.boundingBox = new Rectangle(x, y, 32, 32);
    }

    public void update(float delta, Array<Rectangle> colisiones) {
        if (!activa) return;

        velocidadY += GRAVEDAD * delta;
        boundingBox.y += velocidadY * delta;

        for (Rectangle colision : colisiones) {
            if (boundingBox.overlaps(colision)) {
                boundingBox.y = colision.y + colision.height;
                velocidadY = 0;
                break;
            }
        }
    }

    public DatosEspada generarDatos() {
        return new DatosEspada(boundingBox.x, boundingBox.y, tipo.name(), activa);
    }

    public Rectangle getArea() { return boundingBox; }
    public boolean isActiva() { return activa; }
    public Arma getTipo() { return tipo; }
    public void destruir() { this.activa = false; }
}
