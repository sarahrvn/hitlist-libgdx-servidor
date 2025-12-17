package com.punchline.hitlist.servidor.logica;

import com.badlogic.gdx.maps.MapLayer;
import com.badlogic.gdx.maps.MapObjects;
import com.badlogic.gdx.maps.objects.RectangleMapObject;
import com.badlogic.gdx.maps.tiled.TiledMap;
import com.badlogic.gdx.maps.tiled.TmxMapLoader;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.utils.Array;

public class MapaServidor {
    private TiledMap mapa;
    private Array<Rectangle> colisiones;
    private Array<Rectangle> colisionesVacio;
    public float spawnX, spawnY;

    public MapaServidor(String rutaTmx) {
        mapa = new TmxMapLoader().load(rutaTmx);
        colisiones = new Array<>();
        colisionesVacio = new Array<>();

        cargarCapas();

        int mapWidth = mapa.getProperties().get("width", Integer.class);
        int tileWidth = mapa.getProperties().get("tilewidth", Integer.class);
        int mapHeight = mapa.getProperties().get("height", Integer.class);
        int tileHeight = mapa.getProperties().get("tileheight", Integer.class);

        float anchoTotal = mapWidth * tileWidth;
        float altoTotal = mapHeight * tileHeight;

        spawnX = anchoTotal / 2f;
        spawnY = altoTotal * 0.8f;
    }

    private void cargarCapas() {
        procesarCapa("Colisiones", colisiones);
        procesarCapa("Vacio", colisionesVacio);
    }

    private void procesarCapa(String nombreCapa, Array<Rectangle> destino) {
        MapLayer layer = mapa.getLayers().get(nombreCapa);
        if (layer != null) {
            MapObjects objects = layer.getObjects();
            for (RectangleMapObject rectObj : objects.getByType(RectangleMapObject.class)) {
                destino.add(rectObj.getRectangle());
            }
        }
    }

    public Array<Rectangle> getColisiones() { return colisiones; }
    public Array<Rectangle> getColisionesVacio() { return colisionesVacio; }
}
